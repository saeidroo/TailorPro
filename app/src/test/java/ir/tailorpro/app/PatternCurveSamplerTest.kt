package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternCurveSamplerTest {
    @Test
    fun samplesMultiSegmentEdgeByCumulativeArcLength() {
        val edge = PatternEdge(
            "two-lines",
            listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
                PatternSegment.Line(PatternPointCm(3.0, 0.0), PatternPointCm(3.0, 4.0))
            )
        )
        val sample = PatternCurveSampler.sampleAtOffset(edge, 5.0)
        assertEquals(3.0, sample.point.x, 1e-9)
        assertEquals(2.0, sample.point.y, 1e-9)
        assertEquals(0.0, sample.tangentX, 1e-9)
        assertEquals(1.0, sample.tangentY, 1e-9)
        assertEquals(7.0, sample.totalLengthCm, 1e-9)
    }

    @Test
    fun samplesCubicCurveAtArcLengthRatherThanParameterFraction() {
        val edge = PatternEdge(
            "curve",
            listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(0.0, 10.0),
                    PatternPointCm(10.0, 10.0),
                    PatternPointCm(10.0, 0.0)
                )
            )
        )
        val full = PatternCurveSampler.sampleAtOffset(edge, 0.0)
        val middle = PatternCurveSampler.sampleAtOffset(edge, full.totalLengthCm / 2.0)
        assertEquals(5.0, middle.point.x, 0.02)
        assertTrue(middle.point.y > 7.0)
        assertEquals(1.0, kotlin.math.hypot(middle.tangentX, middle.tangentY), 1e-9)
    }

    @Test
    fun exactSegmentBoundaryUsesForwardSegmentTangent() {
        val edge = PatternEdge(
            "corner",
            listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
                PatternSegment.Line(PatternPointCm(3.0, 0.0), PatternPointCm(3.0, 4.0))
            )
        )
        val corner = PatternCurveSampler.sampleAtOffset(edge, 3.0)
        assertEquals(3.0, corner.point.x, 1e-9)
        assertEquals(0.0, corner.point.y, 1e-9)
        assertEquals(0.0, corner.tangentX, 1e-9)
        assertEquals(1.0, corner.tangentY, 1e-9)
    }

    @Test
    fun samplesExactStartAndEnd() {
        val edge = PatternEdge(
            "line",
            listOf(PatternSegment.Line(PatternPointCm(2.0, 3.0), PatternPointCm(8.0, 3.0)))
        )
        val start = PatternCurveSampler.sampleAtOffset(edge, 0.0)
        val end = PatternCurveSampler.sampleAtOffset(edge, 6.0)
        assertEquals(2.0, start.point.x, 1e-9)
        assertEquals(8.0, end.point.x, 1e-9)
        assertEquals(3.0, end.point.y, 1e-9)
    }


    @Test
    fun adaptiveArcLengthIsExactForLinesAndCollinearCubicSegments() {
        val edge = PatternEdge("known-length", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(3.0, 0.0),
                PatternPointCm(3.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 0.0)
            )
        ))
        val measured = PatternCurveSampler.measureArcLengthCm(edge)
        assertTrue(measured.converged)
        assertEquals(10.0, measured.lengthCm, 1e-7)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-6)
        assertTrue(measured.functionEvaluations > 0)
    }

    @Test
    fun adaptiveArcLengthReportsFailureWhenDepthLimitPreventsConvergence() {
        val edge = PatternEdge("curved", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0, 9.0),
                PatternPointCm(8.0, 6.0),
                PatternPointCm(10.0, 0.0)
            )
        ))
        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-14, maxDepth = 0
        )
        assertTrue(!measured.converged)
        assertTrue(measured.estimatedAbsoluteErrorCm > 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun adaptiveArcLengthRejectsInvalidTolerance() {
        val edge = PatternEdge("line", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0))
        ))
        PatternCurveSampler.measureArcLengthCm(edge, absoluteToleranceCm = 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun adaptiveArcLengthRejectsDiscontinuousSegmentsInsteadOfMeasuringDisconnectedPieces() {
        val edge = PatternEdge(
            "discontinuous-arc",
            listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(2.0, 0.0)),
                PatternSegment.CubicBezier(
                    PatternPointCm(3.0, 0.0),
                    PatternPointCm(4.0, 1.0),
                    PatternPointCm(5.0, 1.0),
                    PatternPointCm(6.0, 0.0)
                )
            )
        )
        PatternCurveSampler.measureArcLengthCm(edge)
    }

    @Test(expected = IllegalArgumentException::class)
    fun adaptiveArcLengthRejectsNonFiniteCurveCoordinates() {
        val edge = PatternEdge("non-finite-arc", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(1.0, Double.NaN),
                PatternPointCm(2.0, 1.0),
                PatternPointCm(3.0, 0.0)
            )
        ))
        PatternCurveSampler.measureArcLengthCm(edge)
    }

    @Test(expected = IllegalArgumentException::class)
    fun adaptiveArcLengthRejectsAnEmptyEdge() {
        PatternCurveSampler.measureArcLengthCm(PatternEdge("empty-arc", emptyList()))
    }

    @Test
    fun measuresDistanceToStraightPatternEdge() {
        val edge = PatternEdge(
            "straight",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0)))
        )
        assertEquals(
            3.0,
            PatternCurveSampler.approximateDistanceToPointCm(edge, PatternPointCm(2.0, 3.0)),
            1e-9
        )
    }

    @Test
    fun measuresDistanceToCubicCurveForDraftingLandmarkDiagnostics() {
        val edge = PatternEdge(
            "armhole-candidate",
            listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(0.0, 10.0),
                    PatternPointCm(10.0, 10.0),
                    PatternPointCm(10.0, 0.0)
                )
            )
        )
        assertEquals(
            0.0,
            PatternCurveSampler.approximateDistanceToPointCm(
                edge, PatternPointCm(5.0, 7.5), curveSteps = 256
            ),
            1e-9
        )
        assertEquals(
            1.0,
            PatternCurveSampler.approximateDistanceToPointCm(
                edge, PatternPointCm(5.0, 8.5), curveSteps = 256
            ),
            0.02
        )
    }

    @Test
    fun findsExactLineIntersectionsWithVerticalSquareGuide() {
        val edge = PatternEdge("two-crossings", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 4.0)),
            PatternSegment.Line(PatternPointCm(4.0, 4.0), PatternPointCm(0.0, 8.0))
        ))
        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 2.0)
        assertEquals(2, hits.size)
        assertEquals(PatternPointCm(2.0, 2.0), hits[0])
        assertEquals(PatternPointCm(2.0, 6.0), hits[1])
    }

    @Test
    fun findsCubicBezierCrossingWithVerticalSquareGuide() {
        val edge = PatternEdge("cubic-crossing", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 3.0),
                PatternPointCm(4.0, 7.0), PatternPointCm(4.0, 10.0)
            )
        ))
        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(
            edge, guideX = 2.0
        )
        assertEquals(1, hits.size)
        assertEquals(2.0, hits.single().x, 1e-8)
        assertEquals(5.0, hits.single().y, 1e-8)
    }

    @Test
    fun smallCubicNearGuideDoesNotFabricateEndpointIntersections() {
        val edge = PatternEdge("sub-tolerance-offset", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(2e-9, 0.0),
                PatternPointCm(3e-9, 1.0),
                PatternPointCm(4e-9, 2.0),
                PatternPointCm(5e-9, 3.0)
            )
        ))
        assertTrue(
            PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 0.0).isEmpty()
        )
    }

    @Test
    fun tinyCubicStillFindsItsExactGuideCrossing() {
        val edge = PatternEdge("tiny-crossing", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(-2e-9, 0.0),
                PatternPointCm(-1e-9, 1.0),
                PatternPointCm(1e-9, 2.0),
                PatternPointCm(2e-9, 3.0)
            )
        ))
        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 0.0)
        assertEquals(1, hits.size)
        assertEquals(1.5, hits.single().y, 1e-8)
    }

    @Test
    fun lineWhollyNearButOutsideVerticalGuideDoesNotFabricateIntersections() {
        val edge = PatternEdge("near-guide-line-no-hit", listOf(
            PatternSegment.Line(
                PatternPointCm(2e-9, 0.0),
                PatternPointCm(5e-9, 3.0)
            )
        ))

        assertTrue(
            PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 0.0).isEmpty()
        )
    }

    @Test
    fun verticalGuideDeduplicatesAnExactSharedEndpointAcrossAdjacentSegments() {
        val shared = PatternPointCm(2.0, 3.0)
        val edge = PatternEdge("shared-guide-vertex", listOf(
            PatternSegment.Line(PatternPointCm(1.0, 2.0), shared),
            PatternSegment.Line(shared, PatternPointCm(3.0, 4.0))
        ))

        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 2.0)

        assertEquals(1, hits.size)
        assertEquals(shared, hits.single())
    }

    @Test
    fun verticalGuidePreservesSpatiallyCloseDistinctCubicCrossings() {
        val firstRoot = 0.45
        val secondRoot = 0.4500001
        val thirdRoot = 0.8
        val sum = firstRoot + secondRoot + thirdRoot
        val pairSum = firstRoot * secondRoot + firstRoot * thirdRoot +
            secondRoot * thirdRoot
        val product = firstRoot * secondRoot * thirdRoot
        val a = 1.0
        val b = -sum
        val c = pairSum
        val d = -product
        val x0 = d
        val x1 = d + c / 3.0
        val x2 = d + 2.0 * c / 3.0 + b / 3.0
        val x3 = d + c + b + a
        val edge = PatternEdge("close-guide-crossings", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(x0, 0.0),
                PatternPointCm(x1, 0.03),
                PatternPointCm(x2, 0.06),
                PatternPointCm(x3, 0.09)
            )
        ))

        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 0.0)

        assertEquals(3, hits.size)
        assertEquals(firstRoot * 0.09, hits[0].y, 5e-10)
        assertEquals(secondRoot * 0.09, hits[1].y, 5e-10)
        assertEquals(thirdRoot * 0.09, hits[2].y, 5e-10)
    }

    @Test
    fun findsThreeCubicGuideCrossingsWithLargeCoordinateOffset() {
        val base = 1_000_000_000.0
        val scale = 10.0
        val edge = PatternEdge("three-crossings-large-offset", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(base - 0.08 * scale, 0.0),
                PatternPointCm(base + 0.14 * scale, 1.0),
                PatternPointCm(base - 0.14 * scale, 2.0),
                PatternPointCm(base + 0.08 * scale, 3.0)
            )
        ))

        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, base)

        assertEquals(3, hits.size)
        assertEquals(0.6, hits[0].y, 1e-6)
        assertEquals(1.5, hits[1].y, 1e-6)
        assertEquals(2.4, hits[2].y, 1e-6)
    }

    @Test
    fun intersectsFiniteLineWithCubicAndReportsParametersAndResidual() {
        val line = PatternSegment.Line(
            PatternPointCm(2.0, -1.0), PatternPointCm(2.0, 7.0)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 3.0),
            PatternPointCm(4.0, 7.0), PatternPointCm(4.0, 10.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(1, result.intersections.size)
        val hit = result.intersections.single()
        assertEquals(0.5, hit.curveParameter, 1e-8)
        assertEquals(0.75, hit.lineParameter, 1e-8)
        assertEquals(0.0, hit.residualCm, 1e-8)
        assertEquals(2.0, hit.point.x, 1e-8)
        assertEquals(5.0, hit.point.y, 1e-8)
    }

    @Test
    fun lineCubicExactCrossingSurvivesLargeCoordinateOffset() {
        val offset = 1e13
        val line = PatternSegment.Line(
            PatternPointCm(offset, offset), PatternPointCm(offset + 2.0, offset)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(offset + 1.0, offset - 1.0),
            PatternPointCm(offset + 1.0, offset - 1.0 / 3.0),
            PatternPointCm(offset + 1.0, offset + 1.0 / 3.0),
            PatternPointCm(offset + 1.0, offset + 1.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(1, result.intersections.size)
        assertEquals(0.5, result.intersections.single().lineParameter, 1e-8)
        assertEquals(0.5, result.intersections.single().curveParameter, 1e-8)
        assertTrue(result.intersections.single().residualCm <= 1e-10)
    }

    @Test
    fun intersectsLineAndCubicAtMicroscopicCentimetreScale() {
        val line = PatternSegment.Line(
            PatternPointCm(0.5e-12, -1e-12), PatternPointCm(0.5e-12, 2e-12)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.5e-12), PatternPointCm(0.3e-12, 0.5e-12),
            PatternPointCm(0.7e-12, 0.5e-12), PatternPointCm(1e-12, 0.5e-12)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(1, result.intersections.size)
        assertEquals(0.5, result.intersections.single().curveParameter, 1e-8)
        assertTrue(result.intersections.single().residualCm <= 1e-24)
    }

    @Test
    fun cubicCubicSubdivisionFindsCrossingWithKnownParameters() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(2.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(0.0, 1.0),
            PatternPointCm(2.0, 1.0), PatternPointCm(2.0, 1.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(first, second, 1e-5)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(2, result.intersections.size)
        assertEquals(0.2113, result.intersections.first().lineParameter, 2e-3)
        assertEquals(0.2113, result.intersections.first().curveParameter, 2e-3)
        assertEquals(0.7887, result.intersections.last().lineParameter, 2e-3)
        assertEquals(0.7887, result.intersections.last().curveParameter, 2e-3)
        assertTrue(result.intersections.all { it.residualCm <= 2e-5 })
    }

    @Test
    fun cubicCubicCrossingParametersAreRefinedBeyondSubdivisionMidpoint() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(2.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(0.0, 1.0),
            PatternPointCm(2.0, 1.0), PatternPointCm(2.0, 1.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(first, second, 1e-4)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(2, result.intersections.size)
        assertEquals(0.2113248654, result.intersections.first().firstParameter, 1e-7)
        assertEquals(0.7886751346, result.intersections.last().firstParameter, 1e-7)
        assertTrue(result.intersections.all { it.residualCm <= 1e-10 })
    }

    @Test
    fun cubicCubicFindsTwoDistinctCloseCrossingsWithoutMergingRoots() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val rootA = 0.45
        val rootB = 0.451
        // Degree-elevated quadratic y(t) = (t - rootA) * (t - rootB).
        val q0 = rootA * rootB
        val q1 = q0 - (rootA + rootB) / 2.0
        val q2 = (1.0 - rootA) * (1.0 - rootB)
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, q0),
            PatternPointCm(1.0, (q0 + 2.0 * q1) / 3.0),
            PatternPointCm(2.0, (2.0 * q1 + q2) / 3.0),
            PatternPointCm(3.0, q2)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-5, maxNodes = 100_000
        )

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(2, result.intersections.size)
        assertEquals(rootA, result.intersections[0].firstParameter, 1e-7)
        assertEquals(rootB, result.intersections[1].firstParameter, 1e-7)
        assertTrue(result.intersections[0].firstParameter < result.intersections[1].firstParameter)
        assertTrue(result.intersections.all { it.residualCm <= 1e-10 })
    }

    @Test
    fun cubicCubicSubdivisionFindsTangentialContact() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(1.0, -1.0 / 3.0),
            PatternPointCm(2.0, -1.0 / 3.0), PatternPointCm(3.0, 1.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(first, second, 1e-5)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertTrue(result.intersections.any {
            kotlin.math.abs(it.lineParameter - 0.5) < 1e-3 &&
                kotlin.math.abs(it.curveParameter - 0.5) < 1e-3
        })
    }

    @Test
    fun cubicCubicNonDyadicTangencyIsNeverReportedAsFabricatedHit() {
        val contact = 0.37
        val q0 = contact * contact
        val q1 = contact * contact - contact
        val q2 = (1.0 - contact) * (1.0 - contact)
        // Degree-elevated quadratic y(t) = (t - contact)^2. Its only
        // contact with the baseline occurs at a non-dyadic parameter.
        val p1 = (q0 + 2.0 * q1) / 3.0
        val p2 = (2.0 * q1 + q2) / 3.0
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, q0), PatternPointCm(1.0, p1),
            PatternPointCm(2.0, p2), PatternPointCm(3.0, q2)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-5, maxNodes = 100_000
        )

        // A singular tangency that the current subdivision/Newton solver
        // cannot certify must remain explicitly unresolved, never a fake hit.
        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicPartialCollinearOverlapIsClassifiedAsOverlap() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 0.0), PatternPointCm(4.0 / 3.0, 0.0),
            PatternPointCm(5.0 / 3.0, 0.0), PatternPointCm(2.0, 0.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-5, maxNodes = 256
        )

        // The monotone collinear parameter ranges share a non-zero interval.
        assertEquals(PatternCurveSampler.IntersectionStatus.OVERLAP, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicCollinearEndpointTouchRemainsUnresolvedNotOverlap() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 0.0), PatternPointCm(4.0 / 3.0, 0.0),
            PatternPointCm(5.0 / 3.0, 0.0), PatternPointCm(2.0, 0.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-5
        )

        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicSubdivisionReportsExactCoincidentCurvesAsOverlap() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(curve, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.OVERLAP, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicSubdivisionFindsEndpointContact() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.0), PatternPointCm(3.3, 1.0),
            PatternPointCm(3.7, 1.0), PatternPointCm(4.0, 1.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(first, second, 1e-5)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertTrue(result.intersections.any {
            it.lineParameter > 0.999 && it.curveParameter < 0.001
        })
    }

    @Test
    fun cubicCubicSubdivisionReportsUnresolvedSearchAsAmbiguous() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.2),
            PatternPointCm(2.0, -0.2), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(1.0, -1.0), PatternPointCm(1.0, -0.3),
            PatternPointCm(2.0, 0.3), PatternPointCm(2.0, 1.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-9, maxNodes = 1
        )

        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicSubdivisionDetectsExactReverseParameterizationAsOverlap() {
        val forward = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val reverse = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.0), PatternPointCm(2.0, 2.0),
            PatternPointCm(1.0, 2.0), PatternPointCm(0.0, 0.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(forward, reverse)

        assertEquals(PatternCurveSampler.IntersectionStatus.OVERLAP, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicIntersectionParametersConvergeWhenToleranceIsHalved() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(2.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(0.0, 1.0),
            PatternPointCm(2.0, 1.0), PatternPointCm(2.0, 1.0)
        )

        val coarse = PatternCurveSampler.intersectCubicsCm(first, second, 2e-4)
        val fine = PatternCurveSampler.intersectCubicsCm(first, second, 1e-4)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, coarse.status)
        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, fine.status)
        val expectedParameters = listOf(0.2113, 0.7887)
        expectedParameters.forEach { expected ->
            val coarseHit = coarse.intersections.minBy {
                kotlin.math.abs(it.firstParameter - expected)
            }
            val fineHit = fine.intersections.minBy {
                kotlin.math.abs(it.firstParameter - expected)
            }
            assertTrue(kotlin.math.abs(coarseHit.firstParameter - fineHit.firstParameter) < 2e-3)
            assertTrue(kotlin.math.abs(coarseHit.secondParameter - fineHit.secondParameter) < 2e-3)
            assertTrue(fineHit.residualCm <= 2e-4)
        }
    }

    @Test
    fun cubicCubicNearMissWithinSearchToleranceIsNotReportedAsIntersection() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val gapCm = 5e-7
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, gapCm), PatternPointCm(1.0 / 3.0, gapCm),
            PatternPointCm(2.0 / 3.0, gapCm), PatternPointCm(1.0, gapCm)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-6
        )

        // The first cubic is an exact degree-elevated line, so the
        // line/cubic polynomial solver can prove this parallel pair separate.
        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicLargeCoordinateOffsetDoesNotTurnResolvableGapIntoHit() {
        val originCm = 1e12
        val gapCm = 1e-3
        val first = PatternSegment.CubicBezier(
            PatternPointCm(originCm, originCm),
            PatternPointCm(originCm + 1.0 / 3.0, originCm),
            PatternPointCm(originCm + 2.0 / 3.0, originCm),
            PatternPointCm(originCm + 1.0, originCm)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(originCm, originCm + gapCm),
            PatternPointCm(originCm + 1.0 / 3.0, originCm + gapCm),
            PatternPointCm(originCm + 2.0 / 3.0, originCm + gapCm),
            PatternPointCm(originCm + 1.0, originCm + gapCm)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-2
        )

        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicVeryLargeOffsetUsesLocalPrecisionForNearMiss() {
        val originCm = 1e13
        val gapCm = 1e-3
        val first = PatternSegment.CubicBezier(
            PatternPointCm(originCm, originCm),
            PatternPointCm(originCm + 1.0 / 3.0, originCm),
            PatternPointCm(originCm + 2.0 / 3.0, originCm),
            PatternPointCm(originCm + 1.0, originCm)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(originCm, originCm + gapCm),
            PatternPointCm(originCm + 1.0 / 3.0, originCm + gapCm),
            PatternPointCm(originCm + 2.0 / 3.0, originCm + gapCm),
            PatternPointCm(originCm + 1.0, originCm + gapCm)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            first, second, toleranceCm = 1e-2
        )

        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun cubicCubicLargeCoordinateOffsetPreservesExactCrossing() {
        val originCm = 1e13
        val horizontal = PatternSegment.CubicBezier(
            PatternPointCm(originCm, originCm),
            PatternPointCm(originCm + 1.0, originCm),
            PatternPointCm(originCm + 2.0, originCm),
            PatternPointCm(originCm + 3.0, originCm)
        )
        val vertical = PatternSegment.CubicBezier(
            PatternPointCm(originCm + 1.5, originCm - 1.0),
            PatternPointCm(originCm + 1.5, originCm - 1.0 / 3.0),
            PatternPointCm(originCm + 1.5, originCm + 1.0 / 3.0),
            PatternPointCm(originCm + 1.5, originCm + 1.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(
            horizontal, vertical, toleranceCm = 1e-2
        )

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertTrue(result.intersections.isNotEmpty())
        assertEquals(originCm + 1.5, result.intersections.first().point.x, 1e-3)
        assertEquals(originCm, result.intersections.first().point.y, 1e-3)
    }

    @Test
    fun cubicCubicSubdivisionFindsNoIntersectionForSeparatedCurves() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 2.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 2.0)
        )

        val result = PatternCurveSampler.intersectCubicsCm(first, second)

        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun reportsLineCubicCollinearOverlapAsAmbiguous() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 0.0), PatternPointCm(2.0, 0.0),
            PatternPointCm(3.0, 0.0), PatternPointCm(4.0, 0.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.OVERLAP, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun collinearCubicOutsideFiniteLineSegmentIsNone() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(2.0, 0.0), PatternPointCm(7.0 / 3.0, 0.0),
            PatternPointCm(8.0 / 3.0, 0.0), PatternPointCm(3.0, 0.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun collinearCubicTouchingFiniteLineAtSingleEndpointRemainsAmbiguous() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 0.0), PatternPointCm(4.0 / 3.0, 0.0),
            PatternPointCm(5.0 / 3.0, 0.0), PatternPointCm(2.0, 0.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun finiteLineCubicIntersectionRejectsHitOutsideLineSegment() {
        val line = PatternSegment.Line(
            PatternPointCm(2.0, 6.0), PatternPointCm(2.0, 8.0)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 3.0),
            PatternPointCm(4.0, 7.0), PatternPointCm(4.0, 10.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun detectsTangentialCubicContactWithVerticalSquareGuide() {
        val edge = PatternEdge("tangent", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(1.0, 0.0),
                PatternPointCm(-1.0 / 3.0, 1.0),
                PatternPointCm(-1.0 / 3.0, 2.0),
                PatternPointCm(1.0, 3.0)
            )
        ))
        val hits = PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 0.0)
        assertEquals(1, hits.size)
        assertEquals(0.0, hits.single().x, 1e-9)
        assertEquals(1.5, hits.single().y, 1e-8)
    }

    @Test
    fun reportsBothEndpointsWhenStraightEdgeOverlapsVerticalGuide() {
        val edge = PatternEdge("overlap", listOf(
            PatternSegment.Line(PatternPointCm(2.0, 1.0), PatternPointCm(2.0, 5.0))
        ))
        assertEquals(
            listOf(PatternPointCm(2.0, 1.0), PatternPointCm(2.0, 5.0)),
            PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 2.0)
        )
    }

    @Test
    fun returnsNoIntersectionsWhenEdgeDoesNotReachVerticalGuide() {
        val edge = PatternEdge("outside", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0))
        ))
        assertTrue(PatternCurveSampler.intersectionsWithVerticalGuideCm(edge, 3.0).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteVerticalGuide() {
        PatternCurveSampler.intersectionsWithVerticalGuideCm(
            PatternEdge("line", listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 1.0))
            )), Double.NaN
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteLandmarkInDistanceDiagnostic() {
        val edge = PatternEdge(
            "straight",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0)))
        )
        PatternCurveSampler.approximateDistanceToPointCm(
            edge, PatternPointCm(Double.NaN, 1.0)
        )
    }


    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteCoordinatesInDiagnosticEdge() {
        val edge = PatternEdge(
            "invalid",
            listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(Double.NaN, 1.0),
                    PatternPointCm(2.0, 1.0),
                    PatternPointCm(3.0, 0.0)
                )
            )
        )
        PatternCurveSampler.approximateDistanceToPointCm(edge, PatternPointCm(1.0, 1.0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyEdgeInDistanceDiagnostic() {
        PatternCurveSampler.approximateDistanceToPointCm(
            PatternEdge("empty", emptyList()),
            PatternPointCm(1.0, 1.0)
        )
    }


    @Test(expected = IllegalArgumentException::class)
    fun rejectsDiscontinuousSegmentsInsteadOfInventingAConnectingLine() {
        val edge = PatternEdge(
            "discontinuous",
            listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(2.0, 0.0)),
                PatternSegment.Line(PatternPointCm(3.0, 0.0), PatternPointCm(3.0, 4.0))
            )
        )
        PatternCurveSampler.sampleAtOffset(edge, 2.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteCoordinatesWhenSamplingAnEdge() {
        val edge = PatternEdge(
            "invalid",
            listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(1.0, Double.POSITIVE_INFINITY),
                    PatternPointCm(2.0, 1.0),
                    PatternPointCm(3.0, 0.0)
                )
            )
        )
        PatternCurveSampler.sampleAtOffset(edge, 1.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOffsetBeyondEdgeLength() {
        val edge = PatternEdge(
            "line",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(2.0, 0.0)))
        )
        PatternCurveSampler.sampleAtOffset(edge, 2.1)
    }

    @Test
    fun adaptiveArcLengthHandlesNonUniformCollinearParameterizationAndStationaryEndpoint() {
        val edge = PatternEdge("non-uniform-collinear", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 0.0)
            ),
            PatternSegment.CubicBezier(
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(20.0, 0.0)
            )
        ))
        val measured = PatternCurveSampler.measureArcLengthCm(edge)
        assertTrue(measured.converged)
        assertEquals(20.0, measured.lengthCm, 1e-8)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-6)
    }

    @Test
    fun adaptiveArcLengthMatchesReferenceForCurvedCubic() {
        val edge = PatternEdge("curved-reference", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0, 7.0),
                PatternPointCm(8.0, -3.0),
                PatternPointCm(10.0, 4.0)
            )
        ))
        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-9, maxDepth = 24
        )
        assertTrue(measured.converged)
        assertEquals(13.027239874594581, measured.lengthCm, 2e-8)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-9)
    }

    @Test
    fun adaptiveArcLengthAccumulatesIndependentSegmentErrorsAndLengths() {
        val edge = PatternEdge("mixed-segments", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(3.0, 0.0),
                PatternPointCm(5.0, 7.0),
                PatternPointCm(11.0, -3.0),
                PatternPointCm(13.0, 4.0)
            )
        ))
        val curvedOnly = PatternCurveSampler.measureArcLengthCm(
            PatternEdge("curve-only", listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(3.0, 0.0),
                    PatternPointCm(5.0, 7.0),
                    PatternPointCm(11.0, -3.0),
                    PatternPointCm(13.0, 4.0)
                )
            )),
            absoluteToleranceCm = 1e-9,
            maxDepth = 24
        )
        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-9, maxDepth = 24
        )
        assertTrue(measured.converged)
        assertTrue(curvedOnly.converged)
        assertEquals(curvedOnly.lengthCm + 3.0, measured.lengthCm, 2e-8)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-9)
    }


    @Test
    fun adaptiveArcLengthUsesOneGlobalEvaluationBudgetAcrossSegments() {
        val edge = PatternEdge("evaluation-budget", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0, 7.0),
                PatternPointCm(8.0, -3.0),
                PatternPointCm(10.0, 4.0)
            ),
            PatternSegment.CubicBezier(
                PatternPointCm(10.0, 4.0),
                PatternPointCm(12.0, 11.0),
                PatternPointCm(18.0, 1.0),
                PatternPointCm(20.0, 8.0)
            )
        ))
        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-300, maxDepth = 30
        )
        assertFalse(measured.converged)
        // Initial Simpson sampling uses 3 evaluations; every refinement adds 2.
        // The shared edge budget must actually be exhausted, not merely stay below it.
        // With 3 initial samples and pairs of refinement samples, the largest
        // reachable count under the 65,536 cap is exactly 65,535.
        assertEquals(65_535, measured.functionEvaluations)
        assertEquals(Double.MAX_VALUE, measured.estimatedAbsoluteErrorCm, 0.0)
    }

    @Test
    fun adaptiveArcLengthHandlesInteriorStationaryPointAndReversal() {
        // x(t) = (t - 0.5)^2: the derivative is zero at t=0.5
        // and the curve reverses direction there. Its total arc length is 0.5 cm.
        val edge = PatternEdge("interior-stationary-point", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.25, 0.0),
                PatternPointCm(-1.0 / 12.0, 0.0),
                PatternPointCm(-1.0 / 12.0, 0.0),
                PatternPointCm(0.25, 0.0)
            )
        ))
        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-10, maxDepth = 24
        )
        assertTrue(measured.converged)
        assertEquals(0.5, measured.lengthCm, 1e-10)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-10)
    }

    @Test
    fun arcLengthSamplingInvertsNonUniformCubicParameterization() {
        val edge = PatternEdge("non-uniform-line", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 0.0)
            )
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, 5.0)

        assertEquals(5.0, sample.point.x, 1e-6)
        assertEquals(0.0, sample.point.y, 1e-9)
        assertEquals(1.0, sample.tangentX, 1e-9)
        assertEquals(0.0, sample.tangentY, 1e-9)
        assertEquals(5.0, sample.offsetCm, 1e-9)
        assertEquals(10.0, sample.totalLengthCm, 1e-6)
        assertTrue(sample.converged)
        assertTrue(sample.estimatedOffsetErrorCm <= 1e-6)
        assertTrue(sample.estimatedTotalLengthErrorCm <= 1e-6)
        assertTrue(sample.functionEvaluations > 0)
    }

    @Test
    fun lineCubicKeepsTwoCloseCrossingsWithoutInventingStationaryRoot() {
        val firstRoot = 0.45
        val secondRoot = 0.45000004
        val sum = firstRoot + secondRoot
        val product = firstRoot * secondRoot
        val q0 = product
        val q1 = product - sum / 2.0
        val q2 = 1.0 - sum + product
        val y0 = q0
        val y1 = (q0 + 2.0 * q1) / 3.0
        val y2 = (2.0 * q1 + q2) / 3.0
        val y3 = q2
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, y0),
            PatternPointCm(1.0, y1),
            PatternPointCm(2.0, y2),
            PatternPointCm(3.0, y3)
        )
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(2, result.intersections.size)
        assertEquals(firstRoot, result.intersections[0].curveParameter, 2e-8)
        assertEquals(secondRoot, result.intersections[1].curveParameter, 2e-8)
    }

    @Test
    fun lineCubicPreservesRootsCloserThanFixedParameterEpsilon() {
        val firstRoot = 0.45
        val secondRoot = 0.45000005
        val scale = 1e8
        val sum = firstRoot + secondRoot
        val product = firstRoot * secondRoot
        val q0 = scale * product
        val q1 = scale * (product - sum / 2.0)
        val q2 = scale * (1.0 - sum + product)
        val y0 = q0
        val y1 = (q0 + 2.0 * q1) / 3.0
        val y2 = (2.0 * q1 + q2) / 3.0
        val y3 = q2
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, y0),
            PatternPointCm(1.0, y1),
            PatternPointCm(2.0, y2),
            PatternPointCm(3.0, y3)
        )
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, result.status)
        assertEquals(2, result.intersections.size)
        assertEquals(firstRoot, result.intersections[0].curveParameter, 1e-9)
        assertEquals(secondRoot, result.intersections[1].curveParameter, 1e-9)
    }

    @Test
    fun lineCubicRejectsSupportingLineCrossingJustOutsideSegment() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val outsideX = -5e-11
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(outsideX, -1.0),
            PatternPointCm(outsideX, -1.0 / 3.0),
            PatternPointCm(outsideX, 1.0 / 3.0),
            PatternPointCm(outsideX, 1.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun lineCubicFindsExactContactsAtBothFiniteSegmentEndpoints() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val atStart = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -1.0),
            PatternPointCm(0.0, -1.0 / 3.0),
            PatternPointCm(0.0, 1.0 / 3.0),
            PatternPointCm(0.0, 1.0)
        )
        val atEnd = PatternSegment.CubicBezier(
            PatternPointCm(1.0, -1.0),
            PatternPointCm(1.0, -1.0 / 3.0),
            PatternPointCm(1.0, 1.0 / 3.0),
            PatternPointCm(1.0, 1.0)
        )

        val startResult = PatternCurveSampler.intersectLineWithCubicCm(line, atStart)
        val endResult = PatternCurveSampler.intersectLineWithCubicCm(line, atEnd)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, startResult.status)
        assertEquals(1, startResult.intersections.size)
        assertEquals(0.0, startResult.intersections.single().lineParameter, 0.0)
        assertEquals(0.0, startResult.intersections.single().point.x, 0.0)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, endResult.status)
        assertEquals(1, endResult.intersections.size)
        assertEquals(1.0, endResult.intersections.single().lineParameter, 0.0)
        assertEquals(1.0, endResult.intersections.single().point.x, 0.0)
    }

    @Test
    fun lineCubicRejectsSubToleranceCrossingJustOutsideSegmentEndpoint() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val outsideX = -1e-15
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(outsideX, -1.0),
            PatternPointCm(outsideX, -1.0 / 3.0),
            PatternPointCm(outsideX, 1.0 / 3.0),
            PatternPointCm(outsideX, 1.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun lineCubicFindsNonDyadicTangencyAsSingleContact() {
        val tangentParameter = 0.37
        val q0 = tangentParameter * tangentParameter
        val q1 = q0 - tangentParameter
        val q2 = 1.0 - 2.0 * tangentParameter + q0
        val y0 = q0
        val y1 = (q0 + 2.0 * q1) / 3.0
        val y2 = (2.0 * q1 + q2) / 3.0
        val y3 = q2
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, y0),
            PatternPointCm(1.0, y1),
            PatternPointCm(2.0, y2),
            PatternPointCm(3.0, y3)
        )
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)
        )

        val result = PatternCurveSampler.intersectLineWithCubicCm(line, curve)

        // The non-dyadic stationary root has a non-zero floating-point
        // residual at the critical parameter. It cannot be distinguished
        // rigorously from a near miss, so the solver must preserve uncertainty.
        assertEquals(PatternCurveSampler.IntersectionStatus.AMBIGUOUS, result.status)
        assertTrue(result.intersections.isEmpty())
    }

    @Test
    fun arcLengthSamplingReportsResidualWhenToleranceSelectsPreviousLineEndpoint() {
        val edge = PatternEdge("line-boundary-residual", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
            PatternSegment.Line(PatternPointCm(3.0, 0.0), PatternPointCm(3.0, 4.0))
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(
            edge, 3.0 + 2e-7, absoluteToleranceCm = 1e-6
        )

        assertEquals(3.0, sample.point.x, 1e-9)
        assertEquals(0.0, sample.point.y, 1e-9)
        assertEquals(2e-7, sample.estimatedOffsetErrorCm, 1e-12)
        assertTrue(sample.estimatedOffsetErrorCm <= 1e-6)
        assertTrue(sample.converged)
    }

    @Test
    fun arcLengthSamplingCarriesOffsetAcrossConnectedSegments() {
        val edge = PatternEdge("line-and-cubic", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(3.0, 0.0),
                PatternPointCm(3.0, 0.0),
                PatternPointCm(13.0, 0.0),
                PatternPointCm(13.0, 0.0)
            )
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, 8.0)

        assertEquals(8.0, sample.point.x, 1e-6)
        assertEquals(0.0, sample.point.y, 1e-9)
        assertEquals(13.0, sample.totalLengthCm, 1e-6)
        assertEquals(1.0, sample.tangentX, 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun arcLengthSamplingRejectsOffsetBeyondMeasuredLength() {
        val edge = PatternEdge("short-line", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(2.0, 0.0))
        ))
        PatternCurveSampler.sampleAtArcLengthOffset(edge, 2.1)
    }

    @Test
    fun arcLengthSamplingFindsMidpointOfSymmetricCurvedBezier() {
        val edge = PatternEdge("symmetric-cap-curve", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 10.0),
                PatternPointCm(10.0, 10.0),
                PatternPointCm(10.0, 0.0)
            )
        ))
        val length = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-9, maxDepth = 24
        )
        assertTrue(length.converged)

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(
            edge, length.lengthCm / 2.0,
            absoluteToleranceCm = 1e-8, maxDepth = 24
        )

        assertEquals(5.0, sample.point.x, 1e-6)
        assertEquals(7.5, sample.point.y, 1e-6)
        assertEquals(1.0, sample.tangentX, 1e-6)
        assertEquals(0.0, sample.tangentY, 1e-6)
    }

    @Test
    fun arcLengthSamplingUsesForwardSecondDerivativeAtInteriorStationaryPoint() {
        val edge = PatternEdge("interior-stationary-tangent", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(1.0, 0.0),
                PatternPointCm(1.0, 0.0),
                PatternPointCm(0.0, 0.0)
            )
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, 0.75)

        assertEquals(0.75, sample.point.x, 1e-6)
        assertEquals(-1.0, sample.tangentX, 1e-9)
        assertEquals(0.0, sample.tangentY, 1e-9)
    }

    @Test
    fun arcLengthSamplingUsesBackwardLimitAtStationaryEndPoint() {
        val edge = PatternEdge("stationary-endpoint-tangent", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(1.0, 0.0),
                PatternPointCm(1.0, 0.0)
            )
        ))
        val length = PatternCurveSampler.measureArcLengthCm(edge)
        assertTrue(length.converged)

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, length.lengthCm)

        assertEquals(1.0, sample.point.x, 1e-9)
        assertEquals(1.0, sample.tangentX, 1e-9)
        assertEquals(0.0, sample.tangentY, 1e-9)
    }

    @Test
    fun arcLengthSamplingUsesThirdDerivativeAtStationaryStart() {
        val edge = PatternEdge("stationary-start-third-order", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(1.0, 0.0)
            )
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, 0.0)

        assertEquals(1.0, sample.tangentX, 1e-9)
        assertEquals(0.0, sample.tangentY, 1e-9)
    }

    @Test
    fun arcLengthSamplingKeepsTangentDirectionForVerySmallGeometry() {
        val edge = PatternEdge("small-stationary-start", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(1e-15, 0.0)
            )
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, 0.0)

        assertEquals(1.0, sample.tangentX, 1e-9)
        assertEquals(0.0, sample.tangentY, 1e-9)
    }

    @Test
    fun arcLengthSamplingSkipsDegenerateLeadingSegments() {
        val edge = PatternEdge("leading-zero-segment", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)),
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0))
        ))

        val sample = PatternCurveSampler.sampleAtArcLengthOffset(edge, 0.0)

        assertEquals(0.0, sample.point.x, 1e-9)
        assertEquals(0.0, sample.point.y, 1e-9)
        assertEquals(1.0, sample.tangentX, 1e-9)
        assertEquals(4.0, sample.totalLengthCm, 1e-9)
        assertEquals(0.0, sample.estimatedTotalLengthErrorCm, 0.0)
        assertTrue(sample.converged)
    }

    @Test(expected = IllegalStateException::class)
    fun arcLengthSamplingDoesNotReturnPointWhenCurveLengthFailsToConverge() {
        val edge = PatternEdge("unresolved-curve", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0, 9.0),
                PatternPointCm(8.0, 6.0),
                PatternPointCm(10.0, 0.0)
            )
        ))

        PatternCurveSampler.sampleAtArcLengthOffset(
            edge, 5.0, absoluteToleranceCm = 1e-12, maxDepth = 0
        )
    }


    @Test
    fun lineCubicPreservesExactContactsAndRejectsOutsideStartOnReversedLine() {
        val line = PatternSegment.Line(
            PatternPointCm(1.0, 0.0), PatternPointCm(0.0, 0.0)
        )
        val atStart = PatternSegment.CubicBezier(
            PatternPointCm(1.0, -1.0),
            PatternPointCm(1.0, -1.0 / 3.0),
            PatternPointCm(1.0, 1.0 / 3.0),
            PatternPointCm(1.0, 1.0)
        )
        val atEnd = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -1.0),
            PatternPointCm(0.0, -1.0 / 3.0),
            PatternPointCm(0.0, 1.0 / 3.0),
            PatternPointCm(0.0, 1.0)
        )
        val justOutsideStartX = 1.0 + 1e-15
        val outsideStart = PatternSegment.CubicBezier(
            PatternPointCm(justOutsideStartX, -1.0),
            PatternPointCm(justOutsideStartX, -1.0 / 3.0),
            PatternPointCm(justOutsideStartX, 1.0 / 3.0),
            PatternPointCm(justOutsideStartX, 1.0)
        )

        val startResult = PatternCurveSampler.intersectLineWithCubicCm(line, atStart)
        val endResult = PatternCurveSampler.intersectLineWithCubicCm(line, atEnd)
        val outsideResult = PatternCurveSampler.intersectLineWithCubicCm(line, outsideStart)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, startResult.status)
        assertEquals(1, startResult.intersections.size)
        assertEquals(0.0, startResult.intersections.single().lineParameter, 0.0)
        assertEquals(1.0, startResult.intersections.single().point.x, 0.0)

        assertEquals(PatternCurveSampler.IntersectionStatus.DISCRETE, endResult.status)
        assertEquals(1, endResult.intersections.size)
        assertEquals(1.0, endResult.intersections.single().lineParameter, 0.0)
        assertEquals(0.0, endResult.intersections.single().point.x, 0.0)

        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, outsideResult.status)
        assertTrue(outsideResult.intersections.isEmpty())
    }


    @Test(expected = IllegalArgumentException::class)
    fun lineCubicRejectsZeroLengthFiniteSegment() {
        val point = PatternPointCm(2.0, 3.0)
        val line = PatternSegment.Line(point, point)
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(2.0, 2.0),
            PatternPointCm(2.0, 2.5),
            PatternPointCm(2.0, 3.5),
            PatternPointCm(2.0, 4.0)
        )

        PatternCurveSampler.intersectLineWithCubicCm(line, curve)
    }

    @Test
    fun collinearCubicReportsOverlapOnlyWhenItsFiniteTraceOverlapsSegment() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0)
        )
        val overlapping = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 0.0),
            PatternPointCm(1.5, 0.0),
            PatternPointCm(2.5, 0.0),
            PatternPointCm(3.0, 0.0)
        )
        val outside = PatternSegment.CubicBezier(
            PatternPointCm(5.0, 0.0),
            PatternPointCm(5.5, 0.0),
            PatternPointCm(6.5, 0.0),
            PatternPointCm(7.0, 0.0)
        )

        val overlapResult = PatternCurveSampler.intersectLineWithCubicCm(line, overlapping)
        val outsideResult = PatternCurveSampler.intersectLineWithCubicCm(line, outside)

        assertEquals(PatternCurveSampler.IntersectionStatus.OVERLAP, overlapResult.status)
        assertTrue(overlapResult.intersections.isEmpty())
        assertEquals(PatternCurveSampler.IntersectionStatus.NONE, outsideResult.status)
        assertTrue(outsideResult.intersections.isEmpty())
    }


    @Test
    fun arcLengthMeasuresStitchPathWithoutAddingSeamAllowance() {
        val edge = PatternEdge(
            "seam-allowance-metadata",
            listOf(
                PatternSegment.Line(
                    PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)
                ),
                PatternSegment.Line(
                    PatternPointCm(3.0, 0.0), PatternPointCm(3.0, 4.0)
                )
            ),
            seamAllowanceCm = 1.5
        )

        val measured = PatternCurveSampler.measureArcLengthCm(edge)

        assertEquals(7.0, measured.lengthCm, 1e-12)
        assertTrue(measured.converged)
    }


    @Test
    fun adaptiveArcLengthSamplingUsesDistanceInsteadOfBezierParameter() {
        // This cubic lies on a straight line but has strongly non-uniform
        // parameter speed: t=0.5 is x=1.25, while half the arc length is x=5.
        val edge = PatternEdge("non-uniform-parameter", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0, 0.0)
            )
        ))
        val total = PatternCurveSampler.measureArcLengthCm(edge)
        assertTrue(total.converged)
        assertEquals(10.0, total.lengthCm, 1e-8)

        val halfway = PatternCurveSampler.sampleAtArcLengthOffset(
            edge, total.lengthCm / 2.0
        )
        assertTrue(halfway.converged)
        assertTrue(halfway.estimatedOffsetErrorCm <= 1e-6)
        assertTrue(halfway.estimatedTotalLengthErrorCm <= 1e-6)
        assertTrue(halfway.functionEvaluations > 0)
        assertEquals(5.0, halfway.point.x, 1e-4)
        assertEquals(0.0, halfway.point.y, 1e-9)
        assertEquals(0.0, halfway.tangentY, 1e-9)
        assertEquals(1.0, halfway.tangentX, 1e-9)
    }


    @Test
    fun arcLengthSamplingFromEndReversesPathAndTangentWithoutChangingLength() {
        val edge = PatternEdge("reversed-walking-path", listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
            PatternSegment.Line(PatternPointCm(3.0, 0.0), PatternPointCm(3.0, 4.0))
        ))

        val forward = PatternCurveSampler.sampleAtArcLengthOffset(edge, 5.0)
        val backward = PatternCurveSampler.sampleAtArcLengthOffsetFromEnd(edge, 2.0)

        assertTrue(backward.converged)
        assertEquals(7.0, backward.totalLengthCm, 1e-9)
        assertEquals(forward.point.x, backward.point.x, 1e-9)
        assertEquals(forward.point.y, backward.point.y, 1e-9)
        assertEquals(0.0, backward.tangentX, 1e-9)
        assertEquals(-1.0, backward.tangentY, 1e-9)
    }
}
