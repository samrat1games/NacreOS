# Experimental udmabuf for Android 12 / 5.10

This is the Android common kernel 5.10 udmabuf driver, from tag
`android12-5.10-2025-05_r1`. It is being compiled out of tree against an
Android 12 GKI 5.10 development kit as a possible provider for the Galaxy Tab
S8+ stock kernel, which reports `# CONFIG_UDMABUF is not set`. The stock 64 MiB
limit remains; OneiOS splits larger imports. No compatibility, load, buffer,
or GPU test on the tablet has passed yet. Never load the result until its
kernel ABI, symbol versions, and recovery path have been checked.

The device has the `shmem_mapping` and `memfd_fcntl` functions but does not
export them. The module resolves both with a temporary kprobe at load time and
refuses registration when either is unavailable, preserving the seal checks.
Its DDK is from 5.10.252, not the tablet's 5.10.236; the edited release string
is only a build experiment and is not proof of binary compatibility.
