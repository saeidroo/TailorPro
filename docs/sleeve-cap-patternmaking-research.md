# Sleeve-cap patternmaking research notes

Research date: 2026-11-23
Scope: the three existing native upper-body blocks only (`w_blouse`,
`w_shirt`, `w_tunic`). These notes are a technical synthesis, not a
claim that any draft is production-approved.

## High-value references

### 1. The Perfect Fit — sleeve measurements and construction
Publisher preview:
https://www.oreilly.com/library/view/the-perfect-fit/9798888141502/xhtml/chapter8.xhtml
Sleeve construction:
https://www.oreilly.com/library/view/the-perfect-fit/9798888141502/xhtml/chapter9.xhtml

Useful points:
- The sleeve is derived from the actual bodice block, not from an isolated
  generic cap formula.
- Explicit inputs include armhole depth, separate back-armhole length,
  separate front-armhole length, and sleeve-cap width.
- The construction chapter's contents explicitly include cap shape, checking
  sleeve-cap against armhole measurements, distributing ease, assembly
  notches, and separate front/back sleeve lengths.

Application:
- Our current FRONT_CROSS/BACK_CROSS widths are not substitutes for front/back
  armhole arc lengths or armhole depth.
- Add geometric diagnostics for armhole depth and front/back seam lengths from
  the already drafted bodice pieces; avoid asking the customer for derived
  measurements that the engine can calculate.
- Preserve front/back seam pairing during walking and notch placement.

### 2. Winifred Aldrich — Metric Pattern Cutting, one-piece sleeve block
Accessible preview copy:
https://imp.dayawisesa.com/wp-content/uploads/2023/09/Winifred_Aldrich_Metric_Pattern.pdf

Useful points from the one-piece sleeve block section:
- The sleeve is based on the bodice armscye and its curved measurements must
  be measured accurately along the curve.
- The book distinguishes a fuller rounded sleeve head from a flatter insertion;
  cap ease can be reduced to change the sleeve-head appearance.
- Front and back balance points are identified independently. The front and
  back sleeve-cap portions are drafted from their corresponding bodice-armhole
  portions, with separate ease amounts in the illustrated size ranges.

Application:
- Keep front and back cap halves parameterized separately.
- Add a balance/notch correspondence model that refers to each seam's own
  measured arc length, rather than dividing the entire cap by a global ratio.
- Treat cap height and cap fullness as distinct design controls.

### 3. Dresspatternmaking — Sleeve Part 2: cap curve and ease
https://dresspatternmaking.com/index.php?Itemid=268&catid=12:blog&id=36:understanding-the-sleeve-part-2&option=com_content&view=article

Useful points:
- The cap curve is constructed around an underlying geometric triangle.
- Quarter/half points on front and back armholes are used to locate shaping
  points before drawing the curve.
- Notches identify where the curve transitions between the front/back armhole
  regions.
- A basic block should use minimal ease; extra fullness belongs to a style
  transformation rather than being hidden in the base block.

Application:
- Build a constrained curve family from geometric landmarks and tangents.
- Calculate and report front and back ease separately.
- Keep style fullness out of the three fitted base blocks.

### 4. Dresspatternmaking — Sleeve Part 3: triangle and bicep/cap-height relationship
https://dresspatternmaking.com/blog/understanding-the-sleeve-part-3

Useful points:
- The underlying sleeve triangle relates the front/back armhole measurements,
  bicep width, and cap height.
- The source warns that setting both bicep width and cap height independently
  can make the front/back armhole lengths wrong; one dimension may need to be
  derived from the others.
- Upper-arm shape and movement needs can conflict with a very high fitted cap;
  adding bicep ease while holding cap height can create excess cap ease.

Application:
- Do not hold UPPER_ARM + ease and cap height fixed while trying to force
  arbitrary seam lengths.
- The solver should expose the trade-off and return infeasible diagnostics
  rather than silently distorting the cap.
- Keep the current sleeve-width formula unchanged until this relationship is
  tested against the actual three-dimensional fit intent.

### 5. Helen Joseph-Armstrong — Patternmaking for Fashion Design
Bibliographic record:
https://books.google.com/books/about/Patternmaking_for_Fashion_Design.html?id=Y94LAQAAMAAJ
Additional searchable preview:
https://dokumen.pub/patternmaking-for-fashion-design-fifth-editionpearson-new-international-edition-129202481x-9781292024813-9781292037486-1292037482.html

Useful points:
- Dedicated treatment of armhole measurement, sleeve-cap ease, walking the
  sleeve around the armhole, and using a flexible ruler to record front/back
  armhole lengths.
- The sleeve cap should be checked against each corresponding bodice section;
  ease distribution and balance notches matter, not just total length.

Application:
- Add a digital seam-walking equivalent: sample each path by arc length,
  compare front-to-front and back-to-back, and position notches at measured
  correspondence points.
- Never let positive ease on one half hide negative ease on the other.

## Reconciliation: do not copy a single ease number

Published methods differ in ease values and how they distribute it. For
example, the sources above discuss approximately 3–4.5 cm total for some fitted
sleeve methods, while other blocks and fitting references use different
amounts. These are not interchangeable standards: fabric, block, size, sleeve
style, body shape, and fitting intent matter.

Therefore:
- Keep the project's 1.5 cm total ease as a provisional experiment only.
- Do not adopt an equal front/back split without a named method and fitting
  evidence.
- First establish the geometric base shape and correct seam correspondence.
- Then run controlled ease experiments and toile/fitting validation.

## Implementation plan informed by the sources

1. Compute the bodice armhole depth and front/back armhole arc lengths from the
   existing geometry.
2. Define the sleeve's underlying triangle from front arc, back arc, bicep
   width, and cap rise. Make the dependency explicit; do not over-constrain all
   four quantities.
3. Define separate front/back cap curve families using measured landmarks,
   tangent directions, and bounded handle lengths.
4. Search a documented cap-rise interval; calculate the achieved front/back
   lengths independently.
5. Place front and back notches by arc-length correspondence. Preserve one
   front notch and two back notches.
6. Report infeasible combinations (e.g. bicep width and cap height incompatible
   with the armhole geometry) instead of forcing a numerical fit.
7. Validate across the five existing size fixtures and boundary fixtures, then
   make toile/fitting review a required gate before production approval.

## Source quality and limitations

- O'Reilly is a publisher-hosted excerpt of a patternmaking book; only preview
  content is publicly visible.
- Aldrich PDF is a third-party hosted preview copy; verify against a legitimate
  edition before treating any numeric instruction as a normative standard.
- Dresspatternmaking is a specialist educational site and is useful for
  conceptual relationships, but its ease figures are one method, not a
  universal standard.
- Armstrong is a recognized textbook; online previews are partial.
- Do not reproduce book diagrams or substantial copyrighted text in the app.
  Implement independently derived geometry and cite the references in internal
  engineering documentation.
