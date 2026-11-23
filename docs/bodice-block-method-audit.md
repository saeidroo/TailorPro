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


## Detailed Chapter 3 construction trace (accessible text, pp. 45–49)

This is a paraphrased trace of the point-by-point sequence, included to prevent
the software team from replacing the chapter with generic quarter-circumference
geometry. Original diagrams must still be checked in a legitimate full copy.

### Front bodice

The accessible front draft establishes the framework from full length,
front across-shoulder and center-front length. It then sets the front bust
boundary from the measured bust arc, applies the stated shoulder slope and
shoulder length, and locates the bust point from bust depth and bust span.
The chest guideline and dart placement are then established from their own
measurements. A separate strap/side construction uses the new-strap and side
length measurements. The waist is completed from the front waist arc, with
ease and dart intake handled at that level; the dart point is positioned
relative to the bust point and the legs are trued. Finally the armhole is
drawn through the specified shoulder/chest construction marks and the
neckline is shaped from the shoulder/center-front framework.

Source-specific construction values visible in the text include:
- full length + 1/8 inch;
- front across shoulder less 1/8 inch;
- bust arc + 1/4 inch;
- shoulder slope + 1/8 inch;
- across chest + 1/4 inch;
- bust span + 1/4 inch;
- waist arc + 1/4 inch ease, with the front dart construction subtracted /
  added as described in the point sequence;
- the standard front waist dart point is offset 5/8 inch from the bust point.

These values belong to this particular standard draft and its stated form/cup
assumptions. They must not be blindly applied to all body shapes or fabrics.

### Back bodice

The back is constructed separately. It starts with full length, back across
shoulder, center-back length and back arc. It then uses back neck, back
shoulder slope and shoulder length. Back dart placement and back waist arc
are handled independently from the front; the back waist calculation has
its own dart intake and ease. Side length determines the side-waist position.
A separate shoulder dart is drafted from the shoulder geometry. Across-back
measurement establishes a guideline used to shape the back armhole.

Source-specific construction values visible in the text include:
- back arc + 3/4 inch;
- back neck + 1/8 inch;
- shoulder slope + 1/8 inch;
- shoulder length + 1/2 inch;
- back waist arc + 1 1/2 inches standard dart intake + 1/4 inch ease
  (the source notes a different standard intake for junior/petite);
- across back + 1/4 inch;
- the shoulder-dart geometry is positioned using the measured shoulder
  length and additional construction marks.

The front and back do not share one common waist-dart intake formula. The
standard method also distinguishes front waist shaping from back waist and
shoulder shaping.

### What the current code lacks

The current implementation does not have enough independent input values to
execute those sequences. It lacks separate full lengths, front/back across
shoulder, front/back shoulder slope, shoulder length, front/back waist arcs,
front/back dart placements, front bust arc, back arc, bust depth/span, across
chest, across back, front strap and side lengths. It also has no explicit
source-landmark contract for those measurements.

Therefore no honest source-faithful point-by-point conversion can be done by
renaming FRONT_CROSS or BACK_CROSS, or by reusing BUST/4 and WAIST/4. The
measurement contract must be expanded before changing the native coordinates.

## Follow-up audit — measurement catalog syntax blocker

A source review of the active branch found a missing comma after the
`SIDE_LENGTH` entry in `MeasurementCatalog.fields`. The following
`BUST_POINT_DISTANCE` entry was therefore parsed as an invalid adjacent
expression in the Kotlin list. This is a compile-time syntax defect, unrelated
to the drafting geometry. The comma has been restored. A clean Android/Kotlin
build still needs to confirm that no additional compilation errors remain.


## Follow-up audit — back waist dart is not the back shoulder dart

The active measurement form previously labelled `BACK_DART_PLACEMENT` only as
"back dart placement". In the Kotlin engine this value is used as the horizontal
starting coordinate of the **back waist dart**. The engine then invents the
back waist-dart apex with a project heuristic
(`max(dartReferenceDepth + 10, waistY - 11)`). It does not construct a
separate back shoulder dart.

Chapter 3, Figure 9 does include a distinct back shoulder dart in the
basic back-bodice draft, in addition to the waist dart. Its construction is
derived from existing draft landmarks; it does **not** call for a separate
customer measurement key. The text specifies: locate P halfway along F–H;
draw P–Q for 3 inches toward the waist-dart point O; mark P–R as 1/4 inch;
then construct the two shoulder-dart legs using the stated 1/8-inch extension
and equal-leg instruction, connecting them to F and H.

The current engine still drafts only the back waist dart. Its BACK_DART_PLACEMENT
input is the waist-dart placement (#20), not a shoulder-dart coordinate. The
field label and instruction correctly limit it to that role.

**No shoulder-dart geometry has been added yet.** The reproduced Figure 9
scan is useful for identifying the construction points, but its low resolution
does not support a reliable coordinate-level reconstruction. The text says
that P is halfway along F–H, Q is marked 3 inches toward O, and R is marked
1/4 inch from P; it then describes a leg from Q extending 1/8 inch past R and
connecting to F, followed by a second leg whose length equals Q–R and which
connects to H after a 1/4-inch mark from P. The text/scan combination still
leaves the exact direction and placement of the auxiliary marks ambiguous
when translated into the current local coordinate frame. Implementing a dart
from guessed coordinates could distort the shoulder seam. No extra customer
measurement field should be invented; first obtain a legible Figure 9 and
validate the folded-dart seam geometry against the front shoulder.

The catalog integrity test now covers all three native upper-body models
(`w_blouse`, `w_shirt`, `w_tunic`) rather than checking only the blouse.
This remains a structural test: it does not validate the geometry or source
fidelity of any dart.


## Follow-up audit — back neck (#12) must be measured independently

A further comparison of the Chapter 2 measurement contract with the active
native engine found that the back shoulder helper expects a distinct Back Neck
(#12) width, but the engine supplied `NECK / 5` from the full neck
circumference. The reference measurement is a one-sided distance from the
center-back neck line to the shoulder-neck point; a circumference fraction is
not the same landmark measurement and can shift the entire back neckline and
shoulder construction.

The measurement contract now includes `BACK_NECK_WIDTH`, explicitly
instructs the user to measure the one-sided back-neck width, and keeps general
neck circumference as a separate measurement. The native garment catalog and
draft adapter require the new key. The engine now passes this direct value to
`BodiceShoulderLandmarks.back` and validates it within 4–15 cm.

A regression test changes neck circumference while holding back-neck width
constant and checks that the drafted back-neck endpoint follows the measured
width plus the method's 1/8-inch construction allowance. Missing and
out-of-range values are also rejected.

This change fixes the input mismatch only. It does not complete the back
shoulder dart, back armhole, or full Armstrong back draft; those remain
preliminary pending full-source figure verification and toile fitting.


## Follow-up consistency check — obsolete #12 comment removed

After the independent Back Neck (#12) measurement was wired into the engine,
one nearby source comment still described the old `NECK / 5` derivation. The
executable code already used `BACK_NECK_WIDTH`, but the stale comment
contradicted both the measurement instructions and implementation. It has
been corrected.

A regression test now drafts the same back block twice with different general
neck circumferences (36 cm and 54 cm) but identical Back Neck (#12) width. It
asserts that the back-neck edge endpoints remain identical. This guards the
measurement contract against accidental reintroduction of a circumference
fraction in the back-neck construction.

The general neck circumference is optional for these native drafts. It
remains a separately stored body measurement when the user chooses to record
it, but the adapter and engine do not require or use it for the back-neck
construction.


## Follow-up correction — general neck circumference is not a drafting prerequisite

A deeper consistency review found that the engine still read and range-validated
the general `NECK` circumference even though the back neckline and shoulder
geometry now use the independent one-sided `BACK_NECK_WIDTH` (#12). The
adapter also still marked general neck circumference as mandatory. This
created a redundant required input with no geometric role in the native block.

The general neck circumference is now optional for the three native upper-body
drafts. It remains available in the customer measurement record when useful,
but the engine and adapter no longer require it or use it to position the back
neck. Back Neck (#12) remains required and range-validated independently.

The source-landmark tests were also updated: their direct helper calls and
expected endpoint now use `BACK_NECK_WIDTH`, not the obsolete `NECK / 5`
formula. A regression test verifies that a native blouse can be drafted with
Back Neck (#12) present and general neck circumference absent.

The measurement-entry page is catalog-driven and displays all non-legacy
body fields; persisted detailed measurements are keyed by enum name in JSON,
so the new field remains compatible with existing saved records. This was
verified by source inspection, not by an executed Android database test.


## Source verification correction — back shoulder dart belongs to the basic draft

A closer transcription check of Chapter 3, Figures 7–10 corrected the earlier
audit wording. Figure 9 is part of the basic back-bodice draft and explicitly
constructs a shoulder dart; it is not merely a later design manipulation.
The construction derives from the shoulder midpoint and the back waist-dart
point, using the source's 3-inch, 1/4-inch, and 1/8-inch marks. It does not
introduce another body-measurement number.

This means the previous statement that a separate shoulder-dart measurement
must be added was too strong and is withdrawn. The current BACK_DART_PLACEMENT
key remains specifically the back waist-dart location (#20). The shoulder dart
should be a second, separately identified PatternDart generated from the
Figure 9 construction, not a reinterpretation of that key.

The secondary reproduction provides a low-resolution scan and a
transcription of Figure 9. It establishes the named points and nominal
distances, but does not provide enough legible geometric detail to settle the
direction of each auxiliary mark in a software coordinate system. Accordingly,
the previous wording that this was already sufficient to specify the complete
construction algorithm is withdrawn. A high-resolution figure and a physical
fold/truing check are still required before implementing the second dart.
The pattern remains preliminary and requires a sewn toile fit.


Figure 9 verification references (secondary reproductions; not publisher-hosted):
- https://magdalenaknezevic.wordpress.com/2017/07/20/drafting-the-basic-pattern-set/ (Figure 9 text and linked scan)
- https://textilelearner.net/drafting-and-making-women-basic-bodice-block/ (transcribed back-bodice sequence)

The publisher's official book listing confirms Chapter 3 is "Drafting the Basic
Pattern Set": https://www.pearson.com/en-us/pearsonplus/p/9780137549436


## Follow-up engineering decision — do not infer shoulder-dart coordinates

The Chapter 3 text and available secondary scan agree that the back shoulder
dart is part of the basic draft and is derived from construction landmarks,
not a new body measurement. They do not yet support a deterministic digital
construction with verified shoulder-seam truing. In particular, the prose
describes marks relative to P, Q, and R while the low-resolution scan does not
make every auxiliary direction unambiguous. A coordinate formula written
without resolving that ambiguity would be an undocumented project heuristic,
not a faithful Armstrong implementation.

Therefore this iteration deliberately makes no Kotlin geometry change. The
existing engine continues to omit the back shoulder dart and must remain
labelled preliminary / not approved for cutting. Next evidence required:
legible Figure 9, a point-by-point coordinate trace in the engine's frame,
closed-dart shoulder seam length compared with the front shoulder, and a
folded-paper or toile verification. Do not add a separate customer measurement
for the shoulder dart unless the selected method explicitly requires one.
