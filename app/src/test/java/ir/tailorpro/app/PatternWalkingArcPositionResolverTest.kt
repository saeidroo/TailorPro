package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Test

class PatternWalkingArcPositionResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    @Test
    fun resolvesCumulativeDistanceAcrossPreviousSegments() {
        val path = listOf(
            line(0.0, 0.0, 3.0, 0.0),
            line(3.0, 0.0, 3.0, 4.0)
        )

        val result = PatternWalkingArcPositionResolver.resolve(
            path = path,
            segmentIndex = 1,
            segmentParameter = 0.5
        )

        assertEquals(PatternWalkingArcPositionResolver.Status.RESOLVED, result.status)
        assertEquals(5.0, result.distanceFromPathStartCm!!, 1e-9)
        assertEquals(5.0, result.distanceFromTraversalStartCm!!, 1e-9)
        assertEquals(7.0, result.totalLengthCm!!, 1e-9)
    }

    @Test
    fun reverseTraversalMeasuresFromTheStoredPathEnd() {
        val path = listOf(
            line(0.0, 0.0, 3.0, 0.0),
            line(3.0, 0.0, 3.0, 4.0)
        )

        val result = PatternWalkingArcPositionResolver.resolve(
            path = path,
            segmentIndex = 0,
            segmentParameter = 0.5,
            direction = PatternWalkingArcPositionResolver.Direction.REVERSE
        )

        assertEquals(PatternWalkingArcPositionResolver.Status.RESOLVED, result.status)
        assertEquals(1.5, result.distanceFromPathStartCm!!, 1e-9)
        assertEquals(5.5, result.distanceFromTraversalStartCm!!, 1e-9)
    }

    @Test
    fun resolvesPartialCubicSegmentWithArcLengthRatherThanParameterFraction() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 5.0),
            PatternPointCm(5.0, 5.0),
            PatternPointCm(5.0, 0.0)
        )
        val result = PatternWalkingArcPositionResolver.resolve(
            path = listOf(curve),
            segmentIndex = 0,
            segmentParameter = 0.5,
            absoluteToleranceCm = 1e-5
        )

        assertEquals(PatternWalkingArcPositionResolver.Status.RESOLVED, result.status)
        assertEquals(result.totalLengthCm!! / 2.0, result.distanceFromPathStartCm!!, 0.05)
        assertEquals(true, result.estimatedAbsoluteErrorCm!! <= 1e-5)
    }

    @Test
    fun rejectsOutOfRangeContactParameter() {
        val result = PatternWalkingArcPositionResolver.resolve(
            path = listOf(line(0.0, 0.0, 1.0, 0.0)),
            segmentIndex = 0,
            segmentParameter = 1.1
        )

        assertEquals(PatternWalkingArcPositionResolver.Status.INVALID_INPUT, result.status)
        assertNull(result.distanceFromTraversalStartCm)
    }
}
