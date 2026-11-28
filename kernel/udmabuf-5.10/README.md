# Experimental udmabuf for Android 12 / 5.10

This is the Android common kernel 5.10 udmabuf driver, from tag
`android12-5.10-2025-05_r1`. It is being compiled out of tree against an
Android 12 GKI 5.10 development kit as a possible provider for the Galaxy Tab
S8+ stock kernel, which reports `# CONFIG_UDMABUF is not set`. The stock 64 MiB
limit remains; OneiOS splits larger imports. Check the kernel ABI, symbol
versions and recovery path before using this experimental module on a device.

The device has the `shmem_mapping` and `memfd_fcntl` functions but does not
export them. The module resolves both with a temporary kprobe at load time and
refuses registration when either is unavailable, preserving the seal checks.
Its DDK is from 5.10.252, not the tablet's 5.10.236; the edited release string
is only a build experiment and is not proof of binary compatibility.

2026-11-28, SM-X806B: a default `verify_only=1` load passed the kernel's ABI checks
and deliberately returned ECANCELED. A `verify_only=0` load then registered the
device for this boot. `gpuctl probe`, `routes` and `submit` passed; the submit
reported zero GPU faults. An iOS session detected 3D, but its first guest frame
and usable UI have not been verified. This is not a persistent installation.
