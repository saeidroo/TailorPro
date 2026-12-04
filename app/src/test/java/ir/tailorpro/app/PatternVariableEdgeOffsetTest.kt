package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternVariableEdgeOffsetTest {
    private fun rectangle(clockwise: Boolean = false): PatternPieceGeometry {
        val points = if (clockwise) listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 8.0),
            PatternPointCm(10.0, 8.0), PatternPointCm(10.0, 0.0)
        ) else listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0),
            PatternPointCm(10.0, 8.0), PatternPointCm(0.0, 8.0)
        )
        val edges = points.indices.map { i ->
            PatternEdge("edge-$i", listOf(PatternSegment.Line(points[i], points[(i + 1) % points.size])))
        }
        return PatternPieceGeometry("variable-offset", "آزمون زاپاس متغیر", edges, label = PatternLabel("آزمون"))
    }

    private fun withAllowances(piece: PatternPieceGeometry, values: List<Double>) =
        piece.copy(edges = piece.edges.mapIndexed { index, edge ->
            edge.copy(seamAllowanceCm = values[index])
        })

    @Test
    fun appliesDifferentAllowanceToEachRectangleEdge() {
        val input = withAllowances(rectangle(), listOf(1.0, 2.0, 3.0, 4.0))
        val result = PatternVariableEdgeOffset.offset(input)
        assertEquals(
            listOf(
                PatternPointCm(-4.0, -1.0), PatternPointCm(12.0, -1.0),
                PatternPointCm(12.0, 11.0), PatternPointCm(-4.0, 11.0),
                PatternPointCm(-4.0, -1.0)
            ),
            result.boundary
        )
        assertEquals(1.0, result.edgeAllowancesCm["edge-0"]!!, 0.0)
        assertEquals(2.0, result.edgeAllowancesCm["edge-1"]!!, 0.0)
    }

    @Test
    fun roundJoinInterpolatesDifferentAdjacentAllowances() {
        val input = withAllowances(rectangle(), listOf(1.0, 2.0, 3.0, 4.0))
        val result = PatternVariableEdgeOffset.offset(
            input,
            joinStyle = PatternVariableEdgeOffset.JoinStyle.ROUND,
            maxRoundStepDegrees = 15.0
        )
        assertTrue(result.boundary.size > 5)
        // گوشه پایین-راست: ابتدا شعاع ۱ و انتها شعاع ۲.
        assertTrue(result.boundary.any {
            kotlin.math.abs(it.x - 10.0) < 1e-8 &&
                kotlin.math.abs(it.y + 1.0) < 1e-8
        })
        assertTrue(result.boundary.any {
            kotlin.math.abs(it.x - 12.0) < 1e-8 &&
                kotlin.math.abs(it.y) < 1e-8
        })
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
    }

    @Test
    fun roundJoinRejectsInvalidAngularStep() {
        val input = withAllowances(rectangle(), listOf(1.0, 2.0, 3.0, 4.0))
        try {
            PatternVariableEdgeOffset.offset(input, maxRoundStepDegrees = 0.0)
            throw AssertionError("Expected invalid angular step to be rejected")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun zeroAllowanceLeavesItsEdgeOnOriginalBoundary() {
        val input = withAllowances(rectangle(), listOf(0.0, 2.0, 0.0, 2.0))
        val result = PatternVariableEdgeOffset.offset(input)
        fun containsDirectedSegment(start: PatternPointCm, end: PatternPointCm): Boolean =
            result.boundary.zipWithNext().any { (a, b) ->
                a.distanceTo(start) <= 1e-8 && b.distanceTo(end) <= 1e-8
            }

        // Both zero-allowance edges must remain exactly on their original
        // sewing lines, while their adjacent 2 cm edges keep the outer offset.
        assertTrue(containsDirectedSegment(PatternPointCm(0.0, 0.0), PatternPointCm(12.0, 0.0)))
        assertTrue(containsDirectedSegment(PatternPointCm(12.0, 8.0), PatternPointCm(0.0, 8.0)))
        assertTrue(containsDirectedSegment(PatternPointCm(14.0, 0.0), PatternPointCm(14.0, 8.0)))
        assertTrue(containsDirectedSegment(PatternPointCm(-2.0, 8.0), PatternPointCm(-2.0, 0.0)))
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun supportsClockwiseBoundaryAndPreservesWinding() {
        val input = withAllowances(rectangle(clockwise = true), listOf(1.0, 2.0, 3.0, 4.0))
        val result = PatternVariableEdgeOffset.offset(input)
        assertTrue(result.signedAreaCm2 < 0.0)
        assertEquals(result.boundary.first(), result.boundary.last())
    }

    @Test
    fun rejectsNegativeOrNonFiniteAllowance() {
        val negative = withAllowances(rectangle(), listOf(1.0, -1.0, 1.0, 1.0))
        val infinite = withAllowances(rectangle(), listOf(1.0, Double.POSITIVE_INFINITY, 1.0, 1.0))
        assertTrue(runCatching { PatternVariableEdgeOffset.offset(negative) }.isFailure)
        assertTrue(runCatching { PatternVariableEdgeOffset.offset(infinite) }.isFailure)
    }

    @Test
    fun adaptivelyFlattensCurvedEdgeAndAppliesItsOwnAllowance() {
        val input = rectangle()
        val top = input.edges[2].copy(
            segments = listOf(PatternSegment.CubicBezier(
                PatternPointCm(10.0, 8.0), PatternPointCm(8.0, 11.0),
                PatternPointCm(2.0, 11.0), PatternPointCm(0.0, 8.0)
            )),
            seamAllowanceCm = 0.75
        )
        val changed = input.copy(edges = input.edges.toMutableList().also { it[2] = top })
        val result = PatternVariableEdgeOffset.offset(changed, curveToleranceCm = 0.01)
        assertTrue(result.maxCurveApproximationErrorCm in 0.0..0.01)
        assertEquals(0.75, result.edgeAllowancesCm["edge-2"]!!, 0.0)
        assertTrue(result.boundary.size > 5)
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun rejectsTangentTurnLimitsOutsideSupportedRange() {
        val input = rectangle()
        assertTrue(runCatching {
            PatternVariableEdgeOffset.offset(input, maxTangentTurnDegrees = 0.0)
        }.isFailure)
        assertTrue(runCatching {
            PatternVariableEdgeOffset.offset(input, maxTangentTurnDegrees = 90.0001)
        }.isFailure)
        assertTrue(runCatching {
            PatternVariableEdgeOffset.offset(input, maxTangentTurnDegrees = Double.NaN)
        }.isFailure)
    }

    @Test
    fun tighterTangentTurnLimitProducesDenserVariableOffsetSampling() {
        val input = rectangle()
        val top = input.edges[2].copy(
            segments = listOf(PatternSegment.CubicBezier(
                PatternPointCm(10.0, 8.0), PatternPointCm(8.0, 11.0),
                PatternPointCm(2.0, 11.0), PatternPointCm(0.0, 8.0)
            )),
            seamAllowanceCm = 0.75
        )
        val changed = input.copy(edges = input.edges.toMutableList().also { it[2] = top })
        val coarse = PatternVariableEdgeOffset.offset(
            changed, curveToleranceCm = 10.0, maxTangentTurnDegrees = 90.0
        )
        val fine = PatternVariableEdgeOffset.offset(
            changed, curveToleranceCm = 10.0, maxTangentTurnDegrees = 5.0
        )
        assertTrue(fine.boundary.size > coarse.boundary.size)
        assertTrue(fine.boundary.all { it.isFinite() })
    }

    @Test
    fun rejectsCurveWhenApproximationSegmentBudgetIsTooSmall() {
        val input = rectangle()
        val top = input.edges[2].copy(segments = listOf(PatternSegment.CubicBezier(
            PatternPointCm(10.0, 8.0), PatternPointCm(8.0, 11.0),
            PatternPointCm(2.0, 11.0), PatternPointCm(0.0, 8.0)
        )))
        val changed = input.copy(edges = input.edges.toMutableList().also { it[2] = top })
        assertTrue(runCatching {
            PatternVariableEdgeOffset.offset(changed, curveToleranceCm = 0.001, maxApproximationSegments = 4)
        }.isFailure)
    }

    @Test
    fun uniformPerEdgeAllowanceMatchesUniformOffsetForRectangle() {
        val input = withAllowances(rectangle(), listOf(1.25, 1.25, 1.25, 1.25))
        val variable = PatternVariableEdgeOffset.offset(input)
        val uniform = PatternLineBoundaryOffset.offset(input, allowanceCm = 1.25)
        assertEquals(uniform.boundary, variable.boundary)
        assertEquals(uniform.signedAreaCm2, variable.signedAreaCm2, 1e-9)
    }

    @Test
    fun rejectsSelfIntersectingInputBoundary() {
        val points = listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 10.0),
            PatternPointCm(0.0, 10.0), PatternPointCm(10.0, 0.0)
        )
        val edges = points.indices.map { i ->
            PatternEdge("cross-$i", listOf(PatternSegment.Line(points[i], points[(i + 1) % points.size])), 0.5)
        }
        val bowTie = PatternPieceGeometry("bow-tie", "مرز خودمتقاطع", edges, label = PatternLabel("آزمون"))
        assertTrue(runCatching { PatternVariableEdgeOffset.offset(bowTie) }.isFailure)
    }

    @Test
    fun rejectsDuplicateEdgeIdentifiers() {
        val input = rectangle()
        val duplicate = input.copy(edges = input.edges.mapIndexed { index, edge ->
            if (index == 1) edge.copy(id = input.edges.first().id) else edge
        })
        assertTrue(runCatching { PatternVariableEdgeOffset.offset(duplicate) }.isFailure)
    }

    @Test
    fun preservesAreaWhenPatternIsFarFromCoordinateOrigin() {
        val base = withAllowances(rectangle(), listOf(1.0, 1.0, 1.0, 1.0))
        val shift = 1_000_000_000.0
        val translated = base.copy(edges = base.edges.map { edge ->
            edge.copy(segments = edge.segments.map { segment ->
                PatternSegment.Line(
                    PatternPointCm(segment.start.x + shift, segment.start.y + shift),
                    PatternPointCm(segment.end.x + shift, segment.end.y + shift)
                )
            })
        })
        val result = PatternVariableEdgeOffset.offset(translated)
        assertEquals(120.0, result.signedAreaCm2, 1e-6)
    }

    @Test
    fun joinsConcaveCornerWithDifferentAdjacentAllowances() {
        val points = listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(6.0, 0.0),
            PatternPointCm(6.0, 2.0), PatternPointCm(2.0, 2.0),
            PatternPointCm(2.0, 6.0), PatternPointCm(0.0, 6.0)
        )
        val allowances = listOf(0.5, 0.5, 0.5, 1.0, 0.5, 0.5)
        val edges = points.indices.map { index ->
            PatternEdge(
                "notch-$index",
                listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size])),
                allowances[index]
            )
        }
        val lShape = PatternPieceGeometry(
            "concave-l", "آزمون گوشه مقعر", edges, label = PatternLabel("آزمون")
        )

        val result = PatternVariableEdgeOffset.offset(lShape)

        // تقاطع دو خط Offset در گوشه مقعر (2,2): x=3 و y=2.5
        assertTrue(result.boundary.contains(PatternPointCm(3.0, 2.5)))
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun rejectsCubicCurveWithInteriorZeroTangentBeforeOffset() {
        val input = rectangle()
        val cusp = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(1.0, 1.0),
            PatternPointCm(0.0, -1.0)
        )
        val changed = input.copy(edges = input.edges.toMutableList().also {
            it[0] = PatternEdge("singular-curve", listOf(cusp), 0.5)
        })
        assertTrue(runCatching {
            PatternVariableEdgeOffset.offset(changed)
        }.isFailure)
    }

    @Test
    fun rejectsOffsetThatCollapsesNarrowConcaveNotch() {
        val points = listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(6.0, 0.0),
            PatternPointCm(6.0, 2.0), PatternPointCm(2.0, 2.0),
            PatternPointCm(2.0, 6.0), PatternPointCm(0.0, 6.0)
        )
        val edges = points.indices.map { index ->
            PatternEdge(
                "narrow-notch-$index",
                listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size])),
                if (index == 2) 5.0 else 0.5
            )
        }
        val piece = PatternPieceGeometry(
            "collapsed-notch", "آزمون فرورفتگی باریک", edges,
            label = PatternLabel("آزمون")
        )

        // تا زمان پیاده‌سازی برش/اتحاد چندضلعی، خروجی فروپاشیده باید رد شود.
        assertTrue(runCatching { PatternVariableEdgeOffset.offset(piece) }.isFailure)
    }
}
