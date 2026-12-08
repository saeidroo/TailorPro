# CI 2307 — failure ledger extraction

- Workflow run: https://github.com/saeidroo/TailorPro/actions/runs/47696565609
- Branch: `work/pattern-engine-completion`
- Commit under test: `7b9c6371c2f7a4f21d40f0ee0afe440ba8565c2a`
- JUnit artifact: `tailorpro-junit-reports` (43 XML files; artifact ID 16007557426)
- Result: 834 tests, 200 failures, 0 errors, 0 skipped.
- Kotlin/profile verification passed; unit tests failed; debug APK build and upload were skipped.

## Failure distribution by test class

| Test class | Failures |
|---|---:|
| PatternSubdivisionGraphTest | 65 |
| PatternDraftingEngineTest | 51 |
| PatternMixedBoundaryOffsetTest | 20 |
| PatternGeometryTest | 14 |
| PatternCurveSamplerTest | 13 |
| CustomerPatternDraftAdapterTest | 5 |
| BasicTopPatternDraftingTest | 4 |
| PatternDocumentJsonCodecTest | 4 |
| PatternGeometryMetricsTest | 4 |
| PatternVariableEdgeOffsetTest | 4 |
| PatternWalkingContactSolverTest | 4 |
| MeasurementSessionValidatorTest | 3 |
| PatternEngineCatalogTest | 3 |
| CatalogValidationTest | 2 |
| PatternCurveSamplerTestKt | 1 |
| PatternWalkingPathLocationResolverTest | 1 |
| StandardSizingPatternInputMapperTest | 1 |
| StandardSizingProfileTest | 1 |
| **Total** | **200** |

## Confirmed error-message groups

| Message group | Count |
|---|---:|
| Sleeve-cap family cannot match armhole length | 95 |
| Mixed-boundary offset cannot produce a valid join/simple boundary/orientation | 17 |
| Adjacent Bézier curves have additional contact/intersection | 6 |
| Bézier subdivision contact classified as AMBIGUOUS instead of DISCRETE | 7 |
| Subdivision graph references a missing edge | 4 |
| Other assertion, geometry, codec, catalog, and measurement failures | 71 |
| **Total** | **200** |

The grouped messages above are extracted from the JUnit XML. They are not claims that every failure in a test class has the same root cause.

## Sleeve-cap dependency split

The 95 sleeve-cap exceptions are distributed as follows:

| Test class | Sleeve-cap exceptions | Classification |
|---|---:|---|
| PatternDraftingEngineTest | 51 | Direct engine-test candidates |
| PatternSubdivisionGraphTest | 37 | Fixture-dependent candidates |
| BasicTopPatternDraftingTest | 4 | Fixture-dependent candidates |
| CustomerPatternDraftAdapterTest | 3 | Fixture-dependent candidates |
| **Total** | **95** | |

The 44 cases outside `PatternDraftingEngineTest` are marked as **fixture-dependent candidates**, not proven collateral defects. Their stack traces show the shared production failure at `PatternDraftingEngine.fitSleeveCapHalf`; after that root cause is resolved, all 44 must be rerun and any remaining failures reclassified.

## Feasibility fields

The JUnit artifact does not contain the per-fixture numeric values needed to calculate:

- target armhole length;
- straight-line lower bound;
- current family upper bound;
- proposed family upper bound.

Therefore all feasibility statuses remain `UNKNOWN` in this extraction. No `BELOW_LOWER`, `ABOVE_UPPER`, or `WITHIN_BOUNDS` label is inferred from the exception text alone.

## Ledger generator

Added `scripts/generate-pattern-failure-ledger.py`. It reads JUnit XML and writes separate CSV files for all failures, sleeve-cap failures, fixture-dependent sleeve-cap candidates, direct engine-test candidates, mixed-boundary offset, Bézier, topology, and other failures.

Example:

```bash
python scripts/generate-pattern-failure-ledger.py "app/build/test-results/testDebugUnitTest/*.xml"
```

Default output: `build/pattern-failure-ledger/`.

The generator is read-only with respect to production sources and tests. It does not skip tests, alter test results, or fabricate missing geometry bounds.
