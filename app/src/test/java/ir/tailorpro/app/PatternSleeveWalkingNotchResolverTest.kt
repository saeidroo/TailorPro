package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingNotchResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    private fun state(side: PatternSleeveWalkingSide) = PatternSleeveWalkingState(
        side = side,
        transform = PatternRigidTransform2D(),
        activePivot = PatternWalkingPivot(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
        )
    )

    private fun pair(front: PatternSleeveWalkingState, back: PatternSleeveWalkingState) =
        PatternSleeveWalkingPairResolver.Request(
            front = angle(front),
            back = angle(back),
            expectedFrontEaseAdvanceCm = 0.0,
            expectedBackEaseAdvanceCm = 0.0,
            frontEaseToleranceCm = 1e-6,
            backEaseToleranceCm = 1e-6
        )

    private fun angle(state: PatternSleeveWalkingState) =
        PatternSleeveWalkingAngleSearchResolver.Request(
            state = state,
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
    fun derivesFrontAndBackNotchStationsFromAcceptedArcProgress() {
        val front = state(PatternSleeveWalkingSide.FRONT)
        val back = state(PatternSleeveWalkingSide.BACK)
        val sequence = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(front, back) { f, b, index ->
                if (index < 2) pair(f, b) else null
            }
        )
        val result = PatternSleeveWalkingNotchResolver.resolve(sequence)

        assertEquals(PatternSleeveWalkingNotchResolver.Status.RESOLVED, result.status)
        assertEquals(2, result.front.size)
        assertEquals(2, result.back.size)
        assertEquals(PatternSleeveWalkingSide.FRONT, result.front.first().side)
        assertEquals(PatternSleeveWalkingSide.BACK, result.back.first().side)
        assertTrue(result.front.zipWithNext().all {
            it.second.sleeveCapDistanceCm > it.first.sleeveCapDistanceCm &&
                it.second.armholeDistanceCm > it.first.armholeDistanceCm
        })
    }

    @Test
    fun refusesToGenerateNotchesFromAnIncompleteSequence() {
        val front = state(PatternSleeveWalkingSide.FRONT)
        val back = state(PatternSleeveWalkingSide.BACK)
        val sequence = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(front, back, maximumSteps = 1) { f, b, _ ->
                pair(f, b)
            }
        )

        assertEquals(
            PatternSleeveWalkingNotchResolver.Status.INCOMPLETE_SEQUENCE,
            PatternSleeveWalkingNotchResolver.resolve(sequence).status
        )
    }
    @Test
    fun rejectsNotchStationsThatDoNotMatchFinalWalkingState() {
        val front = state(PatternSleeveWalkingSide.FRONT)
        val back = state(PatternSleeveWalkingSide.BACK)
        val sequence = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(front, back) { f, b, index ->
                if (index == 0) pair(f, b) else null
            }
        )
        val inconsistent = sequence.copy(
            frontState = sequence.frontState.copy(sleeveProgressCm =
                sequence.frontState.sleeveProgressCm + 0.25)
        )

        assertEquals(
            PatternSleeveWalkingNotchResolver.Status.INVALID_INPUT,
            PatternSleeveWalkingNotchResolver.resolve(inconsistent).status
        )
    }

    @Test
    fun rejectsRepeatedOrOutOfOrderStepIndices() {
        val front = state(PatternSleeveWalkingSide.FRONT)
        val back = state(PatternSleeveWalkingSide.BACK)
        val sequence = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(front, back) { f, b, index ->
                if (index == 0) pair(f, b) else null
            }
        )
        val record = sequence.completedSteps.single()
        val malformed = sequence.copy(
            completedSteps = listOf(record.copy(index = -1))
        )

        assertEquals(
            PatternSleeveWalkingNotchResolver.Status.NON_MONOTONIC_PROGRESS,
            PatternSleeveWalkingNotchResolver.resolve(malformed).status
        )
    }

}
