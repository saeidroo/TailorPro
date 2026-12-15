package ir.tailorpro.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingPathCompletionValidatorTest {
    @Test
    fun acceptsProgressAtMeasuredEndpointWithinMeasurementError() {
        assertTrue(
            PatternSleeveWalkingPathCompletionValidator.reachedEnd(
                progressCm = 10.04,
                measuredLengthCm = 10.0,
                estimatedAbsoluteErrorCm = 0.02,
                toleranceCm = 0.03
            )
        )
    }

    @Test
    fun rejectsSequenceStoppedBeforeEndpoint() {
        assertFalse(
            PatternSleeveWalkingPathCompletionValidator.reachedEnd(
                progressCm = 9.8,
                measuredLengthCm = 10.0,
                estimatedAbsoluteErrorCm = 0.01,
                toleranceCm = 0.03
            )
        )
    }

    @Test
    fun rejectsProgressPastEndpointBeyondAllowedError() {
        assertFalse(
            PatternSleeveWalkingPathCompletionValidator.reachedEnd(
                progressCm = 10.2,
                measuredLengthCm = 10.0,
                estimatedAbsoluteErrorCm = 0.01,
                toleranceCm = 0.03
            )
        )
    }

    @Test
    fun rejectsInvalidOrNegativeMeasurements() {
        assertFalse(
            PatternSleeveWalkingPathCompletionValidator.reachedEnd(
                progressCm = -0.1,
                measuredLengthCm = 10.0,
                estimatedAbsoluteErrorCm = 0.0,
                toleranceCm = 0.03
            )
        )
        assertFalse(
            PatternSleeveWalkingPathCompletionValidator.reachedEnd(
                progressCm = 10.0,
                measuredLengthCm = Double.NaN,
                estimatedAbsoluteErrorCm = 0.0,
                toleranceCm = 0.03
            )
        )
    }

    @Test
    fun requiresAllFourPathsToReachTheirOwnEndpoints() {
        assertFalse(
            PatternSleeveWalkingPathCompletionValidator.allReachedEnd(
                frontSleeveProgressCm = 10.0,
                frontSleeveLengthCm = 10.0,
                frontSleeveErrorCm = 0.0,
                frontArmholeProgressCm = 9.0,
                frontArmholeLengthCm = 10.0,
                frontArmholeErrorCm = 0.0,
                backSleeveProgressCm = 10.0,
                backSleeveLengthCm = 10.0,
                backSleeveErrorCm = 0.0,
                backArmholeProgressCm = 10.0,
                backArmholeLengthCm = 10.0,
                backArmholeErrorCm = 0.0,
                toleranceCm = 0.05
            )
        )
    }
}
