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
