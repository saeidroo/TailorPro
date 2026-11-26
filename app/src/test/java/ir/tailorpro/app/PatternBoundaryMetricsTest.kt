package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternBoundaryMetricsTest {
    private fun rectangle(reverse: Boolean = false, curvedBottom: Boolean = false): PatternPieceGeometry {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(100.0, 0.0)
        val p2 = PatternPointCm(100.0, 60.0)
        val p3 = PatternPointCm(0.0, 60.0)
        val forward = listOf(
            if (curvedBottom) PatternSegment.CubicBezier(
                p0, PatternPointCm(25.0, 0.0), PatternPointCm(75.0, 0.0), p1
            ) else PatternSegment.Line(p0, p1),
            PatternSegment.Line(p1, p2),
            PatternSegment.Line(p2, p3),
            PatternSegment.Line(p3, p0)
        )
        val segments = if (reverse) forward.asReversed().map { segment ->
            when (segment) {
                is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
                is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                    segment.end, segment.control2, segment.control1, segment.start
                )
            }
        } else forward
        return PatternPieceGeometry(
            id = "rectangle",
            title = "مستطیل",
            edges = segments.mapIndexed { index, segment ->
                PatternEdge("edge-$index", listOf(segment))
            },
            label = PatternLabel("مستطیل")
        )
    }

    @Test
    fun counterClockwiseRectangleHasPositiveSignedArea() {
        assertEquals(6000.0, PatternBoundaryMetrics.signedAreaCm2(rectangle()), 1e-8)
    }

    @Test
    fun reversingBoundaryChangesOnlyAreaSign() {
        assertEquals(-6000.0, PatternBoundaryMetrics.signedAreaCm2(rectangle(reverse = true)), 1e-8)
    }

    @Test
    fun cubicBezierBoundaryIsIntegratedWithoutPolylineFlattening() {
        assertEquals(6000.0, PatternBoundaryMetrics.signedAreaCm2(rectangle(curvedBottom = true)), 1e-8)
    }

    @Test
    fun openBoundaryIsRejected() {
        val open = rectangle().copy(edges = rectangle().edges.dropLast(1))
        val errors = runCatching { PatternBoundaryMetrics.signedAreaCm2(open) }
        assertTrue(errors.isFailure)
    }

    @Test
    fun disconnectedBoundaryIsRejected() {
        val source = rectangle()
        val changed = source.edges.toMutableList()
        changed[1] = changed[1].copy(segments = listOf(
            PatternSegment.Line(PatternPointCm(101.0, 0.0), PatternPointCm(100.0, 60.0))
        ))
        val errors = runCatching {
            PatternBoundaryMetrics.signedAreaCm2(source.copy(edges = changed))
        }
        assertTrue(errors.isFailure)
    }
}
