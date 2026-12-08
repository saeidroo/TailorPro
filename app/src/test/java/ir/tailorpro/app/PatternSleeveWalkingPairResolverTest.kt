package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PatternSleeveWalkingPairResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    private fun state(side: PatternSleeveWalkingSide) = PatternSleeveWalkingState(
        side = side,
        transform = PatternRigidTransform2D(),
        activePivot = PatternWalkingPivot(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
        )
    )

    private fun request(side: PatternSleeveWalkingSide) =
        PatternSleeveWalkingAngleSearchResolver.Request(
            state = state(side),
            sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
            armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
            armholeTransform = PatternRigidTransform2D(),
            minimumDeltaRadians = 0.0,
            maximumDeltaRadians = Math.PI,
            angularStepRadians = Math.PI / 2.0,
            targetSleeveAdvanceCm = 1.0,
            targetArmholeAdvanceCm = 1.0,
            sleeveAdvanceToleranceCm = 1e-6,
            armholeAdvanceToleranceCm = 1e-6
        )

    @Test
    fun resolvesFrontAndBackWithIndependentStatesAndChecksEasePerHalf() {
        val result = PatternSleeveWalkingPairResolver.resolve(
            PatternSleeveWalkingPairResolver.Request(
                front = request(PatternSleeveWalkingSide.FRONT),
                back = request(PatternSleeveWalkingSide.BACK),
                expectedFrontEaseAdvanceCm = 0.0,
                expectedBackEaseAdvanceCm = 0.0,
                frontEaseToleranceCm = 1e-6,
                backEaseToleranceCm = 1e-6
            )
        )

        assertEquals(PatternSleeveWalkingPairResolver.Status.ACCEPTED, result.status)
        assertEquals(0.0, result.frontEaseAdvanceCm!!, 1e-8)
        assertEquals(0.0, result.backEaseAdvanceCm!!, 1e-8)
        assertEquals(
            PatternSleeveWalkingAngleSearchResolver.Status.FOUND,
            result.frontResult!!.status
        )
        assertEquals(
            PatternSleeveWalkingAngleSearchResolver.Status.FOUND,
            result.backResult!!.status
        )
    }

    @Test
    fun recordsMeasuredEaseWithoutInventingPerStepAllocation() {
        val result = PatternSleeveWalkingPairResolver.resolve(
            PatternSleeveWalkingPairResolver.Request(
                front = request(PatternSleeveWalkingSide.FRONT),
                back = request(PatternSleeveWalkingSide.BACK),
                expectedFrontEaseAdvanceCm = null,
                expectedBackEaseAdvanceCm = null
            )
        )

        assertEquals(PatternSleeveWalkingPairResolver.Status.ACCEPTED, result.status)
        assertEquals(0.0, result.frontEaseAdvanceCm!!, 1e-8)
        assertEquals(0.0, result.backEaseAdvanceCm!!, 1e-8)
    }

    @Test
    fun refusesToSwapFrontAndBackWalkingStates() {
        val result = PatternSleeveWalkingPairResolver.resolve(
            PatternSleeveWalkingPairResolver.Request(
                front = request(PatternSleeveWalkingSide.BACK),
                back = request(PatternSleeveWalkingSide.FRONT),
                expectedFrontEaseAdvanceCm = 0.0,
                expectedBackEaseAdvanceCm = 0.0
            )
        )

        assertEquals(PatternSleeveWalkingPairResolver.Status.INVALID_INPUT, result.status)
    }
}
