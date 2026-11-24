package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternCurveSamplerArcLengthTest {
    @Test
    fun measuresNonUniformCollinearBezierWithStationaryEndpoints() {
        val edge = PatternEdge("stationary-endpoints", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 0.0)
            )
        ))

        val measured = PatternCurveSampler.measureArcLengthCm(edge)

        assertTrue(measured.converged)
        assertEquals(10.0, measured.lengthCm, 1e-9)
        assertEquals(0.0, measured.estimatedAbsoluteErrorCm, 1e-12)
        assertEquals(5, measured.functionEvaluations)
    }

    @Test
    fun matchesIndependentReferenceForSymmetricCurvedBezier() {
        val edge = PatternEdge("symmetric-curve", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 10.0),
                PatternPointCm(10.0, 10.0),
                PatternPointCm(10.0, 0.0)
            )
        ))

        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-9, maxDepth = 24
        )

        // Independent high-precision reference integral for this symmetric cubic.
        assertTrue(measured.converged)
        assertEquals(20.0, measured.lengthCm, 1e-8)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-9)
    }

    @Test
    fun distributesToleranceAcrossConnectedCurvedSegments() {
        val edge = PatternEdge("two-curves", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 5.0),
                PatternPointCm(5.0, 5.0),
                PatternPointCm(5.0, 0.0)
            ),
            PatternSegment.CubicBezier(
                PatternPointCm(5.0, 0.0),
                PatternPointCm(5.0, -5.0),
                PatternPointCm(10.0, -5.0),
                PatternPointCm(10.0, 0.0)
            )
        ))

        val measured = PatternCurveSampler.measureArcLengthCm(
            edge, absoluteToleranceCm = 1e-7, maxDepth = 24
        )

        assertTrue(measured.converged)
        assertTrue(measured.lengthCm > 10.0)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-7)
    }
}
