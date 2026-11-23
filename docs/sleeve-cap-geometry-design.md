# Sleeve-cap geometry design — independent front/back matching

Status: Armstrong-based sleeve-cap solver implemented; sewn fitting review pending.

## Scope

This work remains limited to the three native upper-body blocks:
- `w_blouse`
- `w_shirt`
- `w_tunic`

The current armhole curves are distinct because they use `FRONT_CROSS` and
`BACK_CROSS`. The sleeve cap is already represented as two cubic Bezier
segments, but its current control points are driven by one legacy cap-height
formula. The resulting front and back cap lengths do not reliably match their
corresponding armholes across sizes. Do not mark the block seam-compatible.

## Geometric contract

Treat the two seam pairs independently:

- front target: measured front-armhole arc length + allocated front ease
- back target: measured back-armhole arc length + allocated back ease

The total ease is not sufficient evidence of fit. A positive error on one side
must never cancel a negative error on the other side.

The sleeve cap remains two connected cubic segments with a shared crown point.
Each half may have its own control handles and curvature profile. The front
segment must join the front armhole; the back segment must join the back
armhole. Preserve the existing front single-notch and back double-notch
convention.

## Required geometric parameters

For each half, the construction function must make explicit:
1. endpoint positions (underarm and shared crown);
2. endpoint tangent directions;
3. cap rise / crown height;
4. independent control-handle placement or a bounded shape parameter;
5. target arc length and achieved arc length;
6. front/back notch locations measured along their own arc lengths.

A single scalar arc length does not uniquely determine a curve. Therefore the
curve family must be constrained by an explicit tailoring construction rule
(tangent and handle relationships), not by arbitrary control-point movement.
If the requested length cannot be achieved inside the approved cap-height and
shape bounds, return a diagnostic instead of stretching the cap without limit.

## Ease policy

The adopted Armstrong basic-sleeve target is 3.5 cm total cap ease (1.75 cm
front and 1.75 cm back). Each half is checked against its own armscye and its
own target; the two values are never combined to conceal a mismatch. The
nominal 3.5 cm is within the source's 1.25–1.5 in total range. It remains a
baseline for the fitted woven basic sleeve, not a universal value for knits,
shirts with lowered armholes, oversized blocks, or style sleeves.

## Solver and acceptance sequence

1. Measure front and back armhole arc lengths separately using the same
   deterministic curve-length routine used by seam diagnostics.
2. Derive the two target cap lengths from an explicitly versioned ease policy.
3. Generate each half from a constrained curve family with shared crown
   continuity. Preserve tangent continuity at the crown; reject a cusp or
   unintended tangent reversal.
4. Search only within a documented, physically plausible cap-rise interval.
   Record the selected rise and shape parameter for each half.
5. Re-measure both generated curves at a sufficiently high sampling resolution.
6. Place front and back notches by arc-length fractions on their matching
   half-curves. The front single notch and both back notches must map to the
   corresponding armhole fractions.
7. Validate at least five body-size fixtures and additional boundary fixtures.
   Assert each half's ease error independently, not only the combined seam.
8. Check bounds, curve continuity, crown position, cap rise, monotonicity, and
   notch ordering. A diagnostic failure must keep the document preliminary.

## Inputs and constraints

Do not add a new customer measurement such as front/back armhole depth unless
the measurement method is clearly defined, repeatable, and exposed in the
measurement form. The current front/back cross widths are useful shaping inputs
but are not equivalent to armhole depth or armhole arc length.

The sleeve width (`UPPER_ARM + 4 cm`) and wrist width
(`WRIST + 3 cm`) are outside this investigation and must remain unchanged
unless separate fitting evidence requires revision.

## Exit criteria

The three native blocks remain preliminary until:
- a documented cap-shape rule produces plausible curves across the supported
  size range;
- front and back cap lengths each meet their separately approved ease target;
- crown and underarm transitions are geometrically continuous;
- notches correspond to the correct front/back seam locations;
- unit tests and Android CI pass on the exact branch head;
- a qualified sewing/fitting review confirms the construction.

A passing length equation alone is not production approval.

## Arc-length sampling implementation note (2026-11-23)

A shared utility now exists at `PatternCurveSampler.sampleAtOffset`. It samples a
pattern edge by cumulative arc length and returns the interpolated point, a
unit traversal tangent, the resolved offset, and the measured polyline length.
Cubic segments are deterministically flattened at 256 steps by default.
Multi-segment edges retain cumulative distance across segment boundaries.

The SVG renderer uses this same utility for notch placement. This removes its
previous private 64-step locator, so notch coordinates and seam-walking tools
can share one sampling convention. Endpoint and multi-segment behavior have
dedicated unit tests.

This is a measurement/interpolation foundation only. It does not solve the
sleeve-cap triangle, select cap height, allocate ease, or prove a fit. The
current sleeve-cap construction remains preliminary until the constrained
front/back curve investigation and fitting checks are complete.

The geometry metrics now delegate edge-length measurement to the same arc-length
sampler used by notch rendering. This prevents a notch offset from being
validated against one flattening resolution and rendered against another.
The default cubic sampling resolution is 256 steps for both. Empty and fully
degenerate edges retain a zero-length metric for compatibility; a point/tangent
sample still correctly rejects an edge with no measurable direction.

## Curve-shape diagnostics before solving the sleeve triangle (2026-11-23)

The geometry metrics now expose per-edge sampled bounds and a
`CurveGeometryCheck` containing arc length, endpoint chord length, horizontal
span, vertical span, and arc-to-chord excess. These are diagnostic descriptors
of the existing drafted edge, not additional customer measurements.

This supports the research sequence: inspect the actual front and back
armscye geometry (including its vertical extent) before choosing cap-rise and
bicep constraints. The vertical span must not be mislabeled as a body
measurement or assumed to equal a patternmaking definition of armscye depth;
the construction method must define which landmarks constitute that depth.

The new tests cover cubic bounds, empty edges, and all five existing size
fixtures across all three native blocks. They verify finite positive curve
descriptors without asserting that the current block is correctly fitted.
At that earlier diagnostic stage, no sleeve-cap formula, bicep width, cap rise, or ease allocation had yet been changed. The later adopted Armstrong method below supersedes that investigation status.

## Adopted construction method — Helen Joseph-Armstrong (2026-11-23)

Selected source: Helen Joseph-Armstrong, *Patternmaking for Fashion Design*,
5th edition, Pearson, Chapter 3, “The Basic Sleeve” and “Adjusting Sleeve to
Armhole of Bodice” (printed pages 60–69). This is the sole construction
reference for the current basic mounted sleeve; Aldrich and other methods are
not mixed into this block.

The implementation follows the book's sleeve-walking and cap-ease control
principles:

- Measure the front and back bodice armscyes as separate curved paths.
- Walk each sleeve-cap half against its corresponding armscye; never use a
  combined length that can hide a short front with an overlong back.
- Use 1.25–1.5 in total cap ease for the basic sleeve. The selected nominal
  value is 1.38 in (3.5 cm), split evenly at 1.75 cm per side so both joins
  have an explicit and independently testable target.
- Keep the one-notch front / two-notch back convention and add a center cap
  notch at the crown.
- Use approximately 2 in (5.08 cm) total biceps ease over the measured arm
  circumference.
- The book emphasizes that biceps width, cap height, and front/back armhole
  lengths interact; the digital construction therefore fits each half against
  its own measured arc and rejects targets outside its bounded curve family.

The solver keeps the underarm endpoints and center crown fixed, preserves
vertical underarm tangents and a horizontal tangent through the crown, and
solves a bounded cubic control-shape factor until each half reaches its own
armscye length plus 1.75 cm. Front and back cap halves are separate edges and
separate seam joins in the pattern document. The resulting checks must each
pass the seam-length tolerance; aggregate ease alone is not accepted.

This is a digital adaptation of Armstrong's walking-and-fitting method, not a
claim that a mathematical length match replaces a sewn test. The three blocks
remain construction drafts until a toile/muslin is sewn and fit-reviewed on
representative bodies, including arm mobility and sleeve hang. The selected
method and ease constants are versioned in code and tested across the five
existing size fixtures for all three base garment IDs.
