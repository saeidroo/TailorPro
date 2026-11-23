# Armstrong Chapter 2–3 traceability study

Research date: 2026-11-23  
Selected reference: Helen Joseph-Armstrong, Patternmaking for Fashion Design,
5th edition, Pearson, Chapters 2 and 3.

## Source verification and limits

Pearson's official catalogue confirms Chapter 2: Form Measurements and Figure
Analysis; Chapter 3: Drafting the Basic Pattern Set; and Chapter 14: Sleeves.
The fifth edition includes revised procedures for drafting the front/back
bodice and sleeve and includes fitting corrections.

Official publisher pages:
- https://www.pearson.com/en-us/pearsonplus/p/9780137549436
- https://www.pearson.com/en-us/subject-catalog/p/Armstrong-Patternmaking-for-Fashion-Design-with-DVD-5th-Edition/P200000001316?view=educator

The detailed Chapter 2–3 text reviewed here was accessible through searchable
third-party hosted copies of the fifth edition, not a licensed Pearson eText.
The source is useful for a technical audit, but the complete original figures
and all surrounding instructions must be checked against a legitimate copy
before a production implementation is declared source-faithful. This document
paraphrases the method and does not reproduce its diagrams or extended text.

Accessible source locations:
- Chapter 2 measurement definitions, printed pp. 36–39:
  https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--
- Chapter 3 front/back bodice drafts, printed pp. 45–49:
  https://studylib.net/doc/28335900/patternmaking-for-fashion-design---pdfdrive--

## Chapter 2 — measurement protocol

The source says arc measurements run from center lines to the side seam and
that the same half of the front and back is measured. These are not generic
full circumferences divided by four. Measurement landmarks and tape paths are
part of the value.

### Front horizontal measurements

| Source measure | Landmark/path described by source | Existing TailorPro equivalent |
| --- | --- | --- |
| Across shoulder (front) | Shoulder tip to center-front neck | SHOULDER is a total shoulder span, not a front arc. |
| Across chest | Center front to 1 inch above mid-armhole pinhead | No exact equivalent. |
| Bust arc | Center front over bust point, ending 2 inches below armplate at side seam | No equivalent; BUST/4 is not this arc. |
| Bust span | Across bust points, divided in half | No equivalent; BUST_POINT_DISTANCE must not be substituted without confirming convention. |
| Waist arc (front) | Center-front waist to side waist seam | No equivalent; WAIST/4 is not this arc. |
| Dart placement (front) | Center-front waist to side-front/princess landmark | No equivalent. |

### Back horizontal measurements

| Source measure | Landmark/path described by source | Existing TailorPro equivalent |
| --- | --- | --- |
| Back neck | Center-back neck to shoulder at neck | NECK is circumference; not equivalent. |
| Across shoulder (back) | Shoulder tip to center-back neck | SHOULDER is not a back-only measurement. |
| Across back | Center back to 1 inch above mid-armhole pinhead | No exact equivalent. |
| Back arc | Center back to bottom of armplate | No equivalent; not BACK_CROSS. |
| Waist arc (back) | Center-back waist to side waist seam | No equivalent; not WAIST/4. |
| Dart placement (back) | Center-back waist to side-back/princess landmark | No equivalent. |

### Vertical measurements

| Source measure | Landmark/path described by source | Existing TailorPro equivalent |
| --- | --- | --- |
| Center length (front/back) | Neck to waist, over bridge for front | FRONT_BODICE_LENGTH / BACK_BODICE_LENGTH are similarly named, but current instructions do not guarantee identical landmarks. |
| Full length (front/back) | Waist to shoulder at neck, parallel to center line | No exact equivalent. |
| Shoulder slope (front/back) | Center line at waist to shoulder tip mark | No equivalent. |
| Bust depth | Shoulder tip to bust point | BUST_HEIGHT has a different verbal definition; do not map without confirmation. |
| Shoulder length | Shoulder tip to neck | No exact equivalent. |
| Side length | Mark below armplate at side seam to side waist | No equivalent. |
| New strap | Shoulder/neck corner to bottom of waist band at side seam | No exact equivalent. |

The source also describes preparing the model, marking center lines, neckline,
mid-armhole and armhole-depth landmarks before measuring. A repeatable
measurement UI must explain these landmarks; a label alone is not enough.

## Chapter 3 — front bodice sequence

The accessible instructions describe a construction sequence, not a generic
rectangle based on quarter bust:

1. Establish full length and across-shoulder construction lines.
2. Set center-front length and bust-arc width with the source's stated ease.
3. Locate shoulder slope, bust depth, and shoulder length.
4. Locate bust point from bust span.
5. Establish the chest guideline and front dart placement.
6. Locate the strap/side region and side length.
7. Complete the waist arc with its ease and dart take-up.
8. Construct and true the waist dart relative to the bust point.
9. Shape the armhole using the stated shoulder/chest guide landmarks and draw
   the neckline from the shoulder/center-front construction.

The standard draft is described as based on a missy dress form with about a
10-inch bust-to-waist difference and a B cup. For personal fit, the text directs
the patternmaker to account for differences from that base and test fit.
This is a major constraint: the printed standard draft must not be treated as
a universal body-shape formula.

The source's numeric instructions include small ease amounts at bust and waist
levels and a personal-fit adjustment for the side region. These are
method-specific and must be converted from inches to centimetres explicitly
if adopted; they must not be mixed with the app's existing global
bustEaseCm parameter.

## Chapter 3 — back bodice sequence

The accessible instructions describe a separate back construction:

1. Establish full length, across shoulder, center-back length and back-arc
   width, with the source's specified ease.
2. Locate back neck, shoulder slope and shoulder length.
3. Set back dart placement and calculate the back waist arc with separate
   dart intake and waist ease.
4. Locate the side waist from the measured side length.
5. Construct the shoulder dart from the measured shoulder geometry.
6. Establish across-back width and use its construction line to shape the
   armhole.
7. Draw neckline and armhole through the named construction landmarks.

The back draft is not a mirror copy of the front. It uses its own back arc,
back neck, across-back, waist arc, dart placement and shoulder-dart geometry.

## Fitting is part of the method

Chapter 3 has separate fitting sections for the bodice, neckline and armhole.
The accessible text directs the maker to cut and sew the bodice in test fabric,
place it on the form/model, measure corrected areas and revise the paper
pattern. It discusses looseness/tightness at the bust, shoulder/armhole gaps,
stress folds and alignment.

Therefore:
- A closed vector boundary is not proof of fit.
- A passing curve-length equation is not proof of correct armhole placement.
- A correct front/back sleeve seam length cannot repair an incorrectly drafted
  bodice.
- The software must eventually represent fitting corrections as controlled
  revisions, not silently change body measurements.

## Direct comparison with current TailorPro implementation

The current native PatternDraftingEngine.bodyPiece does not implement the
sequence above. It currently:
- derives quarter bust, waist and hip from circumference/4;
- adds one shared bust-ease value to all three levels;
- uses a fixed shoulder drop;
- derives armhole depth from bust circumference;
- uses front/back cross widths as cubic armhole control-point inputs;
- positions the waist dart using a fixed proportion of the waist width;
- derives dart intake from a clamped bust-minus-waist heuristic;
- defaults missing front bodice length to back length plus 2 cm;
- uses one generic body-piece construction function for front and back.

These formulas may be useful as a prototype, but they are not demonstrated to
be the Armstrong Chapter 3 method. The current three models must not be
described as Armstrong-drafted or production-ready.

## Measurement contract to implement before geometry

A future source-traceable contract needs separate front/back fields for at
least:
- center length;
- full length;
- across shoulder;
- shoulder slope;
- waist arc;
- dart placement;
- side length.

It also needs:
- front bust arc, bust depth, bust span, across chest and new strap;
- back arc, back neck and across back;
- an explicitly measured shoulder length.

Existing keys must not be reinterpreted by name similarity. In particular:
- FRONT_CROSS / BACK_CROSS are not automatically across chest / back arc;
- SHOULDER is not a substitute for front/back across shoulder or shoulder
  length;
- NECK circumference is not back-neck width;
- BUST_HEIGHT is not automatically shoulder-tip-to-bust-point;
- WAIST circumference is not either waist arc;
- ARMHOLE circumference is not armhole depth.

All values remain centimetres in TailorPro. Any source instruction expressed
in inches must be converted with 1 inch = 2.54 cm, preserving the original
method's meaning and rounding policy.

## Implementation decision

Do not patch the current body-piece control points to imitate the chapter.
First obtain/inspect the complete legitimate chapter and figures, define the
landmark protocol in Persian, and add explicit versioned front/back measurement
fields. Then implement separate front and back construction functions and
compare every construction point against a traceability table.

Only after the two bodice blocks are verified should the sleeve be rebuilt
against their actual armscye geometry. Maintain the current prototype behind
a clearly marked preliminary status until this work and toile fitting pass.
