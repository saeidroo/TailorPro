# Native bodice block method audit

Audit date: 2026-11-23
Scope: existing native women's upper-body drafts only:
`w_blouse`, `w_shirt`, and `w_tunic`.

## Status and evidence limits

**Status: preliminary heuristic block; not source-equivalent and not approved for cutting.**

The selected reference for the basic pattern set is Helen Joseph-Armstrong,
*Patternmaking for Fashion Design*, 5th edition, Chapter 3, "Drafting the Basic
Pattern Set". Pearson's catalogue confirms the chapter title and describes
revised drafting procedures for the front/back bodice and sleeve based on
measurements of newer model forms:
https://www.pearson.com/en-us/pearsonplus/p/9780137549436

The detailed construction comparison below uses searchable text excerpts of
the fifth edition available through third-party indexing/preview pages. Those
copies are not a substitute for a licensed, complete copy of the book and its
figures. Therefore, this is a discrepancy audit, not a claim that every
construction detail has been independently verified against the complete
textbook. No copyrighted diagrams or extended text are reproduced here.

## What the reference method indicates

The accessible Chapter 3 excerpts show that the basic pattern set is built
from separate front and back bodice drafts. Inputs named in the front-draft
instructions include full length, across shoulder, center-front length,
shoulder slope, shoulder length, bust depth/span, bust arc, side length,
dart placement, and armhole depth. Back-draft instructions include full
length, across shoulder, center-back length, back arc, back neck, shoulder
slope, shoulder length, waist arc, dart placement, and side length.

The construction uses measured front/back arcs and waist arcs, defined
landmarks, and explicit dart intake/ease instructions. It then checks fit and
includes fitting corrections. The publisher's description also explicitly
notes revised procedures for drafting front and back bodice and sleeve to
reflect measurements of newer model forms.

Reference locations:
- Pearson catalogue and table of contents:
  https://www.pearson.com/en-us/pearsonplus/p/9780137549436
- Searchable Chapter 3 excerpt (third-party hosted):
  https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--
- Searchable Chapter 3 excerpt (third-party hosted):
  https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html

## Comparison with the current Kotlin implementation

| Construction area | Current implementation | Audit finding |
| --- | --- | --- |
| Separate front/back bodice drafts | Two calls to `bodyPiece(..., front=true/false)` | Separate pieces exist, but they share a simplified coordinate recipe rather than documented front/back draft sequences. |
| Bust/chest shaping | Quarter bust = bust / 4 + bust ease / 4 | Does not use separate front bust arc and back arc inputs described in the reference. |
| Front/back waist shaping | Both use quarter waist and the same calculated dart intake | Reference uses front/back waist arcs and a documented dart allocation; current shared formula is not equivalent. |
| Shoulder geometry | shoulder / 2 and fixed 3 cm drop | Does not use separately measured shoulder slope and shoulder length. |
| Armhole depth | max(18, bust / 6 + 6) | Project heuristic; not verified as the Chapter 3 construction rule. |
| Armhole curve | Cubic controls positioned using 0.65 interpolation from front/back cross width | Project-generated geometry; not traceable to the reference's stated drafting landmarks. |
| Bust point and dart placement | Dart center = waistX * 0.55; dart intake from (bust-waist)/20 with 1.5–3 cm clamp | Does not use measured bust point, bust span, bust depth, or front/back dart-placement values. |
| Front/back length | Front length optional, defaults to back length + 2 cm | This fallback is not a substitute for separately measured front/full and center-front lengths. |
| Waist/hip ease | Same `bustEaseCm` is added to bust, waist, and hip quarter widths | Unjustified assumption that ease is identical at all three body levels. |
| Side seam and waistline | Simple straight side segments and one shared waist level per piece | Does not reproduce the reference's side-length and waistline shaping sequence. |
| Fit correction | No toile/fitting feedback is applied to the draft | Reference includes fit evaluation/corrections; implementation has no equivalent validation loop. |

## Measurement-contract gaps

The current measurement catalog does not expose several distinct inputs
identified in the accessible reference excerpts:

- full length (separate from garment length);
- front and back bust/chest arcs;
- back arc;
- shoulder slope;
- shoulder length;
- side length;
- bust depth and bust span;
- front and back dart placement;
- a clearly defined armhole-depth landmark measurement.

Existing `FRONT_CROSS` and `BACK_CROSS` are not automatically equivalent to
bust arc/back arc, and the current `SHOULDER` total is not equivalent to
shoulder slope plus shoulder length. The current `ARMHOLE` circumference is
not equivalent to armhole depth. Do not silently map these measurements to
one another.

Some of these inputs may be derivable from other measurements in a specific
drafting system, but that derivation must be documented and verified before
the app omits the direct measurement.

## Consequences for sleeve integration

The sleeve currently matches each cap half to an armscye generated by this
heuristic bodice. This proves only that two generated curves can be made to
have selected arc lengths. It does not prove the bodice armscye is correctly
located or shaped, and therefore does not prove sleeve fit.

The following must remain separate acceptance gates:

1. body measurement protocol and landmark validity;
2. source-traceable front bodice construction;
3. source-traceable back bodice construction;
4. front/back dart and waist balance;
5. armscye depth, shape, and seam lengths;
6. sleeve triangle, cap shape, and sleeve walking;
7. 1:1 print and toile fitting.

## Required next work (no speculative formula replacement)

1. Obtain a legitimate complete copy of the selected textbook and inspect
   Chapter 2 measurement definitions plus Chapter 3 front/back draft
   instructions and fitting corrections, including the figures.
2. Build a traceability sheet recording each input's exact body landmark,
   measuring direction, whether it is direct or derived, the construction
   step it controls, and the source page/figure.
3. Compare the existing measurement form to that sheet. Add or revise fields
   only where the reference and actual workflow justify them; define repeatable
   instructions for every field.
4. Reimplement the front and back bodice as separate, source-traceable
   sequences. Do not reuse the current generic `bodyPiece` geometry merely
   because it produces a closed outline.
5. Allocate front/back waist shaping and darts from the selected method and
   measured arcs; do not use one global bust-to-waist heuristic.
6. Only after the bodice blocks are verified, rebuild sleeve geometry against
   the corrected armscyes.
7. Keep all three models PRELIMINARY / NOT APPROVED FOR CUTTING until unit
   tests, exact-head Android CI, 1:1 print checks, and toile/fitting review pass.

## Explicit non-claims

This audit does not claim that the third-party searchable excerpts are an
authoritative replacement for the complete textbook. It does not claim the
current formulas are universally wrong for every drafting system; it states
that they are not demonstrated to implement the selected Armstrong method.
It does not authorize production cutting or customer-facing claims of a
professionally validated pattern.
