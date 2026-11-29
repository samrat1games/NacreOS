# Loadable kernel helpers the runtime ships

These are not Android programs: `elf-check.sh` sees them as static ELF files and does not try to run them. The
session's script loads one only when the running kernel is exactly the one it was built for.

## `udmabuf-5.10.236-X806BXXSBEZE1.ko`

The Galaxy Tab S8+ (SM-X806B) stock kernel has `CONFIG_UDMABUF` unset, so there is no `/dev/udmabuf`: xnuhost's
3D path cannot turn the guest's pages into dma-bufs and falls back to 2D. This module adds that device. It is the
out-of-tree module of `kernel/udmabuf-5.10`, built against Android 12 GKI 5.10 for the tablet's exact kernel:

- release: `5.10.236-android12-9-32140295-abX806BXXSBEZE1`
- vermagic: `5.10.236-android12-9-32140295-abX806BXXSBEZE1 SMP preempt mod_unload modversions aarch64`
- SHA-256: `c04d25fc7cf7925b68fd71aaf90721e849eb919cf0a68b81f98b3c8ada93985e`
- 28,720 bytes, ELF 64-bit ARM aarch64 relocatable

On 2026-11-28 this build loaded on the tablet and `gpuctl probe`, all four `routes` imports and `gpuctl submit`
passed on its Adreno 730. It is not persistent: it is loaded again for each boot by `oneios_switch.sh`, which
requires `/proc/sys/kernel/osrelease` to equal the release above, the file to be root-owned, and the SHA-256 to
match before it runs `insmod verify_only=0`. Any mismatch, a missing file, or `insmod` failing leaves the session
on the 2D path; it never loads a module for another kernel. See `docs/gpu.md`.

The source, its ABI notes and the tablet's symbol CRCs are in `kernel/udmabuf-5.10/`. A new kernel build (a
firmware update changes the release string) needs a new module and a new pin; do not rename this one to fit.
