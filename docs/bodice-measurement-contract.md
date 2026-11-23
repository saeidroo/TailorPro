# Bodice measurement contract — women’s native blocks

Date: 2026-11-23
Scope: `w_blouse`, `w_shirt`, `w_tunic` only.
Units: centimetres.

## Acceptance status

This document defines the measurement inputs needed before replacing the current
heuristic front/back bodice geometry. It is a requirements/traceability contract,
not a claim that the current app already collects these measurements and not a
cutting approval.

The selected reference is Helen Joseph-Armstrong, *Patternmaking for Fashion
Design*, 5th edition, Chapter 3, “Drafting the Basic Pattern Set”. The accessible
text excerpts identify separate front and back construction inputs. The complete
licensed chapter and its figures still need inspection before exact drafting
coordinates and all measuring landmarks can be certified.

## Current fields that must not be conflated

| Existing field | Current meaning in app | Must not be treated as |
| --- | --- | --- |
| `BUST` | Full bust circumference | Front bust arc or back arc |
| `FRONT_CROSS` | Across-front/chest width as currently described | Front bust arc or across-shoulder |
| `BACK_CROSS` | Across-back width as currently described | Back arc or across-shoulder |
| `SHOULDER` | One full tip-to-tip shoulder span, shared by front/back in the prototype | Armstrong's separate front and back across-shoulder measures, individual shoulder length, or shoulder slope |
| `ARMHOLE` | Armscye circumference | Armhole depth |
| `FRONT_BODICE_LENGTH` | Existing front length field | Full length, center-front length, or side length without a defined landmark |
| `BACK_BODICE_LENGTH` | Existing back length field | Full length, center-back length, or side length without a defined landmark |
| `BUST_POINT_DISTANCE` | Existing bust-point spacing | Bust span unless its endpoints and convention are explicitly aligned |
| `BUST_HEIGHT` | Existing neck-to-bust-point length | A substitute for front length or bust depth unless the reference landmark is confirmed |

Do not silently alias any of these fields to a differently named source
measurement. Preserve legacy values for historical customer records.

## Required measurement families before a source-traceable draft

The following families are identified by the accessible Chapter 3 front/back
draft instructions. Exact endpoints and tape path must be checked against the
book’s figures and a repeatable fitting protocol before implementation.

| Family | Front | Back | Drafting purpose | Implementation status |
| --- | --- | --- | --- | --- |
| Full length | Required | Required | Establish vertical framework | Missing as distinct field |
| Center length | Center front | Center back | Establish center neckline/waist relationship | Existing lengths need endpoint audit |
| Across shoulder | Front across shoulder | Back across shoulder | Shoulder framework | Missing as separate fields |
| Shoulder slope | Front slope | Back slope | Set shoulder angle | Missing |
| Shoulder length | Front shoulder length | Back shoulder length | Locate shoulder tip | Missing |
| Bust/chest arc | Front bust arc | Back arc | Set independent front/back width | Missing |
| Bust geometry | Bust depth and span | — | Locate bust point and front dart relationship | Existing fields need landmark audit; span may be distinct |
| Chest/back width | Across chest | Across back | Establish armhole/chest guidelines | Existing cross fields need protocol verification |
| Waist shaping | Front waist arc and dart placement | Back waist arc and dart placement | Independent waist widths and dart allocation | Missing |
| Side length | Front strap/side length as specified | Back side length as specified | Position side-waist/side seam | Missing |
| Back neck | — | Back neck measurement | Establish back neckline | Missing as distinct arc/width input |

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
require `ARMHOLE` circumference. The current native draft engine constructs
its own preliminary armscye curve and does not consume that circumference, so
requesting it in the customer form implied a dependency that did not exist.
Other garment profiles retain their existing `ARMHOLE` requirement. This
change does not validate the generated armscye geometry or replace a source-
defined armscye depth/curve construction method.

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

## Current conclusion

The existing measurement catalog is not sufficient for a demonstrated
Armstrong Chapter 3 front/back draft. Do not rename current fields or add
guessed formulas. First verify the full source figures and define the exact
landmark protocol; then add distinct keys and wire them through persistence
and the model-specific form.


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
The current engine still does not take the source-defined full-length, shoulder
slope, bust depth, bust arc, back arc, waist arcs, dart placement, side length,
or shoulder-length inputs as independent variables. Its armhole depth,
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
