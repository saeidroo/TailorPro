package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternLineBoundaryOffsetTest {
    private fun piece(points: List<PatternPointCm>): PatternPieceGeometry {
        val edges = points.indices.map { index ->
            PatternEdge(
                id = "edge-$index",
                segments = listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size]))
            )
        }
        return PatternPieceGeometry(
            id = "offset-test",
            title = "آزمون زاپاس",
            edges = edges,
            label = PatternLabel("آزمون")
        )
    }

    @Test
    fun directCubicOffsetApiReturnsOffsetCurveWithoutPolygonReoffset() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 8.0),
            PatternPointCm(10.0, 8.0),
            PatternPointCm(10.0, 0.0)
        )
        val result = PatternLineBoundaryOffset.offsetCubicCurve(
            curve = curve,
            allowanceCm = 0.75,
            side = 1.0,
            toleranceCm = 0.002
        )
        assertTrue(result.points.size > 2)
        assertTrue(result.points.all { it.isFinite() })
        assertTrue(result.maxSampledOffsetDeviationCm <= 0.002)
        // سمت مثبت، نرمال راست‌گرد مماس را اعمال می‌کند.
        assertEquals(0.75, result.points.first().x, 1e-9)
        assertEquals(9.25, result.points.last().x, 1e-9)
    }

    @Test
    fun directCubicOffsetApiRejectsNegativeAllowance() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 2.0),
            PatternPointCm(3.0, 2.0),
            PatternPointCm(4.0, 0.0)
        )
        assertTrue(runCatching {
            PatternLineBoundaryOffset.offsetCubicCurve(curve, allowanceCm = -0.1)
        }.isFailure)
    }

    @Test
    fun counterClockwiseRectangleOffsetsOutwardByExactDistance() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0),
            PatternPointCm(100.0, 60.0), PatternPointCm(0.0, 60.0)
        ))
        val result = PatternLineBoundaryOffset.offset(input, 1.0)
        assertEquals(PatternPointCm(-1.0, -1.0), result.boundary[0])
        assertEquals(PatternPointCm(101.0, -1.0), result.boundary[1])
        assertEquals(1.0, result.allowanceCm, 0.0)
        assertEquals(4, result.boundary.size - 1)
    }

    @Test
    fun roundJoinCreatesCircularArcAtConvexCorners() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0),
            PatternPointCm(10.0, 8.0), PatternPointCm(0.0, 8.0)
        ))
        val result = PatternLineBoundaryOffset.offset(
            input, allowanceCm = 1.0,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.ROUND,
            maxRoundStepDegrees = 15.0
        )
        assertTrue(result.boundary.size > 5)
        assertTrue(result.boundary.any { kotlin.math.abs(it.x - 10.0) < 1e-9 && kotlin.math.abs(it.y + 1.0) < 1e-9 })
        assertTrue(result.boundary.any { kotlin.math.abs(it.x - 11.0) < 1e-9 && kotlin.math.abs(it.y - 8.0) < 1e-9 })
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
    }

    @Test
    fun bevelJoinConnectsConvexOffsetEndpointsEvenBelowMiterLimit() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0),
            PatternPointCm(10.0, 8.0), PatternPointCm(0.0, 8.0)
        ))
        val result = PatternLineBoundaryOffset.offset(
            input, allowanceCm = 1.0,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.BEVEL
        )
        assertTrue(result.boundary.any { kotlin.math.abs(it.x - 10.0) < 1e-9 && kotlin.math.abs(it.y + 1.0) < 1e-9 })
        assertTrue(result.boundary.any { kotlin.math.abs(it.x - 11.0) < 1e-9 && kotlin.math.abs(it.y) < 1e-9 })
    }

    @Test
    fun clockwiseRectangleAlsoOffsetsOutward() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 60.0),
            PatternPointCm(100.0, 60.0), PatternPointCm(100.0, 0.0)
        ))
        val result = PatternLineBoundaryOffset.offset(input, 1.0)
        assertEquals(PatternPointCm(-1.0, -1.0), result.boundary[0])
        assertTrue(result.signedAreaCm2 < 0.0)
    }

    @Test
    fun bevelsConvexCornersWhenMiterLimitIsExceeded() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(10.0, 0.0),
            PatternPointCm(0.0, 10.0)
        ))
        val result = PatternLineBoundaryOffset.offset(
            input, allowanceCm = 1.0, miterLimit = 1.2
        )
        assertTrue(result.boundary.size > 4)
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
        // Bevel fallback must preserve the input boundary winding.
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun cubicBezierBoundaryIsAdaptivelyFlattenedWithinTolerance() {
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(10.0, 0.0)
        val curved = PatternSegment.CubicBezier(
            start, PatternPointCm(2.0, 0.0), PatternPointCm(8.0, 2.0), end
        )
        val base = piece(listOf(
            start, end, PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val changed = base.copy(edges = base.edges.toMutableList().also {
            it[0] = PatternEdge("curve", listOf(curved))
        })
        val result = PatternLineBoundaryOffset.offset(
            changed, allowanceCm = 1.0, curveToleranceCm = 0.005
        )
        assertTrue(result.boundary.size > 5)
        assertTrue(result.maxCurveApproximationErrorCm <= 0.005)
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
    }

    @Test
    fun tighterTangentTurnLimitProducesDenserCurveSampling() {
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(10.0, 0.0)
        val curve = PatternSegment.CubicBezier(
            start, PatternPointCm(2.0, 0.0),
            PatternPointCm(8.0, 2.0), end
        )
        val base = piece(listOf(
            start, end, PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val changed = base.copy(edges = base.edges.toMutableList().also {
            it[0] = PatternEdge("turn-limited", listOf(curve))
        })
        val coarse = PatternLineBoundaryOffset.offset(
            changed, 0.5, curveToleranceCm = 10.0, maxTangentTurnDegrees = 90.0
        )
        val fine = PatternLineBoundaryOffset.offset(
            changed, 0.5, curveToleranceCm = 10.0, maxTangentTurnDegrees = 5.0
        )
        assertTrue(fine.boundary.size > coarse.boundary.size)
        assertTrue(fine.boundary.all { it.isFinite() })
    }

    @Test
    fun acceptsRegularCubicWithSmallNonZeroEndpointTangent() {
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(10.0, 0.0)
        val curve = PatternSegment.CubicBezier(
            start, PatternPointCm(0.001, 0.0),
            PatternPointCm(9.999, 0.0), end
        )
        val base = piece(listOf(
            start, end, PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val changed = base.copy(edges = base.edges.toMutableList().also {
            it[0] = PatternEdge("shallow-tangent", listOf(curve))
        })
        val result = PatternLineBoundaryOffset.offset(
            changed, allowanceCm = 0.5, curveToleranceCm = 0.02
        )
        assertTrue(result.boundary.all { it.isFinite() })
    }

    @Test
    fun rejectsCubicWhenEndpointTangentIsBelowConfiguredGeometryTolerance() {
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(10.0, 0.0)
        val curve = PatternSegment.CubicBezier(
            start, PatternPointCm(0.001, 0.0),
            PatternPointCm(9.999, 0.0), end
        )
        val base = piece(listOf(
            start, end, PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val changed = base.copy(edges = base.edges.toMutableList().also {
            it[0] = PatternEdge("near-singular", listOf(curve))
        })
        assertTrue(runCatching {
            PatternLineBoundaryOffset.offset(
                changed, allowanceCm = 0.5, toleranceCm = 0.01
            )
        }.isFailure)
    }

    @Test
    fun rejectsCubicCurveWithInteriorZeroTangent() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0),
            PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val cusp = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(1.0, 1.0),
            PatternPointCm(0.0, -1.0)
        )
        val changed = input.copy(edges = input.edges.toMutableList().also {
            it[0] = PatternEdge("singular-curve", listOf(cusp))
        })
        assertTrue(runCatching {
            PatternLineBoundaryOffset.offset(changed, allowanceCm = 0.5)
        }.isFailure)
    }

    @Test
    fun rejectsCurveWhenSubdivisionDepthCannotMeetTolerance() {
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(10.0, 0.0)
        val curved = PatternSegment.CubicBezier(
            start, PatternPointCm(0.0, 10.0), PatternPointCm(10.0, 10.0), end
        )
        val base = piece(listOf(
            start, end, PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val changed = base.copy(edges = base.edges.toMutableList().also {
            it[0] = PatternEdge("curve", listOf(curved))
        })
        assertTrue(runCatching {
            PatternLineBoundaryOffset.offset(
                changed, 1.0, curveToleranceCm = 1e-9, maxSubdivisionDepth = 1
            )
        }.isFailure)
    }

    @Test
    fun rejectsApproximationBudgetSmallerThanClosedBoundaryMinimum() {
        val rectangle = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0),
            PatternPointCm(10.0, 8.0), PatternPointCm(0.0, 8.0)
        ))
        assertTrue(runCatching {
            PatternLineBoundaryOffset.offset(rectangle, 1.0, maxApproximationSegments = 2)
        }.isFailure)
    }

    @Test
    fun rejectsApproximationWhenSegmentBudgetIsExceeded() {
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(10.0, 0.0)
        val curved = PatternSegment.CubicBezier(
            start, PatternPointCm(0.0, 10.0), PatternPointCm(10.0, 10.0), end
        )
        val base = piece(listOf(
            start, end, PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
        ))
        val changed = base.copy(edges = base.edges.toMutableList().also {
            it[0] = PatternEdge("curve", listOf(curved))
        })
        assertTrue(runCatching {
            PatternLineBoundaryOffset.offset(
                changed, 1.0, curveToleranceCm = 0.001,
                maxApproximationSegments = 4
            )
        }.isFailure)
    }

    @Test
    fun rejectsSelfIntersectingInputEvenWhenItsSignedAreaIsNonZero() {
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 4.0),
            PatternPointCm(0.0, 4.0), PatternPointCm(4.0, 0.0),
            PatternPointCm(5.0, -2.0)
        ))
        assertTrue(runCatching { PatternLineBoundaryOffset.offset(input, 0.5) }.isFailure)
    }

    @Test
    fun rejectsSelfIntersectingOffset() {
        // A narrow concave neck collapses when expanded outwards.
        val input = piece(listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0),
            PatternPointCm(8.0, 3.0), PatternPointCm(5.0, 3.0),
            PatternPointCm(5.0, 5.0), PatternPointCm(8.0, 5.0),
            PatternPointCm(8.0, 8.0), PatternPointCm(0.0, 8.0)
        ))
        assertTrue(runCatching { PatternLineBoundaryOffset.offset(input, 2.0) }.isFailure)
    }

    @Test
    fun cubicBoundaryEdgeUsesOutwardNormalForBothWindings() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 8.0),
            PatternPointCm(10.0, 8.0),
            PatternPointCm(10.0, 0.0)
        )
        val counterClockwise = PatternLineBoundaryOffset.offsetCubicBoundaryEdge(
            curve = curve, allowanceCm = 0.75,
            boundarySignedAreaCm2 = 80.0, toleranceCm = 0.002
        )
        val clockwise = PatternLineBoundaryOffset.offsetCubicBoundaryEdge(
            curve = curve, allowanceCm = 0.75,
            boundarySignedAreaCm2 = -80.0, toleranceCm = 0.002
        )
        assertEquals(0.75, counterClockwise.points.first().x, 1e-9)
        assertEquals(9.25, counterClockwise.points.last().x, 1e-9)
        assertEquals(-0.75, clockwise.points.first().x, 1e-9)
        assertEquals(10.75, clockwise.points.last().x, 1e-9)
        assertTrue(counterClockwise.points.all { it.isFinite() })
        assertTrue(clockwise.points.all { it.isFinite() })
        assertTrue(counterClockwise.maxSampledOffsetDeviationCm <= 0.002)
        assertTrue(clockwise.maxSampledOffsetDeviationCm <= 0.002)
    }

    @Test
    fun cubicBoundaryEdgeRejectsUnknownBoundaryWinding() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 4.0),
            PatternPointCm(4.0, 4.0),
            PatternPointCm(4.0, 0.0)
        )
        listOf(0.0, Double.NaN, Double.POSITIVE_INFINITY).forEach { area ->
            assertTrue(runCatching {
                PatternLineBoundaryOffset.offsetCubicBoundaryEdge(
                    curve = curve, allowanceCm = 0.5, boundarySignedAreaCm2 = area
                )
            }.isFailure)
        }
    }
}
