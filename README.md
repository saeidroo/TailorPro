# TailorPro

A professional, offline-first Android workspace for tailoring: customer measurements, garment design, pattern drafting, fabric estimation, and learning resources.

**Current status:** The Android/Kotlin/Compose foundation is on `setup/android-foundation`. The repository contains preliminary pattern-geometry components and tests, including curve sampling/arc-length estimation and a conservative subset of sleeve-walking contact solving. These are not yet a production-certified drafting system.

**Active priority:** complete and validate the native pattern-making engine before unrelated app sections. The first acceptance scope remains the three pilot women's blocks:
- `w_blouse`
- `w_shirt`
- `w_tunic`

All measurements use centimetres. The current code is still a preliminary prototype; completing a geometry primitive or adding a unit test does not certify a complete block. Broader women's, men's, and children's support remains an architectural goal and is deferred until the pattern engine's pilot blocks pass source-traceable geometry, seam, fit, and test acceptance.

See [README.fa.md](README.fa.md) for the Persian project overview and [the measurement/geometry acceptance contract](docs/pattern/measurement-and-geometry-acceptance-contract-fa.md) for the current technical decisions and implementation-status boundaries.

A failed GitHub Actions run that stops before runner allocation is not evidence that Kotlin tests or Gradle compilation failed. CI infrastructure status must be reported separately from code/test status.


## Photo-based pattern research: SewFormer

SewFormer is tracked as a pinned Git submodule at `external/SewFormer`. It is a research reference, not a ready-to-run Android component. Its Python/PyTorch runtime and model weights are separate dependencies; adding the submodule does not mean offline Android inference has been implemented.

Before redistribution or packaging, review the code, model-weight, and training-data licenses. Image-derived geometry must be validated before it can enter a TailorPro pattern. It must never overwrite a customer's confirmed body measurements.

Persian architecture and integration notes:
- [SewFormer offline architecture](docs/SEWFORMER_OFFLINE_ARCHITECTURE_FA.md)
- [Core tailoring workflow](docs/CORE_WORKFLOW_FA.md)
- [Pattern Studio v14 replacement map](docs/5-map-fa.txt)
