# Sleeve-cap geometry design — independent front/back matching

Status: preliminary computational prototype only; source-method equivalence is NOT established; toile/fitting review pending.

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

The source's cap-ease guidance is a total amount followed by physical walking
and balancing of the front/back correspondence marks. It does not prescribe a
universal fixed 50/50 numerical split before walking. The current implementation
still uses 3.5 cm total as a project experiment and imposes 1.75 cm on each half.
That equal split is NOT an Armstrong rule and is not validated for all sizes,
fabrics, or blocks. Replace it only after the cap is walked against a corrected
bodice and the measured ease distribution is reviewed.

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

The implementation currently borrows selected measurable checks from the book; it does NOT implement the complete Armstrong drafting-and-adjustment procedure:

- Measure the front and back bodice armscyes as separate curved paths.
- Walk each sleeve-cap half against its corresponding armscye; never use a
  combined length that can hide a short front with an overlong back.
- Use the source's total cap-ease guidance only as a fitting starting point.
  Do not assume an equal numerical split between front and back before walking.
- Keep the one-notch front / two-notch back convention and add a center cap
  notch at the crown.
- Use approximately 2 in (5.08 cm) total biceps ease over the measured arm
  circumference.
- The book emphasizes that biceps width, cap height, and front/back armhole
  lengths interact. The current solver only imposes separate numerical targets
  on the heuristic curves; it does not implement the source's walking procedure.

The current solver fixes sleeve-cap endpoints using the heuristic bodice armhole-depth value, then changes cubic control handles to hit two independently prescribed targets (each armhole length + 1.75 cm). This is only a numerical curve-length fit. It is not the book's illustrated paper-sleeve walking and adjustment sequence. The equal 1.75 cm front/back allocation is a project assumption; the source describes walking the cap, marking front/back correspondence, then centering a notch to equalize the actual ease. The current code cannot claim source-equivalent ease distribution or validated sleeve balance.

This is NOT yet a digital implementation of Armstrong's walking-and-fitting
method. It is a numerical curve-length experiment inspired by selected
measurements in the reference. Unit-test cases have been written for five size
fixtures across three model IDs, but no passing Android CI result or physical
fit review is currently available. The three blocks remain preliminary until
a toile/muslin is sewn and reviewed on representative bodies, including arm
mobility and sleeve hang.

## Scientific implementation audit — 2026-11-23

This audit distinguishes source-supported instructions from the current code. The Pearson catalogue confirms that the fifth edition contains Chapter 3, Drafting the Basic Pattern Set, and a separate Chapter 14, Sleeves. The accessible publisher preview/searchable excerpt for Chapter 3 confirms that the basic sleeve is checked by measuring the front and back armholes separately with a thin flexible rule and/or walking the sleeve cap around each matching armhole. The excerpt gives size-dependent cap-ease guidance (approximately 1 1/4–1 1/2 in for sizes 10 and above; approximately 1 1/8–1 1/4 in below size 10), and explains that biceps width, cap height, and front/back armhole lengths interact. When walking the cap, marks are transferred at the shoulder and the center notch is positioned to equalize the observed ease. These points are supported by the accessible excerpt; this is not a review of every page or the complete textbook.

### Feature-by-feature status

| Feature | Status | Finding |
| --- | --- | --- |
| Separate front/back armscye arc measurement | Implemented on heuristic geometry | The engine measures its two generated Bezier edges independently; this does not validate their placement or shape. |
| Separate front/back cap edges and seam joins | Implemented as a data structure | The model reports each imposed length target separately; it does not perform physical sleeve walking. |
| 3.5 cm total cap-ease baseline | Source-range compatible, not universally verified | It lies within the cited range for sizes 10+, but the excerpt gives a different range below size 10 and warns that body/form differences affect the result. |
| Exactly 1.75 cm on each half | Project heuristic; not established by source | Armstrong's described walk-and-mark procedure equalizes observed ease using the marks; it does not prescribe an invariant 50/50 numeric split for all bodies. |
| Biceps width = arm circumference + 5.08 cm | Source-range aligned | The excerpt describes approximately 2 in additional width across biceps. It remains subject to fit and movement review. |
| Cap rise | Heuristic / not source-verified | Current code fixes crown y at zero and underarm y at 35% of armholeDepth; it does not derive cap height from a documented Armstrong drafting formula. |
| Sleeve-cap shape | Heuristic / not source-verified | A bounded cubic-handle search reaches target arc lengths. Equal arc length does not uniquely determine a correct cap shape. |
| Front/back ease distribution | Incomplete | Independent target lengths exist, but the target allocation is imposed rather than determined by walking marks and balancing the ease. |
| Bodice armhole depth | Heuristic / not source-verified | max(18, bust / 6 + 6) is a project formula, not demonstrated here as an Armstrong formula. |
| Bodice armhole control points | Heuristic / not source-verified | The 0.65 interpolation from cross-widths and armholeDepth - 2 are geometric choices without verified textbook derivation. |
| Neck width/depth, shoulder drop, dart intake | Heuristic / needs block-specific source review | Current constants/formulas are not demonstrated to match a named bodice block method. |
| Notch convention | Source-supported in principle; placement incomplete | One front and two back notches are consistent with the excerpt. Current thirds/halves are generated by arc fractions, not yet verified against actual walking correspondence marks. |
| Toile, sleeve hang, mobility and fit | Not done; required | No physical sample or qualified fit review is recorded. |

### Consequence for approval

The authored test cases are intended to establish that generated curves are finite, bounded, closed, and numerically close to their imposed arc-length targets. The latest Android CI run is failing and its logs are unavailable, so those tests must not be reported as passing. Even passing tests cannot establish that the bodice block is a correct Armstrong block, that cap height and fullness are correct, that ease is distributed correctly, or that the sleeve hangs and moves correctly on a body.

The three blocks must remain marked PRELIMINARY / NOT APPROVED FOR CUTTING. Do not describe the current implementation as an Armstrong-based solver without the qualification computational adaptation; source method equivalence not established.

### Required next engineering work

1. Obtain and inspect a legitimate complete copy of the relevant textbook pages and/or a qualified patternmaker's independently drafted reference block. Do not infer missing construction steps from a partial preview.
2. Reconstruct the exact Armstrong bodice and sleeve drafting sequence from its stated landmarks and measurements. Record every formula and source page in an internal traceability table.
3. Replace or explicitly label the current bodice heuristics only after that comparison; preserve the existing measurement contract unless a repeatable new measurement is justified.
4. Implement actual sleeve walking correspondence: front and back seam marks, measured excess, and center-notch balancing. Do not force equal half-ease targets unless the source procedure or fitting evidence yields them.
5. Reconcile biceps width, cap height, and armhole geometry without forcing a curve-length solution that produces an implausible shape.
6. Run the unit suite and Android CI on the exact branch head, then print 1:1 patterns and conduct toile/muslin fitting across representative sizes.

Until these steps are complete, source alignment is PARTIAL, geometric length matching is a numerical property only, and production approval is WITHHELD.

## Bodice-block audit — 2026-11-23

The source review must not stop at the sleeve. The current body draft itself
contains unverified construction assumptions that directly determine the
armscye the sleeve is being fitted to:

- `armholeDepth = max(18, bust / 6 + 6)` is a project heuristic; no
  Armstrong derivation has been documented for this formula.
- The armhole Bezier control points use a fixed 0.65 interpolation from half
  front/back cross width and a second control-point ordinate of
  `armholeDepth - 2`. Neither is yet tied to verified drafting landmarks
  or a traceable textbook construction step.
- `shoulderDrop = 3.0`, neck width/depth clamps, and dart intake
  `clamp((bust - waist) / 20, 1.5, 3.0)` are heuristics. Front and back
  waist darts currently share the same intake and are not derived from a
  documented personal-dart allocation or fitting method.
- The same `bustEaseCm` is added to bust, waist, and hip quarter widths.
  This silently assumes equal ease at three different body levels. There is no
  separate waist/hip ease contract or source justification in the current
  engine. It can alter side-seam shaping and dart take-up even when the
  intended garment ease differs by level.
- When no front bodice length is supplied, the engine invents
  `backLength + 2.0 cm`. This is a compatibility fallback, not a
  measured front length or a verified universal body relationship.
- `FRONT_CROSS` and `BACK_CROSS` are used to position armhole
  control points, but their measurement protocol and exact drafting landmarks
  must be verified before treating those points as authoritative construction
  coordinates.

These assumptions mean that even a perfectly measured sleeve-cap arc match
currently matches a sleeve to a *heuristically drafted armscye*. It does not
validate the armscye itself. The next body-block work must establish the
measurement landmarks and source-traceable formulas first; only then can
sleeve walking be treated as meaningful fit evidence.

No formula above is being replaced in this documentation-only audit. Do not
silently introduce standard-looking constants or new customer measurements
without a named construction source and a repeatable measuring protocol.
