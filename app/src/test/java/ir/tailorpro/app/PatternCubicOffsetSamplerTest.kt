package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternCubicOffsetSamplerTest {
    @Test
    fun offsetsStraightCubicAndReportsZeroSampledDeviation() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(3.0, 0.0),
            PatternPointCm(7.0, 0.0),
            PatternPointCm(10.0, 0.0)
        )
        val result = PatternCubicOffsetSampler.flatten(curve, allowanceCm = 1.0)
        assertEquals(PatternPointCm(0.0, -1.0), result.points.first())
        assertEquals(PatternPointCm(10.0, -1.0), result.points.last())
        assertEquals(0.0, result.maxSampledOffsetDeviationCm, 1e-12)
    }

    @Test
    fun adaptiveSamplingTightensOffsetDeviation() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 8.0),
            PatternPointCm(10.0, 8.0),
            PatternPointCm(10.0, 0.0)
        )
        val result = PatternCubicOffsetSampler.flatten(
            curve, allowanceCm = 0.75, toleranceCm = 0.002,
            maxTangentTurnDegrees = 3.0
        )
        assertTrue(result.points.size > 2)
        assertTrue(result.maxSampledOffsetDeviationCm <= 0.002)
        assertTrue(result.points.all { it.isFinite() })
    }

    @Test
    fun rejectsCubicWithZeroEndpointTangent() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0, 1.0),
            PatternPointCm(4.0, 0.0)
        )
        assertTrue(runCatching {
            PatternCubicOffsetSampler.flatten(curve, allowanceCm = 0.5)
        }.isFailure)
    }

    @Test
    fun rejectsInvalidSubdivisionBudget() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 2.0),
            PatternPointCm(3.0, 2.0),
            PatternPointCm(4.0, 0.0)
        )
        assertTrue(runCatching {
            PatternCubicOffsetSampler.flatten(curve, 0.5, maxSegments = 1,
                toleranceCm = 1e-9, maxDepth = 1)
        }.isFailure)
    }
}
