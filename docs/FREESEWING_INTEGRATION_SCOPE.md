# FreeSewing Integration — Minimal Scope

Project: TailorPro  
Branch: setup/android-foundation  
Status: Research / scope proposal only  
Date: 2026-11-22

## 1. Goal

Add a made-to-measure pattern-generation capability using FreeSewing. The first milestone is deliberately narrow:

- Select one existing FreeSewing design.
- Supply only the required body measurements for that design.
- Map TailorPro measurement IDs to the exact FreeSewing measurement keys.
- Set only the design options needed for a usable first pattern.
- Generate and export a printable pattern (PDF) and an editable vector pattern (SVG).
- Preserve the design/version, measurements, options, and generated artifact metadata so a past pattern can be identified and audited.

This document does not authorize implementation, adding measurement fields, or changing the current measurement catalog.

## 2. Verified FreeSewing workflow

FreeSewing's documented workflow is: choose a design, provide the measurements required by that design, then customize the draft. If required measurements are missing, the editor returns the user to the measurements view. Design-specific options control fit and style. Export includes tiled ISO paper-size PDFs and SVG.

Official references:
- Editor workflow and exports: https://freesewing.eu/docs/editor/
- Measurement entry: https://freesewing.eu/docs/editor/views/measurements/
- Design catalogue: https://freesewing.eu/designs/
- FreeSewing model: https://freesewing.eu/docs/about/

FreeSewing generates a pattern from measurements and design settings; it is not simply grading a ready-made size chart.

## 3. Candidate pilot: Simon button-down shirt

Simon is a real button-down shirt design, not merely a generic body block. Its published required measurements are:

1. Biceps circumference
2. Chest circumference
3. HPS to bust
4. HPS to waist back
5. Neck circumference
6. Shoulder to shoulder
7. Shoulder slope
8. Waist to armpit
9. Waist to hips
10. Waist circumference
11. Hips circumference
12. Shoulder to wrist
13. Wrist circumference

Optional measurement: High bust.

Source: https://freesewing.eu/docs/designs/simon/

### 3.1 Preliminary mapping to TailorPro

| FreeSewing measurement | Existing TailorPro candidate | Mapping status |
|---|---|---|
| Neck circumference | NECK_CIRC | Candidate only; confirm exact measurement protocol and units |
| Chest circumference | CHEST_BUST_CIRC | NOT MAPPED: current ID conflates chest/bust concepts; resolve exact definition first |
| Waist circumference | WAIST_CIRC_NATURAL | Candidate; confirm level and protocol |
| Hips circumference | HIP_CIRC_FULL | Candidate; confirm exact hip level and distinction from maximum hip/seat |
| High bust (optional) | HIGH_BUST_CIRC | Candidate; optional FreeSewing input, still requires method validation |
| Shoulder to shoulder | SHOULDER_WIDTH | NOT MAPPED: ISO shoulder-width candidates are distinct; verify FreeSewing endpoint definition |
| HPS to bust | SHOULDER_TO_BUST | NOT MAPPED: HPS is high point shoulder; existing candidate starts at side neck point in a different standard definition |
| HPS to waist back | BACK_NECK_TO_WAIST | NOT MAPPED: do not assume back neck point equals HPS; inspect FreeSewing measurement definition |
| Waist to armpit | ARMHOLE_DEPTH | NOT MAPPED: likely different endpoints/measurement path; inspect exact definition |
| Waist to hips | WAIST_TO_HIP | NOT MAPPED: current concept unresolved between vertical and surface distance; inspect FreeSewing definition |
| Biceps circumference | No current Category A ID | Missing from current catalog |
| Shoulder slope | No confirmed current Category A ID | Missing as a confirmed measurement; do not infer from shoulder width |
| Shoulder to wrist | No current Category A ID | Missing from current catalog |
| Wrist circumference | No current Category A ID | Missing from current catalog |

Conclusion: Simon cannot safely be connected to the current measurement catalog by name matching. At least four required measurements have no current catalog counterpart, and several apparent matches remain semantically unresolved. Therefore, do not add all Simon measurements blindly and do not mark any current measurement as FreeSewing-compatible yet.

## 4. Important alternative: Brian body block

Brian is FreeSewing's foundational menswear body block, not a finished shirt pattern. Its required measurements are:

- Biceps circumference
- Chest circumference
- HPS to bust
- HPS to waist back
- Neck circumference
- Shoulder to shoulder
- Shoulder slope
- Waist to armpit
- Shoulder to wrist
- Wrist circumference

Optional: High bust.

Source: https://freesewing.eu/docs/designs/brian/

Brian does not shape the waist; its documentation says it runs straight down from the chest. It may be useful as a technical test/block, but it should not be presented as the first finished garment pattern. Its measurement list is also not materially simpler than Simon's.

## 5. Minimal data contract for a pattern request

Only the following data is in scope for the first milestone:

### A. Design identity
- FreeSewing design key (for example, simon)
- Exact design/package version
- Compatible FreeSewing core version

### B. Measurements
- Exact FreeSewing measurement key
- Value in a single normalized internal unit
- Source TailorPro measurement ID, if mapped
- Measurement date / version
- Validation state (verified, missing, or user-entered override)
- No inferred or silently substituted values

### C. Design options
- Only options exposed by the chosen design and needed for the pilot
- Record option values and defaults used
- Fit/ease settings remain distinct from body measurements

### D. Output
- PDF export suitable for tiled printing
- SVG export for vector editing
- Paper size and scale information
- Generation timestamp and design/version metadata
- Preserve the generated artifact; do not rely only on regenerating it after a design update

## 6. Unit handling

TailorPro's measurement entry/display policy remains centimetres. The integration must define and test an explicit conversion boundary for FreeSewing. Do not assume that a numeric value can be passed unchanged merely because both systems display metric units. Store original customer measurements without destructive conversion; conversion is an adapter responsibility. Fabric consumption remains a separate output and is not part of this milestone.

## 7. Runtime / integration boundary

FreeSewing is a JavaScript library. Its published core package currently documents Node.js >=20 and MIT licensing. Android/Kotlin is not itself the FreeSewing runtime.

Potential execution locations (not yet selected):
- A small Node.js service that generates patterns.
- A controlled JavaScript runtime embedded in the app, if compatibility and package requirements are proven.

Do not select an execution architecture until a minimal proof-of-concept can load one design, pass a measurement set, generate an SVG/PDF, and run on the intended deployment target.

References:
- Core package: https://www.npmjs.com/package/@freesewing/core
- Pattern developer template: https://github.com/freesewing/pattern

## 8. Explicitly out of scope for the first milestone

- Building a new pattern drafting engine.
- Supporting every FreeSewing design.
- Adding all possible body measurements up front.
- Automatic body-shape inference or AI measurement estimation.
- 3D garment simulation.
- Fabric consumption calculation and fabric-layout optimization.
- Custom pattern designer/editor.
- Automatic alteration recommendations.
- Changing or replacing the current Category A measurement registry.
- Any code, database, schema, migration, or UI implementation before scope approval.

## 9. Acceptance criteria for the first milestone

The milestone is complete only when:
1. One design is selected and its exact version is pinned.
2. Every required FreeSewing measurement has a documented definition and a verified TailorPro mapping or a deliberately added new measurement.
3. No required value is guessed, inferred from a similar name, or silently defaulted.
4. Unit conversion is tested with known inputs and outputs.
5. A pattern can be generated reproducibly from the saved design, version, measurements, and options.
6. PDF print tiling/scale and SVG geometry are checked.
7. The pattern is reviewed with a test garment before being treated as production-ready.

## 10. Current decision

- FreeSewing is approved as a research candidate only.
- Simon is a candidate pilot, not yet selected.
- Brian is recorded as a block alternative, not a finished garment.
- No new measurement IDs are approved.
- No existing measurement mappings are approved.
- No code, database, schema, migration, or UI has changed.
- The current Category A measurement validation work remains separate and must not be bypassed.

## 11. Next bounded research step

Compare the exact measurement definitions (not just names) for Simon and one simpler FreeSewing garment design. Then recommend one pilot design based on the smallest safe set of required measurements that can be mapped to validated TailorPro measurements. Only after that comparison should the project decide whether any new measurements are truly necessary.


## 12. Bounded pilot-design comparison (2026-11-22)

### 12.1 Decision method

The pilot is chosen by the smallest *required* measurement set, the number of defensible mappings to the existing TailorPro registry, garment complexity, and whether the remaining gaps can be stated explicitly. A matching label is not proof that two measurement definitions are equivalent. No value may be inferred from a nearby landmark or a similarly named measurement.

### 12.2 Candidate comparison

| FreeSewing design | Garment / role | Required measurements shown in current design documentation | Count | Initial assessment |
|---|---|---|---:|---|
| Sandy | Circle skirt | Waist circumference; Waist to floor; Waist to hips; Hips circumference | 4 | Smallest useful garment candidate in this comparison; 2 likely circumference concepts and 2 vertical lengths still require exact mapping/validation |
| Albert | Apron | Chest circumference; HPS to waist back; Waist circumference; Waist to knee; Hips circumference | 5 | Simple garment, but includes HPS reference and waist-to-knee length not currently represented as validated TailorPro measures |
| Simon | Button-down shirt | Biceps circumference; Chest circumference; HPS to bust; HPS to waist back; Neck circumference; Shoulder to shoulder; Shoulder slope; Waist to armpit; Waist to hips; Waist circumference; Hips circumference; Shoulder to wrist; Wrist circumference | 13 | More complex pilot; multiple arm/shoulder/length measures absent or not safely mapped |
| Teagan | T-shirt | Biceps circumference; Chest circumference; HPS to bust; HPS to waist back; Neck circumference; Shoulder to shoulder; Shoulder slope; Waist to armpit; Waist to hips; Hips circumference; Waist circumference; Shoulder to wrist; Wrist circumference | 13 | Similar measurement burden to Simon; fewer shirt construction details does not reduce required input burden |
| Sarah | Skirt block | Waist circumference; Seat circumference; Waist to seat; Waist to floor; Hips circumference; Waist to hips | 6 | A block rather than a finished garment pattern; useful later as a foundation, but has more required measurements than Sandy |
| Penelope | Pencil skirt | Waist circumference; Seat circumference; Waist to hips; Waist to seat; Waist to knee | 5 | Finished skirt, but requires seat and waist-to-seat concepts not yet mapped and verified |

### 12.3 Sandy mapping audit against TailorPro

FreeSewing's general measurement guidance states that its `hips` measurement is taken at the upper point of the hip bones (often called high hip elsewhere), while `seat` is taken at the fullest part of the buttocks and is below `hips`. It also distinguishes the natural waist from a trouser waistband location. Its FAQ describes waist-to-armpit as a straight vertical measurement and emphasizes a consistent waist reference plane for waist-related vertical measurements. These details show why name-only matching is unsafe.

| FreeSewing input | Possible TailorPro candidate | Mapping status | Reason / remaining work |
|---|---|---|---|
| Waist circumference | `WAIST_CIRC_NATURAL` | CANDIDATE_ONLY | FreeSewing describes natural waist; verify exact placement and protocol against the TailorPro card before approval |
| Hips circumference | `HIP_CIRC_HIGH` | CANDIDATE_ONLY | FreeSewing says upper point of hip bones; TailorPro's candidate upper-hip circumference needs landmark and level comparison before approval |
| Waist to hips | `WAIST_TO_HIGH_HIP` | UNRESOLVED | Confirm exact endpoints, vertical-vs-surface path, and whether TailorPro's intended destination is FreeSewing's upper-hip level |
| Waist to floor | No current validated direct ID | MISSING | `BODY_HEIGHT` is not a substitute; this is a waist-level-to-floor vertical measurement and needs its own definition if Sandy is selected |

No existing ID is approved as a FreeSewing mapping by this comparison. In particular, `HIP_CIRC_FULL` must not be substituted for FreeSewing `hips`, and `WAIST_TO_HIP` must not be substituted for `waist to hips` without endpoint/path verification.

### 12.4 Pilot recommendation

**Recommend Sandy as the first technical pilot candidate, not as a production-approved pattern.** It is a straightforward circle skirt and has four required inputs, materially fewer than Simon/Teagan's thirteen. This reduces the first integration experiment to:
1. Verify the exact FreeSewing measurement definitions and current design version for the four inputs.
2. Validate or reject the two likely TailorPro mappings (`WAIST_CIRC_NATURAL`, `HIP_CIRC_HIGH`).
3. Resolve `WAIST_TO_HIGH_HIP` against FreeSewing's endpoint and measurement path.
4. Add a dedicated waist-to-floor measurement only if the definition review confirms it is genuinely required and no existing ID represents it.
5. Pin the FreeSewing package/design version and generate a reproducible sample SVG/PDF only after the mapping contract is complete.

If the product's first demonstrator must be a men's upper-body garment, retain Simon as a later pilot; do not force the circle-skirt candidate into that product requirement.

### 12.5 Scope guardrails

- This is a research recommendation only; no design is selected for production.
- No new measurement ID is approved in this section.
- No existing measurement is renamed, merged, aliased, or marked validated.
- The Category A review remains independent and must not be bypassed.
- No application code, database, schema, migration, UI, or runtime architecture is changed.
- Unit conversion, pattern version pinning, output scale verification, and test-garment review remain acceptance requirements.

### 12.6 Sources

- FreeSewing Sandy design and required measurements: https://freesewing.eu/docs/designs/sandy/
- FreeSewing Albert design and required measurements: https://freesewing.eu/docs/designs/albert/
- FreeSewing Simon design and required measurements: https://freesewing.eu/docs/designs/simon/
- FreeSewing Teagan design and required measurements: https://freesewing.eu/docs/designs/teagan/
- FreeSewing Sarah block and required measurements: https://freesewing.eu/docs/designs/sarah/
- FreeSewing Penelope design and required measurements: https://freesewing.eu/docs/designs/penelope/
- FreeSewing measurement troubleshooting/landmark guidance (natural waist, hips vs seat, waist-to-armpit): https://freesewing.eu/docs/about/faq/measurements-issues/


## 13. Sandy input-definition audit (2026-11-22)

### 13.1 Verified required inputs

The current FreeSewing Sandy documentation lists exactly four required inputs:
- `waist` — Waist circumference
- `waistToFloor` — Waist to floor
- `waistToHips` — Waist to hips
- `hips` — Hips circumference

Source: https://freesewing.eu/docs/designs/sandy/

### 13.2 Definition-level review

| FreeSewing key | Published definition | TailorPro status |
|---|---|---|
| `waist` | Circumference below the ribcage, around the narrowest/natural waist; tape kept horizontal | `WAIST_CIRC_NATURAL` is a plausible candidate only. The measurement card must be checked for the same natural-waist level and horizontal tape protocol before mapping approval. |
| `hips` | Circumference at the top of the hip bones, with tape around the body at that height | `HIP_CIRC_HIGH` is not automatically equivalent. Compare its exact landmark/level definition with FreeSewing's top-of-hip-bone level. Do not substitute `HIP_CIRC_FULL` or seat/fullest-buttock girth. |
| `waistToHips` | From the waist down to the top of the hip bone, measured at the side | `WAIST_TO_HIGH_HIP` and `WAIST_TO_HIP` remain unresolved candidates. Confirm that the destination landmark and path/vertical convention match. The waist reference plane must be the same as the one used for waist circumference and waist-to-floor. |
| `waistToFloor` | From the waist down to the floor; easiest to measure at the side | No validated current TailorPro ID represents this complete measurement. `BODY_HEIGHT` is not a substitute. A new dedicated measurement may be required if Sandy remains the pilot. |

Official measurement definitions:
- Waist circumference: https://freesewing.eu/docs/measurements/waist/
- Hips circumference: https://freesewing.eu/docs/measurements/hips/
- Waist to hips: https://freesewing.eu/docs/measurements/waisttohips/
- Waist to floor: https://freesewing.eu/docs/measurements/waisttofloor/
- Measurement troubleshooting and consistent waist reference plane; hips-vs-seat distinction: https://freesewing.eu/docs/about/faq/measurements-issues/

### 13.3 Important semantic findings

1. FreeSewing's `hips` means the top of the hip bones (often called high hip elsewhere), not the fullest seat/buttock circumference. FreeSewing explicitly warns that `seat` is lower than `hips`.
2. FreeSewing's `waist` is the natural waist, not necessarily the location where ordinary trousers sit.
3. All waist-related vertical measurements should use one consistent horizontal waist reference plane.
4. FreeSewing defines `waistToFloor` as waist-to-floor height. It must not be derived from stature/body height.
5. The documentation's short text descriptions do not by themselves prove equivalence to an ISO-based TailorPro method. Exact endpoint and path comparison remains mandatory.

### 13.4 Pilot readiness decision

Sandy remains the lowest-input-count candidate identified so far, but it is **not ready for a safe integration proof-of-concept** using the current TailorPro measurement registry.

Minimum outstanding work before implementation:
- Review the exact current TailorPro method cards for `WAIST_CIRC_NATURAL`, `HIP_CIRC_HIGH`, `WAIST_TO_HIGH_HIP`, and `WAIST_TO_HIP`.
- Decide whether a dedicated `WAIST_TO_FLOOR` measurement is necessary and define it with an explicit waist reference plane, side location, vertical direction, footwear/floor conditions, and repeatability instructions.
- Confirm the exact Sandy package/design version and measurement-key contract.
- Only then create a mapping table with approved, rejected, and new-measurement entries.

### 13.5 Scope guardrails

- No mapping is approved by name similarity alone.
- No existing measurement ID is renamed, merged, aliased, or marked validated.
- No new measurement ID is created in the application.
- No code, database, schema, migration, UI, or runtime architecture is changed.
- The Category A measurement review remains in force; this research does not bypass it.
- This section records official FreeSewing definitions, not a claim that the generated skirt has been fit-tested.


## 14. Broader pattern-engine landscape review (2026-11-22)

### 14.1 User requirement clarified

The target is not a single pilot garment or a small fixed FreeSewing catalogue. The product goal is a broad, extensible pattern-generation system that can eventually cover garment families and many styles: tops, shirts, trousers, skirts, dresses, jackets/coats, sleeves, collars, children's clothing, and other specialty items.

No reviewed source can honestly be described as an out-of-the-box engine that already contains every garment model and automatically drafts every style from measurements. Broad coverage requires a combination of:
- a parametric geometry/drafting engine;
- a growing, versioned library of garment blocks, components and style templates;
- measurement definitions and adapters;
- construction rules, seam/edge validation and print/export;
- expert review and physical toile testing for each pattern family/style.

### 14.2 Candidates found

| Candidate | What it actually provides | Strength for TailorPro | Limitation / risk |
|---|---|---|---|
| OpenSloper | Open-source parametric drafting application with formula-driven points/curves, reusable pieces, seam checks, darts, hems, facings, buttons, size grading, material/layout tools, CLI/Python automation, SVG/DXF and tiled PDF | Strongest currently surfaced candidate for a reusable drafting/workflow engine and automation boundary | Version 0.6.0 explicitly described as early release; GPL-3.0; it is a drafting system, not a ready-made catalogue of every garment style. GPL obligations need legal review before embedding/distributing in a proprietary Android product |
| GarmentCode / PyGarment | MIT-licensed modular Python framework for programmatically constructing parametric sewing patterns from panels, components, edges and interfaces; includes garment programs, parameter presets and a configurator | Strong candidate for a broad programmatic pattern library and custom garment-family generation; permissive MIT license is attractive | Research/developer framework, not a complete tailor-facing mobile engine; requires Python environment, authored garment programs and technical integration. Verify which garment programs are mature and printable before adoption |
| Seamly2D | GPLv3+ desktop patternmaking CAD; patterns use formulas and individual custom measurement files or multi-size tables | Mature manual/parametric drafting environment; useful reference and potential authoring tool for building a pattern catalogue | Desktop application, not a ready-to-call Android library or automatic all-style generator; GPLv3+ licensing requires review |
| Valentina | Open-source parametric patternmaking CAD related to Seamly workflows; supports formula-driven patterns and export workflows | Useful for authoring and inspecting professional parametric pattern files | Not established as a mobile embeddable engine; patterns still need to be authored and validated |
| FreeSewing | MIT-licensed JavaScript parametric pattern engine and a curated collection of individual design packages | Useful source of reusable finished patterns and an existing JS engine | Catalogue is finite and design-specific; not a universal generator for every garment or style |
| GarmageNet | Research generative model for 2D sewing panels, sewing relationships and 3D garment initializations, conditioned by text, point clouds or sketches | Interesting future research path for sketch-/prompt-driven design assistance | Research/training pipeline with GPU/PyTorch requirements; repository license is CC BY-NC-ND 4.0, so it is not a safe code-integration candidate for a commercial product without separate permission. Not a proven measurement-to-tailor-ready-pattern engine |

### 14.3 Source references

- OpenSloper official feature/status/licence page: https://www.opensloper.com/
- OpenSloper source repository: https://github.com/opensloper/opensloper
- GarmentCode official repository (MIT): https://github.com/maria-korosteleva/GarmentCode
- GarmentCode research/data overview: https://igl.ethz.ch/projects/GarmentCodeData/
- Seamly2D official repository (GPLv3+): https://github.com/FashionFreedom/Seamly2D
- Valentina project: https://valentinaproject.bitbucket.io/
- FreeSewing organisation and package ecosystem: https://github.com/freesewing
- GarmageNet official implementation and licence: https://github.com/Style3D/garmagenet-impl

### 14.4 Preliminary recommendation

Do not commit the project to FreeSewing as the sole universal engine.

The strongest candidates for the next technical evaluation are:

1. **GarmentCode/PyGarment** as a possible programmatic foundation for building a broad, extensible library of garment families and components. Its MIT licence is a significant advantage, but its developer/research orientation and runtime requirements must be tested.
2. **OpenSloper** as a possible drafting, geometry-validation, authoring and export subsystem. Its CLI/Python automation and formula-based pattern model are attractive, but its early-release status and GPL-3.0 licence are major adoption gates.
3. **FreeSewing** as a supplementary source of already-authored parametric designs, not the only engine.
4. **Seamly2D/Valentina** as reference/authoring tools for human patternmakers, rather than assuming their desktop applications can be embedded directly into Android.

A likely long-term architecture is a TailorPro-owned pattern catalogue and measurement contract, with an engine adapter layer. Different backends may serve different pattern families. A common output contract should preserve pieces, curves, seam pairings, allowances, notches, grainlines, units, scale, and source/version metadata. The user should see one unified pattern workflow even if different backends generate different pattern families.

This is a research direction, not an approved architecture. Do not import, fork, embed, or distribute any candidate before checking its exact licence, dependency licences, runtime, build reproducibility, and generated-output rights.

### 14.5 Required next evaluation before selecting an engine

Run a small but representative technical benchmark, not just a single skirt:
- a basic bodice/top;
- a pair of trousers;
- a skirt;
- a shirt with collar and sleeves;
- a jacket/coat component set.

For each candidate, verify:
- can a developer author a new parametric style without rewriting the engine?
- can the pattern be driven by individual customer measurements and controlled ease?
- are curves, darts, folds, seam allowances, notches, grainlines and paired seam lengths represented?
- can it export true-scale tiled PDF and SVG/DXF?
- can it run as a service or be called reliably from the planned Android architecture?
- can all dependencies and licences be used in the intended distribution model?
- can a pattern be tested against a physical toile?

### 14.6 Guardrails

- No engine is selected or approved for production in this section.
- FreeSewing is no longer assumed to be the sole engine.
- No measurement IDs, measurement methods, database schema, app code, UI, or runtime have changed.
- The current Category A measurement validation work remains a separate prerequisite; this research does not bypass it.


## 15. Seamly2D integration feasibility review (2026-11-22)

### 15.1 Decision scope

Seamly2D is the user's preferred candidate for a focused proof-of-concept, not yet an approved production engine and not a promise of universal garment coverage. It is a parametric patternmaking desktop application. Its own project description states that patterns can consume individual custom-measurement files as well as multi-size measurement files. A pattern file and its drafting formulas are still required for each garment/style family; Seamly2D is not a bundled catalogue that automatically drafts every possible garment.

### 15.2 Integration finding

Do not embed the Seamly2D desktop UI in the Android application and do not make Android depend on a native Qt desktop build.

The technically plausible first integration route is a separate Linux service/worker:
1. TailorPro Android collects and validates the customer's existing approved measurements.
2. TailorPro backend maps those values into a Seamly2D-compatible individual measurement file.
3. The worker invokes Seamly2D's console/export mode with a versioned .val pattern file and the measurement file.
4. The worker returns generated SVG/PDF/DXF artifacts and structured metadata to the backend; Android previews/downloads the result.

The CLI documentation exposes console export mode, an explicit custom measurement-file argument, output-format selection, destination folder, and tiled PDF export. Documented formats include SVG, PDF, PNG, OBJ, PS/EPS, multiple DXF variants, and tiled PDF. Recent upstream release notes specifically mention keeping console export/test mode headless. This makes a server-side proof-of-concept credible, but does not yet prove production reliability, throughput, or compatibility with every pattern.

### 15.3 Platform and build constraints

The upstream project's published desktop platforms are Windows, macOS, and Linux; Android is not listed as a supported platform. The current developer build notes require Qt 6.11.3 and a C++ build toolchain, with additional PDF tooling for some layout formats. Therefore a direct Android/Gradle integration would be a separate porting project with substantial native build and dependency work, not a normal library dependency.

### 15.4 Licensing constraint

The project is published under GPLv3+. Before bundling, modifying, linking, or distributing Seamly2D as part of a proprietary TailorPro product, obtain a licence review. Running it as a separate service may reduce some forms of code coupling, but must not be treated as an automatic GPL exemption; distribution, modifications, and the actual communication/deployment arrangement need legal review. Keep the integration boundary replaceable until this is resolved.

### 15.5 Required proof-of-concept

Before choosing Seamly2D for production, build a disposable server-side prototype outside the Android app:
- Prepare one minimal .val pattern and its individual measurement file.
- Invoke the current upstream CLI in console mode with explicit output destination and format.
- Confirm successful headless execution in a clean Linux environment.
- Confirm output dimensions and print scale using a known calibration square/ruler.
- Test SVG, PDF, and tiled PDF; verify DXF only if the workflow needs it.
- Change one customer measurement and confirm the expected pattern geometry changes.
- Run repeated jobs concurrently with isolated temporary directories and verify there is no cross-customer file leakage.
- Record runtime, memory, failure behavior, and the exact Seamly2D build/version.
- Validate the paper pattern with a sewn toile before treating geometry as production-ready.

### 15.6 Pattern-library requirement and recommendation

A broad garment offering still requires a maintained library of authored and physically tested parametric .val patterns. Start the benchmark with a basic bodice/top, skirt, trousers, shirt (collar and sleeves), and jacket/coat. Add variations only after base blocks pass fitting tests. Do not claim "all clothes" based on the engine's export formats or custom-measurement support.

Recommendation: retain Seamly2D as the leading candidate for a server-side proof-of-concept, not as an Android-embedded engine. Keep a TailorPro-owned adapter and common output contract so the engine can be replaced if the GPL terms, operational tests, or pattern coverage prove unsuitable.

### 15.7 Guardrails

- No Seamly2D source code has been copied into TailorPro.
- No Android dependency, backend service, pattern file, measurement file, schema, measurement ID, database migration, or app UI has been added.
- Existing Category A measurement review remains a prerequisite; this research does not authorize new measurement fields or methods.
- Production selection is pending the proof-of-concept, pattern/toile validation, operational testing, and licence review.


## 16. Mandatory product constraint: fully on-device and offline (2026-11-22)

### 16.1 User requirement

The pattern engine and all pattern-generation functionality must be packaged inside the Android application and operate without internet access. No remote API, cloud worker, mandatory login, online pattern download, or server-side generation may be required at runtime. Customer measurements, pattern calculations, geometry, preview, and print-file generation must remain on-device.

### 16.2 Consequences for previous candidate

The previously proposed Seamly2D server/worker route is rejected for this product requirement. Seamly2D is not currently listed as an Android-supported platform; its desktop application is a Qt/C++ project. Porting or embedding it would require a substantial Android-native port and dependency/licence assessment. Do not proceed with a server integration.

### 16.3 Offline-capable implementation routes

- A bundled JavaScript pattern engine and authored design packages can run locally in Android WebView using static app assets. Android's official WebViewAssetLoader supports loading HTML, JavaScript, CSS, and other packaged resources without network access. FreeSewing is a JavaScript made-to-measure pattern library with an MIT-licensed core, but its design catalogue is finite and the upstream GitHub monorepo is archived/moved; verify the maintained upstream packages and bundle all dependencies before adopting it.
- A native Kotlin geometry/pattern engine gives the strongest Android integration and control, but requires TailorPro to implement and validate the parametric drafting primitives and each garment design itself.
- Seamly2D/OpenSloper may remain external authoring/reference tools during development, but their desktop applications are not runtime dependencies in the released Android app. Any imported pattern definitions must be converted into a documented, app-owned format and checked for licence compatibility.

### 16.4 Recommended direction

Use a hybrid, fully local architecture: native Kotlin owns customer data, measurement validation, pattern catalogue, storage, print/export workflow, and app UI; a bundled offline parametric engine performs pattern calculations. Evaluate FreeSewing's JavaScript core/design packages as the first engine prototype inside a local WebView, while keeping the interface replaceable so native Kotlin pattern modules can be added for missing garment families. Do not assume this yields every garment automatically: broad coverage requires a curated and tested catalogue of parametric designs.

### 16.5 Acceptance tests

- Generate a pattern in airplane mode after a fresh app install.
- Confirm no network request is made during measurement-to-pattern generation, preview, save, or PDF export.
- Confirm all engine scripts, design packages, fonts, and required assets are bundled in the APK/app bundle.
- Test low-memory devices and supported Android API levels.
- Test a bodice, skirt, trousers, shirt, and jacket/coat design with individual measurements.
- Verify 1:1 scale using a calibration square and tiled PDF print.
- Confirm customer data and generated patterns remain available after app restart without internet.

### 16.6 Guardrails

- No backend pattern-generation service is to be implemented.
- No online dependency may be required at runtime; internet may be used by developers for source retrieval and app updates only.
- No app code, dependency, pattern file, measurement schema, database, or UI has been changed by this research.
- Existing Category A measurement validation remains a prerequisite; this section does not authorize new measurement fields or methods.


## 17. Combined on-device pattern engine architecture (2026-11-22)

### 17.1 Product decision

Build one TailorPro-owned hybrid engine that runs entirely inside the Android app, without network access at runtime. "Hybrid" means multiple local pattern-generation modules behind one stable interface, not a cloud service and not several separate user-facing tools.

### 17.2 Proposed components

1. **Native Kotlin Pattern Core** — owns the canonical measurement input contract, unit handling (cm), ease rules, validation gates, pattern catalogue, design/version metadata, local storage, job orchestration, and output validation.
2. **TailorPro Pattern IR (intermediate representation)** — a documented app-owned geometry model for points, lines, curves, closed pieces, seam edges, seam allowances, darts, folds, notches, grainlines, labels, cut counts, and paired-seam relationships. Every engine adapter must translate into this same representation. Geometry is stored in millimetres internally; user-facing body measurements remain in centimetres.
3. **FreeSewing adapter (JavaScript, bundled locally)** — first compatibility module for existing MIT-licensed parametric designs that pass review. Bundle the required JavaScript, design packages, fonts, and dependencies in the app; execute locally through WebView/WebViewAssetLoader or another vetted embedded JS runtime. No CDN, remote fonts, npm runtime, or network fallback.
4. **Native Kotlin drafting modules** — implement TailorPro-owned parametric blocks and styles for garment families or features not covered adequately by FreeSewing. This is the long-term coverage path and avoids making the catalogue dependent on a single upstream project.
5. **Local geometry and output module** — validates geometry and seam relationships, lays out pieces, renders preview, and creates true-scale tiled PDF plus SVG. PDF generation and print calibration are native/local responsibilities, not dependent on a remote conversion service.
6. **Pattern catalogue and package manager (offline)** — stores versioned pattern definitions, supported measurement requirements, options, compatibility, provenance, and licence notices inside the app. Catalogue updates arrive only with an app update or a user-installed offline package; generation itself never downloads content.

### 17.3 Role of other projects

- **Seamly2D and OpenSloper:** development-time reference/authoring tools only. Do not ship their desktop applications or link their GPL code into the Android app as part of this plan. Any independently recreated pattern logic or imported definitions require provenance and licence review.
- **FreeSewing:** candidate source for compatible design modules, not the whole engine. Its GitHub monorepo is marked archived and points to the project's new Codeberg home; pin a reviewed commit/package set and verify maintenance, package licences, dependencies, and offline bundling before adoption.
- **No GPL desktop runtime:** no Seamly2D/OpenSloper process or service is required on device.

### 17.4 Runtime flow

Customer and garment selection -> native measurement contract -> choose a compatible local design package -> adapter computes geometry -> convert to TailorPro Pattern IR -> validate piece closure, seam pairing/length, allowance, scale and bounds -> local layout/preview -> save and export tiled PDF/SVG. All stages execute on the device in airplane mode.

### 17.5 Why this is the preferred combination

- Reuses mature parametric design logic where compatible instead of rewriting every pattern immediately.
- Keeps native ownership of customer data, measurements, validation, output quality, and offline guarantees.
- Adds new garment families through native modules without changing the user-facing workflow or output format.
- Avoids tying the app to the GPL desktop applications and their desktop build stacks.
- Preserves an adapter boundary so the JavaScript module can be replaced or supplemented later.

### 17.6 Build order and acceptance gates

A. Define and test the TailorPro Pattern IR with synthetic geometry only; do not introduce new customer measurement IDs before Category A is approved.
B. Build a tiny offline proof-of-concept with one reviewed FreeSewing design bundled locally; verify airplane-mode generation and conversion into Pattern IR.
C. Implement native PDF/SVG output and a calibration square; verify a 100 mm test square prints at 100 mm.
D. Implement native parametric base blocks for uncovered garment families.
E. Benchmark at least bodice/top, skirt, trousers, shirt with collar/sleeves, and jacket/coat; physically test toile fit and seam matching before publishing each pattern.
F. Test cold start, app restart, airplane mode, low-memory Android devices, and absence of network requests throughout generation, preview, save, and export.

### 17.7 Constraints and non-decisions

- This is an architecture proposal, not an implementation commit.
- No engine dependency has yet been added to Gradle or the APK.
- No FreeSewing code or pattern package has yet been copied into the repository.
- No TailorPro Pattern IR schema, customer measurement field, measurement ID, database migration, UI, or Android code has been created or changed.
- The existing Category A measurement validation prerequisite remains in force. This section does not authorize new measurements or bypass its review.
- Final adoption of FreeSewing remains conditional on a pinned-source, licence, dependency, build-size, performance, and offline test.
