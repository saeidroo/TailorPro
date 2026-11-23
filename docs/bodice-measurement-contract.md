# Bodice measurement contract — women’s native blocks

Date: 2026-11-23
Scope: `w_blouse`, `w_shirt`, `w_tunic` only.
Units: centimetres.

## Source-traced role of Center Length (#5)

Armstrong's measurement instructions define Center Length (#5) as neck-to-waist measured over the body's bridge/contour, while Full Length (#6) is waist-to-neck measured parallel to the center line. Both are recorded separately for front and back. In the front and back bodice drafting sequence, the straight baseline A–B uses Full Length (#6); the distance B–D uses Center Length (#5), after which the draft squares out 4 inches from D. Therefore #5 is not merely a historical or informational field: it locates the D construction point used later by the neckline and center-front/center-back geometry.

The source figure places A at the top of the centerline, B at its lower end, and D between them: A–B is Full Length (#6), B–D is Center Length (#5), and the 4-inch square-out starts at D. The current helper's local frame (A at zero, positive Y toward B, D at A–B minus #5) matches that landmark order. Armstrong's size-10 chart provides a useful regression fixture: front #5 = 14 5/8 in and #6 = 17 5/8 in; back #5 = 16 3/4 in and #6 = 17 1/2 in. The new test checks those published values after conversion to centimetres.

The engine now implements the measured A–B / B–D centerline relationship and
the source-derived front/back shoulder construction landmarks. Across Shoulder
(#14), Shoulder Slope (#7), Shoulder Length (#13), and Back Neck (#12) now
locate the measured shoulder and outer-neck points. The neck circumference is
entered as a body measurement; the engine derives Back Neck (#12) by dividing
that circumference by five, then applies the source 1/8-inch allowance.

The neckline curve between D and the outer-neck point is still provisional,
and the armscye, bust/waist arcs, darts and side shaping remain heuristic. #5
is used only through the measured B–D distance; it is never substituted as a
vertical coordinate by itself.

## Full Length (#6) and Center Length (#5) are separate inputs

The native preliminary blocks collect four independent measurements:
- front Center Length (#5)
- back Center Length (#5)
- front Full Length (#6)
- back Full Length (#6)

The existing `FRONT_BODICE_LENGTH` and `BACK_BODICE_LENGTH` keys remain the #5 fields, preserving their saved JSON identities. The new `FRONT_FULL_LENGTH` and `BACK_FULL_LENGTH` keys are stored independently; the generic measurement JSON format persists them without adding SQLite columns. The legacy shared `NECK_TO_WAIST` value is not substituted for either #6 value.

The engine now derives A–B from #6 and B–D from #5 through
BodiceCenterlineLandmarks. Point B sets the waist reference; point D is used
as the endpoint of the provisional neckline curve and the upper endpoint of
the center edge. The front A–B includes the source 1/8-inch allowance; the
back A–B does not. This integrates the centerline landmark relationship, but
does not make the remaining bodice construction source-complete or cutting-ready.

## Acceptance status

This document tracks which measurement families and construction landmarks
have been source-traced into the current preliminary front/back bodice engine.
The app now collects and uses the #5/#6 centerline measures and the #7/#12/#13/#14
shoulder/neck measures. It does not yet implement the complete Armstrong bodice
or authorize production cutting.

مرجع اصلی هلن جوزف-آرمسترانگ، *Patternmaking for Fashion Design*، ویرایش پنجم،
فصل‌های ۲ و ۳ است. اندازه‌های خط مرکزی، شانه، قوس سینه، عمق و نیم‌فاصله سینه،
قوس کمر، محل پنس و ورودی‌های بند جدید جلو (#8) و طول پهلو (#11) تا سطح هندسه اولیه به موتور متصل شده‌اند. ساخت کامل نقاط کمکی پهلوی جلو، ثبت راست/چپ، اصلاح دقیق منحنی یقه و حلقه آستین، تکمیل پنس‌ها و تأیید با نمونه پارچه‌ای هنوز باز هستند. این وضعیت به معنی تأیید الگو برای برش نیست.

## Current fields that must not be conflated

| Existing field | Current meaning in app | Must not be treated as |
| --- | --- | --- |
| `BUST` | Full bust circumference | Front bust arc or back arc |
| `FRONT_CROSS` | Across-front/chest width as currently described | Front bust arc or across-shoulder |
| `BACK_CROSS` | Across-back width as currently described | Back arc or across-shoulder |
| `SHOULDER` | Legacy full tip-to-tip shoulder span, retained for old records and unrelated profiles | Any of the new source-specific front/back #14, #7, or #13 measurements |
| `FRONT_ACROSS_SHOULDER` / `BACK_ACROSS_SHOULDER` | Separate #14 values, one per bodice side | Full bilateral shoulder width or front/back cross width |
| `FRONT_SHOULDER_SLOPE` / `BACK_SHOULDER_SLOPE` | Separate diagonal #7 values from center waist to shoulder-tip mark | Vertical shoulder drop or a shoulder angle in degrees |
| `SHOULDER_LENGTH` | Shoulder tip to shoulder/neck point (#13), shared by front/back | Across shoulder (#14) or shoulder slope (#7) |
| `NECK` | Upper-neck circumference; the native engine derives #12 as circumference / 5 | Direct Back Neck (#12) value or neckline curve length |
| `ARMHOLE` | Armscye circumference | Armhole depth |
| `FRONT_BODICE_LENGTH` | Front center length (#5) per the current form instruction; source endpoint protocol still needs confirmation | Full length (#6) or side length |
| `BACK_BODICE_LENGTH` | Back center length (#5) per the current form instruction; source endpoint protocol still needs confirmation | Full length (#6) or side length |
| `BUST_POINT_DISTANCE` | Existing bust-point spacing | Bust span unless its endpoints and convention are explicitly aligned |
| `BUST_HEIGHT` | Existing neck-to-bust-point length | A substitute for front length or bust depth unless the reference landmark is confirmed |

Do not silently alias any of these fields to a differently named source
measurement. Preserve legacy values for historical customer records.

## Required measurement families before a source-traceable draft

The following families are identified by the accessible Chapter 3 front/back
draft instructions. Implemented rows have source-defined construction formulas;
remaining rows still require endpoint audit and fitting verification.

| Family | Front | Back | Drafting purpose | Implementation status |
| --- | --- | --- | --- | --- |
| Full length (#6) | Required | Required | Establish vertical framework | Integrated into A–B and waist point B |
| Center length | Center front | Center back | Establish center neckline/waist relationship | Integrated into B–D and center neckline endpoint D |
| Across shoulder (#14) | Front across shoulder | Back across shoulder | Locate shoulder guide and shoulder tip | Integrated with front -1/8 in allowance; back no allowance |
| Shoulder slope (#7) | Front slope | Back slope | Locate slope point G | Integrated with +1/8 in allowance on both drafts |
| Shoulder length (#13) | One shared shoulder-length measure | Same #13 value is reused in the back draft | Locate outer neckline/shoulder seam endpoints | Integrated; front uses #13, back uses #13 + 1/2 in |
| قوس سینه (#17/#18) | قوس سینه جلو | قوس پشت | تعیین عرض مستقل جلو و پشت | در موتور اولیه متصل؛ شکل نهایی و پرو باقی است |
| هندسه سینه (#9/#10) | عمق سینه و نیم‌فاصله | — | تعیین نقطه سینه و مرجع پنس جلو | متصل؛ هندسه کامل پنس هنوز نهایی نیست |
| عرض سینه و پشت (#15/#16) | کارور جلو | کارور پشت | ساخت خطوط راهنمای حلقه و سینه | ورودی‌ها موجود؛ جایگاه دقیق خطوط راهنما هنوز نیازمند تطبیق منبع است |
| فرم‌دهی کمر (#19/#20) | قوس کمر و محل پنس جلو | قوس کمر و محل پنس پشت | تعیین عرض کمر و محل پایه پنس | به موتور اولیه متصل؛ بازشدگی پنس جلو و شکل نهایی نیازمند تکمیل است |
| بند جدید جلو و طول پهلو (#8/#11) | #8 از گوشه گردن/سرشانه تا پایین نوار کمر در درز پهلو؛ #11 از علامت زیر صفحه بازو تا کمر پهلو | #11 در رسم پهلوهای جلو و پشت به‌کار می‌رود | تعیین نقطه کمر پهلو با #8 و طول پهلو با #11 | اتصال هندسی اولیه اصلاح شده؛ ساخت کامل نقاط کمکی جلو و عدم تقارن راست/چپ هنوز باقی است |
| پشت گردن (#12) | — | یک‌پنجم دور بالای گردن | تعیین نقطه گردن پشت | از NECK مشتق و با آزادی ۱/۸ اینچ متصل شده است |

## Capture protocol requirements

Every new measurement definition must contain all of the following before it
appears in a customer form:

1. A unique domain key; never reuse a legacy key for a different quantity.
2. A body landmark at the start and end, described in Persian.
3. Tape direction/path (horizontal, vertical, diagonal, or contour).
4. Posture and garment state (standing, relaxed, fitted undergarment, etc.).
5. Whether the value is direct, derived, or optional for a particular model.
6. The exact construction step and geometric coordinates it controls.
7. A source page/figure reference and a repeatability check.

Use separate front and back values wherever the method does. Do not infer a
front/back split by halving a circumference or total span unless the chosen
source explicitly prescribes that operation.

## Backward-compatibility and rollout

- Do not delete or reinterpret saved `FRONT_CROSS`, `BACK_CROSS`,
  `SHOULDER`, `BUST_POINT_DISTANCE`, or bodice-length values.
- Add new measurement keys only after their landmarks and UI instructions are
  source-checked.
- Keep the existing native adapter and patterns marked preliminary until the
  new contract is implemented end-to-end.
- Do not make the new measurements mandatory for unrelated garment profiles.
- Update customer entry, saved measurement serialization, garment-specific
  requirements, adapter validation, drafting engine, previews, and tests as
  one compatibility-reviewed change.
- Validate old customer records and missing-value handling before migration.
- Keep the three blocks NOT APPROVED FOR CUTTING until unit tests, Android CI,
  1:1 print verification, and toile/fitting review pass.

## Native input/catalog alignment checkpoint

The native `w_blouse`, `w_shirt`, and `w_tunic` catalog profiles no longer
require `ARMHOLE` circumference or the legacy full-span `SHOULDER` value.
They require front/back Across Shoulder (#14), front/back Shoulder Slope (#7),
shared Shoulder Length (#13), and upper-neck circumference. The engine derives
Back Neck (#12) as upper-neck circumference divided by five. Other garment
profiles retain their existing `ARMHOLE` and `SHOULDER` requirements.

The native engine now connects these measurements to the front/back outer-neck
and shoulder-seam endpoints. The armhole itself remains a preliminary heuristic;
this change does not validate its curve or replace a source-defined armscye
depth/curve construction method.

## Current implementation checkpoint

The three native profiles now request `FRONT_BODICE_LENGTH` as a distinct
customer measurement, and the adapter and drafting engine reject a missing
value. The former fallback that fabricated front length as back length + 2 cm
has been removed. This is a compatibility tightening: older customer records
without the front value remain readable, but cannot generate these preliminary
native blocks until the missing measurement is recorded.

This does not certify the existing front-length tape path. Its exact landmarks
still require source-figure review and a repeatable measuring protocol. The
change only prevents the engine from silently inventing a value.

## Shoulder landmark integration — 2026-11-23

The native models now use five appended, JSON-persisted keys:
`FRONT_ACROSS_SHOULDER`, `BACK_ACROSS_SHOULDER`,
`FRONT_SHOULDER_SLOPE`, `BACK_SHOULDER_SLOPE`, and `SHOULDER_LENGTH`.
The existing `NECK` value remains an upper-neck circumference; Back Neck (#12)
is derived as circumference / 5 and is not stored under a misleading new key.
The legacy `SHOULDER` full-span value remains intact for historical records
and unrelated garment profiles, but is no longer required by the three native
blocks.

Source construction connected in the engine:
- Front A–C uses front Across Shoulder (#14) less 1/8 inch.
- Back A–C uses back Across Shoulder (#14) without that deduction.
- Both B–G slope constructions use the corresponding Shoulder Slope (#7)
  plus 1/8 inch and intersect the 3-inch vertical guide from C.
- Front G–I uses Shoulder Length (#13).
- Back A–F uses derived Back Neck (#12) plus 1/8 inch; F–H uses Shoulder
  Length (#13) plus 1/2 inch and is constructed through G.

The helper rejects measurements that cannot satisfy these geometric
relationships. Tests check the measured segment lengths, separate front/back
inputs, engine edge endpoints, missing inputs, and impossible geometry.
Right/left shoulder asymmetry is still not represented by the current single
front/back slope values; it requires a later explicit per-side model and fitting
workflow.

## Current conclusion

The measured centerline and shoulder construction landmarks are now connected
to the native front/back outline. The complete bodice is still not an
Armstrong-complete block: bust/back arcs, chest/back construction guides,
waist arcs/dart placement, side length, full neckline shaping, and armscye
geometry remain to be source-traced and fitted. Do not approve these blocks
for cutting until unit tests, Android CI, 1:1 print verification, and toile/
fitting review pass.


## Chapter 2 landmark verification — measurement semantics

Source reviewed: Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, 5th ed.,
Chapter 2, “Form Measurements and Figure Analysis”, printed pp. 38–39
(PDF preview pp. 44–45). The preview identifies these distinct landmarks and
measurement paths:

- Center length (5): neck to waist over the front bridge; the corresponding
  front/back center-length lines are shown separately.
- Full length (6): waist to shoulder at neck, parallel with the center lines.
- Shoulder slope (7): center line at waist to shoulder tip.
- Bust depth (9): shoulder tip to bust point.
- Across chest (15): center front to a point 1 inch above mid-armhole.
- Across back (16): center back to a point 1 inch above mid-armhole at the
  pinhead ridge.
- Bust arc (17) and back arc (18) are separate curved arc measurements; neither
  is synonymous with across chest/back.
- Across-shoulder (14), shoulder length (13), and the front/back center lengths
  are distinct measurements, not one generic “shoulder” or “bodice length”.

The book says arc measurements run from center lines to the side seam, and
specifically permits measurements to be taken across the model between the two
landmarks and divided in half for recording, provided the front/back center lines
are definitely centered. If those center lines are not centered, it instructs the
measurer to measure from the center line to the corresponding side seam instead
(Chapter 2, printed p. 38; preview pp. 37–38).

TailorPro stores the bilateral full span in FRONT_CROSS/BACK_CROSS and the
engine divides by two. This is a documented project storage convention supported
by the book's conditional instruction, not permission to assume symmetry when
the center lines are misplaced or the figure is asymmetric. The native engine
still uses the resulting half-span only as an x-control input; it does not yet
place a curve point at the source-defined across-chest/back landmark. The UI now
states the centered-line condition, and a unit test locks that warning.

The current FRONT_BODICE_LENGTH and BACK_BODICE_LENGTH instructions were
corrected to identify front/back center length, rather than an ambiguous
side-neck tape path. FRONT_CROSS and BACK_CROSS now identify the 1-inch
(2.54 cm) above-mid-armhole landmarks. Unit tests lock these definitions.

This review does NOT establish a complete Armstrong bodice implementation.
The current engine now collects front and back Full Length (#6) as distinct
inputs and uses them for its prototype waistY references. However, it does not
yet model the source A–B construction line or its front 1/8-inch allowance.
Shoulder slope, bust depth, bust arc, back arc, waist arcs, dart placement, side
length, and shoulder-length inputs are still absent as independent variables. Its armhole depth,
shoulder drop, dart intake, and waist shaping remain project heuristics. The
three native profiles remain preliminary and not approved for cutting.

Source preview:
https://api.pageplace.de/preview/DT0400.9781292037486_A24622054/preview-9781292037486_A24622054.pdf


### Additional source distinction — across shoulder versus shoulder span

Chapter 2, printed p. 37 (preview p. 37), defines across-shoulder separately:
front is shoulder tip to center-front neck; back is shoulder tip to center-back
neck. The measurement chart stores front and back values independently.
TailorPro's existing SHOULDER key is a single full tip-to-tip span. The current
engine halves that value and uses the same shoulder-tip x coordinate for both
bodice pieces. This is a symmetric prototype approximation, not the source's
separate front/back across-shoulder input. The form instruction, engine comment,
and unit test now state this limitation. Do not rename or reinterpret existing
customer values; add separate keys only with an end-to-end storage/UI migration.
## Chapter 3 drafting traceability — front and back bodice

Source checked against the accessible Chapter 3 text: front bodice draft, printed pp. 46–47 (figures 1–5), and back bodice draft, printed pp. 48–49 (figures 6–10). The corresponding form-measurement chart is on printed pp. 73–74. This is a dependency audit, not a claim that the current engine implements the book. Source allowances are inch-based; any future port must convert constants explicitly (1 inch = 2.54 cm).

### Front bodice sequence (printed pp. 46–47)

| Armstrong construction step | Source input / operation | Current TailorPro mapping | Status |
| --- | --- | --- | --- |
| A–B vertical framework | Full length (6) + 1/8 in | BodiceCenterlineLandmarks.front() creates A–B and B is the waist reference | Centerline framework integrated; other front geometry remains heuristic |
| A–C shoulder framework | Across shoulder (14) − 1/8 in; square 3 in | FRONT_ACROSS_SHOULDER; BodiceShoulderLandmarks.front() | Integrated; measured front guide C is used |
| B–D center line | Center-front length (5); square 4 in | FRONT_BODICE_LENGTH locates D; D is the provisional neckline and center-edge endpoint | D endpoint integrated; 4-inch square-out remains a construction reference only |
| B–E front width | Bust arc (17) + 1/4 in; square 11 in from E | FRONT_BUST_ARC + 0.635 cm | Arc width and 11-inch vertical construction guide are stored; armhole vertical placement/curve remains provisional |
| B–G shoulder slope | Shoulder slope (7) + 1/8 in, touching C line | FRONT_SHOULDER_SLOPE; measured intersection G | Integrated; source length and 3-inch guide validated |
| G–H bust level | Bust depth (9) | No direct coordinate; armhole depth estimated from bust circumference | Missing; bust depth must be independent |
| G–I shoulder/neck endpoint | Shoulder length (13) | SHOULDER_LENGTH; measured I endpoint | Integrated; G–I equals #13 |
| J–K bust point location | Bust span (10) + 1/4 in | BUST_POINT_DISTANCE exists but is not used by this draft | Existing field requires endpoint audit and adapter wiring |
| D–L midline | One-half D–J | No explicit source construction | Missing |
| L–M chest guideline | Across chest (15) + 1/4 in | FRONT_CROSS / 2 influences heuristic Bézier controls | Partial semantic relation only; curve does not anchor the source landmark |
| B–F dart placement | Dart placement (20); square 3/16 in | Dart center derived from waist width | Missing; current dart position is heuristic |
| I–N new strap | New strap (8) + 1/8 in | No equivalent point/measurement | Missing |
| N–O side length | Side length (11) | No independent side-length input | Missing |
| P–Q waist arc | Waist arc (19) + 1/4 in ease, less B–F; dart legs measured from K–F | WAIST/4 + bustEase/4 and one calculated intake | Not equivalent; front waist arc and source dart placement missing |
| Dart point | 5/8 in from bust point; redraw dart legs | Dart apex based on neck depth and waist Y | Heuristic; does not use bust point |
| Armhole | Curve rule touches G, M, and square line | Cubic curve controls from shoulder tip, cross half-width and estimated depth | Not source-traceable; source guide points absent |
| Neckline | Curve I to D, inside angle by 1/8 in | D from #5; I from #13 and #14 | Endpoints integrated; curve shape and 1/8-inch angle correction remain provisional |

### Back bodice sequence (printed pp. 48–49)

| Armstrong construction step | Source input / operation | Current TailorPro mapping | Status |
| --- | --- | --- | --- |
| A–B vertical framework | Full length (6) | BodiceCenterlineLandmarks.back() creates A–B and B is the waist reference | Centerline framework integrated; other back geometry remains heuristic |
| A–C shoulder framework | Across shoulder (14); square 3 in | BACK_ACROSS_SHOULDER; measured guide C | Integrated; back value is independent from front |
| B–D center line | Center-back length (5); square 4 in | BACK_BODICE_LENGTH locates D; D is the provisional neckline and center-edge endpoint | D endpoint integrated; 4-inch square-out remains a construction reference only |
| B–E back width | Back arc (18) + 3/4 in; square up from E | BACK_ARC + 1.905 cm | Arc width and 11-inch vertical construction guide are stored; armhole vertical placement/curve remains provisional |
| A–F back neck | Back neck (12) + 1/8 in | NECK circumference / 5, plus 1/8 in | Integrated; derived Back Neck #12 locates F |
| B–G shoulder slope | Shoulder slope (7) + 1/8 in | BACK_SHOULDER_SLOPE; measured intersection G | Integrated; source length and 3-inch guide validated |
| F–H shoulder length | Shoulder length (13) + 1/2 in; line passes through G | SHOULDER_LENGTH; measured H endpoint along F–G | Integrated; F–H equals #13 + 1/2 in |
| B–I dart placement | Dart placement (20) | Dart center derived from waist width | Missing |
| B–J waist width | Waist arc (19) + 1 1/2 in dart intake + 1/4 in ease (standard size) | Shared waist quarter and same calculated intake as front | Not equivalent; back waist arc and source dart allocation missing |
| I–K dart intake / L center | Source intake and center | One symmetric project heuristic intake | Not source-traceable |
| J–M waistline | Square down 3/16 in | No corresponding source construction | Missing |
| M–N side length | Side length (11) | Side seam uses center-back length as vertical extent | Missing |
| L–O back dart point | Square up 1 in less than M–N; dart legs through I/K | One generic dart apex based on neck depth and waist Y | Heuristic |
| F–P shoulder-dart location | One-half of F–H | No back shoulder dart geometry | Missing |
| P–Q shoulder dart | 3 in direction O; 1/4 in offset and balanced dart legs | No equivalent | Missing |
| D–S / S–T back guideline | One-quarter D–B; across back (16) | BACK_CROSS / 2 used only as Bézier control input | Partial semantic relation; landmark is not constructed |
| Armhole | French curve touches H, T, N and square line | Cubic curve from heuristic controls | Not source-traceable |
| Neckline | 3/8 in angle and curve F to D | F from derived Back Neck #12; D from Center Length #5 | Endpoints integrated; 3/8-inch angle and curve shaping remain provisional |



### Source clarification — shoulder-length measurement

The Chapter 2 measurement chart lists shoulder length (#13) as one measurement, while across shoulder (#14) is explicitly split into front and back values. Chapter 3 then uses the same shoulder-length input (#13) in both the front instruction G–I and the back instruction F–H. Therefore, do not create separate front/back shoulder-length fields unless a different drafting method is deliberately selected. The existing generic `SHOULDER` field is still not a valid substitute: it is a full tip-to-tip span, whereas #13 runs from shoulder tip to neck. Across-shoulder front/back and shoulder length remain three distinct quantities.

### Consequences for the current engine

The current implementation now uses independent front Bust Arc (#17) and Back Arc (#18) values plus their source allowances to set the front/back upper side endpoint widths. It also stores B–E and the 11-inch square-up as construction guide lines. The vertical armhole depth/placement, across-chest/back guide placement, front bust-point geometry, waist/dart operations, and armscye curves remain heuristic or incomplete.

Accordingly, armholeDepth, dartIntake, frontWaistX, backWaistX, and the current Bézier armhole controls are not source-equivalent. The 11-inch square-up is retained as a guide, but is not yet connected to a source-derived armscye/side-seam intersection. The previous shoulderHalf and fixed shoulderDrop approximations have been replaced by measured shoulder landmarks. Changing the remaining heuristic constants cannot make the draft Armstrong-compliant.

### Safe implementation order

1. Add and trace Bust Depth (#9), Bust Span (#10), Across Chest (#15), Across Back (#16), front/back Dart Placement (#20), front/back Waist Arc (#19), and Side Length (#11).
2. Implement the measured bust point and source chest/back construction guides before replacing the armhole curve.
3. Implement independent front/back waist arcs and dart placement/intake, including the back shoulder dart.
4. Reconstruct the armscyes from the source guide points; only then walk the sleeve cap against each matching armscye and validate notches/ease.
5. Add explicit right/left shoulder asymmetry capture and fitting correction rather than silently mirroring the current front/back values.
6. Keep all three blocks preliminary and NOT APPROVED FOR CUTTING until automated tests, a functioning Android CI build, 1:1 print checks, and toile/fitting review are completed.

Source: Helen Joseph-Armstrong, Patternmaking for Fashion Design, 5th ed., Chapter 3, Front Bodice Draft (printed pp. 46–47) and Back Bodice Draft (printed pp. 48–49). Accessible Pearson page-place preview: https://api.pageplace.de/preview/DT0400.9781292037486_A24622054/preview-9781292037486_A24622054.pdf

## Implementation architecture audit — 2026-11-23

The current UI and persistence paths were inspected before adding source-specific
measurement keys. The following constraints are confirmed in the current code:

- The customer measurement notebook renders `MeasurementCatalog.entryFields`.
  That list currently contains every catalog field whose kind is `BODY`.
  Adding a new source-specific key as `BODY` therefore exposes it in the
  general customer notebook for every customer, not only when one of the three
  native women's blocks is selected.
- The native fabric/pattern screen instead renders
  `MeasurementCatalog.fieldsFor(selectedGarment)`; the model-specific
  `GarmentDefinition.measurementKeys` set is the gate for its visible fields.
  The three native profiles share `nativeBlouseMeasurements`.
- The adapter has its own explicit `requiredKeys` set. A field appearing in
  the model form does not make it an input to the adapter or drafting engine.
  The engine reads its own explicit keys with `value(key)`; unconsumed values
  would be collected but would not alter the geometry.
- Saved detailed values are serialized by enum name in
  `measurementValuesJson` and decoded by matching `GarmentMeasurementKey`
  names. This supports new JSON keys without adding a dedicated SQLite column,
  but existing customer records naturally have no values for newly introduced
  measurements. Legacy columns do not contain the source-specific Chapter 2/3
  measurements.
- The customer history save path filters edited values by
  `MeasurementValueKind.BODY`; new true body measurements must preserve that
  classification if they are intended to become reusable customer history.

### Safe consequence and current implementation

The source-specific #7/#12/#13/#14 and #17/#18 measurements have now been
added together across the enum, Persian measurement definitions, the three
native model profiles, adapter validation, engine geometry, JSON-backed
customer records, and regression tests. The general customer notebook displays BODY fields from
the shared entry catalog; the model-specific pattern screen displays only the
selected garment's required fields. This behavior is intentional for now and
must remain explicit when further source-specific fields are introduced.

The current native adapter requires BUST, WAIST, HIP, NECK, front/back Across
Shoulder (#14), front/back Shoulder Slope (#7), Shoulder Length (#13), front
Bust Arc (#17), Back Arc (#18), front and back cross widths, front/back Center
Length (#5), front/back Full Length (#6), waist-to-hip depth, sleeve length,
upper arm and wrist. The legacy
full-span SHOULDER key remains readable but is no longer required by the three
native blocks. DRESS_LENGTH is supplied separately as a garment dimension.

Never treat a value as implemented merely because it appears in the form or
survives JSON serialization. A drafting input is complete only when its
measured landmark feeds the corresponding named construction point/constraint
in the engine. The remaining missing source measurements are tracked in the
safe implementation order below.


## Bust and back arc integration — 2026-11-23

The form now records #17 and #18 independently as half-body curved measurements
from the center line to the side seam. #17 runs from center front over the bust
point to 2 inches below the armplate at the side seam; #18 runs from center back
to the bottom of the armplate. These are not full bust circumference and not
Across Chest/Across Back (#15/#16).

The native engine applies the Chapter 3 B–E formulas:
- Front: `FRONT_BUST_ARC + 0.635 cm` (1/4 inch).
- Back: `BACK_ARC + 1.905 cm` (3/4 inch).

It stores each B–E baseline and the 11-inch square-up from E as construction
guide lines, and the resulting front/back widths independently set the upper
side endpoint x-coordinates. The armhole's vertical location and Bézier shape
remain provisional; the 11-inch guide has not yet been used to solve the
source armscye/side-seam intersection.

Both keys are appended to the measurement enum to preserve old ordinals,
classified as BODY values, exposed in the native garment forms, required by
the adapter, range-validated, and covered by JSON/geometry regression tests.
Old customer records remain readable; the new draft adapter correctly reports
the new values missing until they are measured.

## Geometry status — measured A–B / B–D landmarks are connected

The earlier prototype incorrectly passed `FRONT_BODICE_LENGTH` and
`BACK_BODICE_LENGTH` (Center Length #5) directly to `waistY`. Separate
persisted #6 keys corrected the input distinction. The current engine now
constructs `BodiceCenterlineLandmarks` for each side:
- A–B is Full Length (#6); the front includes the source 1/8-inch allowance.
- B–D is Center Length (#5).
- B sets the waistline; D is the endpoint of the provisional neckline curve
  and the upper endpoint of the center edge.

The #5 value is not used as a vertical coordinate by itself. Centerline and
shoulder landmarks now drive the waist, neckline endpoints and shoulder seams;
neckline curve shaping, armscye, darts and waist shaping remain heuristic. Preserve the #5 and #6 persisted keys and existing customer
values; do not alias or migrate one into the other. This partial integration
does not make the block source-complete or approved for cutting.


## Source centerline landmark helper — 2026-11-23

The source-based construction helper now supplies the front and back
centerline landmarks directly to the native engine:
- A is the local origin and A–B uses Full Length (#6).
- The front A–B includes the source 1/8-inch allowance; the back A–B does not.
- B–D uses the corresponding Center Length (#5).
- A 4-inch square-out reference is created from D.

The helper validates that D lies between A and B. Unit tests cover front/back
segment lengths, the front-only allowance, the 4-inch square-out, and invalid
landmark combinations.

Integration boundary: A–B/B–D and the measured shoulder construction now drive
points B, D, I/F, G and the shoulder-tip endpoint. The 4-inch square-out remains
a construction reference, and bust/back arcs, darts, side shaping and armscye
are still heuristic. The pattern remains preliminary and is not approved for cutting.

## Customer-facing labels and storage compatibility

The customer measurement form displays `GarmentMeasurementKey.label` directly.
The existing persisted keys remain `FRONT_BODICE_LENGTH` and
`BACK_BODICE_LENGTH` for compatibility, but their visible labels now say
`طول مرکزی جلو (#5)` and `طول مرکزی پشت (#5)`. This is a terminology correction,
not a data migration. The engine now uses the tested A–B/B–D landmarks: #6 locates waist point B
(and includes the front-only 1/8-inch allowance), while #5 locates point D and
therefore the center-front/back neckline endpoint. Shoulder endpoints now use
#7/#12/#13/#14; neckline curve shaping, armhole, dart and waist shaping remain heuristic.


## Existing NECK_TO_WAIST key is not an automatic #6 substitute

The legacy `NECK_TO_WAIST` field is a single generic side-neck-to-natural-waist
measurement. The Armstrong drafting framework distinguishes front and back
Full Length (#6) inputs. Do not alias this one-value legacy key to either side,
and do not copy it into both sides. Its visible label and instruction now make
that limitation explicit. A future migration may reuse stored values only after
its original tape landmarks and measurement provenance are confirmed.


## بازبینی فارسی اندازه‌های عمق و فاصله سینه — ۱۴۰۵/۰۹/۰۲

در بررسی بعدی اندازه‌های بالاتنه، دو تعریف مستقل در روش آرمسترانگ دوباره کنترل شد:

- **عمق سینه (#9):** از نوک سرشانه تا نوک سینه اندازه‌گیری می‌شود.
- **فاصله سینه (#10):** متر از روی دو نوک سینه عبور می‌کند و برای ثبت این اندازه، مقدار به‌دست‌آمده بر ۲ تقسیم می‌شود؛ بنابراین مقدار ثبت‌شده #10 نیم‌فاصله است، نه فاصله کامل دو نوک سینه.

دو فیلد قدیمی برنامه نباید به‌صورت خودکار جای این اندازه‌ها استفاده شوند:

- `BUST_HEIGHT` در فرم فعلی «از کنار گردن تا نوک سینه» تعریف شده است؛ نقطه شروع آن با #9 یکی نیست.
- `BUST_POINT_DISTANCE` فاصله کامل بین دو نوک سینه را نگه می‌دارد؛ قرارداد ثبت نیم‌فاصله #10 با آن یکسان نیست.

**تصمیم سازگاری:** شناسه‌ها و داده‌های ذخیره‌شده قدیمی بدون تغییر باقی می‌مانند. این دو فیلد تا زمانی که اندازه‌های مستقل #9 و #10 با راهنمای فارسی، اعتبارسنجی، اتصال به نقطه هندسی الگو و آزمون سرتاسری آماده نشده‌اند، به‌عنوان ورودی معادل آرمسترانگ معرفی نمی‌شوند. همچنین در این مرحله هیچ مقدار قدیمی به‌صورت خودکار نصف، تبدیل یا جابه‌جا نمی‌شود.

**اثر روی الگوی فعلی:** نقطه نوک سینه و ارتباط آن با ساسون جلو هنوز به اندازه‌های مستقل #9 و #10 متصل نشده است. بنابراین جای نقطه سینه و رأس ساسون همچنان کامل و منبع‌محور نیست و الگو همچنان برای برش نهایی تأیید نشده است.

**مرجع بررسی:** هلن جوزف-آرمسترانگ، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۲ (تعریف اندازه‌ها) و فصل ۳ (ترتیب رسم بالاتنه جلو). همه توضیحات این بخش برای مستندسازی پروژه به فارسی نوشته شده‌اند.


## اتصال عمق و نیم‌فاصله سینه به نقطه سینه — ۱۴۰۵/۰۹/۰۲

دو اندازه مستقل به کاتالوگ و سه الگوی پایه زنانه اضافه شدند:

- **عمق سینه جلو (#9):** از نوک سرشانه تا نوک سینه اندازه‌گیری می‌شود.
- **نیم‌فاصله سینه جلو (#10):** فاصله کامل بین دو نوک سینه اندازه‌گیری و بر ۲ تقسیم می‌شود؛ مقدار ثبت‌شده در برنامه همان نیم‌فاصله است.

در موتور الگو، نقطه‌های ساخت به این شکل تعیین می‌شوند:

1. نقطه G از شیب سرشانه جلو به دست می‌آید.
2. روی خط G–B، به اندازه عمق سینه (#9) حرکت می‌کنیم تا نقطه H ساخته شود.
3. از مرکز جلوی بدن، خط افقی J–K از تراز H عبور می‌کند.
4. طول J–K برابر نیم‌فاصله سینه (#10) به‌علاوه ۰٫۶۳۵ سانتی‌متر (یک‌چهارم اینچ) است؛ انتهای K محل نقطه سینه در این ساخت است.
5. رأس پنس جلو در امتداد عمودی، ۱٫۵۸۷۵ سانتی‌متر (۵/۸ اینچ) پایین‌تر از نقطه سینه قرار می‌گیرد.

این اتصال، نقطه سینه و فاصله اولیه رأس پنس را از اندازه‌های مستقل می‌گیرد؛ اما **به معنی تکمیل پنس آرمسترانگ نیست**. جای پنس روی کمر، مقدارگیری و تعادل پایه‌های پنس، خط پهلو، قوس سینه و منحنی حلقه هنوز نیازمند تکمیل و آزمون پرو هستند. پنس پشت نیز همچنان روش موقت قبلی را دارد.

کلیدهای قدیمی `BUST_HEIGHT` و `BUST_POINT_DISTANCE` تغییر معنا نداده‌اند و در محاسبه جدید استفاده نمی‌شوند. هیچ داده قدیمی به‌صورت خودکار تبدیل یا نصف نمی‌شود. رکوردهای قبلی بدون دو کلید جدید خوانده می‌شوند، اما برای ساخت الگوی جدید باید اندازه‌های #9 و #10 جداگانه ثبت شوند.

محدوده کنترل ورودی در برنامه: عمق سینه ۱۵ تا ۴۰ سانتی‌متر و نیم‌فاصله سینه ۵ تا ۲۰ سانتی‌متر. این محدوده‌ها کنترل نرم‌افزاری اولیه‌اند و جای کنترل اندازه‌گیری واقعی یا پرو را نمی‌گیرند.

آزمون‌های جدید، طول G–H، طول J–K، عبور خط J–K از مرکز جلو، هم‌ترازی K با H و فاصله ۵/۸ اینچی رأس پنس از نقطه سینه را کنترل می‌کنند. الگوی سه مدل همچنان مقدماتی است و برای برش نهایی تأیید نشده است.

**مرجع:** هلن جوزف-آرمسترانگ، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۲ (اندازه‌گیری عمق و فاصله سینه) و فصل ۳، دستور رسم بالاتنه جلو، شکل‌های ۲ و ۳.


کنترل تکمیلی هندسی: موتور الگو رد می‌کند اگر نیم‌فاصله سینه به‌علاوه آزادی یک‌چهارم اینچ از عرض قوس سینه جلو بیشتر یا مساوی شود؛ در این حالت نقطه K بیرون از عرض قطعه جلو قرار می‌گیرد.

در نسخه فعلی، محل شروع پایه پنس جلو از اندازه مستقل شماره ۲۰ گرفته می‌شود و رأس آن همچنان بر اساس نقطه سینه تعیین می‌شود؛ بازشدگی پنس جلو هنوز برآوردی است و مرکز پنس لزوماً زیر نقطه سینه قرار نمی‌گیرد.


## اتصال قوس کمر (#19) و محل پنس (#20) — ۱۴۰۵/۰۹/۰۲

برای سه الگوی پایه زنانه، چهار اندازه مستقل به کاتالوگ، فرم مشتری، آداپتر و موتور الگو افزوده شد:

- **قوس کمر جلو (#19):** از خط مرکزی جلو در کمر تا درز پهلوی جلو.
- **قوس کمر پشت (#19):** از خط مرکزی پشت در کمر تا درز پهلوی پشت.
- **محل پنس جلو (#20):** از خط مرکزی جلو در کمر تا خط پرنسسی/محل شروع پنس جلو.
- **محل پنس پشت (#20):** از خط مرکزی پشت در کمر تا خط پرنسسی/محل شروع پنس پشت.

این اندازه‌ها یک‌طرفه‌اند؛ دور کامل کمر یا فاصله بین دو پنس نیستند. مقدار جلو و پشت باید جداگانه گرفته شود. کلیدهای قدیمی دور کمر همچنان برای کاربردهای عمومی حفظ شده‌اند و جایگزین این چهار اندازه نیستند.

### فرمول‌های واردشده به موتور

- عرض خط کمر جلو = قوس کمر جلو + ۰٫۶۳۵ سانتی‌متر آزادی (یک‌چهارم اینچ).
- عرض خط کمر پشت = قوس کمر پشت + ۰٫۶۳۵ سانتی‌متر آزادی + ۳٫۸۱ سانتی‌متر بازشدگی استاندارد پنس پشت (۱٫۵ اینچ).
- پایه اول پنس جلو و پشت از محل ثبت‌شده شماره ۲۰ آغاز می‌شود؛ پایه دوم به اندازه بازشدگی پنس از آن فاصله می‌گیرد.
- برای پشت، بازشدگی ۱٫۵ اینچ مستقیماً از دستور پایه فصل سوم گرفته شده است.
- بازشدگی پنس جلو در این نسخه هنوز برآورد اولیه بر اساس اختلاف دور سینه و کمر است؛ بنابراین فقط **محل شروع پنس** از اندازه #20 می‌آید و مقدار نهایی پنس جلو هنوز منبع‌محور و شخصی‌سازی‌شده نیست.

خطوط راهنمای جداگانه برای قوس کمر و محل پنس در هر دو نیم‌الگو ثبت می‌شوند تا اندازه واردشده در خروجی هندسی قابل کنترل باشد. کنترل ورودی فعلی: قوس کمر جلو/پشت ۱۰ تا ۳۵ سانتی‌متر و محل پنس جلو/پشت ۵ تا ۲۵ سانتی‌متر؛ علاوه بر آن، محل پنس باید داخل عرض قابل استفاده خط کمر باشد.

سوابق قبلی بدون تغییر باقی می‌مانند و برای رسم الگوی جدید باید این چهار مقدار مستقل ثبت شوند. هیچ مقداری از دور کمر به قوس جلو/پشت یا محل پنس تبدیل نمی‌شود.

**مرجع:** هلن جوزف-آرمسترانگ، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۲، تعریف قوس کمر و محل پنس (ص. ۳۸)؛ فصل ۳، رسم بالاتنه جلو و پشت (صص. ۴۷–۴۸). در دستور پایه، عرض کمر پشت با ۱٫۵ اینچ بازشدگی پنس و یک‌چهارم اینچ آزادی ساخته می‌شود. توضیحات اجرایی این بخش فارسی است.


## ممیزی منبع اندازه طول پهلو (#11) — ۱۴۰۵/۰۹/۰۲

در فصل دوم، اندازه شماره ۱۱ با دو نشانه مشخص تعریف شده است: علامت زیر صفحه بازو در درز پهلو تا خط کمر پهلو. این اندازه نه «قد کنار گردن تا کمر» است، نه دور بدن و نه جایگزین طول مرکزی جلو/پشت (#5) یا قد کامل (#6). متر از نشانه زیر حلقه آستین تا نقطه کمر پهلو روی مسیر تعیین‌شده قرار می‌گیرد. در نمودار اندازه‌گیری، راست و چپ بدن باید جداگانه کنترل شوند تا عدم تقارن پنهان نماند.

### وابستگی مهم به اندازه شماره ۸

در نسخه پنجم، بند جدید (#8) از گوشه اتصال گردن و سرشانه تا پایین نوار کمر در درز پهلو اندازه‌گیری می‌شود؛ طول پهلو (#11) از علامت زیر صفحه بازو در درز پهلو تا کمر پهلو است. دستور رسم جلو I–N را برابر #8 به‌علاوه ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) می‌گیرد و آن را تا خط عمودی E ادامه می‌دهد؛ سپس N–O برابر #11 ساخته می‌شود. در پشت نیز J–M سه‌شانزدهم اینچ پایین آمده و M–N برابر #11 است.

**اتصال هندسی به‌روزشده بر پایه شکل‌های ۳ و ۸:**

- در جلو، نقطه I همان گوشه گردن/سرشانه در ساخت منبع است. خط I–N برابر #8 به‌علاوه ۱/۸ اینچ رسم می‌شود و N روی خط E قرار می‌گیرد.
- از N به سمت بالا روی خط E، نقطه O به فاصله #11 ساخته می‌شود؛ بنابراین N–O دقیقاً برابر طول پهلو است.
- نقطه P با فاصله مستقیم ۱٫۲۵ اینچ به سمت بیرون از N تعیین می‌شود؛ سپس O–P نیز برابر N–O یعنی #11 ساخته می‌شود. بنابراین مثلث N–O–P دو ضلع مساوی #11 و قاعده ۱٫۲۵ اینچی دارد. خط O–P اکنون قطعه بالایی درز پهلو است.
- خط P–F به‌عنوان راهنمای تکمیل کمر ثبت می‌شود؛ F از محل پنس #20 و افت ۳/۱۶ اینچ از خط پایه کمر تعیین می‌شود.
- در پشت، J–M به‌اندازه ۳/۱۶ اینچ عمود به پایین ساخته می‌شود و M–N برابر #11 است. N روی خط عمودی E قرار می‌گیرد و همین دو نقطه، ابتدا و انتهای قطعه بالایی پهلو را تعیین می‌کنند.

این تغییر، نقاط و طول‌های کمکی مشخص‌شده در شکل‌های منبع را در مختصات الگو پیاده می‌کند؛ اما به معنی تکمیل کل الگو نیست. منحنی حلقه آستین هنوز با منحنی‌ساز منبع و نقاط G/M/N یا H/T/N بازسازی نشده، اتصال کامل خطوط کمر و ساسون‌ها هنوز نیازمند تکمیل و کنترل است، و الگو همچنان برای برش نهایی تأیید نشده است. جدول اندازه‌گیری شخصی منبع، #8 و #11 را برای راست و چپ جدا ثبت می‌کند؛ نسخه فعلی هنوز برای هرکدام یک مقدار مشترک می‌گیرد و عدم تقارن را مدل نمی‌کند.

**منبع:** Helen Joseph-Armstrong، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۲، شکل‌های ۱۰ تا ۱۶ (صفحات چاپی ۳۸–۳۹)؛ فصل ۳، شکل‌های ۳ و ۴ برای جلو و شکل ۸ برای پشت (صفحات چاپی ۴۷–۴۸). تعریف #8 در شکل‌های ۱۵ و ۱۶: گوشه گردن/سرشانه تا پایین نوار کمر در درز پهلو. آزادی رسم I–N برابر ۱/۸ اینچ است.


## اتصال اصلاح‌شده بند جدید جلو (#8) و طول پهلو (#11) — ۱۴۰۵/۰۹/۰۲

دو کلید جدید به انتهای enum افزوده شدند تا ترتیب و سازگاری کلیدهای قبلی حفظ شود:

- **FRONT_STRAP (#8):** گوشه اتصال گردن و سرشانه تا پایین نوار کمر در درز پهلو؛ فقط اندازه واقعی بدن ذخیره می‌شود و موتور ۱/۸ اینچ آزادی رسم می‌افزاید.
- **SIDE_LENGTH (#11):** علامت زیر صفحه بازو در درز پهلو تا کمر پهلو؛ یک مقدار مشترک برای نیم‌الگوی جلو و پشت در نسخه فعلی؛ ثبت جداگانه راست و چپ هنوز پشتیبانی نمی‌شود.

بازه ۲۵ تا ۵۵ سانتی‌متر برای #8 در اعتبارسنجی نرم‌افزار یک کنترل اولیه معقول‌بودن ورودی است، نه بازه‌ای که کتاب به‌عنوان قانون قطعی تعیین کرده باشد. منبع برای #8 و #11 ثبت راست/چپ را پیش‌بینی می‌کند؛ فرم فعلی هنوز هر کدام را فقط یک‌بار می‌گیرد و این محدودیت باید پیش از استفاده حرفه‌ای برطرف شود.

موتور برای بند جدید جلو ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) آزادی رسم اضافه می‌کند و نقطه N را روی خط E می‌سازد. در جلو، N–O و O–P هر دو با #11 برابرند و فاصله مستقیم N–P برابر ۱٫۲۵ اینچ است و دو ضلع N–O و O–P هر دو #11 هستند. در پشت، J–M برابر ۳/۱۶ اینچ و M–N برابر #11 است. آزمون‌ها طول این خطوط، آفست، محل خط E و جابه‌جایی نقطه N با تغییر #8 را کنترل می‌کنند و ورودی‌های هندسی ناممکن را رد می‌کنند.

**محدودیت‌ها:** ساخت کمکی N/O/P جلو و J/M/N پشت اکنون در موتور پیاده‌سازی شده و آزمون‌های هندسی طول‌ها و فاصله ۱٫۲۵ اینچی را کنترل می‌کنند؛ اما فرمول کامل P–Q برای اتصال قوس کمر جلو (#19)، آزادی ۱/۴ اینچ و فاصله B–F هنوز به هندسه نهایی پنس متصل نشده است. شکل‌دهی منحنی حلقه آستین و توازن نهایی درزها همچنان تقریبی است و مسیر سه‌بعدی متر روی بدن بازسازی نمی‌شود. جدول شخصی منبع برای #8 و #11 مقادیر راست و چپ جداگانه دارد؛ برنامه فعلی برای هرکدام فقط یک مقدار مشترک می‌گیرد. بنابراین این موتور همچنان مقدماتی است و برای برش نهایی تأیید نشده است.

**منبع:** هلن جوزف-آرمسترانگ، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۲، شکل‌های ۱۰ تا ۱۶ (صفحات چاپی ۳۸–۳۹)؛ فصل ۳، شکل‌های ۳ و ۴ جلو و شکل ۸ پشت (صفحات چاپی ۴۷–۴۸). در نسخه پنجم، I–N برابر بند جدید #8 به‌علاوه ۱/۸ اینچ است؛ N–O و M–N به‌ترتیب با طول پهلو #11 ساخته می‌شوند.


## اصلاح نقطه N بند جلو روی خط E — ۱۴۰۵/۰۹/۰۲

در شکل ۳ ویرایش پنجم، دستور #8 چنین است: از نقطه I به اندازه بند جدید به‌علاوه ۱/۸ اینچ خط رسم شود تا خط E را قطع کند؛ محل تقاطع، نقطه N است. خط E همان خط عمودی‌ای است که در مرحله نخست ۱۱ اینچ از نقطه E به بالا گونیا شده است.

**اصلاح انجام‌شده در موتور:**
- خط راهنمای `front-strap-8` اکنون از نقطه I تا نقطه N روی خط E رسم می‌شود؛ دیگر انتهای این راهنما به نقطه کمر پهلوی محاسبه‌شده با #19 متصل نیست.
- آزادی ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) در طول I–N اعمال می‌شود.
- نقطه N باید روی بازه ۱۱ اینچی خط E قرار بگیرد. اگر طول #8 برای رسیدن به خط E کافی نباشد یا تقاطع بیرون از راهنمای ۱۱ اینچی بیفتد، ورودی برای این ساخت رد می‌شود.
- آزمون‌ها طول I–N، قرارگیری N روی خط E، حرکت N با تغییر #8 و رد تقاطع ناممکن/خارج از راهنما را کنترل می‌کنند.

**مرز مهم این اصلاح:** نقطه N اکنون به دستور منبع وصل شده است؛ اما هندسه فعلی نقطه کمر پهلو و خط پهلو هنوز بازسازی کامل شکل ۳ نیست. ساخت دقیق O و P، جهت و آفست N–P برابر ۱٫۲۵ اینچ، برابری O–P با N–O، و اتصال نهایی P–F هنوز پیاده‌سازی نشده‌اند. بنابراین خط راهنمای N نباید به‌عنوان تأیید نهایی درز پهلو یا الگوی آماده برش تفسیر شود. در پشت نیز جزئیات J–M–N شکل ۸ هنوز باید جداگانه با مختصات واقعی و آزمون طول بررسی شود.

**منبع:** Helen Joseph-Armstrong، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۳، شکل ۳، صفحه چاپی ۴۷؛ دستور I–N و تقاطع با خط E.


## تکمیل ساخت کمکی پهلو جلو و پشت — ۱۴۰۵/۰۹/۰۲

این بخش وضعیت پیشین «ساخت N/O/P هنوز پیاده‌سازی نشده» را به‌روزرسانی می‌کند.

### جلو — شکل ۳
- نقطه N از تقاطع I–N با خط E و با طول #8 به‌علاوه ۱/۸ اینچ تعیین می‌شود.
- نقطه O روی خط N–O با طول دقیق #11 ساخته می‌شود.
- نقطه P طوری محاسبه می‌شود که N–P برابر ۱٫۲۵ اینچ و O–P برابر N–O و در نتیجه برابر #11 باشد؛ این محاسبه از حل مثلث متساوی‌الساقین استفاده می‌کند، نه از فرض افست افقی ساده.
- خط P–F به‌عنوان راهنمای اتصال نقطه پهلو به محل پنس ثبت شده است.

### پشت — شکل ۸
- خط J–M با افت عمودی ۳/۱۶ اینچ ساخته می‌شود.
- نقطه N با طول مستقیم M–N برابر #11 روی خط کناری محاسبه می‌شود.

### کنترل‌های آزمون
آزمون‌ها طول I–N، N–O، O–P، فاصله مستقیم N–P، اتصال O–P به انتهای درز پهلو، خط P–F و افت ۳/۱۶ اینچی J–M را کنترل می‌کنند. همچنین کنترل می‌شود که پایه‌های پنس با خط کمر واقعیِ مرکز تا پهلو هم‌راستا باشند.

**محدودیت باقی‌مانده:** این پیشرفت به معنی تکمیل کل شکل ۳ و ۴ نیست. فرمول منبع برای P–Q بر پایه قوس کمر (#19)، آزادی ۱/۴ اینچ و فاصله B–F هنوز به‌طور کامل به تعیین Q و پایه دوم پنس متصل نشده است. شکل نهایی قوس کمر، پنس جلو، حلقه آستین و توازن درزها هنوز نیازمند تکمیل و آزمون مستقل هستند. همچنین ثبت مستقل راست و چپ #8 و #11 هنوز در فرم داده وجود ندارد؛ بنابراین این موتور همچنان نمونه مقدماتی است و برای برش نهایی تأیید نشده است.

**منبع:** Helen Joseph-Armstrong، *Patternmaking for Fashion Design*، ویرایش پنجم، فصل ۳، شکل‌های ۳ و ۴، صفحه چاپی ۴۷؛ شکل ۸ پشت، صفحه چاپی ۴۹.
