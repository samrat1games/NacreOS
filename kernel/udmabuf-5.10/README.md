# Experimental udmabuf for Android 12 / 5.10

This is the Android common kernel 5.10 udmabuf driver, from tag
`android12-5.10-2025-05_r1`. It is being compiled out of tree against an
Android 12 GKI 5.10 development kit as a possible provider for the Galaxy Tab
S8+ stock kernel, which reports `# CONFIG_UDMABUF is not set`. The stock 64 MiB
limit remains; OneiOS splits larger imports. No compatibility, load, buffer,
or GPU test on the tablet has passed yet. Never load the result until its
kernel ABI, symbol versions, and recovery path have been checked.
