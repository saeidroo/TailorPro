# TailorPro

A professional, offline-first Android workspace for tailoring: customer measurements, garment design, pattern drafting, fabric estimation, and learning resources.

**Current status:** The Android/Kotlin/Compose foundation is on `setup/android-foundation`. The repository contains preliminary pattern-geometry components and tests, including curve sampling/arc-length estimation and a conservative subset of sleeve-walking contact solving. These are not yet a production-certified drafting system.

The active engineering scope is deliberately limited to completing the measurement system and three native women's blocks:
- `w_blouse`
- `w_shirt`
- `w_tunic`

All measurements use centimetres. Broader women's, men's, and children's support remains an architectural goal, but unrelated feature work is deferred until the current measurement and block acceptance criteria are met.

See [README.fa.md](README.fa.md) for the Persian project overview and [the measurement/geometry acceptance contract](docs/pattern/measurement-and-geometry-acceptance-contract-fa.md) for the current technical decisions and implementation-status boundaries.

A failed GitHub Actions run that stops before runner allocation is not evidence that Kotlin tests or Gradle compilation failed. CI infrastructure status must be reported separately from code/test status.
