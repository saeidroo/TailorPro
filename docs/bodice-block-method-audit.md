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

## Measurement-contract gaps — historical baseline, then corrected

The list below records the gaps found in the initial audit. It is **not a
description of the current measurement catalog**: subsequent commits added
separate front/back Full Length (#6), Center Length (#5), Across Shoulder
(#14), Shoulder Slope (#7), Shoulder Length (#13), Front Bust Arc (#17),
Back Arc (#18), Front Bust Depth (#9), Front Bust Span (#10), Front/Back Waist
Arc (#19), Front/Back Dart Placement (#20), Front Strap (#8), Side Length
(#11), and independent Back Neck (#12). The native catalog requires these
inputs for all three supported models. General neck circumference and legacy
full shoulder/armhole measurements are not substitutes and are not required
by this native draft.

The following distinctions remain important: `FRONT_CROSS` and
`BACK_CROSS` are the across-chest (#15) and across-back (#16) guides, not
bust arc/back arc. The legacy `SHOULDER` total is not equivalent to the
separate shoulder slope and shoulder length. The legacy `ARMHOLE`
circumference is not the armhole-depth construction. The catalog now keeps
these inputs distinct; that fixes the input contract, not the geometry's
source fidelity.

Still unresolved in the current native engine are the source-specific
G–M-square / H–T-square armscye construction, the full source-traced front
and back curve/waist sequences, left/right asymmetry, and a measured/proven
armhole-depth landmark. Do not infer these from similarly named legacy fields.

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

### What remains incomplete in the current code

The initial measurement-contract deficiency described in this section has
since been partly corrected: the independent fields listed above now exist,
have Persian measuring instructions, and are consumed by the native engine.
That is an input-contract improvement, not proof that every source construction
step has been translated correctly.

The remaining geometry is still incomplete. In particular, the current engine
uses provisional waist/dart shaping and cubic armhole controls rather than a
fully traceable execution of all Figure 3 / Figure 8 construction marks. The
back shoulder dart from Figure 9 is still absent. These are geometry and
verification gaps, not missing customer measurements that should be guessed
or replaced with legacy fields.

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


## Follow-up geometry audit — darts are annotations, not folded seam geometry

A code-level review of `PatternGeometry.kt` found that `PatternDart` stores
only four points: `apex`, `legStart`, and `legEnd` (plus its identifier).
The pattern boundary remains the original edge list. There is no dart-fold
operation, no transformed/folded edge representation, and no seam-truing
routine that compares the two dart legs after folding. `TailorPatternDocument
.validate()` checks that dart points are finite and the identifier is present;
it does not check that the legs meet the boundary, that the apex lies inside
the piece, that the intake is valid, or that the folded seam lengths match.

The current engine places the front and back waist darts in
`PatternPieceGeometry.darts`, but that data alone does not alter the outline
or establish the post-fold waist/shoulder seam. The back shoulder dart is not
present at all. Consequently, the existing closed-boundary tests prove only
that the **unfolded outline** is closed; they do not prove that a dart can be
folded and sewn without changing the intended seam length.

Required before treating dart geometry as production-ready:
1. Complete the dart convention: apex, two boundary legs, intake, the mapping
   of source legs A/B to `legStart`/`legEnd`, and the exact stitching reference.
   The current metadata records the source-backed direction and folding method,
   but deliberately leaves the A/B mapping unresolved.
2. Implement a deterministic fold transform or equivalent seam-walking
   calculation without mutating the original cutting geometry.
3. Compare the two dart legs after folding and true the adjoining seam to the
   selected method's construction rule.
4. Validate dart endpoints against the **intended seam/construction line**
   (for the current waist darts, the waistline construction), not blindly
   against the outer piece perimeter. Reject degenerate, inverted, or
   out-of-piece darts using an explicitly defined coordinate/ownership rule.
5. Add tests for folded-leg equality, preserved seam length, and all three
   native models; then verify with folded paper and a sewn toile.

Important scope correction: the current bodice geometry represents the waist
as an internal construction line while the cut outline runs continuously from
shoulder to hem. Therefore a waist-dart leg is not expected to lie on the
outer perimeter. A generic "dart endpoint lies on piece boundary" validator
would incorrectly reject the current representation. The validator must
first model the waist seam/construction path (or represent the waist seam as
an explicit edge/path) and then validate dart attachment against that path.

No speculative shoulder-dart points or formula were added in this audit.

## Follow-up correction — dart attachment is not necessarily the cut perimeter

The current engine's waist darts are positioned on an internal waistline
construction (waistlineYAt), while each bodice piece's cut outline is
continuous from shoulder to hem. The two waist-dart legs therefore belong to
the waist seam/construction line, not to the outer cut perimeter. A blanket
validator requiring every dart leg endpoint to lie on the polygon perimeter
would be conceptually wrong for this document model and would reject valid
waistline-dart representation.

Before adding geometric validation, the data model needs an explicit
attachment reference (for example, a named seam path or construction-line ID)
and a documented convention for how the dart is folded. Validation should
check the legs against that referenced construction path, not infer ownership
from proximity to the silhouette. This is a model-contract correction only;
no code-side dart validation or shoulder-dart geometry is claimed by this
commit.

## Follow-up geometry diagnostic — raw dart measurements

The geometry metrics layer now exposes a read-only diagnostic for each stored
dart: first and second apex-to-leg lengths, their absolute difference, the
intake chord, and the apex-to-intake-midpoint distance. This intentionally
does not require equal raw leg lengths and does not claim to fold the dart,
walk the folded seam, or true the adjoining seam.

The diagnostic rejects non-finite input coordinates and rejects dimensions
that overflow the numeric range even when the original coordinates are finite.
Midpoint calculation uses half-coordinate addition to avoid an avoidable
overflow when averaging large finite values.

Regression tests cover unequal raw leg lengths, non-finite coordinates, and
overflowing measurements. The test assertion for the non-finite case uses the
Persian error text so it remains consistent with the project-language rule.

This paragraph records the initial diagnostic-only state before later
attachment and fold-metadata additions. The current model has an optional
attachment reference and source-backed fold metadata, but still has no folded
geometry or seam-truing operation. Do not use these metrics as a cutting
approval gate.


## Follow-up geometry contract — explicit waist-dart attachment references

`PatternDart` now has an optional `attachmentLineId`. The optional default
preserves source compatibility for existing constructors and allows legacy
pattern documents without this metadata to remain valid. When the reference is
present, document validation requires it to resolve to an internal construction
line on the same piece. It does not require the dart legs to lie on the cut
perimeter.

The native front and back waist darts now reference their matching
`<piece-id>-waistline` construction lines. A diagnostic reports whether the
reference resolves and the shortest distance from each dart leg endpoint to
the referenced polyline. It intentionally reports distances rather than
applying an unverified pass/fail tolerance or moving the geometry.

At the time this audit entry was first recorded, both waist-dart endpoints
were placed 0.2 cm above the computed waistline. A later geometry correction
removed that unexplained offset: current native dart endpoints are constructed
directly on the referenced waistline. The diagnostic remains useful for
detecting future attachment drift.

At the time this intermediate audit entry was recorded, fold direction,
folded transform, seam walking, and truing had not yet been implemented. The
later fold-semantics section below records the source-backed direction and
method now stored on native waist darts. Folded geometry and seam truing remain
unimplemented. Older documents with no attachment reference remain valid.


A final contract check also requires internal construction-line identifiers to
be unique within each piece. A dart attachment reference must resolve to
exactly one line; an absent or ambiguous target is reported as unresolved.
This avoids silently measuring against the first of multiple same-named lines.
The legacy JSON importer still creates darts without attachment metadata, which
remains valid under the optional-reference compatibility rule; this audit does
not claim that imported legacy darts have been semantically attached.


## Follow-up diagnostic verification — polyline projection

The point-to-polyline diagnostic is covered for an interior perpendicular
projection, a projection onto a later segment, a point beyond the first
segment endpoint, repeated/zero-length segments, and non-finite input geometry.
It remains a measurement-only helper: no tolerance threshold is imposed and
no construction point is moved.

## Follow-up verification — sloped waistline attachment distance

The waistline construction stored by the current native engine is a straight
segment from the centre-waist point to the actual side-waist point. The
function `waistlineYAt(x)` interpolates linearly between those same endpoints;
it is not a separate curved waist seam. The native engine previously placed
each dart leg 0.2 cm above this line in the vertical coordinate. That offset
had no verified method-based justification and meant the dart legs were not
actually attached to their declared construction line.

The native engine now places both dart-leg endpoints directly on the
referenced waistline (`waistlineYAt(x)` with no vertical offset). The
diagnostic therefore reports zero distance for both legs in all three native
models. A regression test checks this exact attachment for front and back
pieces in `w_blouse`, `w_shirt`, and `w_tunic`. The separate synthetic
metric test retains a non-zero offset fixture to verify that the diagnostic
can still measure a genuine distance.

This correction establishes geometric attachment to the current straight
construction line only. It does not establish that the line is the final
sewing seam, generate a folded transform, or true the adjoining seam. The
source-backed fold convention was added in a later audit entry below. It is
not approval for cutting or fitting.

## Follow-up audit — waist-dart fold semantics and drafting gaps

### Verified fold instruction

The fifth edition of Helen Joseph-Armstrong's *Patternmaking for Fashion
Design*, Chapter 1, "More About Darts" (pp. 75–76, Figures 1, 4 and 5),
provides a usable rule for waist darts:

- Waistline dart excess is folded toward the center front or center back.
- The excess is placed on the back side of the pattern and the wrong side of
  the garment.
- The folded dart must follow the shape of the seam it lies against; otherwise
  it can twist during stitching.
- The illustrated method cups the pattern, crease-folds one dart leg to the
  dart point and folds it over to the other leg. With the dart folded, the
  waistline is traced across the fold to establish the shape of the dart
  excess.

For the current half-pattern coordinate frame, the center front/back is
x = 0 and the body extends toward positive x. Therefore the documented
waist-dart excess direction is toward the centerline. This is a direct
coordinate mapping of the source instruction, not a guessed fold direction.

The native `PatternDart` model now records three explicit, backward-compatible
properties: `foldDirection`, `excessSide`, and `foldMethod`. The three
native models set them to centerline, back side of pattern, and cup-and-trace.
Legacy dart instances retain `UNSPECIFIED` defaults. Tests cover the metadata
for all three native models and verify that the existing JSON importer keeps
legacy darts unspecified rather than inventing fold instructions.

### What is still not implemented

The source's cupping-and-tracing operation is not equivalent to a simple
rigid 2D rotation. The current waistline is only an internal construction
line, not a cut/sewing edge. The model still has no folded boundary, traced
seam segment, crease/fold-leg identity, notch transfer, or seam-truing result.
The new properties document the sewing instruction; they do not claim that a
folded pattern has been generated.

### Drafting geometry still differs from the source

A second check against Chapter 3, "Drafting the Basic Pattern Set", Figures 4,
7 and 8, shows that the current dart construction itself is still incomplete:

- Front Figure 4 determines the second waist-dart leg by measuring K–F and
  drawing K–R equal to K–F, then places the dart point 5/8 inch from the bust
  point and redraws the legs to F and R. The engine now records F, K, Q and R
  construction guides and verifies P–Q and K–R lengths for all three native
  models. However, the actual dart legs still use the heuristic intake; the
  guide points are not yet connected to the final dart geometry, and the
  5/8-inch apex direction remains provisional pending a legible source figure.
- Back Figures 7–8 define the waist arc plus a 1 1/2-inch dart intake and
  1/4-inch ease, place the dart from the measured dart-placement point, and
  locate its apex from the side-length construction. At the time this audit
  paragraph was first written, the back apex was still a fixed-depth
  heuristic. Later corrections replaced that expression: the current engine
  retains the measured I–K intake as a separate guide, places L at its
  midpoint, and places O vertically above L by the constructed M–N side
  length (#11) minus 1 inch. The B–J–M waistline and 1/8-inch extensions past
  I/K are also represented explicitly. Tests assert these geometric
  relationships for all three native garment IDs. This is a source-derived
  coordinate construction, but not a claim that the entire back block,
  shoulder dart, folded seam, or toile fit has been completed.
- Back Figure 9 also describes a separate shoulder dart. Its point/leg
  geometry remains unresolved in the project audit; it must not be inferred
  from the waist-dart model or fabricated from unclear figure coordinates.

Accordingly, no automatic leg equalization, fold transform, or seam-boundary
mutation has been added. The next front-dart geometry step must connect the
verified Figure 4 construction to the actual dart legs only after the apex
direction is resolved against a legible source figure. The folded waistline
must be traced with the documented cupping method, not approximated by a
straight rotation. After that, adjoining seam lines must be trued with the
dart folded, and the result checked on paper and in a sewn toile.

These changes improve traceability and make the fold instruction explicit;
they do not complete the bodice block, approve the darts for production, or
make the three native models ready for cutting.

### References

- Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, 5th ed.,
  Chapter 1, "More About Darts", pp. 75–76, Figures 1, 4 and 5; Chapter 3,
  "Drafting the Basic Pattern Set", Figures 4, 7, 8 and 9.
- Pearson publisher listing and table of contents:
  https://www.pearson.com/en-us/pearsonplus/p/9780137549436
- Textual preview of the fifth edition used to verify the cited instructions:
  https://dokumen.pub/patternmaking-for-fashion-design-with-dvd-5nbsped-0135018765-9780135018767.html


## Follow-up source correction — back waist-dart apex (Chapter 3, Figure 8)

The back waist-dart apex was previously placed by an unsupported expression
based on a fixed depth heuristic. That did not follow the Figure 8 construction.
The source places point O vertically above point L by the measured side length
(M–N, #11) minus 1 inch. In the current half-pattern coordinate frame, y grows
downward, so the implementation now places O at the waistline point above the
dart midpoint by (#11 − 2.54 cm). The construction is derived independently
for each of the three native garment IDs.

A regression test checks the apex's horizontal alignment with the dart midpoint
and the exact vertical rise from the interpolated waistline for all three
models. This is a narrow correction to the back waist-dart apex only. It does
not resolve the source's 1/8-inch extensions at I and K, implement dart folding
or seam truing, or complete the back shoulder dart.

The front waist-dart construction remains incomplete. The engine now records
Figure 4 construction guides F, K, Q and R and tests the source-derived P–Q
and K–R distances for all three native models. These guides are not yet used
to define the actual waist-dart legs or the curved waistline seam. The apex
still uses a provisional vertical 5/8-inch offset from H; the source's exact
direction has not been verified against a legible Figure 4. Therefore the
current geometry is a measured construction trace, not a completed
source-faithful front waist dart.


## Follow-up source correction — segmented back waistline (Chapter 3, Figure 8)

A second review found that the back waistline had been represented as one
diagonal segment from B directly to M. Figure 8 instead squares J down to M
by 3/16 inch: B–J is horizontal and J–M is vertical. The back construction
line is now represented as the explicit three-point polyline B–J–M. Since
the dart legs and midpoint L fall on B–J, their attachment coordinates now
use the horizontal B–J level rather than interpolating along the former
diagonal approximation. The Figure 8 apex O is measured vertically from L.

The front waistline remains a separate construction and is unchanged. Tests
now assert the three-point back waistline, the 3/16-inch vertical J–M segment,
and dart-leg placement on horizontal B–J. This corrects the construction
representation only; the 1/8-inch extensions at I/K and the full fold-and-trace
seam geometry remain unresolved and require further source/geometry validation.


## Follow-up source correction — back dart-leg extensions (Chapter 3, Figure 8)

The Figure 8 instruction says to draw the dart legs from O 1/8 inch past I
and K. The back dart legs now extend 0.3175 cm beyond the measured I and K
marks on the horizontal B–J waistline. The original I–K intake remains 3.81 cm;
the finished construction legs span 4.445 cm because each leg continues
1/8 inch beyond its corresponding mark. The front dart is not changed because
its separate Figure 4 construction defines different leg geometry.

A guard now ensures both extended back legs remain on the actual horizontal
waistline segment. Regression assertions verify the exact extension and
preserve the independent #20 measurement guide. This records the literal
Figure 8 drafting instruction; it does not claim that the folded seam line
has been trued or that the resulting pattern is fit-approved.


The original measured I–K dart intake is now retained as a separate internal
construction guide (`back-dart-intake-i-k`). This keeps the 1.5-inch intake
measurement distinguishable from the finished dart legs, which extend 1/8 inch
past both marks as directed in Figure 8. A regression assertion checks both
measured endpoints independently of the extended legs.


## ممیزی تکمیلی پنس کمر جلو — فصل ۳، شکل ۴

متن دستور شکل ۴ در نسخه پنجم کتاب، ترتیب ساخت زیر را مشخص می‌کند:

۱. نقطه F از محل پنس (#20) روی خط کمر با مربع‌کردن ۳/۱۶ اینچ به پایین ساخته می‌شود.
۲. فاصله P تا Q برابر قوس کمر جلو (#19) به‌علاوه ۱/۴ اینچ آزادی، پس از کسر فاصله B تا F است.
۳. ابتدا خط K–F رسم و اندازه‌گیری می‌شود؛ سپس ساق دوم از K، از Q عبور می‌کند و به‌اندازه K–F ادامه می‌یابد تا نقطه R تعیین شود.
۴. نقطه نوک پنس در فاصله ۵/۸ اینچ از نقطه سینه قرار می‌گیرد و ساق‌های نهایی از نوک پنس به F و R بازترسیم می‌شوند.
۵. خط کمر با قوس ملایم از B به F و از R به P اصلاح می‌شود.

**وضعیت پیاده‌سازی فعلی موتور با این دستور یکسان نیست:**

- محل شروع ساق اول از مقدار #20 گرفته می‌شود، اما ساخت F با مربع‌کردن ۳/۱۶ اینچ و نگهداری آن به‌عنوان landmark مستقل در هندسه فعلی وجود ندارد.
- نقاط کمکی شکل ۴ اکنون به‌صورت جداگانه ثبت می‌شوند: F با مربع‌کردن ۳/۱۶ اینچ از محل #20، Q روی مسیر P–F با طول P–Q = قوس کمر جلو + ۱/۴ اینچ − B–F، و R روی امتداد K–Q به‌گونه‌ای که K–R = K–F باشد. این نقاط در هر سه مدل native به‌عنوان خطوط سازنده داخلی ذخیره و با تست هندسی کنترل می‌شوند؛ پنس نهایی هنوز از این نقاط بازترسیم نشده است.
- مقدار بازشدگی پنس جلو هنوز با فرمول تخمینی `min(3.0, max(1.5, (bust - waist) / 20.0))` تعیین می‌شود؛ این فرمول از دستور شکل ۴ یا جدول شخصی‌سازی منبع استخراج نشده است.
- نقطه انتهایی ساق دوم از جمع محل پنس و همین مقدار تخمینی ساخته می‌شود؛ محاسبه P–Q و برابری طول K–F با K–R در موتور اجرا نمی‌شود.
- در بازبینی شکل‌های ۲ و ۴، نقطه H (محل تقاطع عمق سینه با خط شیب) از نقطه K (انتهای خط نیم‌فاصله سینه) تفکیک شد. نوک پنس باید ۵/۸ اینچ از H سنجیده شود؛ K فقط نقطه شروع خط ساق K–F است. موتور پیش‌تر به‌اشتباه x نقطه K را برای نوک پنس استفاده می‌کرد. این خطا اصلاح شد و تست اکنون فاصله ۱٫۵۸۷۵ سانتی‌متری از H را می‌سنجد، نه جهت تأییدنشده را. پیاده‌سازی فعلی هنوز نقطه را به‌صورت موقت در امتداد عمودی زیر H قرار می‌دهد؛ متن منبع فاصله را مشخص می‌کند اما جهت دقیق باید با Figure 4 خوانا تطبیق داده شود و تا آن زمان این مختصات منبع‌وفادار محسوب نمی‌شود. K به‌عنوان انتهای خط #10 باقی می‌ماند.
- خطوط سازنده F، K، Q و R اکنون ثبت می‌شوند، اما ساق‌های نهایی پنس هنوز از رأس فعلی و پایه‌های heuristic ساخته می‌شوند؛ منحنی‌های ملایم B–F و R–P و عملیات بازترسیم پس از تعیین جهت معتبر رأس هنوز پیاده‌سازی نشده‌اند.

بنابراین پنس جلوی فعلی صرفاً یک تقریب مقدماتی است و نباید «پنس آرمسترانگ تکمیل‌شده» یا آماده برش معرفی شود. برای پیاده‌سازی بعدی باید landmarks شکل ۲ تا ۴ (B، F، K، P، Q، R و نقطه سینه) در مختصات واقعی موتور به‌طور صریح تعریف شوند؛ سپس طول ساق‌ها، محل رأس، اتصال به خط کمر و بسته‌شدن پنس با تست هندسی مستقل بررسی شود. تا وقتی نگاشت مختصات با شکل خوانا تأیید نشده، تغییر عددی حدسی در هندسه انجام نمی‌شود.

منبع متنی مورد استفاده، بازنشر متن فصل ۳ است و نه تصویر باکیفیت ناشر؛ فهرست رسمی Pearson فقط عنوان فصل و ساختار کتاب را تأیید می‌کند. این ممیزی ادعای بررسی کامل نسخه چاپی یا تأیید پرو عملی ندارد.
