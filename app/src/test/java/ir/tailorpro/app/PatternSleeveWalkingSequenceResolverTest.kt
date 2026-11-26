package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PatternSleeveWalkingSequenceResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    private fun state(side: PatternSleeveWalkingSide) = PatternSleeveWalkingState(
        side = side,
        transform = PatternRigidTransform2D(),
        activePivot = PatternWalkingPivot(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
        )
    )

    private fun request(
        front: PatternSleeveWalkingState,
        back: PatternSleeveWalkingState
    ) = PatternSleeveWalkingPairResolver.Request(
        front = PatternSleeveWalkingAngleSearchResolver.Request(
            state = front,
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
        ),
        back = PatternSleeveWalkingAngleSearchResolver.Request(
            state = back,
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
        ),
        expectedFrontEaseAdvanceCm = 0.0,
        expectedBackEaseAdvanceCm = 0.0,
        frontEaseToleranceCm = 1e-6,
        backEaseToleranceCm = 1e-6
    )

    @Test
    fun advancesBothHalvesAtomicallyAndStopsWhenBuilderReportsCompletion() {
        val front = state(PatternSleeveWalkingSide.FRONT)
        val back = state(PatternSleeveWalkingSide.BACK)
        val result = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(front, back) { f, b, index ->
                if (index == 0) request(f, b) else null
            }
        )

        assertEquals(PatternSleeveWalkingSequenceResolver.Status.COMPLETED, result.status)
        assertEquals(1, result.completedSteps.size)
        assertEquals(1, result.frontState.stepIndex)
        assertEquals(1, result.backState.stepIndex)
        assertEquals(PatternSleeveWalkingSide.FRONT, result.frontState.side)
        assertEquals(PatternSleeveWalkingSide.BACK, result.backState.side)
        assertNotNull(result.completedSteps.single().front.stepResult?.contact)
        assertNotNull(result.completedSteps.single().back.stepResult?.contact)
    }

    @Test
    fun rejectsStaleStepRequestInsteadOfReusingPreviousPose() {
        val front = state(PatternSleeveWalkingSide.FRONT)
        val back = state(PatternSleeveWalkingSide.BACK)
        val stale = request(front, back)
        val result = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(front, back) { _, _, _ -> stale }
        )

        assertEquals(PatternSleeveWalkingSequenceResolver.Status.STEP_LIMIT_REACHED, result.status)
        assertEquals(1, result.completedSteps.size)
        assertEquals(1, result.frontState.stepIndex)
        assertEquals(1, result.backState.stepIndex)
    }

    @Test
    fun rejectsWrongInitialSideAssignments() {
        val result = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(
                state(PatternSleeveWalkingSide.BACK),
                state(PatternSleeveWalkingSide.FRONT)
            ) { _, _, _ -> null }
        )

        assertEquals(PatternSleeveWalkingSequenceResolver.Status.INVALID_INPUT, result.status)
    }
}
