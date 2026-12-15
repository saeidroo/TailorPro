# Native bodice block method audit

Audit date: 2026-11-23
Scope: existing native women's upper-body drafts only:
`w_blouse`, `w_shirt`, and `w_tunic`.

## Status and evidence limits

**Status: preliminary heuristic block; not source-equivalent and not approved for cutting.**


### وضعیت اجرایی فعلی نقاط ساخت و حلقه‌ها (مرجع معتبر این سند)

- نقاط J/K/L/M جلو و S/T پشت اکنون در `PatternDraftingEngine.kt` محاسبه و به‌صورت خطوط داخلی ذخیره می‌شوند؛ گزارش‌های تاریخی پایین‌تر که می‌گویند این نقاط هنوز ساخته نشده‌اند، مربوط به نسخه‌های پیشین‌اند.
- J–K از #10، L–M از #15، و S–T از #16 ساخته می‌شوند. ورودی‌های #15 و #16 در قرارداد فعلی عرض کامل دوطرفه‌اند و موتور آن‌ها را نصف می‌کند؛ این قرارداد فقط با اندازه‌گیری متقارن و مرکزخط معتبر است.
- نقاط J/K/L/M جلو و S/T پشت علاوه بر خطوط داخلی، اکنون در هندسه مرزی حلقه نیز نقش دارند: `front-armhole` از نوک شانه G شروع و در M پایان می‌یابد؛ `back-armhole` از H شروع می‌شود، در N پایان می‌یابد و از T عبور می‌کند.
- در جلو، کنترل‌پوینت دوم هم‌مختصات افقی با M دارد؛ بنابراین مماس انتهایی منحنی در M عمودی است و حلقه پس از خط راهنمای M ادامه پیدا نمی‌کند. قطعه M تا زیر بغل در لبه بالایی پهلو قرار گرفته، نه در ادامه حلقه.
- در پشت، کنترل‌پوینت‌ها طوری حل شده‌اند که نقطه منحنی در پارامتر t=0.5 دقیقاً T باشد و مؤلفه افقی مشتق در همان نقطه صفر شود؛ بنابراین منحنی در T از راهنمای عمودی عبور نمی‌کند، بلکه با مماس عمودی آن را لمس می‌کند.
- تست‌های `PatternDraftingEngineTest` این قیود را برای هر سه شناسه `w_blouse`، `w_shirt` و `w_tunic` بررسی می‌کنند. تست پشت همچنین تغییر مستقل `BACK_CROSS` را اعمال می‌کند و جابه‌جایی متناظر T و حفظ شرط عبور/مماس را می‌سنجد. این‌ها آزمون‌های هندسی کد هستند؛ صحت برداشت بدنی، تناسب لباس و نتیجه پرو را ثابت نمی‌کنند.
- این پیشرفت به معنی بازسازی کامل روش منبع نیست: خانواده منحنی هنوز یک Cubic Bezier محدودشده است و شکل نهایی، توزیع انحنا و فیت آن باید با نقاط ساخت کامل منبع، اندازه‌گیری واقعی و toile اعتبارسنجی شود.
- شناسه خطوط داخلی برای ردیابی عبارت‌اند از `front-across-chest-15-l-m` و `front-across-chest-square-guide` در جلو، و `back-across-16-s-t` و `back-across-square-guide` در پشت. نام N در جلو و پشت به دو نقطه محلی متفاوت اشاره دارد: N جلو مربوط به بند/سرشانه است؛ N پشت نقطه انتهایی پهلو/زیر بغل است که به انتهای `back-armhole` می‌رسد.
- قرارداد ورود #15/#16 همچنان عرض کامل دوطرفه را می‌گیرد و موتور نصف می‌کند و ۰٫۶۳۵ سانتی‌متر اضافه می‌کند. این قرارداد فقط با خط مرکزی معتبر و فرض تقارن قابل تفسیر است؛ داده مستقل راست/چپ در آن حفظ نمی‌شود.
- کنترل‌پوینت‌های فعلی بر اساس ضریب‌های ابتکاری و `armholeDepth = max(18, bust / 6 + 6)` ساخته می‌شوند؛ این فرمول، روش منبع‌دار Armstrong نیست.
- در کاتالوگ اندازه‌ها، `ARMHOLE` به معنی دور قوس/حلقه و `ARMHOLE_DEPTH` به‌عنوان فیلد عمق حلقه کودک تعریف شده‌اند؛ هیچ‌کدام در ورودی‌های الزامی سه مدل بزرگسال native نیستند. مقدار `armholeDepth` داخل موتور از فرمول ابتکاریِ مبتنی بر دور سینه ساخته می‌شود، نه از فیلد اندازه‌گیری‌شده `ARMHOLE_DEPTH`. بنابراین این سه مفهوم نباید به‌جای یکدیگر استفاده یا در فرم بزرگسال با هم ادغام شوند.
- تطبیق عددی طول تاج آستین با طول فعلی دو حلقه، فقط تطبیق طول با هندسه ابتکاری موجود است؛ اثبات صحت شکل حلقه، روش walking روی الگوی کاغذی یا اعتبار دوخت محسوب نمی‌شود.
- تا زمان بازسازی منحنی‌های منبع‌محور، آزمون عبور/تماس/مماس، بررسی طول قوس و پرو نمونه، هر سه مدل صرفاً نمونه مقدماتی هستند.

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
- one searchable secondary transcription gives a 5/8-inch front dart-point offset; another educational transcription gives 1/2 inch. Because the reproduced Figure 4 is not legible enough to resolve the discrepancy, neither value is treated as a verified universal rule.

These values belong to this particular standard draft and its stated form/cup
assumptions. They must not be blindly applied to all body shapes or fabrics.
The front dart-point offset is additionally disputed between the available
secondary transcriptions; its exact value and direction remain unresolved.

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

- The front Figure 4 transcription is not consistent across the accessible
  secondary copies. The Magdalena Knezevic transcription and the searchable
  fifth-edition PDF text describe M–F and M–Q (through P), with the second
  length equal to M–F, then redraw the legs from a point offset from the bust
  point to F and Q. A separate Dokumen transcription instead labels the
  construction K–F / K–Q / K–R and gives a different apex offset. The small
  reproduced diagram is not sufficiently legible to resolve these differences.
  The previous code treated the bust-span endpoint as K and implemented the
  K–F / P–Q / K–R interpretation. That mapping was not adequately supported.
  Those four provisional construction guides and their tests have now been
  removed; the engine retains only the separately identified bust-depth (H)
  and bust-span (M) measurement guides. The actual front waist dart remains
  heuristic and is not represented as an Armstrong Figure 4 construction.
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

Accordingly, no automatic front-leg equalization, fold transform, or
seam-boundary mutation has been added. Before drafting the front waist dart,
the conflicting Figure 4 point labels and apex offset must be resolved against
a legible copy of the printed figure. The folded waistline must then be traced
with the documented cupping method, not approximated by a straight rotation.
After that, adjoining seam lines must be trued with the dart folded, and the
result checked on paper and in a sewn toile.

These changes improve traceability and make the fold instruction explicit;
they do not complete the bodice block, approve the darts for production, or
make the three native models ready for cutting.

### References

- Helen Joseph-Armstrong, *Patternmaking for Fashion Design*, 5th ed.,
  Chapter 1, "More About Darts", pp. 75–76, Figures 1, 4 and 5; Chapter 3,
  "Drafting the Basic Pattern Set", Figures 4, 7, 8 and 9.
- Pearson publisher listing and table of contents:
  https://www.pearson.com/en-us/pearsonplus/p/9780137549436
- Textual preview of the fifth edition used for the earlier point-label
  interpretation (contains a conflicting transcription):
  https://dokumen.pub/patternmaking-for-fashion-design-with-dvd-5nbsped-0135018765-9780135018767.html
- Secondary educational transcription of the front/back bodice draft and
  reproduced Figure 4:
  https://magdalenaknezevic.wordpress.com/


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

The front waist-dart construction remains incomplete. The earlier F/K/Q/R
guides were removed after a source cross-check found conflicting point labels
and apex offsets in the available secondary transcriptions. The current engine
keeps the bust-depth endpoint H and bust-span endpoint M as distinct
measurement landmarks, but the actual front dart still uses a heuristic
intake and a provisional vertical 5/8-inch offset from H. It is not a
source-faithful Figure 4 construction.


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
1/8 inch beyond its corresponding mark. The front dart remains provisional; its Figure 4 construction has not
been established.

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

متن و شکل‌های قابل‌دسترسی از فصل ۳، درباره نقاط پنس جلوی شکل ۴ یکسان نیستند:

- بازنشر آموزشی Magdalena Knezevic و متن قابل جست‌وجوی فایل PDF نسخه پنجم، مسیرهایی با نقطه M را توصیف می‌کنند: رسم M–F و M–Q از مسیر P، برابر کردن طول آن‌ها، تعیین نوک پنس با فاصله‌ای از نقطه سینه و بازترسیم ساق‌ها به F و Q. در بازنشر آموزشی فاصله نوک پنس ۱/۲ اینچ ذکر شده، درحالی‌که متن PDF قابل جست‌وجو ۵/۸ اینچ را نشان می‌دهد.
- بازنشر Dokumen برای همان Figure 4، حروف K و R و مسیر K–F / K–Q / K–R را ذکر می‌کند. این اختلاف در نام نقاط و مسیر رسم، با تصویر کوچک و کم‌وضوح موجود قابل حل قطعی نیست.
- در تصویر بازنشرشده، نقطه M در ناحیه نیم‌فاصله/سینه دیده می‌شود و K در ناحیه پهلو/زیر بغل قرار دارد؛ بنابراین استفاده قبلی از انتهای نیم‌فاصله به‌عنوان K و ساخت راهنماهای K–F / P–Q / K–R قابل اتکا نبود.

**اصلاح انجام‌شده در موتور:**

- چهار راهنمای موقت F/K/Q/R که بر اساس برداشت ناسازگار قبلی ساخته شده بودند، حذف شدند؛ تست‌های عددی وابسته به همان برداشت نیز حذف شدند.
- راهنمای مستقل عمق سینه با انتهای H و راهنمای نیم‌فاصله سینه با انتهای M حفظ شدند و نام‌گذاری آن‌ها در تست اصلاح شد.
- ساق‌های واقعی پنس جلو هنوز از بازشدگی تخمینی `min(3.0, max(1.5, (bust - waist) / 20.0))` و محل پنس #20 ساخته می‌شوند. رأس فعلی نیز ۵/۸ اینچ در راستای عمودی از H جابه‌جا می‌شود؛ جهت این جابه‌جایی هنوز با شکل خوانا تأیید نشده است.

بنابراین پنس جلوی فعلی صرفاً یک تقریب مقدماتی است و نباید «پنس آرمسترانگ تکمیل‌شده» یا آماده برش معرفی شود. گام بعدی، حل اختلاف نام نقاط و فاصله/جهت رأس با نسخه خوانای شکل چاپی است؛ تا آن زمان هیچ هندسه حدسی جدیدی به ساق‌های نهایی متصل نمی‌شود.

منبع متنی مورد استفاده، بازنشر متن فصل ۳ است و نه تصویر باکیفیت ناشر؛ فهرست رسمی Pearson فقط عنوان فصل و ساختار کتاب را تأیید می‌کند. این ممیزی ادعای بررسی کامل نسخه چاپی یا تأیید پرو عملی ندارد.

## Follow-up audit — bilateral widths versus left/right body asymmetry

This review checked the active measurement instructions, native adapter,
drafting inputs, and customer measurement persistence. The current contract
must be understood as a **single-value prototype contract**, not a
left/right body model.

### Current input semantics

| Inputs | Current entry contract | Consequence |
| --- | --- | --- |
| `FRONT_CROSS` (#15), `BACK_CROSS` (#16) | One full bilateral span for each front/back level | The engine divides each value by two. This assumes the relevant centre line bisects the measured span; it cannot preserve unequal left/right half-widths. |
| `FRONT_BUST_ARC` (#17), `BACK_ARC` (#18) | One centre-to-side arc for each front/back piece | These are already one-sided arcs. They must not be halved again. |
| `FRONT_WAIST_ARC` / `BACK_WAIST_ARC` (#19) | One centre-to-side arc for each front/back piece | Already one-sided; no further division is valid. |
| `FRONT_ACROSS_SHOULDER` / `BACK_ACROSS_SHOULDER` (#14) | One neck-to-shoulder value per front/back definition | Front/back are distinct, but right/left are not separately represented. |
| `BACK_NECK_WIDTH` (#12) | One centre-back-to-one-shoulder value | Explicitly one-sided; it is not a full bilateral neck width. |
| `FRONT_BUST_SPAN` (#10) | Half of the measured distance between bust points | The entry instruction asks the operator to divide the bilateral point-to-point distance by two before saving. It is a centre-to-one-bust-point distance, not a pair of side values. |
| `FRONT_STRAP` (#8), `SIDE_LENGTH` (#11) | One selected side/reference value | The instructions tell the operator to use a consistent reference side and record a visible opposite-side difference in notes. The engine cannot draft each side independently. |
| Shoulder slopes (#7) | Separate front and back values, not separate left/right values | The back instruction mentions recording right/left differences in notes; that note does not feed the geometry. |
| `SHOULDER_LENGTH` (#13) | One value | No left/right distinction is stored or consumed. |

### Data compatibility finding

Customer measurements are persisted in the JSON `measurement_values`
column, keyed by `GarmentMeasurementKey.name`. The legacy scalar columns
remain available as fallback values for the original fields. Consequently,
a future left/right extension can append new enum keys and store new JSON
properties without changing the SQLite table shape. It must **not** reinterpret
an existing `FRONT_CROSS` or `BACK_CROSS` value as a one-sided value:
existing records represent the current full-span contract.

The `GarmentFeature.ASYMMETRIC` flag describes a garment/design feature. It
does not provide left/right body measurements and must not be treated as
evidence that asymmetric body drafting is supported.

### Decision and safe next step

Do not change the current division by two or silently convert existing records.
The selected textbook's exact #15/#16 measuring landmarks and the way its
standard block handles a non-centred body need confirmation from a legitimate,
readable source copy before changing the measurement contract.

Before implementing left/right drafting, prepare a source-backed mapping for
each side-sensitive input: exact start/end landmarks, measuring path,
whether the value is direct or derived, and the geometry point it controls.
Then append distinct right/left keys (rather than changing old key meanings),
update the customer form and adapter, and add migration/round-trip tests proving
old full-span records retain their meaning. Until then, asymmetric body
measurements may be documented in customer notes for fitting review only;
they are not inputs to the current native geometry.

No geometry or measurement formula was changed in this audit. This is a
contract and compatibility finding, not validation of the current prototype.

## تکمیل ممیزی اندازه‌های عرض سینه جلو و عرض پشت (#15 و #16)

در بازبینی متن فصل «Form Measurements and Figure Analysis» از کتاب
*Patternmaking for Fashion Design*، ویرایش پنجم، تعریف نقاط اندازه‌گیری روشن‌تر شد:

- جلو (#15): از خط مرکزی جلو تا نقطه‌ای در یک اینچ (۲٫۵۴ سانتی‌متر) بالاتر از
  وسط حلقه آستین جلو؛ نقطه متناظر با علامت سوزن/پین در شکل اندازه‌گیری است.
- پشت (#16): از خط مرکزی پشت تا نقطه‌ای یک اینچ بالاتر از وسط حلقه آستین پشت،
  روی خط نشانه/برجستگی.
- متن منبع اجازه می‌دهد فاصله بین دو نقطه متناظر در عرض بدن اندازه‌گیری و بر
  دو تقسیم شود. اگر خطوط مرکزی جلو و پشت قطعاً در مرکز قرار گرفته باشند،
  اندازه‌گیری مستقیم از خط مرکزی تا درز پهلو نیز روش جایگزین معرفی شده است.

بنابراین قرارداد فعلی برنامه ــ دریافت عرض کامل دوطرفه و تقسیم بر دو در موتور ــ
با روش اول منبع سازگار است؛ اما تنها زمانی که دو نقطه متناظر واقعاً در دو سوی
خط مرکزی قرار گرفته و خط مرکزی، بدن/لباس اندازه‌گیری را درست نصف کند. راهنمای
ورودی اکنون نقطه مرجع و روش جایگزین منبع را صریح‌تر توضیح می‌دهد. فرم فعلی
هنوز مقدار نیم‌عرض را مستقیماً نمی‌پذیرد؛ پس نباید اندازه یک‌طرفه را در همان
فیلد وارد کرد.

این متن منبع، اندازه‌گیری چپ و راست را به‌عنوان دو ورودی مستقل برای الگوسازی
نامتقارن تعریف نمی‌کند. پس پشتیبانی از عدم تقارن بدن همچنان اثبات نشده است و
یادداشت اختلاف طرفین، جایگزین داده عددی مستقل نیست.

منابع بررسی‌شده:
- فهرست رسمی ویرایش پنجم و اطلاعات کتاب‌شناختی ناشر: Pearson،
  https://www.pearson.com/en-us/subject-catalog/p/patternmaking-for-fashion-design/P200000001316
- متن قابل جست‌وجوی فصل اندازه‌گیری (نسخه بازنشرشده؛ منبع ثانویه، نه نسخه ناشر):
  https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html

به دلیل ثانویه بودن نسخه متنی در دسترس، این نتیجه برای روشن‌کردن تعریف نقاط
اندازه‌گیری استفاده شده است، نه برای ادعای تأیید مستقل پرو یا اعتبارسنجی کامل
روش الگوسازی.

## ممیزی اختصاصی شانه و عدم تقارن راست/چپ

این مرحله با پیش‌نمایش رسمی Pearson از ویرایش پنجم و متن بخش
«Personal Fit: Asymmetric Verification» تطبیق داده شد. پیش‌نمایش ناشر، جدول
اندازه‌گیری شخصی را نشان می‌دهد و تصریح می‌کند که شیب شانه باید در سمت راست و
چپ اندازه‌گیری شود؛ اختلاف بیش از ۱/۸ اینچ (۰٫۳۱۷۵ سانتی‌متر) نشانه عدم تقارن
شانه است. برای مدل نامتقارن، روش کتاب ابتدا رسم روی کاغذ تاخورده با اندازه‌های
سمت بلندتر و سپس بازکردن، برش و اصلاح سمت کوتاه‌تر را شرح می‌دهد.

### آنچه جدول منبع جدا می‌کند

- شیب شانه (#7): مقدارهای راست و چپ؛ در جدول، F/R و F/L و دو خانه پشت درج شده
  است. متن توضیحی نیز مقایسه راست و چپ را صریح می‌کند.
- بند جلو (#8): F/R و F/L.
- طول پهلو (#11): F/R و F/L.
- عرض سرشانه (#14): جلو و پشت جداگانه.
- طول سرشانه (#13): یک مقدار مشترک در جدول.
- پنس کمر (#20) و قوس کمر (#19): جلو و پشت جداگانه.

در پیش‌نمایش قابل‌استخراج، برچسب‌های دو خانه پشت برای شیب شانه هر دو به صورت
B/L خوانده می‌شوند؛ بنابراین از روی OCR به‌تنهایی برچسب دوم را به B/R اصلاح
نمی‌کنیم. اصل اندازه‌گیری دو طرف راست و چپ در متن توضیحی کتاب روشن است.

### شکاف نسخه فعلی TailorPro

| اندازه منبع | داده فعلی برنامه | اثر |
| --- | --- | --- |
| شیب شانه راست/چپ | فقط `FRONT_SHOULDER_SLOPE` و `BACK_SHOULDER_SLOPE` | اختلاف دو سمت در هندسه قابل استفاده نیست. |
| بند جلو راست/چپ | فقط `FRONT_STRAP` | طول نامتقارن دو سمت از دست می‌رود. |
| طول پهلو راست/چپ | فقط `SIDE_LENGTH` | جای کمر پهلو برای دو طرف مستقل نیست. |
| عرض سرشانه جلو/پشت | دو کلید مستقل موجود است | تفکیک راست/چپ هنوز وجود ندارد. |
| طول سرشانه | یک کلید مشترک | مطابق جدول منبع یک مقدار ثبت می‌شود، اما اثر نهایی آن باید در پرو بررسی شود. |

یادداشت متنی اختلاف راست و چپ، داده عددی نیست و موتور نمی‌تواند از آن مختصات
متفاوت بسازد. همچنین روش کتاب برای شانه نامتقارن، صرفاً انتخاب میانگین دو طرف
نیست؛ ابتدا سمت بلندتر مبنای رسم قرار می‌گیرد و سپس سمت کوتاه‌تر اصلاح می‌شود.
این روند دستی/پرو محور را نباید بدون تعریف الگوریتم دقیق به یک فرمول خودکار
تبدیل کرد.

### تصمیم مهندسی

1. دو کلید فعلی شیب جلو/پشت حفظ می‌شوند و معنای آن‌ها تغییر نمی‌کند؛ هر دو
   همچنان نماینده مقدار مرجع تک‌سمتی در قرارداد نسخه فعلی هستند.
2. برای پشتیبانی کامل آینده، باید اندازه‌های شیب شانه، بند جلو و طول پهلو
   به تفکیک راست و چپ به‌صورت کلیدهای جدید افزوده شوند؛ اطلاعات موجود نباید
   به‌عنوان داده راست یا چپ بازتفسیر شود.
3. پیش از اتصال این کلیدها به هندسه، باید روش الگوسازی کاغذ تاخورده و اصلاح
   سمت کوتاه‌تر با مراحل قابل آزمون و نقاط کنترل روشن پیاده‌سازی شود.
4. فعلاً مدل سه‌بعدی/هندسه دوطرفه، فرم ورود و محاسبات تغییر نکرده‌اند. این
   یافته شکاف واقعی پوشش اندازه‌گیری را مشخص می‌کند، نه تأیید آمادگی تولید.

منبع اصلی قابل دسترس:
- پیش‌نمایش رسمی Pearson، *Patternmaking for Fashion Design*, Fifth Edition،
  صفحات نمونه شامل Personal Measurement Chart و توضیح Personal Fit:
  https://www.pearson.de/media/muster/ext/9781292037486.pdf
  (جدول اندازه‌گیری در صفحه چاپی 271 و توضیح عدم تقارن در بخش اندازه‌گیری
  فصل سوم پیش‌نمایش کتاب آمده است.)

## ممیزی اتصال شانه، حلقه آستین و تاج آستین

### زنجیره واقعی داده در موتور فعلی

- FRONT_ACROSS_SHOULDER و FRONT_SHOULDER_SLOPE به ساخت نقطه راهنمای شانه جلو
  وارد می‌شوند؛ SHOULDER_LENGTH نقطه گردن/سرشانه و نوک شانه را کامل می‌کند.
- همین منطق جداگانه برای پشت اجرا می‌شود و BACK_NECK_WIDTH نیز محل داخلی
  خط شانه پشت را کنترل می‌کند.
- نوک شانه (shoulderTip) نقطه شروع منحنی حلقه آستین جلو و پشت است.
- انتهای حلقه (underarm) و دو کنترل منحنی با عمق حلقه محاسبه‌شده و راهنمای
  عرض سینه/پشت ساخته می‌شوند. عمق فعلی max(18, bust / 6 + 6) یک تخمین پروژه‌ای
  است؛ نه اندازه عمق حلقه استخراج‌شده از بدن و نه اجرای نقاط کامل شکل منبع.
- طول همین دو منحنی مکعبی محاسبه می‌شود و حل‌گر تاج آستین برای هر نیمه، طول
  هدف «طول حلقه همان سمت + ۱٫۷۵ سانتی‌متر» را تنظیم می‌کند.
- در نتیجه تغییر نقطه شانه می‌تواند طول حلقه و شکل نهایی منحنی را تغییر دهد؛
  اما تطبیق طول به‌تنهایی صحت محل، انحنا، تعادل یا افت آستین را اثبات نمی‌کند.

### تطبیق با روش انتخابی

در متن فصل سوم آرمسترانگ، اندازه‌گیری حلقه جلو و پشت با خط‌کش پلاستیکی نازک و
انعطاف‌پذیر و به‌صورت جداگانه انجام می‌شود. مقدار آزادی تاج برای سایزهای ۱۰ به
بالا حدود ۱٫۲۵ تا ۱٫۵ اینچ و برای سایزهای پایین‌تر حدود ۱٫۱۲۵ تا ۱٫۲۵ اینچ
گزارش شده است؛ خود کتاب تأکید می‌کند جدول به‌تنهایی مقدار صحیح آزادی را برای
همه فرم‌ها تضمین نمی‌کند. روش کنترل، حرکت دادن تاج آستین روی منحنی حلقه و
بررسی محل علامت‌ها و توزیع آزادی است.

در کد فعلی آزادی کل ۳٫۵ سانتی‌متر (حدود ۱٫۳۸ اینچ) انتخاب شده که در بازه
تقریبی بالا قرار می‌گیرد؛ اما تقسیم ثابت آن به دو مقدار برابر ۱٫۷۵ سانتی‌متر،
قانون اثبات‌شده منبع نیست. توزیع آزادی جلو و پشت باید با اندازه‌گیری واقعی،
شکل حلقه و پرو تعیین شود؛ نباید آن را صرفاً نصف مساوی فرض کرد.

### محدودیت‌های مهمی که نباید با تست طول اشتباه شوند

1. حلقه جلو و پشت فعلی منحنی‌های مکعبی با کنترل‌پوینت‌های ابتکاری‌اند؛ مسیر
   کامل نقاط ساخت و خط‌کش‌گذاری منبع هنوز پیاده نشده است.
2. حل‌گر طول قوس را در خانواده محدودی از منحنی‌ها هدف می‌گیرد؛ «راه رفتن»
   واقعی الگوی آستین روی حلقه و کنترل فیزیکی علامت‌ها انجام نمی‌شود.
3. جای علامت جلو در ۵۰٪ طول منحنی و دو علامت پشت در یک‌سوم و دوسوم طول منحنی
   قرار می‌گیرد. این نسبت‌ها با دستور منبع برای علامت‌گذاری و بالانس تاج
   تطبیق مستند نشده‌اند؛ پس فقط نشانگرهای آزمایشی‌اند.
4. تست نرم‌افزاری فقط برابری طول‌های هدف و نسبت موقعیت نشانگرها را بررسی
   می‌کند؛ نه درستی هندسه حلقه، نه توزیع واقعی آزادی، نه راحتی حرکت و نه
   کیفیت دوخت را.
5. تستی که قبلاً نام «Armstrong sleeve walking» داشت به
   heuristicSleeveCapLengthTargetsAndProportionalNotchesRemainConsistent
   تغییر نام داده شد تا ادعای اجرای روش کتاب از نام تست برداشت نشود.

### تصمیم

فعلاً فرمول منحنی حلقه، مقدار آزادی و محل نشانگرها تغییر داده نشد؛ زیرا
تغییر بدون بازسازی کامل نقاط منبع، اصلاحی حدسی خواهد بود. گام فنی لازم پیش از
تأیید آستین: پیاده‌سازی منحنی‌های حلقه از نقاط ساخت قابل ردیابی، سپس اندازه‌گیری
قوس با خط‌کش/روش متناظر، تعیین آزادی متناسب با سایز و پرو، و در نهایت حرکت
واقعی الگوی تاج روی حلقه با ثبت محل علامت‌ها. تا آن زمان، آزمون فعلی فقط
آزمون سازگاری عددی نمونه اولیه است.

منبع روش: Helen Joseph-Armstrong, Patternmaking for Fashion Design,
5th ed., Chapter 3, “Sleeve Cap Ease”, “Armhole Measurement”, “Adjusting
Sleeve to Armhole of Bodice” (متن در دسترس برای تطبیق؛ شکل‌ها و پرو نهایی
همچنان باید با نسخه کامل و خوانا کنترل شوند).

## ممیزی عمق حلقه، زیر بغل و عرض کارور

این بررسی زنجیره واقعی ورودی تا نقطه‌های هندسی را در نسخه فعلی موتور دنبال می‌کند؛
صرف وجود کلید اندازه در کاتالوگ به معنی مصرف آن در رسم نیست.

### ۱) عمق حلقه

- موتور مقدار armholeDepth را از اندازه مشتری نمی‌خواند؛ آن را با فرمول
  max(18, bust / 6 + 6) محاسبه می‌کند.
- کلید ARMHOLE_DEPTH در GarmentCatalog وجود دارد، اما در مجموعه ورودی‌های
  الزامی سه مدل native قرار ندارد و در PatternDraftingEngine مصرف نمی‌شود.
- عمق تخمینی فقط ارتفاع کنترل‌پوینت دوم منحنی حلقه را تعیین می‌کند
  (armholeDepth - 2) و ارتفاع آستین را نیز از آن مشتق می‌کند.
- بنابراین این مقدار نه عمق واقعی حلقه بدن است و نه مستقیماً محل زیر بغل را
  تعیین می‌کند. جایگزین کردن آن با ورودی ARMHOLE_DEPTH بدون تعریف نقاط ابتدا،
  انتها و روش اندازه‌گیری منبع، اصلاح قابل دفاعی نیست.

### ۲) نقطه زیر بغل و خط پهلو

- در قطعه جلو، نقطه زیر بغل از نقطه N ساخته‌شده با بند جلو (#8) و طول پهلو
  (#11) به دست می‌آید؛ نقطه O با پایین‌آمدن عمودی به اندازه طول پهلو تعیین
  می‌شود. مختصات پهلوی کمر P نیز از ساخت کمکی فعلی به دست می‌آید.
- در قطعه پشت، نقطه M از قوس کمر پشت ساخته می‌شود و نقطه N روی خط عرض پشت
  قرار می‌گیرد؛ فاصله M تا N با طول پهلو (#11) حل می‌شود.
- پس نقطه زیر بغل جلو و پشت از یک فرمول مشترک یا یک عمق ثابت استخراج نمی‌شود.
  این تفاوت در کد قابل مشاهده است، اما صحت آن به معنی تکمیل شکل‌های منبع نیست.
- در هر دو نیم‌الگو، خط پهلو از زیر بغل تا پهلوی کمر امتداد دارد؛ نقطه زیر بغل
  انتهای منحنی حلقه و ابتدای خط پهلو است.

### ۳) عرض کارور جلو و پشت (#15/#16)

- موتور مقدار کامل دوطرفه FRONT_CROSS و BACK_CROSS را بر ۲ تقسیم و ۰٫۶۳۵
  سانتی‌متر آزادی ساخت اضافه می‌کند.
- این عرض فقط مختصات افقی دو کنترل‌پوینت حلقه را جابه‌جا می‌کند؛ نقطه زیر بغل
  یا عمق عمودی حلقه را مستقیماً تعیین نمی‌کند.
- چون دو کنترل‌پوینت با ضرایب ثابت ۰٫۶۵ ساخته شده‌اند، منحنی فعلی از توالی
  نقاط G–M-square / H–T-square منبع عبور نمی‌کند. «اثر داشتن اندازه در منحنی»
  را نباید با «اجرای روش ساخت کتاب» یکسان گرفت.
- تقسیم بر ۲ فقط در قرارداد اندازه‌گیری کامل و متقارن با خط مرکزی واقعاً
  مرکزی معتبر است؛ برای بدن نامتقارن داده راست و چپ مستقل موجود نیست.

### ۴) نتیجه ردیابی

| ورودی/پارامتر | اثر فعلی در هندسه |
| --- | --- |
| FRONT_ACROSS_SHOULDER / BACK_ACROSS_SHOULDER | تعیین نقطه نوک شانه از طریق سازنده نقاط شانه |
| FRONT_SHOULDER_SLOPE / BACK_SHOULDER_SLOPE | تعیین نقطه شیب شانه در سازنده نقاط شانه؛ در ساخت جلو، مرجع عمق سینه نیز از آن استفاده می‌کند |
| SHOULDER_LENGTH | فاصله نقطه گردن تا نوک شانه در سازنده نقاط شانه |
| FRONT_CROSS / BACK_CROSS | فقط مختصات افقی کنترل‌پوینت‌های حلقه |
| SIDE_LENGTH و FRONT_STRAP | تعیین نقطه زیر بغل و ساخت پهلوی جلو |
| SIDE_LENGTH و BACK_ARC | تعیین نقطه زیر بغل و پهلوی پشت |
| ARMHOLE_DEPTH | فعلاً در موتور native مصرف نمی‌شود |
| فرمول armholeDepth | ارتفاع کنترل‌پوینت منحنی و بخشی از ارتفاع تاج آستین؛ تخمین پروژه‌ای |

### تصمیم اجرایی

هیچ فرمول هندسی در این مرحله عوض نشد. ابتدا باید نسخه کامل و خوانای شکل‌های
Chapter 3 برای ساخت حلقه جلو و پشت، نقاط مربع‌کردن کارور، و محل دقیق خط زیر بغل
بررسی شود. سپس باید قرارداد اندازه‌گیری عمق حلقه و تفاوت آن با عمق ساخت الگو
مشخص شود. فقط پس از آن می‌توان تصمیم گرفت آیا ARMHOLE_DEPTH ورودی لازم است،
اندازه‌ای مشتق‌شده است، یا باید از مسیر اندازه‌گیری دیگری جایگزین شود.

تا آن زمان، منحنی حلقه فعلی یک تقریب هندسی بسته و قابل اندازه‌گیری است، نه
پیاده‌سازی تأییدشده روش رسم آرمسترانگ و نه الگوی آماده برش.

## تکمیل ردیابی منبع: عمق حلقه و نقاط واقعی منحنی جلو/پشت

بررسی متن قابل جست‌وجوی فصل دوم و سوم، چند ابهام قبلی را دقیق‌تر می‌کند.
این جزئیات از متن نسخه پنجم به دست آمده‌اند؛ چون نسخه در دسترس، بازنشر
ثالث است، برای تصمیم نهایی هندسی باید با نسخه مجاز و شکل‌های چاپی تطبیق شوند.

### تفکیک سه مفهوم مستقل در فصل دوم

1. **وسط حلقه (mid-armhole):** در آماده‌سازی فرم، نقطه‌ای روی خط چین/تاخوردگی
   زیر بغل و هم‌تراز پیچ صفحه حلقه علامت‌گذاری می‌شود.
2. **عمق حلقه (armhole depth):** نقطه جداگانه‌ای در پهلو، زیر بغل و محل اتصال
   عضله پشت بازو و بازو علامت می‌خورد. متن برای فرم، مقدار جدول متناسب با سایز
   را از صفحه حلقه به سمت پایین پیاده می‌کند و تأکید دارد که نتیجه با آستین
   پرو شود.
3. **طول قوس حلقه:** طول مسیر منحنی درز حلقه است؛ نه فاصله عمودی عمق حلقه و نه
   فاصله افقی وسط حلقه.

همچنین عرض سینه جلو (#15) از خط مرکزی جلو تا نقطه‌ای یک اینچ بالاتر از
mid-armhole تعریف شده و عرض پشت (#16) از خط مرکزی پشت تا یک اینچ بالاتر از
mid-armhole در برجستگی پشت است. بنابراین #15/#16 نه عمق حلقه‌اند و نه طول
قوس حلقه.

### اصلاح قرارداد راهنمای اندازه‌گیری

تعریف قدیمی ARMHOLE_DEPTH که آن را از کنار گردن تا خط زیر بغل معرفی می‌کرد،
با مرجع فصل دوم سازگار نبود. راهنمای این فیلد در کاتالوگ اصلاح شد:
- برای فرم کودک، مرجع عمودی از صفحه حلقه و جدول متناسب با سایز است؛
- روی بدن، محل زیر بغل در پهلو و محل اتصال عضله پشت بازو و بازو علامت می‌خورد؛
- مقدار جدول فقط پیشنهاد اولیه است و باید همراه آستین پرو شود؛
- این فیلد همچنان مخصوص گروه کودک در کاتالوگ است و به ورودی الزامی سه مدل
  native زنانه اضافه نشده است.

### نقاطی که متن فصل سوم برای ترسیم حلقه مشخص می‌کند

- **جلو، شکل ۳ تا ۵ (صفحات چاپی 46–47):** نقطه N از نقطه I با بند جدید (#8)
  به‌اضافه ۱/۸ اینچ تا خط E ساخته می‌شود؛ N–O برابر طول پهلو (#11) است؛
  N–P برابر ۱ و ۱/۴ اینچ به بیرون علامت می‌خورد؛ خط O–P با طول پهلو تا P
  تکمیل و از P به F وصل می‌شود. سپس متن دستور رسم حلقه را جداگانه می‌دهد:
  خط‌کش منحنی باید از G و M عبور کند و به خط کوتاه عمودشده از J مماس شود؛
  منحنی نباید پس از رسیدن به آن خط ادامه یابد.
- **پشت، شکل ۹ و ۱۰ (صفحات چاپی 48–49):** S–T با عرض پشت (#16) به‌اضافه
  ۱/۴ اینچ تعیین و از T خط عمودی بالا/پایین ساخته می‌شود. حلقه باید از H،
  T و N عبور کند و به خط مربع‌شده مماس باشد.

### تطبیق با موتور فعلی؛ تفاوت‌های مشخص

- نقطه شروع حلقه جلو در موتور همان نقطه شیب شانه G است؛ این بخش با مرجع جلو
  هم‌راستاست. اما منحنی Bezier فعلی از نقطه M عبور تضمین‌شده ندارد و به‌جای
  مماس‌شدن مستند با خط کوتاه J، در نقطه O پایان می‌یابد.
- موتور نقطه‌های N/O/P ساخت پهلوی جلو را تا حدی بازسازی می‌کند؛ این موضوع
  به‌تنهایی جایگزین ساخت مستقل انتهای حلقه از خط J نیست.
- نقطه شروع حلقه پشت H و نقطه انتهایی زیر بغل N در مدل فعلی وجود دارند؛ اما
  T به‌عنوان نقطه عبور صریح منحنی و خط عمودی مربع‌شده از T در هندسه حلقه
  ساخته نشده‌اند. کنترل‌پوینت‌های فعلی فقط از عرض پشت اثر می‌گیرند و تضمین
  نمی‌کنند که منحنی از T عبور کند.
- در نتیجه، یادداشت قبلی درباره G–M و H–T به‌عنوان نقاط عبور مرجع درست است،
  اما هندسه فعلی هنوز این شروط عبور و مماس را پیاده‌سازی نمی‌کند.

### تصمیم

در این نوبت فقط قرارداد اندازه‌گیری عمق حلقه و مستند ردیابی منبع اصلاح شد.
هیچ نقطه یا منحنی در موتور جابه‌جا نشد؛ زیرا محل دقیق خط کوتاه J در جلو و
مختصات/طول خط مربع‌شده پشت باید از شکل واضح و کامل بازسازی شود. تغییر حدسی
در این مرحله می‌تواند اتصال درز پهلو، توازن حلقه و تطبیق آستین را خراب کند.

منبع متنی قابل جست‌وجو:
- فصل دوم، صفحات چاپی 34–37: آماده‌سازی فرم، علامت mid-armhole و عمق حلقه،
  و تعریف عرض سینه/پشت: https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--
- فصل سوم، صفحات چاپی 46–49: مراحل رسم جلو و پشت و نقاط عبور منحنی:
  https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--
- فهرست رسمی ناشر برای عنوان و فصل‌ها:
  https://www.pearson.com/en-us/pearsonplus/p/9780137549436

## ردیابی به‌روز نقاط M جلو و T پشت؛ اصلاح وضعیت نسخه فعلی

این بخش جایگزین گزارش‌های قدیمی همین عنوان است. در نسخه فعلی، برخلاف ممیزی‌های اولیه، نقاط و خطوط ساخت هر دو سمت در موتور محاسبه می‌شوند؛ اما منحنی‌های حلقه هنوز از این نقاط عبور نمی‌کنند.

### جلو
- H روی خط G–B با عمق سینه (#9) تعیین می‌شود.
- J روی مرکز جلو و هم‌تراز H است؛ K از J در راستای J→H و به طول #10 + ۱/۴ اینچ ساخته می‌شود.
- L وسط D–J است؛ M از L در راستای مثبت X و به طول نصف ورودی کامل دوطرفه #15 + ۱/۴ اینچ ساخته می‌شود.
- راهنمای عمودی M بین ترازهای A و B ذخیره می‌شود.
- منحنی فعلی `front-armhole` هنوز یک Cubic Bezier مستقل از shoulderTip تا underarm است؛ نه از M عبور می‌کند و نه به راهنمای M ختم/مماس می‌شود. صرف ذخیره نقاط ساخت، اجرای شکل ۵ نیست.

### پشت
- S روی پاره‌خط D–B و در یک‌چهارم فاصله از D ساخته می‌شود.
- T از S در راستای مثبت X و به طول نصف ورودی کامل دوطرفه #16 + ۱/۴ اینچ ساخته می‌شود.
- راهنمای عمودی T بین ترازهای A و B ذخیره می‌شود.
- منحنی فعلی `back-armhole` هنوز یک Cubic Bezier از shoulderTip تا underarm است؛ از T عبور نمی‌کند و شرط تماس/مماس با راهنمای T ندارد.

### معنای تست‌های فعلی
تست‌های J/K/L/M و S/T طول و هم‌ترازی خطوط ساخت را بررسی می‌کنند. تست‌های seam join نیز طول منحنی‌های موجود را با تاج آستین عددی تطبیق می‌دهند و ease تعریف‌شده را کنترل می‌کنند. این تست‌ها عبور منحنی از M/T، تماس با خطوط مربع‌شده، یا صحت روش رسم منبع را اثبات نمی‌کنند.

### گام بعدی معتبر
پیش از تغییر منحنی، باید شکل کامل و مسیر دقیق منحنی در شکل‌های منبع از روی نسخه خوانا تأیید شود. سپس منحنی قیددار/چندبخشی باید از نقاط مرجع عبور کند، شرط تماس و جهت مماس با خطوط مربع‌شده را برآورده سازد و در جلو از خط مربع‌شده عبور نکند. پس از آن طول قوس‌ها، تاج آستین و تطبیق درزها باید دوباره ارزیابی شوند. از انتخاب مختصات یا کنترل‌پوینت صرفاً حدسی خودداری شود.

## رفع ارجاع باقی‌مانده پس از تفکیک K و M

> یادداشت تاریخی: این بخش مستند وضعیت یک نسخه پیشین است. در نسخه فعلی، J/K/L/M و S/T ساخته شده‌اند؛ برای وضعیت معتبر به بخش «وضعیت اجرایی فعلی» ابتدای سند و بخش «ردیابی به‌روز» مراجعه کنید.

بازبینی کامل فایل موتور پس از اصلاح قبلی نشان داد یک ارجاع باقی‌مانده به
frontBustSpanPoint در خطوط داخلی قطعه جلو وجود داشت. تعریف این متغیر حذف شده
بود، اما استفاده‌اش در خط ساختگی front-bust-span-10 باقی مانده بود؛ این
ارجاع می‌توانست باعث خطای کامپایل شود.

این خط داخلی از نظر روش رسم نیز نادرست بود: از مرکز جلو در تراز H به نقطه‌ای
با مختصات #10 می‌رفت و آن را به‌اشتباه خط L–M می‌نامید. طبق منبع، #10 برای
ساخت K از J استفاده می‌شود؛ M از L و عرض سینه (#15) ساخته می‌شود.

اقدام انجام‌شده:
- ارجاع بلااستفاده و تعریف‌نشده frontBustSpanPoint حذف شد.
- خط ساختگی front-bust-span-10 حذف شد؛ خط عمق سینه #9 باقی است.
- کامنت موتور توضیح می‌دهد تا وقتی J بازسازی نشده، خطی برای #10 جعل نمی‌شود.
- تست جدید حضور خط عمق #9 و نبود خط ساختگی #10/M را بررسی می‌کند.

این اصلاح عمداً هندسه حلقه را دست‌کاری نمی‌کند و ادعای تکمیل K، L یا M
نیست. تست اضافه شده ولی هنوز اجرای موفق Gradle در دسترس نیست.
- در بازبینی نهایی تست، import مربوط به assertFalse نیز اضافه شد تا تست
  نبودن خط ساختگی بدون وابستگی به wildcard یا import ضمنی کامپایل شود.

## بازسازی هندسی نقاط J، K، L و M در جلو

در بازبینی مجدد دستور چاپی شکل ۲، متن کامل ساخت نقاط جلو به‌صورت روشن در دسترس
قرار گرفت: J–K برابر #10 به‌اضافه ۱/۴ اینچ و روی امتداد J از مسیر H؛
D–L نصف D–J و L–M برابر #15 به‌اضافه ۱/۴ اینچ است. از M نیز راهنمای عمودی
به بالا و پایین مربع می‌شود. این ترتیب، مبنای پیاده‌سازی محدود این مرحله است.

پیاده‌سازی در موتور:
- J روی خط مرکزی جلو و هم‌تراز H قرار می‌گیرد.
- K از J در راستای J→H و به طول #10 + ۰٫۶۳۵ سانتی‌متر ساخته می‌شود.
- L نقطه میانی D و J است.
- M از L در راستای مثبت X و به طول نصف عرض کامل #15 ثبت‌شده + ۰٫۶۳۵ سانتی‌متر ساخته می‌شود.
- راهنمای عمودی M بین ترازهای A و B نگه داشته می‌شود تا به‌اندازه یک خط بی‌نهایت و نامحدود در فایل الگو گسترش پیدا نکند.

چهار خط ساخت داخلی اکنون به‌صورت مستقل ذخیره می‌شوند:
- `front-bust-span-10-j-k`
- `front-center-half-d-j`
- `front-across-chest-15-l-m`
- `front-across-chest-square-guide`

تست‌ها فاصله J–K، نیمه‌بودن D–L، طول L–M، عمودی بودن راهنمای M و استقلال
اثر #10 از #15 را بررسی می‌کنند. چون ورودی #15 در قرارداد فعلی به‌صورت عرض
کامل دوطرفه ثبت می‌شود، موتور آن را نصف کرده و سپس ۱/۴ اینچ اضافه می‌کند؛
این تبدیل فقط با فرض خط مرکزی و تقارن معتبر است.

محدودیت باقی‌مانده: این گام نقاط و خطوط ساخت را بازسازی می‌کند، اما هنوز
منحنی حلقه جلو را از G و M عبور نمی‌دهد و شرط تماس/پایان روی خط مربع‌شده
را اعمال نمی‌کند. همچنین نباید با این تغییر، الگوی جلو آماده تولید یا
اعتبارسنجی‌شده تلقی شود.

## بازسازی هندسی نقاط S و T در پشت

طبق دستور شکل ۹، D–S برابر یک‌چهارم D–B است و S–T برابر عرض پشت (#16)
به‌اضافه ۱/۴ اینچ. از T نیز راهنمای عمودی بالا و پایین مربع می‌شود. این
ترتیب اکنون در موتور ثبت شده است:
- S روی پاره‌خط D تا B و در فاصله یک‌چهارم آن از D قرار می‌گیرد.
- T از S در راستای مثبت X و به طول نصف عرض کامل #16 ثبت‌شده + ۰٫۶۳۵ سانتی‌متر ساخته می‌شود.
- راهنمای عمودی T بین ترازهای A و B نگه داشته می‌شود.

سه خط ساخت داخلی پشت:
- `back-center-quarter-d-b`
- `back-across-16-s-t`
- `back-across-square-guide`

تست‌ها فاصله یک‌چهارم D–B، طول S–T، هم‌ترازی S/T و عمودی بودن راهنمای T
را بررسی می‌کنند. همانند جلو، نصف‌کردن #16 بر اساس قرارداد فعلی ورودی
عرض کامل دوطرفه و فرض تقارن است.

محدودیت باقی‌مانده: منحنی حلقه پشت هنوز از H، T و N عبور داده نشده و
تماس آن با راهنمای عمودی T پیاده‌سازی نشده است. این مرحله فقط نقاط و
خطوط سازنده را ثبت می‌کند؛ الگو هنوز برای تولید یا دوخت تأیید نشده است.

## ممیزی تکمیلی حلقه آستین و پوشش تست‌ها — ۲۴ نوامبر ۲۰۲۶

بازبینی مجدد موتور و تست‌های الگوسازی در شاخه `setup/android-foundation`
نشان می‌دهد تست‌های فعلی، اثر عرض‌های #15 و #16 بر نقاط کنترل منحنی Bezier
را بررسی می‌کنند؛ اما این تست‌ها اثبات نمی‌کنند که خود منحنی مرزی از نقاط
مرجع M و T عبور می‌کند یا در محل راهنمای مربع‌شده به آن مماس می‌شود.

شواهد در کد فعلی:
- `frontAcrossChestPointM` و `backPointT` و راهنماهای عمودی آن‌ها ساخته و
  به‌صورت خطوط داخلی ذخیره می‌شوند.
- تابع `bodyPiece` فقط مقدار عددی `acrossBodyGuide` و عمق heuristic حلقه را
  برای ساخت دو کنترل‌پوینت دریافت می‌کند؛ مختصات M/T یا راهنمای عمودی به آن
  داده نمی‌شود.
- مرز `front-armhole` و `back-armhole` هرکدام هنوز یک منحنی Cubic Bezier
  از نوک شانه تا زیر بغل هستند.
- تست‌های `frontAndBackArmholesUseTheirOwnMeasuredCrossWidths` و
  `acrossChestAndBackGuidesIncludeTheSourceQuarterInchAllowance` تغییر کنترل‌پوینت‌ها
  را می‌سنجند؛ تست‌های ساخت خطوط M/T نیز نقاط و خطوط کمکی را می‌سنجند، نه
  عبور منحنی مرزی از این نقاط یا شرط تماس با راهنما.

نتیجه و تصمیم مهندسی:
- تأثیر یک عرض اندازه‌گیری بر کنترل‌پوینت، معادل قید هندسی عبور منحنی از نقطه
  مرجع نیست؛ بنابراین وضعیت حلقه جلو و پشت همچنان ناقص است.
- فعلاً هیچ مختصات یا کنترل‌پوینتی به‌صورت حدسی تغییر داده نشد. پیش از اصلاح،
  باید تبدیل دستگاه مختصات شکل‌های منبع به نیم‌الگوی محلی، جهت واقعی خط مربع‌شده،
  و جایگاه نقاط G/M و H/T/N با هندسه قطعات تطبیق داده شود.
- گام کدنویسی بعدی باید تست هندسی مستقل برای عبور منحنی از نقاط مرجع و
  شرط تماس/مماس با خط راهنما داشته باشد؛ صرف assert روی کنترل‌پوینت‌ها کافی نیست.
- تا آن زمان، طول‌سنجی قوس و تطبیق طول تاج آستین فقط سازگاری عددی بین دو
  هندسه مقدماتی را نشان می‌دهد و تأیید روش رسم یا قابلیت دوخت محسوب نمی‌شود.

اجرای Gradle در این نوبت انجام نشد. آخرین اجرای ثبت‌شده GitHub Actions برای
HEAD قبلی نیز job را با وضعیت failure و بدون فهرست step برگردانده است؛
دریافت لاگ با خطای `BlobNotFound` مواجه شد، پس علت شکست قابل انتساب به کد نیست.

## تطبیق قرارداد اندازه‌گیری #15/#16 با مختصات نقطه راهنما — ۲۴ نوامبر ۲۰۲۶

در بازبینی هم‌زمان کاتالوگ اندازه‌ها و موتور، یک نکته نیازمند تطبیق منبع و مختصات باقی ماند:
- راهنمای ورودی #15 و #16 در `MeasurementCatalog.kt` محل نقطه اندازه‌گیری را ۲٫۵۴ سانتی‌متر بالاتر از وسط حلقه آستین جلو/پشت توصیف می‌کند.
- در موتور، نقاط ساخت `frontAcrossChestPointM` و `backPointT` از مختصات خطوط مرکزی و عرض‌های #15/#16 ساخته می‌شوند؛ مختصات عمودی آن‌ها به‌ترتیب از میانگین D–J و نقطه S گرفته می‌شود و جابه‌جایی مستقل ۲٫۵۴ سانتی‌متری در این محاسبه دیده نمی‌شود.
- این دو گزاره لزوماً متناقض نیستند: یکی می‌تواند محل برداشت اندازه روی بدن و دیگری محل نقطه ساخت روی کاغذ باشد. اما نگاشت هندسی بین این دو در مستندات و مدل داده فعلی به‌صراحت اثبات نشده است.

تصمیم: فعلاً هیچ آفست ۲٫۵۴ سانتی‌متری به مختصات M یا T اضافه نمی‌شود. پیش از هر اصلاح باید شکل و دستور دقیق برداشت اندازه #15/#16، خط مبنای «وسط حلقه»، جهت محور عمودی در الگوی جلو و پشت، و تبدیل بدن به نیم‌الگو با یکدیگر تطبیق داده شوند. تا آن زمان، راهنمای اندازه‌گیری و نقاط ساخت باید به‌عنوان دو مفهوم جداگانه تلقی شوند و صحت نگاشت آن‌ها باز است.

## تصحیح ممیزی محل برداشت #15 و #16 — ۲۴ نوامبر ۲۰۲۶

بررسی دوباره متن فصل اندازه‌گیری منبع، ابهام قبلی را دقیق‌تر می‌کند و مانع نتیجه‌گیری نادرست می‌شود:
- تعریف #15 در شکل اندازه‌گیری جلو: از خط مرکزی جلو تا نقطه‌ای یک اینچ بالاتر از وسط حلقه آستین (علامت سوزن).
- تعریف #16 در شکل اندازه‌گیری پشت: از خط مرکزی پشت تا نقطه‌ای یک اینچ بالاتر از وسط حلقه آستین، روی برجستگی/خط نشانه.
- متن منبع همچنین اجازه می‌دهد اندازه از یک سوی بدن تا سوی دیگر گرفته و بر دو تقسیم شود؛ مشروط بر آنکه خطوط مرکزی جلو و پشت واقعاً در مرکز قرار گرفته باشند. این با قرارداد فعلی ورود عرض کامل دوطرفه و نصف‌کردن آن در موتور سازگار است.
- در دستور رسم الگوی جلو، نقطه M با امتداد L–M به اندازه عرض سینه (#15) به‌علاوه یک‌چهارم اینچ ساخته می‌شود. بنابراین نقطه برداشت #15 روی بدن و نقطه M روی کاغذ دو مرحله متفاوت‌اند؛ نباید انتظار داشت مختصات عمودی نقطه بدن عیناً به مختصات M منتقل شود.

در نتیجه، صرف تفاوت مختصات عمودی راهنمای اندازه‌گیری بدن با خط ساخت M/T، خطای اثبات‌شده موتور نیست. ابهام باقی‌مانده محدودتر است: باید مشخص شود تعریف و ساخت نقطه متناظر T در دستور پشت و تبدیل اندازه تمام‌عرض به نیم‌الگو، دقیقاً با نسخه و شکل مورد استفاده پروژه یکسان است. هیچ آفست عمودی جدیدی نباید بدون تطبیق مستقیم شکل‌های رسم جلو و پشت اعمال شود.

منابع بررسی‌شده برای این تصحیح:
- متن اندازه‌گیری و دستور رسم فصل سوم، نسخه پنجم Armstrong: https://dokumen.pub/patternmaking-for-fashion-design-with-dvd-5nbsped-0135018765-9780135018767.html
- اطلاعات رسمی کتاب و ویرایش پنجم، Pearson: https://www.pearson.com/en-us/subject-catalog/p/patternmaking-for-fashion-design/P200000001316/9780135018767

توجه: متن کامل دستورهای شکل‌ها در این بررسی از نسخه متنی عمومی استخراج شد؛ صفحه رسمی Pearson مشخصات و ویرایش کتاب را تأیید می‌کند، نه تمام جزئیات شکل‌ها.

## تثبیت مرجع شکل‌های حلقه آستین در ویرایش پنجم — ۲۴ نوامبر ۲۰۲۶

این بازبینی بر متن قابل جست‌وجوی ویرایش پنجم آمریکایی کتاب *Patternmaking for Fashion Design*، هلن جوزف آرمسترانگ (Pearson/Prentice Hall، ۲۰۱۰)، فصل ۳، صفحات چاپی ۴۱ تا ۴۴ استوار است. برای جلوگیری از مخلوط شدن دستورهای ویرایش‌ها، مرجع این بخش به‌صورت مشخص ثبت می‌شود:

- جلو، شکل ۲: `D–L = نصف D–J` و `L–M = #15 + 1/4 inch`؛ از M خط راهنمای عمودی بالا و پایین رسم می‌شود.
- جلو، شکل ۵: ابزار منحنی باید G، M و خط مربع‌شده را لمس کند؛ منحنی نباید از آن خط مربع‌شده عبور کند/پس از آن ادامه داده شود.
- پشت، شکل ۹: `D–S = 1/4 D–B` و `S–T = #16 + 1/4 inch`؛ از T خط مربع‌شده عمودی رسم می‌شود.
- پشت، شکل ۱۰: منحنی حلقه باید از H، T و N عبور کند و خط مربع‌شده را لمس کند.

پس برای این مرجع مشخص، افزوده اندازه #16 نیز یک‌چهارم اینچ (۰٫۶۳۵ سانتی‌متر) است؛ نباید عدد ۳/۸ اینچ را از رونویسی یا ویرایش دیگری وارد این پیاده‌سازی کرد. مقدار فعلی `0.635` برای افزوده یک‌چهارم اینچ #15/#16 با همین متن سازگار است.

**نتیجه ممیزی کد:** موتور فعلی نقاط ساخت M و T و خطوط مربع‌شده را ذخیره می‌کند، اما لبه‌های `front-armhole` و `back-armhole` هنوز یک Bezier مستقل از نوک شانه تا زیر بغل‌اند. تست‌های موجود کنترل‌های عددی/ابعاد قوس را بررسی می‌کنند؛ هیچ تستی ثابت نمی‌کند منحنی جلو از M عبور کند و به خط مربع‌شده نرسد/از آن نگذرد، یا منحنی پشت از H/T/N عبور کند و خط مربع‌شده را لمس کند. بنابراین این بخش همچنان نقص پیاده‌سازی نسبت به دستور رسم منبع است، نه یک خطای آفست اندازه‌گیری.

منبع متنی شکل‌ها: https://dokumen.pub/patternmaking-for-fashion-design-with-dvd-5nbsped-0135018765-9780135018767.html (فصل ۳، خطوط متناظر شکل‌های ۲، ۵، ۹ و ۱۰). مشخصات و ویرایش پنجم کتاب در صفحه رسمی ناشر: https://www.pearson.com/en-us/subject-catalog/p/patternmaking-for-fashion-design/P200000001316/9780135018767 . متن کامل شکل‌ها در این بررسی از نسخه متنی عمومی خوانده شده؛ صفحه Pearson برای تأیید مشخصات کتاب استفاده شده است.

## تفکیک دستور حلقه جلو و پشت و اتصال به پهلو — ۲۴ نوامبر ۲۰۲۶

بازخوانی دقیق صفحات ۴۶ تا ۴۹ ویرایش پنجم، یک تفاوت مهم را روشن می‌کند که نباید در پیاده‌سازی به یک قاعده مشترک تبدیل شود:

### جلو — صفحه ۴۷، شکل ۵
- متن دستور: منحنی حلقه با ابزار منحنی از G و M و خط مربع‌شده عبور/تماس داده می‌شود.
- دستور صریح می‌گوید منحنی را پس از خط مربع‌شده ادامه ندهید.
- بنابراین محدودیت جلو، «ادامه ندادن منحنی از خط مربع‌شده» است؛ متن این بخش الزام مستقلی برای مماس‌بودن منحنی با خط در نقطه‌ای دلخواه بیان نمی‌کند.
- در کد، انتهای `front-armhole` فعلاً `pointO` است؛ `pointO` از ساخت بند/پهلو و #11 می‌آید. دستور شکل ۵ به‌تنهایی ثابت نمی‌کند این اتصال انتهایی دقیقاً همان نقطه‌ای است که باید برای مرز حلقه استفاده شود. اتصال G–M–square به ساخت N/O/P شکل ۳ باید با شکل اصلی و هندسه قطعه تطبیق داده شود.

### پشت — صفحات ۴۸ و ۴۹، شکل‌های ۹ و ۱۰
- شکل ۹: S یک‌چهارم D–B است؛ S–T برابر #16 به‌علاوه یک‌چهارم اینچ است و از T خط مربع‌شده بالا و پایین می‌رود.
- شکل ۱۰: منحنی حلقه باید H، T و N را لمس کند و خط مربع‌شده را نیز لمس کند.
- در موتور، `backPointT` ساخته می‌شود و `pointN` انتهای `back-armhole` است؛ اما هنوز هیچ قیدی وجود ندارد که Bezier از T بگذرد یا خط مربع‌شده را لمس کند.

### نتیجه برای طراحی اصلاح
1. حلقه جلو و پشت نباید با یک تابع کنترل‌پوینت مشترک و یکسان‌سازی‌شده اصلاح شوند؛ شروط منبع آن‌ها متفاوت است.
2. برای پشت، تست هندسی باید عبور از H/T/N و تماس با خط مربع‌شده را جداگانه کنترل کند.
3. برای جلو، تست باید عبور از G/M و عدم ادامه منحنی پس از خط مربع‌شده را بررسی کند؛ ابتدا باید نقطه اتصال نهایی منحنی با مرز پهلو از شکل و ساخت N/O/P قطعی شود.
4. «تماس» با خط را نباید بدون تعریف ریاضی و بررسی شکل به‌صورت مماس عمودی فرض کرد. همچنین صرف قرار داشتن T یا M روی خط راهنما، به‌تنهایی تضمین تماس منحنی مرزی نیست.
5. تا تعیین این اتصال‌ها، تغییر Bezier فعلی خطر جابه‌جایی نقطه اتصال پهلو، طول حلقه و تطبیق تاج آستین را دارد؛ بنابراین در این مرحله هیچ مختصات یا منحنی تولیدی تغییر داده نشد.

مرجع متن شکل‌ها: فصل ۳ ویرایش پنجم، صفحه ۴۷ شکل ۵ و صفحات ۴۸–۴۹ شکل‌های ۹ و ۱۰؛ نسخه متنی قابل جست‌وجو: https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html . اطلاعات رسمی ناشر درباره کتاب و فصل ۳: https://www.pearson.com/en-us/subject-catalog/p/Armstrong-Patternmaking-for-Fashion-Design-5th-Edition/P200000001316/9780137549436 .
## ابزار تشخیص فاصله نقطه مرجع تا منحنی — ۲۴ نوامبر ۲۰۲۶

برای آماده‌سازی تست‌های هندسی حلقه جلو و پشت، در PatternCurveSampler تابع
approximateDistanceToPointCm اضافه شد. این تابع کمترین فاصله یک نقطه مرجع
تا لبه را بر حسب سانتی‌متر محاسبه می‌کند: فاصله از خط مستقیم به‌صورت تصویر
نقطه روی پاره‌خط و فاصله از Bezier با نمونه‌برداری چندپاره‌خطی محاسبه می‌شود.

تست‌های واحد، فاصله نقطه از خط، نقطه روی منحنی مکعبی، نقطه خارج از منحنی
و ورودی مختصات نامعتبر را پوشش می‌دهند.

**محدودیت مهم:** این ابزار فقط امکان سنجش عددی فاصله M/T یا هر نقطه مرجع دیگر
از منحنی را فراهم می‌کند؛ خودش منحنی را اصلاح نمی‌کند و به‌تنهایی تماس دقیق،
مماس‌بودن، یا عبور از نقطه را اثبات نمی‌کند. دقت تخمین منحنی به curveSteps
وابسته است. هیچ تغییری در مختصات یا شکل حلقه جلو/پشت در این commit انجام نشده
و نتیجه تست‌های Gradle تا اجرای واقعی آن‌ها تأییدشده محسوب نمی‌شود.
### سخت‌گیری ورودی ابزار فاصله

در تکمیل ابزار تشخیصی، ورودی لبه نیز پیش از محاسبه اعتبارسنجی می‌شود:
- لبه خالی رد می‌شود.
- مختصات ابتدا، انتها و هر دو کنترل Bezier باید متناهی باشند.
- تست‌های منفی برای لبه خالی و کنترل‌پوینت NaN افزوده شده‌اند.
- این اعتبارسنجی فقط از تولید فاصله گمراه‌کننده جلوگیری می‌کند و جای تست هندسی منبع را نمی‌گیرد.

## کنترل پیوستگی لبه در نمونه‌برداری طول قوس

در بازبینی ابزار نمونه‌برداری، مشخص شد که نسخه قبلی هنگام پردازش چند قطعه
پشت‌سرهم، نقطه شروع قطعه بعدی را بدون بررسی اتصال حذف می‌کرد. اگر انتهای قطعه
قبلی با ابتدای قطعه بعدی یکسان نبود، مسیر مصنوعی و طول نادرست می‌توانست
محاسبه شود.

در نسخه اصلاح‌شده:
- مختصات ابتدا، انتها و نقاط کنترل همه قطعات باید متناهی باشند.
- انتهای هر قطعه باید با ابتدای قطعه بعدی حداکثر به اندازه
  ۰٫۰۰۰۰۰۰۰۱ سانتی‌متر اختلاف داشته باشد.
- در صورت ناپیوستگی، نمونه‌برداری با خطای ورودی متوقف می‌شود؛ مسیر اتصال
  فرضی ساخته نمی‌شود.
- دو آزمون منفی برای ناپیوستگی قطعات و مختصات نامتناهی اضافه شده است.

این کنترل، صحت روش ترسیم حلقه آستین یا انطباق با شکل‌های ۵ و ۱۰ آرمسترانگ
را اثبات نمی‌کند؛ فقط از محاسبه طول و نمونه‌برداری روی لبه نامعتبر جلوگیری
می‌کند.


## ثبت فاصله واقعی نقاط M و T از منحنی‌های فعلی — ۲۴ نوامبر ۲۰۲۶

برای تبدیل ایراد کیفی «منحنی از نقطه مرجع عبور نمی‌کند» به یک بررسی عددی،
یک آزمون مشخصه‌ساز به تست‌های موتور اضافه شد. این آزمون در هر سه مدل
زنانه پایه (w_blouse، w_shirt و w_tunic) و پنج نمونه اندازه موجود،
نقطه M را از خط سازنده #15 جلو و نقطه T را از خط سازنده #16 پشت استخراج
می‌کند و فاصله تقریبی هر نقطه تا لبه واقعی حلقه مربوط را می‌سنجد.

- تعداد نمونه‌ها: ۱۵ حالت برای جلو و ۱۵ حالت برای پشت.
- تمام فاصله‌ها باید متناهی و نامنفی باشند.
- آزمون عمداً ثبت می‌کند که دست‌کم در یک نمونه، فاصله M از حلقه جلو و
  فاصله T از حلقه پشت بیش از ۰٫۰۱ سانتی‌متر است؛ این یک آزمون مشخصه‌ساز
  برای نقص فعلی است، نه تأیید الگوی صحیح.
- پس از پیاده‌سازی منحنی‌های مقید به منبع، این آزمون باید به شرط عبور
  در محدوده تلورانس تبدیل شود و آزمون مشخصه‌ساز حذف یا جایگزین گردد.

این آزمون هنوز تماس با خط مربع‌شده را نمی‌سنجد و به‌تنهایی محل اتصال نهایی
جلو به ساخت پهلو را تعیین نمی‌کند. هیچ مختصات تولیدی در این مرحله تغییر نکرده است.


## ابزار تشخیص برخورد حلقه با خط مربع‌شده — ۲۴ نوامبر ۲۰۲۶

برای بررسی مرحله بعدی حلقه آستین، تابع
`intersectionsWithVerticalGuideCm` به ابزار هندسه اضافه شد.
این تابع برخورد لبه با خط عمودی (x = guideX) را در ترتیب پیمایش لبه
برمی‌گرداند. برخورد خط مستقیم به‌صورت دقیق و برخورد Bezier با نمونه‌برداری
و درون‌یابی بین نقاط مجاور تخمین زده می‌شود.

آزمون‌ها این حالت‌ها را پوشش می‌دهند: دو برخورد متوالی با خط راهنما،
برخورد یک منحنی Bezier، هم‌پوشانی یک خط مستقیم با خط راهنما (با گزارش
دو سر هم‌پوشانی)، نبود برخورد، و رد کردن مختصات غیرمتناهی خط راهنما.

**محدودیت هندسی:** نمونه‌برداری ممکن است تماس مماسی Bezier را که بین دو
نمونه رخ می‌دهد از دست بدهد؛ پس خروجی برای تشخیص اولیه و گزارش برخوردهای
عرضی مناسب است، اما اثبات ریاضی تماس مماسی یا صحت ترسیم منبع نیست.
در این مرحله هیچ منحنی یا مختصات الگوی تولیدی تغییر نکرده است.


### ارتقای تشخیص تماس مماسی خط مربع‌شده

نسخه نخست ابزار برخورد از نمونه‌برداری Bezier استفاده می‌کرد و ممکن بود
تماس مماسی میان دو نمونه را از دست بدهد. این محدودیت برای دستور «لمس خط
مربع‌شده» کافی نبود؛ بنابراین الگوریتم اصلاح شد:

- مختصات x منحنی مکعبی به چندجمله‌ای درجه سه تبدیل می‌شود.
- نقاط بحرانی مشتق درجه دو محاسبه می‌شوند تا بازه‌های یکنواخت مشخص شوند.
- ریشه‌های عبوری با دونیم‌سازی و ریشه‌های مماسی در نقاط بحرانی بررسی می‌شوند.
- برای هم‌پوشانی کامل منحنی با خط، ابتدا و انتهای آن گزارش می‌شود.
- آزمون مستقل تماس مماسی در t = 0.5 اضافه شد.

این محاسبه برای منحنی مکعبی از نمونه‌برداری گسسته دقیق‌تر است و تماس مماسی
را نیز پوشش می‌دهد؛ با این حال، هنوز فقط ابزار تشخیص است و هیچ قید یا
تغییری روی منحنی الگوی تولیدی اعمال نمی‌کند.


## همسان‌سازی نام ابزار برخورد با پیاده‌سازی — ۲۴ نوامبر ۲۰۲۶

بازبینی مجدد کد نشان داد نام تابع نهایی ابزار برخورد عمودی
`intersectionsWithVerticalGuideCm` است؛ در بخشی از مستندات نام قدیمی
`approximateIntersectionsWithVerticalGuideCm` باقی مانده بود. ارجاع‌ها
با نام واقعی API همسان شدند.

همچنین نام آزمون برخورد Bezier از «تخمین برخورد» به «یافتن برخورد» تغییر کرد؛
زیرا پیاده‌سازی فعلی ریشه‌های چندجمله‌ای مختصات x را با بررسی نقاط بحرانی،
دونیم‌سازی ریشه‌های عبوری و کنترل ریشه‌های مماسی محاسبه می‌کند. این ابزار
صرفاً محل برخورد با خط عمودی را گزارش می‌کند و به‌خودی‌خود شکل صحیح حلقه
آستین را تضمین نمی‌کند.

در بازبینی این مرحله، هیچ مختصات یا منحنی تولیدی تغییر داده نشد. آزمون‌های
واحد و بیلد Gradle نیز در محیط اجرا نشدند؛ وضعیت GitHub Actions همچنان
به دلیل در دسترس نبودن لاگ قابل تشخیص قطعی نیست.

## ممیزی تفکیک واقعی سه مدل در مسیر اجرایی

بررسی نسخه فعلی `PatternDraftingEngine.kt`، `CustomerPatternDraftAdapter.kt` و
`GarmentCatalog.kt` نشان می‌دهد سه شناسه لباس هنوز سه پروفایل الگوسازی مستقل
نیستند:

- هر سه شناسه `w_blouse`، `w_shirt` و `w_tunic` به همان تابع
  `PatternDraftingEngine.draftBasicBlouse(...)` هدایت می‌شوند.
- تابع برای هر سه مدل همان مجموعه اندازه‌ها، همان محاسبات مرکز جلو/پشت،
  همان ساخت بدنه، همان منحنی‌های حلقه و همان سازنده آستین را اجرا می‌کند.
- `CustomerPatternDraftAdapter.requiredKeys` یک مجموعه مشترک از ورودی‌های
  الزامی دارد و `GarmentCatalog.nativeBlouseMeasurements` نیز برای هر سه
  مدل استفاده می‌شود.
- تفاوت‌های صریح فعلی عمدتاً جزئیات خروجی‌اند: برای `w_shirt` دو خط
  سجاف/دکمه و برش دو لایه جلو تعریف می‌شود؛ برای `w_tunic` یک راهنمای
  چاک پهلو با فاصله ثابت ۱۵ سانتی‌متر از قد لباس افزوده می‌شود؛ بلوز و تونیک
  جلو روی دولا بسته می‌شوند.
- آزادی سینه، منطق کمر و باسن، منحنی‌های حلقه و منطق آستین در این تابع
  بر اساس شناسه مدل به پروفایل روش مستقل تفکیک نشده‌اند.

### نتیجه

در وضعیت فعلی، این سه شناسه سه «گونه خروجی» روی یک بلوک مقدماتی مشترک‌اند،
نه سه بلوک پایه با روش، ورودی و قواعد مستقلِ تأییدشده. وجود تفاوت در سجاف،
تعداد برش یا راهنمای چاک، به معنی تفکیک روش الگوسازی نیست.

این یافته به‌تنهایی اثبات نمی‌کند که اشتراک همه اجزای هندسی اشتباه است؛
ممکن است پس از تعیین روش‌ها، بعضی زیرروال‌های هندسی مشترک باقی بمانند.
اما اشتراک باید در سطح primitiveهای معتبر و پارامتری انجام شود، نه با
فرض یکسان‌بودن پروفایل اندازه و فرمول‌های سه لباس.

### شرط عبور پیش از توسعه بیشتر

برای هر مدل باید یک قرارداد نسخه‌دار مستقل تعریف شود که دست‌کم این موارد را
مشخص کند:

1. مرجع روش و ویرایش/فصل/شکل مورد استفاده؛
2. نوع لباس، فرم فیت و آزادی‌های بدن/لباس؛
3. کلیدهای ضروری، اختیاری و مشتق‌شده؛
4. landmark و تکنیک برداشت هر ورودی؛
5. قواعد جداگانه تنه، کمر، پنس، حلقه، آستین و جزئیات طراحی؛
6. آزمون‌های مرجع مستقل و نمونه toile برای همان مدل.

تا زمان تکمیل این قراردادها، نباید خروجی مشترک فعلی را به‌عنوان بلوک
تأییدشده بلوز، شومیز یا تونیک معرفی کرد. این بخش صرفاً ممیزی مسیر کد موجود
است و هیچ فرمول یا هندسه اجرایی را تغییر نمی‌دهد.

## به‌روزرسانی وضعیت منحنی‌های حلقه بر اساس کد و تست فعلی

این یادداشت، بندهای تاریخی این سند را که هنوز عبور منحنی از M/T را پیاده‌سازی‌نشده
می‌دانند، به‌روزرسانی می‌کند. در نسخه فعلی شاخه:

- انتهای `front-armhole` برابر نقطه M است و مماس انتهایی آن عمودی است.
- منحنی `back-armhole` از H به N می‌رود؛ با حل جبری کنترل‌پوینت‌ها در
  `t=0.5` از T می‌گذرد و مماس عمودی دارد.
- تست‌های مربوط در `PatternDraftingEngineTest.kt` برای هر سه مدل وجود دارند؛
  تغییر `BACK_CROSS` نیز برای جابه‌جایی T و حفظ قید هندسی آزمایش می‌شود.
- این تست‌ها اثبات نمی‌کنند که اندازه‌گیری روی بدن دقیق انجام شده، تمام نقاط
  ساخت و منحنی منبع بازسازی شده‌اند، یا الگو پس از دوخت fit صحیح دارد.
- سایر محدودیت‌های مستندشده درباره عرض کامل دوطرفه #15/#16، فرض تقارن،
  کنترل‌پوینت‌های هنوز نیازمند اعتبارسنجی، آزادی تاج و نبود walking واقعی
  باید همچنان پابرجا تلقی شوند.

بنابراین وضعیت از «M/T در خطوط کمکی و خارج از مرز حلقه» به
«M/T در قیود هندسی منحنی حلقه و دارای تست عددی» ارتقا یافته است؛ اما بلوک
همچنان مقدماتی و تأییدنشده برای برش نهایی است.



## بررسی منبع تکمیلی شکل ۹ پنس سرشانه پشت — ۲۶ نوامبر ۲۰۲۶

بازبینی دوباره متن قابل جست‌وجوی ویرایش پنجم، ترتیب دستور را با جزئیات زیر تأیید کرد:
- F–P برابر نصف F–H است.
- P–Q یک خط ۳ اینچی در جهت نقطه O است.
- P–R برابر ۱/۴ اینچ علامت‌گذاری می‌شود.
- ساق نخست از Q، به‌اندازه ۱/۸ اینچ از R عبور می‌کند و به F متصل می‌شود.
- سپس علامت ۱/۴ اینچ از P گذاشته می‌شود؛ ساق دوم از Q با طول برابر Q–R رسم و به H متصل می‌شود.

منبع متنیِ قابل جست‌وجوی ویرایش پنجم، فصل ۳، صفحه چاپی ۴۸، شکل ۹:
https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html
هم‌خوانی متن همین دستور در بازنشر دیگری نیز دیده می‌شود:
https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--

این بازبینی ترتیب و فاصله‌های اسمی را روشن‌تر می‌کند، اما متن استخراج‌شده به‌تنهایی جهت هندسی علامت P–R و علامت دومِ یک‌چهارم اینچ را نسبت به خط P–Q مشخص نمی‌کند. پیش‌نمایش PDF در دسترس نیز صفحات چاپی ۴۴ تا ۵۰ را حذف کرده است؛ بنابراین شکل اصلیِ خوانا هنوز در دسترس نیست. تا زمان تأیید جهت این دو علامت از تصویر باکیفیت، هندسه مختصاتی پنس نباید پیاده‌سازی شود. این یادداشت منبع را تقویت می‌کند و به معنی تکمیل پنس یا تأیید فیت نیست.


## ممیزی اتصال هندسی پنس کمر به مرز قطعه — ۲۶ نوامبر ۲۰۲۶

بازبینی مسیر اجرایی فعلی در `PatternDraftingEngine.kt` نشان می‌دهد پنس کمر به‌صورت
`PatternDart` ثبت شده، اما دو ساق آن به مرز بسته قطعه متصل نیستند:

- مرز قطعه از گردن، سرشانه، حلقه، پهلو، خط باسن، پایین لباس و مرکز تشکیل می‌شود.
- خط کمر و ساق‌های پنس در `internalLines`/landmarkهای داخلی نگهداری می‌شوند؛
  هیچ‌یک از `PatternEdge.segments` در نقطه ساق‌های پنس شکسته یا به آن‌ها متصل نشده است.
- `attachmentLineId` به خط داخلی کمر اشاره می‌کند؛ این شناسه به‌تنهایی رابطه توپولوژیک
  بین ساق پنس و یک لبه مرزی ایجاد نمی‌کند.
- در نتیجه، `PatternDartSeamTracer` که مسیر متحرک را با انتها روی
  `legEnd` و مسیر ثابت را با ابتدا روی `legStart` می‌خواهد، هنوز به‌طور
  معنادار از روی `PatternPieceGeometry.edges` قابل تغذیه نیست.

این یک مانع مدل‌سازی است، نه صرفاً یک تابع جاافتاده. در وضعیت فعلی، پنس در
هندسه به‌عنوان wedge داخلی ثبت شده، درحالی‌که عملیات تا و ردیابی درز نیازمند
تعریف روشن برش/بازشدگی در مرز واقعی قطعه است. وصل‌کردن خودکار ساق‌ها به نزدیک‌ترین
لبه، یا جابه‌جایی مرز با حدس، می‌تواند توپولوژی قطعه و مقدار پارچه را خراب کند.

### شرط لازم پیش از اتصال ردیاب به قطعه

1. قرارداد هر مدل مشخص کند خط کمر در این الگو مرز برش است یا خط سازنده داخلی؛
2. اگر مرز برش است، outline باید در نقاط اتصال ساق‌ها به‌صورت صریح شکسته شود و
   ترتیب قطعات قبل/بعد از دهانه پنس ثبت گردد؛
3. مدل داده باید تفاوت «خط سازنده»، «ساق پنس» و «لبه برش» را حفظ کند؛
4. تا شدن باید wedge را از مرز حذف کند، مسیر مرزی باقی‌مانده را به هم وصل کند،
   و درز اصلاح‌شده را بدون تغییر طول صلب قطعات بسازد؛
5. زاپاس دوخت باید پس از تعیین مرز نهایی و فقط یک بار اعمال شود.

بنابراین ردیاب فعلی یک primitive مستقل با ورودی‌های صریح است؛ هنوز integration
با `PatternPieceGeometry` یا راست‌کردن درز واقعی محسوب نمی‌شود. تا تعیین
قرارداد مرز لباس، پیاده‌سازی خودکار این اتصال متوقف می‌ماند. این نتیجه از
ساختار فعلی کد استخراج شده و جایگزین منبع روش الگوسازی یا تأیید toile نیست.


## بازبینی سراسری وضعیت موتور الگوسازی — ۲۶ نوامبر ۲۰۲۶

این بازبینی، READMEها، قرارداد پذیرش، کاتالوگ پروتکل و landmark اندازه‌گیری،
مدل هندسه، موتور رسم سه بلوک، تست‌های هندسه/رسم و اسناد آستین و متراژ را
با سورس شاخه `setup/android-foundation` تطبیق داد. وضعیت‌ها بر اساس کد موجود
هستند، نه صرفاً نقشه راه.

| حوزه | آنچه واقعاً در مخزن وجود دارد | کار ناتمام / محدودیت |
|---|---|---|
| مدل هندسه قطعه | Line و Cubic Bézier، قطعات مرزی، خطوط داخلی، پنس، چرت و اعتبارسنجی بسته‌بودن outline | مدل توپولوژی برش/درز پنس کامل نیست؛ شناسه‌های معنایی پایدار چرت و نسخه هندسه به‌صورت کامل اجرا نشده‌اند |
| عملیات پایه منحنی | تقسیم دقیق خط و Bézier با De Casteljau | گواهی بازه‌ای طول قوس و محاسبات ده‌دهی دقیق هنوز پیاده‌سازی نشده‌اند |
| جهت پیمایش مسیر | وارونه‌سازی دقیق خط، منحنی و فهرست قطعات اکنون اضافه شده است | مصرف `PatternSeamEdgeRef.reversed` در نمونه‌برداری مسیر، مماس جهت‌دار، کنترل پیوستگی در مونتاژ و کنترل مسیر چندلبه‌ای طول قوس وجود دارد؛ بااین‌حال استخراج فهرست segmentهای جهت‌دار برای مصرف مستقیم در عملیات تغییر هندسه، API مستقلی ندارد. |
| پنس | metadata جهت خواب، دوران صلب برگشت‌پذیر، تبدیل segment و primitive ردیابی مسیر با ورودی صریح | اتصال دهانه به مرز واقعی، حذف wedge از outline، شبیه‌سازی کاپ‌کردن و trueing نهایی انجام نشده است |
| سه بلوک زنانه | prototype بومی برای `w_blouse`, `w_shirt`, `w_tunic` و تست‌های واحد متعدد | خود فایل موتور صریحاً هندسه را heuristic و غیرمنطبق با توالی کامل Armstrong اعلام می‌کند؛ بلوک تولیدی/آماده برش نیست |
| ورودی‌های نامتقارن | کاتالوگ اندازه‌ها و مدل جلسه/مشاهده با سمت چپ/راست | موتور رسم هنوز کلیدهای سمت‌دار را رد می‌کند؛ سازگارسازی ورودی و هندسه نامتقارن انجام نشده است |
| روش برداشت اندازه | کاتالوگ landmark و protocol با وضعیت‌های مستند/نیازمند بازبینی منبع | پوشش کامل همه کلیدها و پیوند end-to-end با فرم و ذخیره‌سازی جلسه تأیید نشده است |
| ثبت جلسه اندازه‌گیری | قرارداد دامنه، اعتبارسنجی، منشأ مشاهده و وضعیت جلسه | فایل قرارداد به‌تنهایی persistence، migration یا اتصال UI/موتور را ثابت نمی‌کند |
| حلقه آستین و تاج | منحنی‌های آزمایشی جلو/پشت و مستندات قیود | نگاشت landmarkهای روش منبع، خانواده منحنی منبع‌دار و برازش مستقل معتبر هنوز کامل نیست |
| Walking آستین | زیرساخت تبدیل صلب/حل تماس و انتقال فاصله قوسی مستقل | الگوریتم کامل دو سوزن، تماس مرحله‌ای، تعیین چرت‌های تأییدشده و اتصال تولیدی به بلوک‌ها کامل نیست |
| تطبیق درز | مدل seam pair/join و primitives طول/مسیر | سرویس پذیرش با بازه خطا، ease policy مستقل و هندسه نسخه‌دار کامل نشده است |
| متراژ پارچه | سند طراحی مفصل | README و سند موتور متراژ، پیاده‌سازی واقعی marker/nesting را تأیید نمی‌کنند؛ موتور متراژ هنوز انجام نشده است |
| دامنه لباس‌ها | سه مدل آزمایشی بالاتنه زنانه | لباس مردانه، کودک، پایین‌تنه، کت، لباس مجلسی و بانک گسترده مدل‌ها هنوز در موتور رسم پشتیبانی نمی‌شوند |

### اصلاح اجرایی این بازبینی

1. `PatternSegmentOperations.reversed(segment)` و
   `reversed(segments)` اضافه شدند. برای Bézier، ابتدا/انتها و دو نقطه کنترل
   به ترتیب معکوس جابه‌جا می‌شوند؛ ترتیب کل فهرست قطعات نیز برمی‌گردد.
2. سه تست واحد برای معکوس‌سازی خط، منحنی مکعبی و مسیر چندقطعه‌ای اضافه شدند.
   این تست‌ها در مخزن ثبت شده‌اند، اما اجرای Gradle در این نوبت در دسترس نبود؛
   بنابراین «تست اجراشده» محسوب نمی‌شوند.
3. README انگلیسی و فارسی اصلاح شدند تا اولویت فعال، تکمیل موتور الگوسازی باشد
   و دامنه سه بلوک آزمایشی به‌عنوان محدوده پذیرش اولیه روشن بماند.

### ترتیب ادامه فنی

1. resolver جهت‌دار برای `PatternSeamPath` بسازید که ارجاع قطعه/لبه،
   `reversed`، پیوستگی و مرز مختصات قطعات را صریح کنترل کند؛ بدون فرض
   اینکه دو قطعه در یک دستگاه مختصات هستند.
2. توپولوژی outline و attachment پنس را تعریف و سپس برش/تا/ردیابی را به‌صورت
   یک عملیات اتمیک و قابل اعتبارسنجی پیاده کنید؛ نه با نزدیک‌ترین‌نقطه.
3. هندسه بلوک را از prototype heuristic به مراحل منبع‌دار Armstrong منتقل کنید.
   هر قاعده مبهم باید مانع خروجی تأییدشده باشد، نه اینکه با منحنی حدسی پر شود.
4. خانواده منحنی حلقه و تاج، Walking مستقل جلو/پشت، و seam match را با داده
   عددی و نمونه دوخت اعتبارسنجی کنید.
5. پس از تثبیت بلوک و خطوط دوخت، سراغ grading و متراژ واقعی بروید.

**نتیجه:** موتور الگوسازی از صفر نیست و زیرساخت هندسی قابل استفاده دارد، اما
هنوز موتور عمومی یا حتی سه بلوک پایه تأییدشده نیست. کار انجام‌شده در این بازبینی
فقط primitive معکوس‌سازی مسیر، تست‌های متناظر و هم‌راستاسازی اسناد اولویت است؛
موارد دیگر بالا به‌عنوان کار ناتمام ثبت شده‌اند و به‌اشتباه تکمیل‌شده اعلام نمی‌شوند.


## اصلاح یافته‌های ممیزی بر اساس بازبینی عمیق‌تر — ۲۶ نوامبر ۲۰۲۶

بازبینی مستقیم `PatternGeometryMetrics.kt` و تست‌های آن نشان داد بخشی از
ممیزی قبلی درباره مسیرهای جهت‌دار بیش از حد کلی بوده است. این قابلیت‌ها از قبل
پیاده‌سازی شده‌اند و نباید دوباره به‌عنوان کار انجام‌نشده گزارش شوند:

- `sampleSeamPathAtDistance` جهت `PatternSeamEdgeRef.reversed` را در فاصله
  تجمعی، نقطه نمونه و جهت مماس اعمال می‌کند.
- `sampleSeamPathInAssembly` پیوستگی مسیر را پس از تبدیل صلب قطعات بررسی می‌کند.
- `checkSeamJoinArcLengths` جهت شروع/پایان لبه‌ها و پیوستگی لبه‌های متوالی
  در یک دستگاه مختصات محلی را کنترل می‌کند.
- تست‌های `adaptiveSeamJoinSupportsReversedEdgeTraversalWithinPiece`,
  `assembledSeamPathPreservesReversedTraversalTangent` و
  `seamPathSamplingUsesCumulativeDistanceAndReversedTangent` در مخزن وجود دارند.

بنابراین ردیابی جهت پیمایش مسیر در سطح نمونه‌برداری و اعتبارسنجی طول درز موجود
است. در commitهای بعدی همین بازبینی، `PatternSeamPathResolver.resolve` اضافه شد تا segmentهای جهت‌دار را با تبدیل صلب صریح هر قطعه استخراج کند و پیوستگی داخل لبه و بین لبه‌ها را بدون snap بررسی کند. استفاده از این resolver در عملیات تغییر واقعی هندسه (مانند بریدن و بستن دهانه پنس) همچنان مرحله بعدی است.

همچنین ممیزی تازه `TailorDatabase.kt` نشان داد جدول‌های
`measurement_sessions` و `measurement_observations` و عملیات افزودن،
به‌روزرسانی، خواندن و حذف جلسه از قبل پیاده‌سازی شده‌اند. این قابلیت از وضعیت
«فقط قرارداد دامنه» عبور کرده است. بااین‌حال تست اختصاصی یکپارچه دیتابیس،
مهاجرت نسخه‌های قدیمی و سناریوهای rollback/تراکنش در فایل تست فعلی دیده نشد؛
پس این موارد هنوز نیازمند آزمون مستقل‌اند.


## وضعیت اجرای خودکار پس از تغییرات این بازبینی — ۲۶ نوامبر ۲۰۲۶

برای commitهای `781bd71`, `ef3ee38` و `99e7a0c` اجرای workflow
`Android Build` با conclusion برابر `failure` ثبت شده است. هر سه job در حدود
سه ثانیه تمام شده‌اند و API مربوط به jobها `steps: null` برگردانده است؛
دریافت log نیز با پاسخ `BlobNotFound` ممکن نشد. بنابراین این شواهد، شکست
کامپایل یا شکست تست جدید را اثبات نمی‌کنند و در عین حال هیچ اجرای موفقی هم
تأیید نشده است. تست‌های افزوده‌شده در مخزن موجودند اما وضعیت اجرای آن‌ها
**تأییدنشده** باقی می‌ماند.


## بازبینی تکمیلی یکپارچگی پنس و Walking — ۲۶ نوامبر ۲۰۲۶

بازخوانی مستقیم پیاده‌سازی و نقاط اتصال اپلیکیشن نشان می‌دهد زیرساخت‌های هندسی
بخش‌هایی از عملیات را پوشش می‌دهند، اما اتصال آن‌ها به یک عملیات کامل الگوسازی
هنوز انجام نشده است:

- `PatternEdgeOperations.splitAt` می‌تواند یک لبه خطی یا بزیه را در پارامتر
  داخلی تقسیم کند و زاپاس را حفظ کند؛ اما تعیین محل دقیق برخورد ساق پنس با
  مرز، جست‌وجوی پارامتر روی منحنی و جایگزینی اتمیک مرز قطعه هنوز یک سرویس واحد
  و قابل فراخوانی ندارد.
- `PatternDartFoldTransform` تا و بازکردن صلب را انجام می‌دهد.
  `PatternDartSeamTracer` نیز مسیر متحرک/ثابتِ از پیش استخراج‌شده را کنترل و
  ردیابی می‌کند؛ اما فراخواننده باید این دو مسیر را دستی تأمین کند. این API
  هنوز از `PatternSeamPathResolver` و توپولوژی قطعه به‌طور خودکار مسیر دو
  طرف پنس را استخراج نمی‌کند.
- نتیجه tracer فقط `PatternDartFoldedSeam` است؛ عملیات اتمیک برای حذف دهانه
  پنس از outline، ایجاد مرز جدید، به‌روزرسانی شناسه لبه‌ها و اعتبارسنجی مجدد
  کل قطعه وجود ندارد. صاف‌سازی مماس و trueing کمر نیز عمداً ادعا نشده است.
- `PatternSleeveWalkingDraftingIntegrator` توالی Walking را با مسیرهای جلو و
  پشت جداگانه اجرا می‌کند و `PatternSleeveWalkingPatternIntegrator` چرت‌ها را
  به سند اضافه می‌کند؛ این زیرساخت هنوز به‌معنای تأیید منحنی تاج آستین یا
  آماده‌بودن بلوک بالاتنه نیست. هندسه ورودی از همان draft آزمایشی می‌آید.
- مسیر اپلیکیشن برای سه مدل `w_blouse`, `w_shirt`, `w_tunic` از
  `CustomerPatternDraftAdapter` و موتور بومی استفاده می‌کند؛ اما فایل
  `PatternDraftingEngine.kt` خودش صریحاً بلوک را heuristic و غیرمنطبق با
  توالی کامل Armstrong معرفی می‌کند. خروجی آن پیش‌نویس بازبینی‌پذیر است، نه
  الگوی تأییدشده برای برش. مدل‌های دیگر به موتور قدیمی JavaScript متصل‌اند و
  این اتصال به‌تنهایی اثبات‌کننده الگوسازی بومی و منبع‌دار نیست.

در همین بازبینی، سه تست تکمیلی برای resolver اضافه شد: رد قطعه/لبه ناشناخته،
وارونه‌سازی نقاط کنترل Bézier و رد ناپیوستگی داخل یک لبه معکوس. تست‌ها به مخزن
افزوده شده‌اند؛ به‌علت نبود نتیجه قابل‌خواندن از اجرای GitHub Actions، اجرای
موفق آن‌ها تأیید نشده است.

**اولویت فنی بعدی:** سرویس اتمیک `PatternDartBoundaryOperation` که ورودی آن
برنامه صریح برش (شناسه قطعه/لبه، محل ساق متحرک و ثابت، و مسیرهای دو طرف) باشد؛
ابتدا باید نقاط اتصال را روی Line/Bézier به‌طور عددی resolve کند، سپس لبه‌ها را
تقسیم، مسیرها را fold/trace و مرز جدید را بسازد. تا وقتی قرارداد انتخاب سمت
متحرک و جهت تا از داده منبع/الگو تعیین نشده، این انتخاب نباید حدس زده شود.


## اتصال resolver مسیر درز به نمونه‌برداری مونتاژ — ۲۶ نوامبر ۲۰۲۶

در ادامه، `PatternGeometryMetrics.sampleSeamPathInAssembly` به
`PatternSeamPathResolver.resolve` متصل شد. از این پس نمونه‌برداری مونتاژ پیش از
محاسبه نقطه و مماس، هر دو شرط زیر را از یک مسیر اعتبارسنجی می‌گیرد:
1. پیوستگی segmentهای داخلی هر لبه، با رعایت جهت `reversed`؛
2. پیوستگی انتهای لبه جاری و ابتدای لبه بعدی پس از تبدیل صلب هر قطعه.

یک تست رگرسیون نیز اضافه شد که مسیر تک‌لبه‌ای با دو segment جدا از هم را رد
می‌کند. این تغییر از دو منطق موازی برای اتصال مسیر جلوگیری می‌کند؛ تست جدید
ثبت شده اما هنوز اجرای موفق آن در CI تأیید نشده است.


## اتصال مسیرهای درز به ردیاب تاخوردن پنس — ۲۶ نوامبر ۲۰۲۶

کلاس `PatternDartSeamTraceResolver` اضافه شد تا سه جزء موجود را به یک
جریان واحد متصل کند:
1. پنس را با شناسه یکتا از قطعه میزبان در سند پیدا می‌کند؛
2. مسیر متحرک و ثابت را به‌صورت ورودی صریح می‌گیرد و فقط لبه‌های همان قطعه
   را می‌پذیرد؛ مسیرهای هم‌پوشان یا تکرار یک لبه رد می‌شوند؛
3. مسیرها را با `PatternSeamPathResolver` در دستگاه مونتاژ حل می‌کند،
   نقاط پنس را با همان تبدیل صلب به دستگاه مونتاژ می‌برد و سپس
   `PatternDartSeamTracer` را اجرا می‌کند.

این سرویس جهت تا را از هندسه دو ساق تعریف‌شده در داده پنس محاسبه می‌کند؛
انتخاب لبه متحرک/ثابت را حدس نمی‌زند و در صورت نامشخص‌بودن قرارداد تا یا
سمت اضافه، عملیات را رد می‌کند. محاسبه خالص است و سند ورودی را تغییر نمی‌دهد.

چهار تست برای اتصال مسیرها در دستگاه مونتاژ، تبدیل صلب، رد تبدیل مفقود،
رد مسیرهای هم‌پوشان و عدم تغییر سند در شکست اضافه شده‌اند. تست‌ها در سورس
ثبت و پس از commit از GitHub بازخوانی شدند؛ اجرای موفق آن‌ها هنوز تأیید نشده است.

**مرز باقی‌مانده:** این resolver فقط مسیر تاخورده را محاسبه می‌کند. هنوز
لبه‌های outline را با مسیر جدید جایگزین نمی‌کند، نقاط اتصال ساق پنس را روی
Line/Bézier به‌طور خودکار پیدا نمی‌کند، زاپاس و چرت‌ها را بازتوزیع نمی‌کند
و trueing مماس/خط کمر را انجام نمی‌دهد. برای این مرحله باید قرارداد هندسی
و مسیرهای واقعی هر مدل ابتدا با هندسه مرزی آن مدل تطبیق داده شوند؛ در مدل‌های
فعلی، مختصات پنس لزوماً به‌عنوان رأس‌های واقعی edgeهای outline ذخیره نشده‌اند.


## ایمن‌سازی ورود الگوی legacy — پنس و محل چرت‌ها

بازبینی `PatternEngineJsonAdapter` دو مورد مهم در تبدیل خروجی قدیمی به هندسه
جدید مشخص کرد:

- قالب `tailorpro/1` برای پنس فقط سه نقطه می‌دهد و قرارداد جهت تا، سمت اضافه
  و روش بستن را منتقل نمی‌کند. مدل واردشده عمداً این مقادیر را
  `UNSPECIFIED` نگه می‌دارد؛ اکنون هشدار صریحی اضافه شده تا چنین پنس‌هایی
  به‌اشتباه آماده ردیابی/بستن خودکار تلقی نشوند.
- محل چرت‌ها از نزدیک‌ترین لبه به‌دست می‌آید. پیش از این حتی اگر نقطه چرت
  فاصله زیادی از مرز داشت، بی‌هشدار به یک لبه تصویر می‌شد. اکنون فاصله تصویر
  محاسبه می‌شود و اگر بیش از ۰٫۰۵ سانتی‌متر باشد، هشدار بازبینی با شناسه قطعه
  و چرت ثبت می‌شود؛ داده اصلی JSON همچنان حفظ می‌شود و این آستانه صرفاً
  هشدار است، نه اصلاح خودکار یا اثبات صحت چرت.

برای این دو رفتار تست‌های مجزا افزوده شده‌اند. فایل‌های adapter و تست پس از
ثبت دوباره از GitHub خوانده و SHA آن‌ها بررسی شده است. اجرای موفق تست‌ها
تا زمان مشاهده نتیجه معتبر CI تأیید نمی‌شود.


## مانع هندسی بستن پنس در بلوک فعلی

بازبینی مستقیم `PatternDraftingEngine.bodyPiece` نشان داد که ساق‌های پنس
فعلی هنوز به‌عنوان نقاط مرزی ثبت نشده‌اند:

- مرز قطعه از یقه، سرشانه، حلقه، پهلو، پهلوی باسن، پایین و خط مرکز ساخته
  می‌شود؛ در این فهرست edge مرزی مستقلی برای خط کمر وجود ندارد.
- خط کمر با شناسه `$id-waistline` در `internalLines` ثبت شده است، نه در
  `edges`.
- ساق‌های پنس با مختصات محاسبه‌شده ساخته و در `PatternDart` نگهداری
  می‌شوند؛ محل آن‌ها به تقسیم edgeهای مرزی متصل نشده است.
- نوک و ساق‌های پنس جلو و پشت از ساخت‌های متفاوت به دست می‌آیند؛ بنابراین
  نمی‌توان یک فرض عمومی مبنی بر قرارگرفتن هر سه نقطه روی یک لبه را به هر دو
  مدل تعمیم داد.

در نتیجه، عملیات split روی edgeهای موجود به‌تنهایی برای بستن پنس کافی نیست.
ابتدا باید خط کمر به‌عنوان مرجع هندسی با محل تقاطع واقعی آن با مرزهای قطعه
مرتبط شود و قرارداد صریحی برای اتصال ساق‌ها، بازکردن برش از خط کمر تا نوک
پنس، و حفظ قطعه‌های مرزی تعریف شود. این تغییر نباید با جابه‌جایی نزدیک‌ترین
نقطه یا حدس‌زدن پارامتر Bézier انجام شود.

**تصمیم اجرایی:** فعلاً عملیات تغییردهنده outline پیاده‌سازی نمی‌شود؛
ابتدا مدل draft باید مرز کمر و نقاط اتصال پنس را صریح و قابل‌ردیابی کند.
این محدودیت از کد فعلی استخراج شده و به معنی تأیید نهایی روش ترسیم پنس
از نظر منبع خیاطی نیست.


## قرارداد اولیه اتصال صریح ساق پنس به مرز

در فایل PatternGeometry.kt اکنون PatternEdgeAnchor و
PatternDartBoundaryAnchorResolver اضافه شده‌اند:

- محل اتصال باید با edgeId، segmentIndex و پارامتر داخلی t مشخص شود.
- مختصات محل اتصال از همان segment با تقسیم دقیق Line/Bézier در پارامتر داده‌شده
  استخراج می‌شود؛ نزدیک‌ترین نقطه یا projection حدسی انجام نمی‌شود.
- محل متحرک باید با dart.legEnd و محل ثابت با dart.legStart در محدوده
  تلرانس منطبق باشد.
- شناسه لبه، شاخص segment، پارامتر، یکتایی پنس و فاصله دو محل اتصال کنترل می‌شوند.
- resolver فقط قرارداد اتصال را اعتبارسنجی می‌کند؛ هنوز هیچ edgeای را split،
  حذف یا جایگزین نمی‌کند و هیچ outline یا seam allowanceای را تغییر نمی‌دهد.

این قرارداد زیرساخت لازم برای مرحله بعد است، اما به‌تنهایی مشکل فعلی سه draft را
حل نمی‌کند؛ زیرا نقاط پنس آن‌ها هنوز به‌طور تضمین‌شده روی edgeهای مرزی قرار
نگرفته‌اند. گام بعدی همچنان باید تولید نقاط مرزی/خط کمر و اتصال مستند آن‌ها
به پارامترهای edge باشد، سپس عملیات اتمیک تغییر توپولوژی طراحی شود.


## اتصال ساق پنس به خط سازنده داخلی

چون دهانه پنس کمر در این بلوک‌ها روی خط سازنده داخلی قرار دارد و نه الزاماً
روی outline، قرارداد جداگانه‌ای با نام PatternInternalLineAnchor و
PatternDartInternalLineAnchorResolver اضافه شد:

- اتصال با شناسه خط، شماره segment و پارامتر دقیق t تعریف می‌شود.
- نقطه اتصال با درون‌یابی همان segment خط چندنقطه‌ای محاسبه می‌شود.
- شناسه خط باید با attachmentLineId خود پنس یکسان باشد.
- هر دو نقطه محاسبه‌شده باید با legStart و legEnd پنس در محدوده تلرانس منطبق باشند.
- انتخاب نزدیک‌ترین نقطه و جابه‌جایی خودکار ساق‌ها انجام نمی‌شود.

برای این قرارداد تست موفقیت و تست رد پارامتر/شناسه خط اشتباه اضافه شده است.
این مرحله همچنان فقط اتصال هندسی را اعتبارسنجی می‌کند و برش، چرخش یا تغییر
outline را اجرا نمی‌کند. همچنین وجود یک خط اتصال معتبر در نمونه تست به معنی
تأیید اتصال هندسی هر سه مدل واقعی نیست؛ این بررسی باید جداگانه روی خروجی
واقعی هر مدل انجام شود.


## ممیزی اتصال واقعی پنس در draft فعلی (بازبینی کد)

بازبینی مجدد PatternDraftingEngine.kt نشان داد که صرف داشتن
attachmentLineId برای تأیید اتصال کافی نیست:

- در پشت، back-waistline به‌صورت چندپاره B–J–M ذخیره می‌شود. ساق‌های پنس
  با waistlineYAt(...) تعریف می‌شوند و برای بازه B–J روی خط افقی قرار
  می‌گیرند؛ بنابراین اتصال پارامتری باید با segment صحیح B–J محاسبه و
  سپس با resolver کنترل شود.
- در جلو، خط پایه $id-waistline از B تا P ذخیره می‌شود، اما ساخت
  مستقل P–F نیز در front-waistline-p-f وجود دارد و نقطه F با
  waistY + 0.47625 ساخته می‌شود. ساق دیگر از frontWaistDartConstruction
  می‌آید. بنابراین نباید بدون بررسی مختصات نهایی فرض کرد هر دو ساق روی
  segment خط پایه B–P قرار دارند.
- attachmentLineId فعلی هر دو قطعه به $id-waistline اشاره می‌کند؛
  این شناسه به‌تنهایی اثبات نمی‌کند دو ساق روی همان خط سازنده ثبت‌شده‌اند.
- مدل فعلی هندسه پنس را صریحاً prototype/heuristic معرفی می‌کند و این
  وضعیت باید حفظ شود تا زمانی که هر دو ساق برای جلو و پشت با مختصات
  خروجی واقعی و روش منبع‌دار تأیید شوند.

تصمیم مهندسی: در این مرحله پارامتر t برای draft واقعی به‌صورت حدسی تولید
نمی‌شود و اتصال خودکار فعال نمی‌گردد. ابتدا باید خروجی واقعی سه مدل با
مقادیر اندازه‌گیری آزمون‌پذیر ارزیابی شود؛ سپس قرارداد داده پنس در صورت
نیاز از یک attachmentLineId واحد به دو مرجع مستقل ساق (legStart و legEnd)
ارتقا یابد. این کار از پذیرفتن اتصال هندسی نادرست جلوگیری می‌کند.


## آزمون اتصال صریح روی خروجی واقعی سه مدل

برای جلوگیری از باقی‌ماندن آزمون اتصال در حد نمونه مصنوعی، یک آزمون یکپارچه
در PatternDraftingEngineTest اضافه شد. این آزمون برای هر یک از مدل‌های
w_blouse، w_shirt و w_tunic، قطعات جلو و پشت را واقعاً از موتور draft می‌کند،
برای هر ساق پنس segment و پارامتر t را فقط در صورت انطباق هندسی دقیق با
خط سازنده پیدا می‌کند، و سپس هر دو مرجع را به
PatternDartInternalLineAnchorResolver می‌دهد.

آزمون در صورت نبود دقیقاً یک segment منطبق برای هر ساق، یا در صورت عدم
انطباق resolver با تلرانس 0.000001 سانتی‌متر، شکست می‌خورد. بنابراین
پارامترهای اتصال از روی حدس یا نزدیک‌ترین نقطه انتخاب نمی‌شوند.

این آزمون به سورس افزوده و از GitHub بازخوانی و تأیید شده است؛ اما در این
مرحله runner یا اجرای Gradle در دسترس/گزارش‌شده نیست. نتیجه اجرای آزمون
هنوز تأیید نشده و نباید موفق اعلام شود.


## اصلاح دامنه آزمون اتصال صریح

بازبینی دقیق ساختار ساخت پنس جلو نشان داد که ساق دوم جلو از
FrontWaistDartConstruction.pointR می‌آید؛ این نقطه لزوماً روی segment
خط پایه front-waistline (از B تا P) قرار نمی‌گیرد. بنابراین آزمون
یکپارچه اتصال صریح به‌درستی به قطعات پشت هر سه مدل محدود شد؛ این بخش
دارای ساق‌هایی است که طبق ساخت فعلی روی segment افقی B–J قرار می‌گیرند.

اتصال پنس جلو هنوز تأیید نشده است و نباید با آزمون پشت پوشش‌داده‌شده
فرض شود. برای جلو ابتدا باید مرجع هندسی واقعی F و R و مسیر صحیح دهانه
پنس در ساخت Fig. 4 تعیین شود؛ سپس یا attachment مستقل برای هر ساق
طراحی می‌شود یا خط سازنده مرجع اصلاح می‌شود. هیچ نقطه‌ای به خط پایه
B–P تحمیل نمی‌شود و هیچ مقدار t حدسی ثبت نمی‌شود.


## بررسی مجدد ارجاع پنس جلو در کد فعلی

در نسخه فعلی `PatternDraftingEngine.kt`، خروجی `FrontWaistDartConstruction.calculate`
شامل `pointQ` و `pointR` است. کد این نقاط را در خطوط داخلی مستقل
`front-waist-allocation-p-q` و `front-dart-equal-leg-k-r` ثبت می‌کند.
در عین حال، `PatternDart` هنوز `attachmentLineId = "front-waistline"`
دریافت می‌کند؛ درحالی‌که خط کمکی `front-waistline-p-f` نیز جداگانه ذخیره
می‌شود. بنابراین شناسه اتصال به‌تنهایی اثبات نمی‌کند که هر دو ساق پنس
روی یک خط مرجع واحد قرار گرفته‌اند.

نقطه شروع ساق اول پنس جلو در کد از مختصات
`(frontDartPlacement, waistY + 0.47625)` ساخته می‌شود و انتهای ساق دوم
از `pointR` می‌آید. پیش از تغییر قرارداد داده، باید پیاده‌سازی
`FrontWaistDartConstruction.calculate` و روابط هندسی F/P/Q/R از همان
نسخه شاخه بررسی و با شکل منبع تطبیق داده شوند. در این مرحله هیچ
`attachmentLineId` یا مختصات جدیدی حدس زده نمی‌شود.

**تصمیم مهندسی:** فعلاً resolver پنس داخلی و عملیات close-dart به
پنس جلو تعمیم داده نشوند. ابتدا قرارداد هندسی و مدل attachment باید
صریحاً مشخص شود؛ سپس آزمون اتصال واقعی برای هر دو ساق نوشته شود.


## استخراج مستقیم فرمول F/P/Q/R از پیاده‌سازی شاخه

تعریف واقعی `FrontWaistDartConstruction` در فایل
`PatternGeometry.kt` (نه در فایل مستقل) قرار دارد. پیاده‌سازی و آزمون‌های
فعلی این روابط را اعمال می‌کنند:

- `BF = distance(B, F)`
- `PQ = frontWaistArcCm + 0.635 cm - BF` (یک‌چهارم اینچ ease)
- `Q` روی پاره‌خط `P–F` قرار می‌گیرد، در فاصله `PQ` از `P`.
- `KF = distance(K, F)`
- `R` روی امتداد شعاعی `K–Q` قرار می‌گیرد، طوری که `KR = KF`.

در نتیجه، `R = K + (Q-K) * (KF/KQ)`. تابع وجود `Q` روی `P–F` و
برابری طول‌های `KF` و `KR` را کنترل می‌کند؛ اما هیچ قیدی در آن وجود ندارد
که `F` یا `R` را روی خط داخلی `front-waistline` قرار دهد.

### شکاف اتصال که اکنون دقیقاً قابل بازتولید است

در `PatternDraftingEngine.kt`:
- `front-waistline` از `B=(0, waistY)` تا `P` تعریف می‌شود.
- `front-waistline-p-f` به‌عنوان خط ساخت مستقل از `P` تا
  `F=(frontDartPlacement, waistY + 0.47625)` ذخیره می‌شود.
- ساق‌های پنس نهایی از apex به `F` و `R` می‌روند.
- با این حال `PatternDart.attachmentLineId` برابر شناسه
  `front-waistline` است.

بنابراین، قرارداد داده فعلی ادعا می‌کند پنس به خط B–P متصل است، ولی
کد هیچ اثباتی برای انطباق دو نقطه انتهایی ساق با آن خط ندارد؛ F حتی
به‌صراحت روی خط ساخت P–F با جابه‌جایی عمودی 0.47625 cm ساخته می‌شود.
آزمون‌های موجود فقط فاصله P–Q و برابری KF/KR را می‌سنجند و اتصال F/R
به مرز یا خط داخلی را نمی‌آزمایند.

**اقدام ایمن بعدی:** آزمون اتصال پنس جلو باید قبل از تغییر مدل نوشته شود
و روشن کند آیا F/R باید به‌عنوان نقاط اتصال روی مرز، روی خط ساخت مستقل،
یا با یک قرارداد دو-attachment ثبت شوند. تا تعیین این موضوع، استفاده از
`PatternDartInternalLineAnchorResolver` با یک `attachmentLineId`
مشترک برای پنس جلو و اجرای close-dart ممنوع می‌ماند. فرمول‌های بالا
صرفاً روابط پیاده‌سازی فعلی‌اند و تأیید مستقل صحت الگوسازی منبع محسوب
نمی‌شوند.


## اصلاح ایمنی قرارداد اتصال پنس جلو در خروجی موتور

پس از استخراج فرمول‌ها، ادعای اتصال پنس جلو به `front-waistline` از خروجی حذف شد:
`PatternDart.attachmentLineId` برای قطعه جلو اکنون `null` است؛ پنس پشت همچنان
به `back-waistline` متصل می‌ماند، چون آزمون اتصال دقیق آن را تأیید می‌کند.
این تغییر مختصات، اندازه‌ها، ساق‌ها یا فرمول‌های الگو را دست‌کاری نمی‌کند؛ فقط
از انتشار یک شناسه اتصال اثبات‌نشده جلوگیری می‌کند.

آزمون‌های سه مدل پایه اکنون صریحاً انتظار دارند اتصال جلو حل‌نشده/بدون شناسه
باشد و اتصال پشت همچنان قابل حل و دقیق بماند. آزمون قدیمی که مختصات Y ساق‌های
جلو را با برون‌یابی روی خط کمر مقایسه می‌کرد حذف شد؛ برابری Y به‌تنهایی ثابت
نمی‌کند نقطه روی segment محدود خط قرار دارد و می‌تواند امتداد نامحدود خط را
به‌اشتباه به‌عنوان اتصال بپذیرد.

این تغییر عمداً موتور بستن پنس جلو را فعال نمی‌کند. مرحله بعد باید یک قرارداد
دو-اتصالی یا هندسه مرجع صحیح را با منبع و آزمون نقطه-روی-segment اثبات کند.
تست‌های جدید هنوز نیازمند اجرای Gradle/CI هستند.


## ثبت مسیر ساخت K–Q برای ممیزی مستقل پنس جلو

موتور اکنون خط داخلی کمکی `front-waist-dart-k-q` را از نقطه K تا Q
در Pattern IR نگه می‌دارد. این خط فقط مرجع ساخت محاسبه R است و **خط اتصال
به مرز، خط دوخت یا attachment پنس محسوب نمی‌شود**.

آزمون `frontDartApexAndFinalLegsFollowTheFigureFourConstruction` برای هر
سه مدل پایه علاوه بر تطبیق ساق‌های نهایی با F و R، اکنون کنترل می‌کند که:
- نقطه آغاز K–Q همان نقطه K باشد.
- بردار K–R با K–Q هم‌خط باشد.
- تصویر برداری K–R روی جهت مثبت K–Q قرار گیرد؛ قرارگرفتن روی امتداد معکوس پذیرفته نیست.
- طول K–R با K–F برابر باشد.

این کنترل، رابطه ساختی R را در خروجی قابل ممیزی می‌کند؛ اما هنوز ثابت نمی‌کند
F و R روی مرز قطعه یا مسیر دوخت قرار دارند. بنابراین `attachmentLineId`
جلو عمداً `null` باقی می‌ماند و عملیات بستن پنس فعال نمی‌شود.



## ممیزی توپولوژی واقعی قطعه جلو پس از ثبت K–Q

بازخوانی مجدد سازنده `bodyPiece` و فهرست `edges` نشان داد یک تمایز
مهم باید در مرحله طراحی اتصال حفظ شود:

- مرز واقعی قطعه جلو از edgeهای یقه، سرشانه، حلقه، پهلو، پهلوی باسن،
  پایین و مرکز تشکیل می‌شود؛ edge مستقلی با شناسه خط کمر در `edges`
  وجود ندارد.
- `front-waistline` فقط یک `PatternInternalLine` از B تا P است.
  بنابراین اتصال پنس به آن، اتصال به خط سازنده داخلی است و نه اتصال
  به outline یا مرز برش.
- `front-waistline-p-f` یک خط داخلی مستقل از P تا F است؛ F انتهای
  همین خط است، نه نقطه‌ای که کد آن را از تقاطع با B–P به دست آورده باشد.
- Q روی segment محدود P–F محاسبه می‌شود؛ K–Q نیز راهنمای ساخت R است.
  R با فاصله‌گذاری روی نیم‌خط K→Q ساخته می‌شود. در این مرحله هیچ
  تقاطع/پارامتر صریحی برای R روی B–P یا P–F تعریف نشده است.
- ساق‌های نهایی پنس از apex به F و R هستند؛ هیچ‌یک از این روابط به‌تنهایی
  ثابت نمی‌کند هر دو انتهای ساق روی یک خط اتصال مشترک قرار دارند.

### نتیجه اجرایی

مدل فعلی `PatternDartInternalLineAnchorResolver` عمداً هر دو ساق را به
یک `attachmentLineId` مشترک مقید می‌کند؛ پس برای پنس جلو قابل استفاده
نیست، مگر آنکه منبع روش و مختصات خروجی ثابت کنند هر دو ساق روی همان
خط و segmentهای محدود آن قرار می‌گیرند. resolver مرزی نیز راه‌حل این
مسئله نیست، چون خط کمر فعلاً edge مرزی نیست.

گام بعدی باید با داده‌های واقعی سه مدل، فاصله نقطه‌ای F و R تا segmentهای
محدود B–P و P–F را جداگانه محاسبه و گزارش کند؛ نزدیک‌ترین نقطه فقط
برای تشخیص/گزارش مجاز است، نه برای ساخت anchor. اگر منبع نشان دهد دو
ساق روی دو مرجع متفاوت قرار می‌گیرند، قرارداد داده باید برای هر ساق
مرجع مستقل داشته باشد. اگر یکی از نقاط خارج از هر دو segment باشد،
ابتدا خود روش ساخت/خط مرجع باید با منبع خیاطی روشن شود؛ افزودن دو
attachment به‌تنهایی خطای هندسی را حل نمی‌کند.

تا آن زمان، `attachmentLineId = null` برای جلو، عدم اجرای close-dart،
و عدم تغییر outline/زاپاس/چرت‌ها تصمیم ایمن باقی می‌ماند. این ممیزی
گزارش توپولوژی کد فعلی است و صحت منبعی فرمول Fig. 4 را تأیید نمی‌کند.


## تطبیق دوباره پنس جلو با دستورهای متوالی شکل‌های ۳ و ۴ آرمسترانگ

برای جلوگیری از تفسیر جداافتاده شکل ۴، متن دستورهای شکل ۳ و شکل ۴
از فصل سوم، صفحه چاپی ۴۱، پشت سر هم بررسی شد
(*Patternmaking for Fashion Design*, Helen Joseph-Armstrong,
5th edition, Pearson/Prentice Hall, 2010).

ترتیب منبع چنین است:
1. در شکل ۳ خط ساخت P–F رسم می‌شود.
2. در شکل ۴ فاصله P–Q از قوس کمر شماره ۱۹، به‌علاوه ۱/۴ اینچ ease،
   منهای B–F محاسبه می‌شود.
3. ساق K–F اندازه‌گیری می‌شود؛ ساق دوم از K در امتداد Q رسم و با همان
   طول تعیین می‌شود تا R به دست آید.
4. رأس پنس ۵/۸ اینچ از نقطه سینه جابه‌جا و ساق‌های نهایی از رأس جدید
   به F و R بازترسیم می‌شوند.
5. خط کمر نهایی به‌صورت دو منحنی ملایم B–F و R–P رسم می‌شود.

بنابراین Q در امتداد خط ساخت P–F شکل ۳ قرار می‌گیرد؛ پیاده‌سازی فعلی
که Q را با نسبت طولی روی segment محدود P–F می‌سازد، با ترتیب این دو
شکل سازگار است. اختلافی که در بازبینی اولیه مطرح شده بود، پس از خواندن
متوالی دستورها تأیید نشد.

### آزمون تکمیلی

آزمون `frontDartApexAndFinalLegsFollowTheFigureFourConstruction`
برای هر سه مدل پایه اکنون علاوه بر هم‌خطی K–Q–R، موارد زیر را نیز
بررسی می‌کند:
- Q روی segment محدود P–F باشد، نه امتداد نامحدود آن.
- Q و خط P–Q نقطه شروع مشترک P داشته باشند.
- فاصله P–Q با قوس کمر + ۱/۴ اینچ ease − فاصله B–F منطبق باشد.

### مانع واقعی باقی‌مانده

منبع دو مسیر نهایی جداگانه B–F و R–P را با انحنای ملایم مشخص می‌کند.
در مدل فعلی `PatternInternalLine` فقط فهرست نقاط خطی دارد و
`front-waistline` همچنان یک خط B–P است؛ مسیرهای نهایی منحنی B–F و
R–P هنوز در سند الگو ساخته نشده‌اند. در نتیجه:
- F و R نباید به‌زور به یک خط داخلی مشترک متصل شوند.
- `attachmentLineId = null` برای پنس جلو همچنان تصمیم درست است.
- resolver تک‌خطی فعلی برای این دو مسیر جدا کافی نیست.
- پیش از close-dart باید نمایش مسیر منحنی داخلی و قرارداد دو مرجع اتصال
  با هندسه و آزمون مستقل تکمیل شود.

این بخش فقط تطبیق دستورهای منبع و ثبت شکاف پیاده‌سازی است؛ شکل منحنی
یا نقاط کنترل آن حدس زده نشده و هیچ تغییر مختصات/فرمولی در موتور اعمال نشده است.


## زیرساخت مسیر داخلی منحنی و اتصال مستقل ساق‌ها

برای رفع محدودیت `PatternInternalLine` بدون تغییر هندسه فعلی قطعات،
نوع افزایشی `PatternInternalPath` اضافه شد. این نوع از فهرست جهت‌دار
`PatternSegment` تشکیل می‌شود و می‌تواند Line یا CubicBezierهای
پیوسته را نگه دارد. فیلد `internalPaths` در انتهای سازنده
`PatternPieceGeometry` و با مقدار پیش‌فرض خالی افزوده شده تا فراخوانی‌های
قدیمی سازنده از نظر ترتیب آرگومان‌ها نشکنند.

همچنین:
- `PatternInternalPathAnchor` مرجع صریح مسیر، شماره segment و پارامتر t است.
- `PatternDartInternalPathAnchorResolver` هر ساق را مستقل روی مسیر خودش
  ارزیابی می‌کند؛ دو ساق دیگر مجبور به استفاده از یک شناسه مشترک نیستند.
- ارزیابی نقطه روی منحنی با `PatternSegmentOperations.splitAt` انجام
  می‌شود؛ projection یا نزدیک‌ترین نقطه‌سازی وجود ندارد.
- اعتبارسنجی سند، شناسه تکراری، مسیر خالی، مختصات نامعتبر، خط صفرطول
  و ناپیوستگی segmentهای مسیر داخلی را گزارش می‌کند.

### حدود این تغییر

این commit فقط قابلیت مدل‌سازی و اعتبارسنجی مسیرهای داخلی منحنی را فراهم
می‌کند. هیچ نقطه کنترل یا شکل منحنی برای کمر جلو تولید نشده است؛ چون
منبع فقط «منحنی ملایم» را تعیین می‌کند و نقاط کنترل/شرط مماس عددی در
داده‌های فعلی تثبیت نشده‌اند. همچنین مسیرهای جدید هنوز به renderer،
خروجی فایل یا تولید الگوی سه مدل وصل نشده‌اند. پس این زیرساخت به‌تنهایی
اثبات اتصال F و R به منحنی‌های واقعی نیست و close-dart همچنان غیرفعال است.

آزمون‌های افزوده:
- دو ساق پنس به دو منحنی مکعبی مستقل با پارامترهای معلوم متصل می‌شوند.
- پارامتر خارج از بازه و شناسه مسیر ناموجود رد می‌شوند.
- سند دارای segmentهای ناپیوسته یا شناسه مسیر تکراری نامعتبر شناخته می‌شود.

اجرای Gradle هنوز جداگانه لازم است؛ وجود این آزمون‌ها به‌معنی اجرای موفق آن‌ها نیست.


### ذخیره‌سازی پایدار anchorها در خود پنس

در بازبینی تکمیلی، مرجع‌های مستقل از حالت صرفاً ورودی resolver به
داده پایدار منتقل شدند:
- `PatternDartInternalPathAnchorPair` جفت anchor ساق اول و دوم را نگه می‌دارد.
- `PatternDart.internalPathAnchors` این جفت را همراه پنس ذخیره می‌کند
  و برای سازگاری با پنس‌های قدیمی مقدار پیش‌فرض آن `null` است.
- `TailorPatternDocument.validate()` در صورت وجود این جفت، resolver را
  اجرا می‌کند و هر اتصال نامنطبق را به‌عنوان خطای اعتبارسنجی گزارش می‌دهد.

آزمون مثبت اکنون علاوه بر محاسبه نقطه روی دو منحنی مستقل، ذخیره anchorها
در مدل پنس و عبور سند از اعتبارسنجی را هم کنترل می‌کند. آزمون‌های منفی
پارامتر مرزی نامعتبر و مسیر ناموجود را رد می‌کنند.

این مدل هنوز روی الگوهای واقعی سه مدل مقداردهی نشده است؛ هیچ anchor
تولیدی برای F/R حدس زده نشده و attachment خطی قدیمی هم تغییر نکرده است.

### اتصال مسیرهای داخلی به پیش‌نمایش SVG

در commitهای بعدی، مسیرهای داخلی منحنی به `PatternSvgRenderer` متصل شدند:
- هر `PatternInternalPath` به‌صورت یک SVG path مستقل با شناسه
  `data-internal-path` رسم می‌شود.
- segmentهای Line و CubicBezier به‌ترتیب به دستورهای L و C تبدیل می‌شوند؛
  مختصات کنترل Bézier عیناً حفظ می‌شوند و مسیر به‌صورت polyline تخت نمی‌شود.
- `PatternGeometryMetrics.pieceBoundsCm()` اکنون مسیرهای داخلی را نیز
  در محاسبه محدوده قطعه لحاظ می‌کند تا مسیر بیرون از مرز اصلی از viewBox
  و ابعاد سند SVG حذف نشود.
- آزمون رندر، مسیر مرکب Bézier + Line را در مختصات خارج از محدوده مرز
  قطعه می‌سازد و هم خروجی SVG و هم افزایش عرض سند را کنترل می‌کند.

این اتصال فقط برای پیش‌نمایش SVG است؛ هنوز serializer پایدار و round-trip
برای `internalPaths` و `internalPathAnchors` تعریف نشده و این مسیرها در
الگوهای واقعی سه مدل نیز مقداردهی نشده‌اند. آزمون افزوده شده اما اجرای
Gradle آن تا زمان ثبت نتیجه معتبر CI تأیید نشده است.

## ذخیره‌سازی نسخه‌دار کامل سند هندسی

قالب مستقل `tailorpro-pattern-document` نسخه ۲ و `PatternDocumentJsonCodec` اضافه شد؛ واردکننده `tailorpro/1` بدون تغییر باقی مانده است.
- سند کامل شامل metadata، قطعات، لبه‌ها، زاپاس هر لبه، پنس‌ها و semantics تا، خطوط داخلی، علامت‌ها، grainline، برچسب برش، مسیرهای داخلی Line/Bézier، anchor مستقل هر ساق، seam pair و seam join ذخیره و بازیابی می‌شود.
- واحد مختصات در قالب صریحاً cm است و نوع segment و ترتیب segmentها حفظ می‌شود؛ هیچ نمونه‌برداری یا تخت‌کردن منحنی در serialization انجام نمی‌شود.
- نسخه یا نوع segment ناشناخته، عدد غیرمحدود، enum ناشناخته و ساختارهای ناقص رد می‌شوند تا داده هندسی بی‌صدا حذف نشود.
- آزمون round-trip برابری کامل data class سند را همراه مسیر Bézier، anchorهای دو ساق، زاپاس، notch، grainline و اتصال درز کنترل می‌کند؛ آزمون‌های منفی نسخه، segment و مختصات نامعتبر را رد می‌کنند.

این codec در این مرحله یک API مستقل برای ذخیره/بازیابی است؛ هنوز به مخزن پایدار محلی/دیتابیس یا جریان export/import رابط کاربری متصل نشده است. آزمون‌های Gradle باید در CI اجرا شوند و صرف وجود تست، نتیجه اجرای موفق نیست.

### اتصال قالب نسخه ۲ به رکوردهای پایدار دیتابیس

پس از ایجاد codec، مسیر ذخیره‌سازی `pattern_documents` نیز بازبینی شد. جدول موجود از قبل JSON سند را در `source_json` نگه می‌داشت، اما اعتبارسنجی آن فقط قالب legacy/1 را می‌پذیرفت.
- `PatternDocumentJsonCodec.validateForRecord()` اکنون قالب کامل نسخه ۲ را decode و اعتبارسنجی می‌کند و تطابق `garmentId` و `revision` سند با رکورد را اجباری می‌سازد.
- قالب `tailorpro/1` همچنان از همان importer قبلی عبور می‌کند؛ رکوردهای موجود و مسیر قدیمی حذف یا تبدیل اجباری نشده‌اند.
- عملیات ساخت پیش‌نویس، به‌روزرسانی نسخه و نهایی‌سازی رکورد دیتابیس از validator مشترک استفاده می‌کنند. در به‌روزرسانی نسخه ۲، JSON ارسالی باید revision جدید را داشته باشد.
- آزمون‌های validator تطابق نسخه و مدل لباس را کنترل می‌کنند.

این اتصال، API دیتابیس موجود را قادر می‌کند سند کامل نسخه ۲ را در `source_json` ذخیره کند؛ رابط کاربری هنوز تولید و ارسال سند نسخه ۲ را انجام نمی‌دهد. تست instrumentation دیتابیس و اجرای Gradle همچنان لازم است.


## اتصال بازه دهانه پنس به ترتیب واقعی ساق‌ها

در موتور هندسی، `PatternDartBoundaryIntervalResolver` اکنون پس از اعتبارسنجی anchorهای صریح روی ساق متحرک و ثابت همان پنس، ترتیب پارامتری آن‌ها را روی لبه بررسی می‌کند. بازه دهانه بدون فرض ثابت بودن جهت ساق‌ها از `PatternEdgeIntervalOperations.splitBetween` استخراج می‌شود. فیلد `intervalRunsFixedToMoving` مشخص می‌کند جهت بازه استخراج‌شده از ساق ثابت به متحرک است یا برعکس.

این اصلاح از رد اشتباه پنس‌هایی جلوگیری می‌کند که ترتیب هندسی ساق‌هایشان روی مسیر لبه معکوس است. تقسیم همچنان دقیق و مبتنی بر De Casteljau است و زاپاس دوخت هر سه بخش از لبه منبع حفظ می‌شود.

آزمون‌های جدید:
- تطبیق هر دو ساق با anchorهای مرزی همان پنس
- رد anchor نامنطبق با ساق
- پشتیبانی از حالتی که ساق متحرک پیش از ساق ثابت در جهت لبه قرار دارد

محدودیت: این قابلیت فقط بازه دهانه را استخراج می‌کند؛ هنوز عملیات اتمیک تغییر توپولوژی قطعه، تا صلب، جایگزینی outline و trueing منحنی کمر را انجام نمی‌دهد. آزمون‌های جدید در سورس ثبت شده‌اند، اما اجرای Gradle برای این commit تأیید نشده است.

## تبدیل صلب یکپارچه برای اجزای قطعه

برای اینکه جابه‌جایی/چرخش یک قطعه پس از جداسازی توپولوژیک، فقط outline را تغییر ندهد و اجزای وابسته از مختصات قدیمی جا نمانند، `PatternPieceRigidTransformOperations.transform()` افزوده شد.

این عملیات تبدیل صلب دوبعدی موجود (`PatternRigidTransform2D`) را به موارد زیر اعمال می‌کند:
- تمام segmentهای مرزی، شامل هر چهار نقطه هر CubicBezier؛
- رأس و دو ساق پنس؛
- نقاط خطوط داخلی و segmentهای مسیرهای داخلی؛
- دو انتهای grainline.

شناسه‌ها، زاپاس هر لبه، شناسه/offset چرت‌ها، برچسب برش، anchorهای پارامتری و metadata حفظ می‌شوند؛ زیرا تبدیل صلب، طول و پارامتر موضعی روی همان edge/path را تغییر نمی‌دهد. ارجاع‌های seam pair/join در سطح سند باقی می‌مانند و این تابع عمداً سند یا قطعات دیگر را mutate نمی‌کند.

### آزمون و محدوده

آزمون `rigidPieceTransformMovesEveryGeometricLayerAndPreservesMetadata` چرخش ۹۰ درجه همراه انتقال را روی قطعه مصنوعی بررسی می‌کند؛ مختصات endpoint و control point منحنی، ساق‌های پنس، خطوط داخلی، grainline، زاپاس، notch و metadata کنترل می‌شوند.

متد `PatternDartFoldTransform.asRigidTransform()` نیز تبدیل محلیِ تا حول رأس پنس را به یک `PatternRigidTransform2D` معادل تبدیل می‌کند؛ انتقال جبرانی طوری محاسبه می‌شود که رأس پنس ثابت بماند و ساق متحرک روی ساق ثابت قرار گیرد. آزمون `dartFoldRigidTransformMatchesPointAndBezierFold` برابری تبدیل نقطه و control pointهای Bézier را با مسیر قبلی fold بررسی می‌کند.

این primitive فقط تبدیل کل قطعه را انجام می‌دهد. انتخاب زیرمجموعه متحرک یک پنس، استخراج و حذف دهانه، جهت‌گذاری صحیح مسیر مرزی، اتصال outline و به‌روزرسانی seam references هنوز پیاده‌سازی نشده‌اند. بنابراین این تغییر close-dart نیست و نباید برای تولید قطعه آماده برش استفاده شود. اجرای Gradle نیز تا زمان مشاهده نتیجه معتبر build/test تأیید نشده است.

## نرمال‌سازی جهت دهانه پنس مستقل از ترتیب ساق‌ها

`PatternDartBoundaryIntervalResolver` پیش‌تر بازه دهانه را با ترتیب پارامتری صعودی روی لبه استخراج می‌کرد و جهت واقعی را در `intervalRunsFixedToMoving` نگه می‌داشت. برای جلوگیری از استفاده اشتباه این مسیر در مراحل بعدی، دو دسترسی جهت‌دار به `PatternDartBoundaryInterval` افزوده شد:
- `openingSegmentsFixedToMoving()` همیشه مسیر را از ساق ثابت به ساق متحرک ارائه می‌کند.
- `openingSegmentsMovingToFixed()` همان مسیر را در جهت معکوس ارائه می‌کند.

در حالت معکوس، از `PatternSegmentOperations.reversed()` استفاده می‌شود؛ بنابراین ترتیب segmentها و جهت هر segment برمی‌گردد و در Bézier، دو نقطه کنترل نیز با ترتیب درست جابه‌جا می‌شوند. هیچ نمونه‌برداری یا تقریب منحنی انجام نمی‌شود.

آزمون‌های resolver در هر دو ترتیب ساق ثابت/متحرک اکنون ابتدا و انتهای هر دو جهت نرمال‌شده را کنترل می‌کنند.

این تغییر فقط قرارداد جهت مسیر دهانه را قطعی می‌کند. انتخاب مسیر پیرامونی متحرک/ثابت، تعیین مرز ناحیه‌ای که باید بچرخد، حذف دهانه از outline و بازسازی توپولوژی هنوز انجام نشده است؛ پس close-dart و خروجی آماده برش همچنان وجود ندارد. اجرای Gradle باید جداگانه تأیید شود.

## سنجش پیوستگی مماس در محل بسته‌شدن نظری پنس

`PatternDartFoldedSeam` اکنون تعداد قطعات مسیر متحرکِ تاخورده را نگه می‌دارد تا مرز میان مسیر متحرک و ثابت بدون حدس قابل شناسایی باشد. `PatternDartSeamJoinAnalyzer` مشتق انتهایی segment متحرک و مشتق ابتدایی segment ثابت را محاسبه می‌کند و زاویه چرخش علامت‌دار و قدرمطلق آن را برمی‌گرداند.

- برای Line، بردار مماس از اختلاف دو انتهای segment به دست می‌آید.
- برای Cubic Bézier، مماس انتهایی از `end - control2` و مماس ابتدایی از `control1 - start` محاسبه می‌شود؛ ضریب ۳ در زاویه اثری ندارد.
- مماس صفر، مرز قطعات نامعتبر یا اتصال ناهماهنگ با `foldJoin` رد می‌شود.
- `isTangentContinuous` فقط زاویه را با تلرانس زاویه‌ای قابل تنظیم مقایسه می‌کند.

این analyzer صرفاً تشخیصی است: منحنی را جابه‌جا، صاف یا true نمی‌کند و هیچ تضمینی برای آماده‌بودن درز برش صادر نمی‌کند. آزمون‌ها حالت مماس هم‌جهت، شکست ۹۰ درجه و مماس/شاخص اتصال نامعتبر را پوشش می‌دهند.

هنوز تبدیل این seam trace به outline نهایی قطعه، remap کردن notchها و anchorها، و بازسازی زاپاس دوخت پیاده‌سازی نشده است؛ بنابراین close-dart کامل و cut-ready همچنان باقی است.


## پیش‌بررسی توپولوژی مرز قطعه برای عملیات بستن پنس

`PatternBoundaryTopologyAnalyzer` به‌عنوان پیش‌نیاز مستقل عملیات تغییر توپولوژی اضافه شد.
این تحلیل‌گر ترتیب edgeها را دقیقاً همان‌طور که در سند آمده مصرف می‌کند و هیچ
مرتب‌سازی، snap یا اصلاح خودکاری انجام نمی‌دهد. موارد زیر را بررسی می‌کند:

- خالی نبودن مسیر و segmentهای هر edge؛
- یکتایی شناسه edgeها؛
- محدود بودن مختصات endpointها و control pointهای Bézier؛
- پیوستگی segmentهای داخل هر edge و پیوستگی edgeهای متوالی؛
- بسته‌شدن انتهای آخرین edge به ابتدای نخستین edge؛
- معتبر بودن زاپاس دوخت هر edge.

سه آزمون مصنوعی، مرز بسته ترکیبی Line/Bézier، مسیر باز/ناپیوسته، و شناسه
تکراری همراه زاپاس نامعتبر را پوشش می‌دهند.

**محدودیت مهم:** این تحلیل‌گر فقط پیوستگی و بسته‌بودن ترتیبی را می‌سنجد؛
خودتقاطع، جهت ساعت‌گرد/پادساعت‌گرد، محصوربودن سطح، remap کردن notch و
anchorها، یا صحت درز پس از تا را اثبات نمی‌کند. بنابراین به‌تنهایی مجوز
close-dart یا اعلام الگو به‌عنوان آماده برش نیست. اجرای Gradle هنوز باید
از طریق CI یا محیط ساخت واقعی تأیید شود.


## درگاه پیش‌بررسی مرز کامل برای بستن پنس

PatternDartClosurePreflight به‌عنوان درگاه محافظ قبل از resolver محلی دهانه اضافه شد. این درگاه ابتدا تمام مرز قطعه را با PatternBoundaryTopologyAnalyzer بررسی می‌کند؛ اگر ترتیب مرز بسته و پیوسته نباشد، هیچ بازه‌ای استخراج نمی‌شود. فقط پس از عبور توپولوژی، anchorهای صریح ساق متحرک و ثابت به resolver بازه تحویل داده می‌شوند.

- نتیجه شامل تحلیل توپولوژی، بازه دهانه و فهرست خطاهاست.
- قطعه باز یا ناپیوسته پیش از تطبیق ساق‌ها رد می‌شود.
- resolver سطح پایین قبلی همچنان مستقل باقی مانده و برای کاربردهای محلی روی یک لبه قابل استفاده است.
- آزمون مثبت قطعه مستطیلی بسته با anchorهای دقیق را می‌پذیرد؛ آزمون منفی قطعه باز را پیش از استخراج بازه رد می‌کند.

**محدوده صریح:** این درگاه فقط preflight است. انتخاب ناحیه متحرک، چرخش آن، حذف دهانه از outline، trueing، نگاشت notchها و anchorها، seam references و بازسازی زاپاس دوخت هنوز انجام نمی‌شود. isValid فقط معتبر بودن ورودی هندسی این مرحله را اعلام می‌کند و هرگز به‌معنی بسته‌شدن پنس یا آماده‌بودن قطعه برای برش نیست. آزمون‌های افزوده‌شده تا زمان اجرای Gradle/CI اجراشده محسوب نمی‌شوند.


## قرارداد طراحی بازسازی توپولوژیک مرز پس از تا

این بخش قرارداد پیاده‌سازی مرحله بعد را تثبیت می‌کند؛ **خودِ عملیات بستن پنس در این تغییر پیاده‌سازی نشده است**. دلیل این تفکیک آن است که مدل فعلی فقط محل دو ساق روی یک لبه را مشخص می‌کند و به‌تنهایی نمی‌گوید کدام کمان مرزی باید حرکت کند. انتخاب ضمنی یا حدس‌زدن این ناحیه می‌تواند سمت اشتباه قطعه را بچرخاند.

### قرارداد ورودی عملیات تک‌لبه‌ای

عملیات واقعی باید یک درخواست immutable و صریح دریافت کند که حداقل شامل این موارد باشد:

- شناسه قطعه و پنس؛
- شناسه لبه مرزی حامل هر دو ساق؛
- anchor دقیق ساق ثابت و متحرک (segment index و پارامتر t)؛
- شناسه‌های یکتای لبه‌های خروجی برای بخش قبل از دهانه، دهانه و بخش بعد از دهانه؛
- **انتخاب صریح کمان/ناحیه متحرک** در ترتیب پیمایش مرز؛
- سیاست حفظ یا حذف پنس در مدل خروجی، بدون حذف ضمنی سایر پنس‌ها؛
- تلرانس هندسی محدود و مثبت.

انتخاب ناحیه متحرک نباید از foldDirection یا excessSide به‌تنهایی استنتاج شود؛ این فیلدها جهت/روش تا را توصیف می‌کنند، نه توپولوژی اتصال ناحیه به مرز. اگر درخواست نتواند ناحیه متحرک و ثابت را به‌صورت یک تقسیم‌بندی پیوسته و بدون هم‌پوشانی مشخص کند، عملیات باید پیش از هر تغییر رد شود.

### ترتیب الگوریتم اتمیک

1. اعتبارسنجی کامل قطعه و مرز بسته، شناسه‌ها، anchorها، ساق‌ها، مختصات و زاپاس‌ها.
2. تقسیم دقیق لبه حامل ساق‌ها با De Casteljau؛ حفظ ترتیب و هندسه دقیق بخش‌های قبل/دهانه/بعد.
3. ساخت دو زنجیره جهت‌دار از مرز اصلی: زنجیره ثابت و زنجیره متحرک. هر segment باید دقیقاً در یک زنجیره باشد؛ دهانه بین ساق‌ها عضو هیچ‌یک از مرزهای نهایی نیست.
4. اعمال تبدیل صلب فقط به زنجیره متحرک و اجزای وابسته‌ای که مالکیت آن‌ها صریحاً به ناحیه متحرک متصل شده است. رأس پنس باید ثابت بماند و نقطه ساق متحرک پس از تا روی ساق ثابت قرار گیرد.
5. اتصال دو زنجیره در نقاط ساق، بدون snap خودکار یا جابه‌جایی پنهان نقاط کنترل. اختلاف اتصال بیش از تلرانس باعث رد عملیات می‌شود.
6. تولید مرز نهایی با ترتیب جهت‌دار و شناسه‌های جدید/حفظ‌شده قطعی؛ حذف بازه دهانه از outline و حذف یا ثبت وضعیت پنس بسته‌شده طبق سیاست درخواست.
7. نگاشت همه ارجاع‌های وابسته و اجرای اعتبارسنجی نهایی؛ فقط در صورت موفقیت همه مراحل، قطعه جدید برگردانده شود. ورودی اصلی هرگز mutate نمی‌شود.

### حفظ داده و ارجاع‌ها

- زاپاس دوخت باید از مالک هندسی منبع منتقل شود؛ تقسیم یک edge مقدار زاپاس را بین سه قطعه کپی می‌کند، اما این به‌تنهایی offset نهایی گوشه‌ها و محل اتصال جدید را حل نمی‌کند. در نسخه اول، اگر سیاست زاپاس در محل اتصال تعریف نشده باشد، عملیات باید نتیجه را «هندسه بسته‌شده بدون زاپاس نهایی» علامت بزند یا رد کند؛ نباید زاپاس را آماده برش جلوه دهد.
- چرت‌های متصل به edge باید با پارامتر طولی/هندسی به segment خروجی متناظر نگاشت شوند. حفظ offset قدیمی روی edge جدید بدون تبدیل، خطاست.
- anchorهای مسیر داخلی باید به مسیر و پارامتر جدید نگاشت شوند؛ اگر مسیر متحرک transform شده، نقطه و کنترل‌های آن نیز باید transform شوند.
- seam pair/joinهای سند باید پس از تغییر شناسه edgeها بازنویسی یا به‌عنوان ارجاع حل‌نشده گزارش شوند؛ تغییر صرف یک قطعه بدون بررسی سند کافی نیست.
- grainline، خطوط داخلی، برچسب برش، پنس‌های دیگر و metadata باید طبق مالکیت هندسی تعریف‌شده حفظ شوند. هیچ collectionای نباید بی‌صدا حذف شود.

### مرز نسخه اول و پنس جلوی چندمسیره

نسخه اول فقط پنس با دو anchor صریح روی **یک edge مرزی** را هدف می‌گیرد. پنس جلوی متصل به دو مسیر داخلی منحنی، عملیات مستقلی می‌خواهد: دو attachment مستقل با pathId/segmentIndex/t، تعیین زنجیره متحرک میان دو اتصال، تبدیل صلب مسیرهای متعلق به ناحیه، و بازسازی outline بدون جعل edge مرزی برای مسیرهای داخلی. resolver فعلی مسیر داخلی فقط محل اتصال ساق را ارزیابی می‌کند و مجوز ادغام آن دو مسیر با outline نیست.

### معیار پذیرش و تست

- حفظ دقیق شکل Bézierهای تقسیم‌شده پیش از تبدیل؛
- ثابت ماندن apex و ساق ثابت، و انطباق ساق متحرک تاخورده با ساق ثابت؛
- تبدیل فقط زنجیره متحرک؛ نقاط کنترل Bézier نیز باید تبدیل شوند؛
- بسته و پیوسته بودن مرز خروجی در هر دو جهت ترتیب ساق‌ها؛
- رد انتخاب ناحیه متحرک مبهم، هم‌پوشان، ناقص یا غیرپیوسته؛
- حفظ شناسه‌ها و داده‌های غیرمرتبط و نگاشت صریح داده‌های وابسته؛
- رد نتیجه‌ای که زاپاس، چرت یا seam reference آن قابل نگاشت معتبر نیست؛
- تست‌های مستقل برای Line و CubicBezier، تا مثبت/منفی، و عدم تغییر ورودی در شکست عملیات.

تا زمان پیاده‌سازی و اجرای این آزمون‌ها، مرحله «بازسازی مرز بسته» و تمام موارد وابسته همچنان باقی است. هیچ‌یک از این مشخصات، به‌تنهایی اجرای موفق تست یا آماده‌بودن الگو برای برش را ثابت نمی‌کند.


## تکمیل استخراج مسیرهای مکمل مرز پنس

در مرحلهٔ بعد از resolver زنجیرهٔ مرزی، کلاس‌های زیر به موتور هندسه افزوده شدند:

- `PatternBoundaryChainPartition`: نگهدارندهٔ دو مسیر هندسی متحرک و ثابت.
- `PatternBoundaryChainGeometryExtractor.partition(...)`: پس از اعتبارسنجی زنجیرهٔ صریح، مسیر متحرک و مسیر مکمل contour را با همان جهت پیمایش استخراج می‌کند.
- `PatternBoundaryChainGeometryExtractor.extract(...)`: برای سازگاری، استخراج مستقل مسیر متحرک را حفظ می‌کند.

### قرارداد هندسی

- هر دو مسیر در anchorهای ساق پنس به هم می‌رسند؛ مسیر متحرک از anchor متحرک به ثابت و مسیر مکمل از ثابت به متحرک پیمایش می‌شود.
- جهت FORWARD و REVERSE و حالت‌های same-edge مستقیم و wrap صریح پشتیبانی می‌شوند.
- Line و CubicBezier بدون flattening یا نمونه‌برداری استخراج می‌شوند؛ زیرمنحنی‌ها با De Casteljau حفظ می‌شوند.
- ترتیب شناسهٔ لبه‌های منبع برای هر مسیر در خروجی ثبت می‌شود.
- عملیات immutable است و هیچ مختصات، edge، dart یا metadata از قطعهٔ ورودی را تغییر نمی‌دهد.

### محدودیت‌های صریح

این قابلیت هنوز **تقسیم کامل PatternPieceGeometry یا بستن پنس نیست**. خروجی دو مسیر هندسی است، نه یک قطعهٔ جدید. Notch، internal line/path، grainline، label و seam reference هنوز remap نشده‌اند. بنابراین هیچ metadataای حذف یا جابه‌جا نمی‌شود و این خروجی به‌تنهایی برای برش یا تولید الگوی نهایی کافی نیست.

چهار تست جدید مسیرهای مکمل forward، reverse، same-edge مستقیم با مکمل wrap و same-edge wrap با مکمل مستقیم را پوشش می‌دهند. تا زمان اجرای Gradle یا CI، نتیجهٔ این تست‌ها اجراشده/موفق محسوب نمی‌شود.


## دروازهٔ محافظ metadata پیش از بستن پنس

کلاس‌های `PatternDartClosureMetadataPreflight` و `PatternDartClosureMetadataPreflightResult` اضافه شدند تا پیش از هر عملیات closure، وجود ارجاع‌های مکانی یا سندیِ بدون remapper را صریحاً گزارش کنند.

مواردی که فعلاً باعث توقف می‌شوند:

- `PatternNotch`: فاصلهٔ offset باید پس از تغییر طول/هندسهٔ لبه به anchor جدید نگاشت شود.
- `PatternInternalLine` و `PatternInternalPath`: هندسه و anchorهای وابسته هنوز remap نمی‌شوند.
- `PatternGrainline`: سیاست انتقال آن به ناحیهٔ ثابت/متحرک هنوز تعیین نشده است.
- پنس‌های دیگر در همان قطعه: موقعیت و ارجاع آن‌ها باید پس از تقسیم توپولوژیک دوباره تعیین شود.
- `PatternSeamPair` و `PatternSeamJoin`: ارجاع‌ها در سطح سند هستند و فقط remapper سندی می‌تواند آن‌ها را ایمن اصلاح کند.

برچسب قطعه (`PatternLabel`) فاقد مختصات مکانی است؛ در این preflight فقط به همان شکل حفظ و برگردانده می‌شود، نه اینکه موقعیت مکانی فرضی برای آن ساخته شود.

این preflight محافظه‌کارانه است: حتی اگر یک metadata در عمل روی بخش ثابت قرار گرفته باشد، تا وقتی نگاشت صریح و قابل اثبات وجود ندارد، اجازهٔ ادامه نمی‌دهد. دو تست جدید حالت بدون blocker و حالت وجود همهٔ blockerهای پشتیبانی‌نشده را پوشش می‌دهند. این قابلیت هنوز geometry را تغییر نمی‌دهد و جایگزین remapper نیست.

## نگاشت مالکیت دقیق segmentهای مرز به هندسه منبع

برای جلوگیری از گم‌شدن منشأ هندسه در استخراج مسیرهای مکمل، مدل
`PatternBoundarySegmentOwnership` اضافه شد. هر segment خروجی اکنون دقیقاً
یک رکورد مالکیت دارد که شامل این داده‌هاست:

- `sourceEdgeId`: شناسه لبه اصلی؛
- `sourceSegmentIndex`: شماره segment در همان لبه؛
- `sourceTStart` و `sourceTEnd`: بازه پارامتری دقیق در segment اصلی؛
- `traversalDirection`: جهت پیمایش خروجی نسبت به contour.

قرارداد پارامترها ثابت است: بازه همیشه در دستگاه پارامتری اصلی و به‌صورت
صعودی ذخیره می‌شود؛ جهت پیمایش جداگانه ثبت می‌شود. بنابراین در پیمایش معکوس
نیازی به تبدیل بازه به پارامترهای تقریبی یا معکوس‌سازی شناسه‌ها نیست.

مالکیت برای segmentهای کامل و بخش‌های بریده‌شده در ابتدا/انتهای مسیر تولید
می‌شود. بازه‌های جزئی از همان anchorهای معتبر و پارامترهای دقیق De Casteljau
می‌آیند؛ هیچ sampling یا projection انجام نمی‌شود. ترتیب رکوردها باید دقیقاً
با ترتیب segmentهای هندسی خروجی برابر باشد. سازندهٔ
`PatternBoundaryChainGeometry` این invariant را enforce می‌کند و اگر حتی
یک segment بدون مالکیت باشد، ساخت خروجی رد می‌شود.

آزمون‌های افزوده‌شده:
- بازهٔ منبع دقیق یک زیرمنحنی Bézier در پیمایش forward؛
- ترتیب مالکیت در پیمایش reverse با چند segment در یک لبه؛
- حفظ جهت reverse و بازه‌های پارامتری اصلی.

این تغییر فقط provenance هندسهٔ استخراج‌شده را اضافه می‌کند. هنوز remap کردن
Notchها، internal path anchors، خطوط داخلی، grainline، پنس‌های دیگر یا
ارجاعات seam انجام نشده است. همچنین هیچ مرز نهایی بازسازی یا تبدیلی روی
ناحیهٔ متحرک اعمال نشده؛ بنابراین این مرحله close-dart یا خروجی آماده برش
نیست. اجرای Gradle/CI باید جداگانه تأیید شود.

## تبدیل طول Notch به مالکیت پارامتریک منبع

مدل ذخیره‌سازی فعلی `PatternNotch(edgeId, offsetCm)` در این مرحله حفظ شد؛
Codec و داده‌های ذخیره‌شده تغییر نکردند. برای ورود به عملیات هندسی، سرویس
`PatternNotchSourceLocator` موقعیت طولی را به
`PatternNotchSourceLocation(edgeId, segmentIndex, t, offsetWithinSegmentCm)`
تبدیل می‌کند. وجود `segmentIndex` ضروری است، چون هر `PatternEdge` می‌تواند
چند segment داشته باشد و `t` بدون شماره segment مبهم است.

برای Line طول قوس مستقیماً از طول اقلیدسی و نسبت پارامتر محاسبه می‌شود.
برای Cubic Bézier، انتگرال سرعت مشتق منحنی با quadrature پنج‌نقطه‌ای
Gauss-Legendre و تقسیم تطبیقی بازه محاسبه می‌شود. خطای تخمینی با مقایسه
انتگرال یک بازه با مجموع دو نیم‌بازه کنترل و عمق بازگشت محدود می‌شود.
هیچ polyline flattening، fixed sampling یا جست‌وجوی نزدیک‌ترین نمونه‌ای
استفاده نمی‌شود.

معکوس طول قوس با Bisection ثابت‌تعداد (۶۴ تکرار) انجام می‌شود؛ بنابراین
به مشتق کوچک یا صفر وابسته نیست و برای منحنی‌های با سرعت موضعی نزدیک صفر
از Newton-Raphson خالص پایدارتر است. پارامتر نهایی در بازه اصلی منحنی
بازگردانده می‌شود تا بتوان آن را مستقیماً با De Casteljau split هماهنگ کرد.

قرارداد محل Notch روی چند segment:
- offset درون یک segment به همان `segmentIndex` و پارامتر `t` تبدیل می‌شود؛
- در مرز segmentها، مالکیت به segment بعدی داده می‌شود؛
- در انتهای کل edge، موقعیت به انتهای آخرین segment محدود می‌شود؛
- موقعیت خارج از طول edge بیش از tolerance رد می‌شود.

تست‌های افزوده‌شده:
- طول و معکوس پارامتر Line؛
- رفت‌وبرگشت طول قوس Cubic Bézier؛
- قرارداد مالکیت در مرز دو segment؛
- تبدیل offset روی Bézier بدون sampling.

این یک مالکیت پارامتریک موقت در لایه هندسه است، نه مهاجرت مدل دائمی
`PatternNotch`. هنوز هیچ remap پس از تغییر شناسه لبه یا closure انجام نشده؛
مرحله بعد باید انتقال مالکیت به `OnEdge` یا `OnSplitVertex` و سپس نگاشت
دقیق به segmentهای خروجی را طراحی کند. Codec عمداً دست‌نخورده باقی مانده است.

## انتقال مالکیت Notch هنگام تقسیم یک edge

مدل توپولوژیک موقت `PatternNotchOwnership` اضافه شد:
- `OnEdge(edgeId, segmentIndex, t)` برای موقعیت‌های داخل segmentهای خروجی؛
- `OnSplitVertex(sourceEdgeId, sourceSegmentIndex, sourceT, previousEdgeId, nextEdgeId)`
  برای Notch دقیقاً منطبق با یکی از دو رأس ایجادشده از split.

`PatternNotchSplitOwnershipResolver`، مالکیت پارامتریک منبع را با توجه به
دو anchor و نتیجهٔ `PatternEdgeIntervalOperations.splitBetween` به یکی از
سه edge خروجی منتقل می‌کند. تبدیل پارامترها از روابط affine دقیق تقسیم
De Casteljau می‌آید:
- بخش قبل از anchor اول: `t' = t / a`؛
- بخش بین دو anchor روی یک segment: `t' = (t-a)/(b-a)`؛
- نیمهٔ باقی‌ماندهٔ segment اول یا آخر: نسبت پارامتری متناظر با بازهٔ
  باقی‌مانده محاسبه می‌شود؛
- segmentهای کامل میانی فقط index جدید می‌گیرند و `t` آن‌ها تغییر نمی‌کند.

برای اطمینان از اینکه split ارسالی واقعاً متعلق به edge منبع است، resolver
خروجی سه‌گانه را با اجرای مجدد split از روی edge اصلی و همان anchorها
می‌سازد و برابری کامل داده‌ای segmentها را بررسی می‌کند؛ بنابراین حتی
تغییر نقاط کنترل Bézier با ثابت ماندن ابتدا و انتهای منحنی نیز پذیرفته
نمی‌شود. در صورت mismatch یا index نامعتبر، عملیات رد می‌شود.

اگر `t` دقیقاً برابر پارامتر anchor باشد، مالکیت به `OnSplitVertex`
تبدیل می‌شود و دو edge مجاور ثبت می‌شوند. اگر مقدار به anchor بسیار نزدیک
باشد ولی برابر نباشد، resolver آن را به رأس snap نمی‌کند و به‌جای حدس‌زدن،
عملیات را با خطای ambiguity رد می‌کند. تلرانس پیش‌فرض این بررسی
`1e-12` در فضای پارامتری است.

تست‌های افزوده‌شده:
- انتقال Notch به بخش قبل، بخش میانی و بخش بعد در edge چند-segment؛
- تبدیل هر دو محل دقیق split به رأس مشترک با edgeهای مجاور درست؛
- انتقال پارامتر در split تک-segment؛
- رد موقعیت نزدیک به split که دقیقاً روی آن نیست.

محدودیت مهم: این resolver خروجی هندسی و مالکیت را محاسبه می‌کند، اما هنوز
`PatternPieceGeometry.notches` یا Codec را تغییر نمی‌دهد. تبدیل مالکیت
پارامتریک به مدل ذخیره‌سازی دائمی و remap یکپارچهٔ تمام metadataها همچنان
مرحله‌ای جداگانه است. این قابلیت نیز به‌تنهایی Dart Closure نیست.

تست تکمیلی Bézier نیز بررسی می‌کند که پس از نگاشت پارامتر به segment
میانی، ارزیابی نقطهٔ منحنی در پارامتر جدید با نقطهٔ همان منحنی منبع
منطبق بماند. یک تست منفی نیز split ساخته‌شده از Bézier دیگری با ابتدا و انتهای یکسان
اما نقاط کنترل متفاوت را به resolver می‌دهد تا provenance کامل هندسه بررسی شود.

## انتقال گروهی و اتمیک Notchهای یک edge

`PatternNotchBatchOwnershipResolver` تمام Notchهایی را که در یک
`PatternPieceGeometry` به edge منبع اشاره می‌کنند، یک‌جا resolve می‌کند.
برای هر Notch، شناسه، offset ذخیره‌شده، موقعیت پارامتریک منبع و مالکیت خروجی
در `PatternNotchBatchOwnershipEntry` نگهداری می‌شود.

قواعد ایمنی:
- edge منبع باید دقیقاً یک‌بار در قطعه موجود باشد؛ حتی batch خالی نیز باید anchorها و هندسه split را اعتبارسنجی کند؛
- شناسه‌های سه edge خروجی باید یکتا، غیرخالی و متفاوت از شناسه منبع و
  edgeهای دیگر قطعه باشند؛
- شناسه Notchها در کل قطعه نباید تکراری باشد؛
- تمام Notchهای متعلق به edge منبع باید resolve شوند؛
- اگر حتی یک Notch خارج از محدوده، مبهم یا ناسازگار باشد، هیچ نتیجه گروهی
  برگردانده نمی‌شود؛
- Notchهای edgeهای دیگر وارد batch نمی‌شوند و در این مرحله تغییر نمی‌کنند.

### تشخیص رأس مشترک با طول قوس

مقایسه صرف `t == splitT` کافی نیست، چون معکوس‌سازی طول قوس Bézier ممکن است
به‌علت دقت ممیز شناور پارامتری بسیار نزدیک اما نه bit-identical برگرداند.
Resolver اکنون offset محلی Notch را با طول قوس منبع تا anchor مقایسه می‌کند.
اگر دو مقدار دقیقاً برابر باشند، مالکیت به `OnSplitVertex` می‌رود؛ اگر اختلاف
غیرصفر ولی در محدوده تلرانس ابهام باشد، عملیات رد می‌شود و هیچ snapping
انجام نمی‌شود. برای فاصله‌های بزرگ‌تر، جهت پارامتر و جهت طول قوس باید
با یکدیگر سازگار باشند.

برای Line، معکوس‌سازی طول قوس به نسبت مستقیم `distance / totalLength`
ارتقا یافت تا پارامتر splitهای خطیِ قابل بازنمایی با خطای تکرار bisection
آلوده نشود. برای Bézier همچنان حل عددی طول قوس استفاده می‌شود.

تست گروهی شامل Notchهای قبل، دقیقاً روی هر دو رأس تقسیم، داخل بازه میانی،
و بعد از آن است؛ یک Notch روی edge دیگر نیز عمداً خارج از batch می‌ماند.
تست منفی، رد کل batch را در صورت یک Notch مبهم و نیز برخورد شناسه edge
خروجی با edge موجود بررسی می‌کند.

این API فقط یک طرح مالکیت اتمیک تولید می‌کند؛ هنوز `PatternPieceGeometry`
را بازسازی یا `PatternNotch(offsetCm)` را به شناسه‌های خروجی تبدیل نمی‌کند.
این محدودیت عمدی است تا تا زمان تکمیل remap سایر metadataها، سند ناقص
یا ناسازگار ذخیره نشود.
