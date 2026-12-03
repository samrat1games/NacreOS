//! Read the owner's Sileo Debian package without running its maintainer scripts.
//! The guest still needs a working package bootstrap and a verified app registration.

use anyhow::{bail, Context, Result};
use std::collections::BTreeSet;
use std::io::{Cursor, Read, Write};
use std::path::{Component, Path};
use sha2::{Digest, Sha256};

const MAX_DEB: u64 = 64 * 1024 * 1024;
const MAX_UNPACKED: usize = 128 * 1024 * 1024;
const MAX_FILES: usize = 10000;
// Official Procursus iOS 16+ rootless bootstrap, fetched 2026-12-03. Pin the complete archive before
// allowing its executables into the owner trust cache; a changed bootstrap requires a separate review.
const BOOTSTRAP_SHA256: &str = "8354c3aa1ecdad8ebc47d9a76dfca6f830a2b757278068bd33b98bf1d638a9cb";

struct BootstrapEntry {
    path: String,
    owner: (u32, u32),
    mode: u32,
    content: BootstrapContent,
}
enum BootstrapContent { Directory, File(Vec<u8>), Link(String) }

fn read_bootstrap(path: &Path) -> Result<Vec<BootstrapEntry>> {
    if std::fs::metadata(path).with_context(|| path.display().to_string())?.len() > MAX_DEB {
        bail!("{}: bootstrap exceeds compressed size limit", path.display());
    }
    let compressed = std::fs::read(path).with_context(|| path.display().to_string())?;
    if compressed.len() > MAX_DEB as usize || format!("{:x}", Sha256::digest(&compressed)) != BOOTSTRAP_SHA256 {
        bail!("{}: bootstrap SHA-256 does not match the reviewed Procursus archive", path.display());
    }
    let decoder = ruzstd::decoding::StreamingDecoder::new(Cursor::new(compressed)).context("invalid bootstrap zstd stream")?;
    let mut archive = tar::Archive::new(decoder);
    let mut out = Vec::new();
    let mut names = BTreeSet::new();
    let mut total = 0usize;
    for entry in archive.entries()? {
        oneios_common::job::check()?;
        let mut entry = entry?;
        let path = entry.path()?.into_owned();
        let parts: Vec<_> = path.components().filter(|c| *c != Component::CurDir).collect();
        if parts.iter().any(|c| !matches!(c, Component::Normal(_))) { bail!("unsafe bootstrap path: {}", path.display()); }
        if parts.is_empty() || (parts.len() == 1 && parts[0].as_os_str() == "var") { continue; }
        if parts.len() < 2 || parts[0].as_os_str() != "var" || parts[1].as_os_str() != "jb" {
            bail!("bootstrap entry is outside /var/jb: {}", path.display());
        }
        let rel = parts[1..].iter().map(|c| c.as_os_str().to_str().context("non-UTF-8 bootstrap path")).collect::<Result<Vec<_>>>()?.join("/");
        if !names.insert(rel.clone()) || out.len() >= MAX_FILES { bail!("duplicate or too many bootstrap entries: {rel}"); }
        let header = entry.header();
        let mode = header.mode()? & 0o7777;
        let owner = (u32::try_from(header.uid()?)?, u32::try_from(header.gid()?)?);
        let kind = header.entry_type();
        let content = if kind.is_dir() {
            BootstrapContent::Directory
        } else if kind.is_symlink() {
            let link = entry.link_name()?.context("bootstrap symlink without target")?;
            BootstrapContent::Link(link.to_str().context("non-UTF-8 bootstrap symlink")?.to_string())
        } else if kind.is_file() {
            let size = usize::try_from(entry.size())?;
            total = total.checked_add(size).context("bootstrap size overflow")?;
            if total > MAX_UNPACKED { bail!("bootstrap exceeds unpacked size limit"); }
            let mut bytes = Vec::with_capacity(size);
            entry.read_to_end(&mut bytes)?;
            if crate::macho::is_macho(&bytes) {
                for slice in crate::macho::describe(&bytes).map_err(|e| anyhow::anyhow!("{rel}: {e}"))? {
                    if slice.hash != "sha256" { bail!("{rel}: unsupported trust-cache hash {}", slice.hash); }
                }
            }
            BootstrapContent::File(bytes)
        } else { bail!("unsupported bootstrap entry type: {rel}"); };
        out.push(BootstrapEntry { path: rel, owner, mode, content });
    }
    for required in ["jb/.procursus_strapped", "jb/usr/bin/apt-get", "jb/usr/bin/dpkg", "jb/Library/dpkg/status"] {
        if !names.contains(required) { bail!("bootstrap is missing {required}"); }
    }
    let links: BTreeSet<&str> = out.iter().filter_map(|entry| match entry.content {
        BootstrapContent::Link(_) => Some(entry.path.as_str()), _ => None,
    }).collect();
    for entry in &out {
        let mut parent = Path::new(&entry.path).parent();
        while let Some(path) = parent {
            if path.to_str().is_some_and(|path| links.contains(path)) {
                bail!("bootstrap entry follows an archive symlink: {}", entry.path);
            }
            parent = path.parent();
        }
    }
    Ok(out)
}

/// Stage the pinned bootstrap without executing any of its scripts. A pre-existing jb tree is never overwritten.
pub fn stage_bootstrap(cx: &mut crate::tweaks::Context, path: &Path) -> Result<()> {
    let entries = read_bootstrap(path)?;
    if cx.data.lexists("jb")? { bail!("Data seed already contains /private/var/jb; refusing to overwrite it"); }
    // Links last: writing a later archive member can never follow an archive-provided symlink.
    for entry in &entries {
        match &entry.content {
            BootstrapContent::Directory => cx.data.mkdir(&mut cx.m, &entry.path, entry.owner, entry.mode)?,
            BootstrapContent::File(bytes) => {
                cx.data.write(&mut cx.m, &entry.path, bytes, entry.owner, entry.mode, None)?;
                if crate::macho::is_macho(bytes) {
                    for slice in crate::macho::describe(bytes).map_err(|e| anyhow::anyhow!("{}: {e}", entry.path))? {
                        cx.trusted.push(crate::trust_entry(&format!("/private/var/{}", entry.path), &slice, &[]));
                    }
                }
            }
            BootstrapContent::Link(_) => {}
        }
    }
    for entry in &entries {
        if let BootstrapContent::Link(target) = &entry.content {
            cx.data.symlink(&mut cx.m, &entry.path, target, entry.owner)?;
        }
    }
    cx.say("off", "Sileo bootstrap", &format!("{} Procursus entries staged and signed binaries added to owner trust; execution, package installation and dynamic trust remain unverified", entries.len()), None);
    Ok(())
}

/// An application file, relative to Sileo.app, with its executable bit retained.
#[derive(Debug)]
pub struct File {
    pub path: String,
    pub bytes: Vec<u8>,
    pub executable: bool,
}

struct Limited(Vec<u8>);
impl Write for Limited {
    fn write(&mut self, bytes: &[u8]) -> std::io::Result<usize> {
        if bytes.len() > MAX_UNPACKED.saturating_sub(self.0.len()) {
            return Err(std::io::Error::other("Sileo archive exceeds the unpacked size limit"));
        }
        self.0.extend_from_slice(bytes);
        Ok(bytes.len())
    }
    fn flush(&mut self) -> std::io::Result<()> { Ok(()) }
}

fn ar_member<'a>(deb: &'a [u8], wanted: &str) -> Result<&'a [u8]> {
    if !deb.starts_with(b"!<arch>\n") { bail!("not a Debian ar archive"); }
    let mut at = 8usize;
    let mut found = None;
    while at < deb.len() {
        let h = deb.get(at..at + 60).context("truncated ar header")?;
        if &h[58..60] != b"`\n" { bail!("invalid ar header"); }
        let name = std::str::from_utf8(&h[..16])?.trim().trim_end_matches('/');
        let size: usize = std::str::from_utf8(&h[48..58])?.trim().parse().context("invalid ar member size")?;
        let start = at.checked_add(60).context("ar size overflow")?;
        let end = start.checked_add(size).context("ar size overflow")?;
        let body = deb.get(start..end).context("truncated ar member")?;
        if name == wanted {
            if found.replace(body).is_some() { bail!("duplicate {wanted} member"); }
        }
        at = end.checked_add(size % 2).context("ar size overflow")?;
        if at > deb.len() { bail!("truncated ar padding"); }
    }
    found.with_context(|| format!("missing {wanted} member"))
}

fn xz(bytes: &[u8]) -> Result<Vec<u8>> {
    let mut out = Limited(Vec::new());
    lzma_rs::xz_decompress(&mut Cursor::new(bytes), &mut out).context("invalid xz archive")?;
    Ok(out.0)
}

/// Extract only the Sileo application from a Debian package. Refuses links, special files,
/// duplicate names, traversal and executables without a parseable signature; never extracts directly to the host.
pub fn read_deb(path: &Path) -> Result<Vec<File>> {
    let mut input = std::fs::File::open(path).with_context(|| path.display().to_string())?;
    if input.metadata()?.len() > MAX_DEB { bail!("Sileo package exceeds size limit"); }
    let mut deb = Vec::new();
    input.read_to_end(&mut deb)?;
    if ar_member(&deb, "debian-binary")? != b"2.0\n" { bail!("unsupported Debian package format"); }
    let control = xz(ar_member(&deb, "control.tar.xz")?)?;
    let mut metadata = None;
    for entry in tar::Archive::new(Cursor::new(control)).entries()? {
        let mut entry = entry?;
        if entry.path()?.as_ref() == Path::new("./control") || entry.path()?.as_ref() == Path::new("control") {
            if metadata.is_some() || !entry.header().entry_type().is_file() || entry.size() > 65536 {
                bail!("invalid or duplicate Debian control file");
            }
            let mut value = String::new();
            entry.read_to_string(&mut value)?;
            metadata = Some(value);
        }
    }
    let metadata = metadata.context("missing Debian control file")?;
    if !metadata.lines().any(|l| l.trim_end() == "Package: org.coolstar.sileo") {
        bail!("package is not org.coolstar.sileo");
    }
    let data = xz(ar_member(&deb, "data.tar.xz")?)?;
    let mut files = Vec::new();
    let mut names = BTreeSet::new();
    for entry in tar::Archive::new(Cursor::new(data)).entries()? {
        let mut entry = entry?;
        let path = entry.path()?.into_owned();
        let components: Vec<_> = path.components().filter(|c| *c != Component::CurDir).collect();
        if components.iter().any(|c| !matches!(c, Component::Normal(_))) { bail!("unsafe package path: {}", path.display()); }
        if components.len() < 2 || components[0].as_os_str() != "Applications" || components[1].as_os_str() != "Sileo.app" {
            continue;
        }
        let rel = components[2..].iter().map(|c| c.as_os_str().to_str().context("non-UTF-8 Sileo path")).collect::<Result<Vec<_>>>()?.join("/");
        if rel.is_empty() { continue; }
        let kind = entry.header().entry_type();
        if kind.is_dir() { continue; }
        if !kind.is_file() { bail!("unsupported Sileo file type: {rel}"); }
        if !names.insert(rel.clone()) || files.len() >= MAX_FILES { bail!("duplicate or too many Sileo files: {rel}"); }
        let executable = entry.header().mode()? & 0o111 != 0;
        let mut bytes = Vec::new();
        entry.read_to_end(&mut bytes)?;
        if crate::macho::is_macho(&bytes) {
            crate::macho::describe(&bytes).map_err(|e| anyhow::anyhow!("{rel}: {e}"))?;
        }
        files.push(File { path: rel, bytes, executable });
    }
    if !names.contains("Info.plist") || !names.contains("Sileo") { bail!("Sileo.app is missing Info.plist or its executable"); }
    let executable = files.iter().find(|f| f.path == "Sileo").unwrap();
    if !executable.executable || !crate::macho::is_macho(&executable.bytes) { bail!("Sileo executable is not an executable signed Mach-O"); }
    Ok(files)
}

/// Place the checked application in the Data seed and add every signed Mach-O to owner trust.
/// The kernel provides an app view; the guest still needs a verified package bootstrap and registration.
pub fn stage(cx: &mut crate::tweaks::Context, deb: &Path, libs: Option<&Path>) -> Result<()> {
    let files = read_deb(deb)?;
    // Sileo's @rpaths include /var/jb/usr/lib. Do not add a jailbreak marker there: this is the rootful build.
    // Validate both libraries before changing the seed; an explicitly supplied incomplete set is an error.
    let mut library_files = Vec::new();
    if let Some(libs) = libs {
        for name in ["liblzma.5.dylib", "libzstd.1.dylib"] {
            let source = libs.join(name);
            let bytes = std::fs::read(&source).with_context(|| source.display().to_string())?;
            if !crate::macho::is_macho(&bytes) { bail!("{} is not a Mach-O", source.display()); }
            let slices = crate::macho::describe(&bytes).map_err(|e| anyhow::anyhow!("{}: {e}", source.display()))?;
            if !slices.iter().any(|slice| slice.arch == "arm64" || slice.arch == "arm64e") {
                bail!("{} has no arm64 slice", source.display());
            }
            library_files.push((name, bytes, slices));
        }
    }
    let base = "oneios/sileo/Applications/Sileo.app";
    cx.data.mkdir(&mut cx.m, base, crate::tree::ROOT, 0o755)?;
    for file in &files {
        let dest = format!("{base}/{}", file.path);
        let parent = crate::tree::dirname(&dest);
        cx.data.mkdir(&mut cx.m, parent, crate::tree::ROOT, 0o755)?;
        cx.data.write(&mut cx.m, &dest, &file.bytes, crate::tree::ROOT, if file.executable { 0o755 } else { 0o644 }, None)?;
        if crate::macho::is_macho(&file.bytes) {
            for slice in crate::macho::describe(&file.bytes).map_err(|e| anyhow::anyhow!("{}: {e}", file.path))? {
                cx.trusted.push(crate::trust_entry(&format!("/private/var/{dest}"), &slice, &[]));
            }
        }
    }
    if !library_files.is_empty() {
        cx.data.mkdir(&mut cx.m, "jb/usr/lib", crate::tree::ROOT, 0o755)?;
        for (name, bytes, slices) in &library_files {
            let dest = format!("jb/usr/lib/{name}");
            cx.data.write(&mut cx.m, &dest, bytes, crate::tree::ROOT, 0o755, None)?;
            for slice in slices {
                cx.trusted.push(crate::trust_entry(&format!("/private/var/{dest}"), slice, &[]));
            }
        }
    }
    let libraries = if !library_files.is_empty() || (cx.data.lexists("jb/usr/lib/liblzma.5.dylib")? && cx.data.lexists("jb/usr/lib/libzstd.1.dylib")?) {
        "liblzma and libzstd staged (guest loading unverified)"
    } else { "the required liblzma and libzstd were not supplied" };
    let bootstrap = if cx.data.lexists("jb/.procursus_strapped")? { "APT bootstrap staged; execution and installation are unverified" } else { "APT bootstrap is not implemented" };
    cx.say("off", "Sileo", &format!("{} files staged in /private/var/{base}; {libraries}; application mount and registration are unverified, {bootstrap}", files.len()), None);
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_bad_ar_headers() {
        assert!(ar_member(b"not an archive", "data.tar.xz").is_err());
        assert!(ar_member(b"!<arch>\nshort", "data.tar.xz").is_err());
    }

    #[test]
    fn supplied_package_when_available() {
        let Some(path) = std::env::var_os("ONEIOS_TEST_SILEO_DEB") else { return };
        let files = read_deb(Path::new(&path)).expect("the supplied Sileo package must be readable");
        assert!(files.iter().any(|f| f.path == "Sileo" && f.executable));
        assert!(files.iter().any(|f| f.path == "Info.plist"));
    }

    #[test]
    fn supplied_rootless_bootstrap_when_available() {
        let Some(path) = std::env::var_os("ONEIOS_TEST_SILEO_BOOTSTRAP") else { return };
        let entries = read_bootstrap(Path::new(&path)).expect("pinned bootstrap must be readable");
        assert!(entries.iter().any(|e| e.path == "jb/.procursus_strapped"));
        assert!(entries.iter().any(|e| e.path == "jb/usr/bin/dpkg"));
        assert!(entries.iter().any(|e| e.path == "jb/usr/bin/apt-get"));
    }
}
