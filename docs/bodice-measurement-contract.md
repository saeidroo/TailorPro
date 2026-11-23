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
| `SHOULDER` | One shoulder-to-shoulder span | Individual shoulder length or shoulder slope |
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
