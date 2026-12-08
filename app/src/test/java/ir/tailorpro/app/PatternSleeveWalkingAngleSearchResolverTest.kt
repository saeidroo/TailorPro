package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingAngleSearchResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    private fun state() = PatternSleeveWalkingState(
        side = PatternSleeveWalkingSide.FRONT,
        transform = PatternRigidTransform2D(),
        activePivot = PatternWalkingPivot(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
        )
    )

    @Test
    fun selectsOnlyAngleThatAdvancesBothSeamsByRequestedAmount() {
        val result = PatternSleeveWalkingAngleSearchResolver.resolve(
            PatternSleeveWalkingAngleSearchResolver.Request(
                state = state(),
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
        )

        assertEquals(PatternSleeveWalkingAngleSearchResolver.Status.FOUND, result.status)
        assertEquals(Math.PI / 2.0, result.selectedDeltaRadians!!, 1e-10)
        assertEquals(1.0, result.stepResult!!.sleeveProgressCm!!, 1e-8)
        assertEquals(1.0, result.stepResult!!.armholeProgressCm!!, 1e-8)
        assertTrue(result.evaluations in 1..64)
    }

    @Test
    fun refusesToInventAngleWhenTargetSeamAdvanceCannotBeMet() {
        val result = PatternSleeveWalkingAngleSearchResolver.resolve(
            PatternSleeveWalkingAngleSearchResolver.Request(
                state = state(),
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                minimumDeltaRadians = 0.0,
                maximumDeltaRadians = Math.PI,
                angularStepRadians = Math.PI / 2.0,
                targetSleeveAdvanceCm = 10.0,
                targetArmholeAdvanceCm = 10.0
            )
        )

        assertEquals(
            PatternSleeveWalkingAngleSearchResolver.Status.NO_FEASIBLE_STEP,
            result.status
        )
        assertNull(result.selectedDeltaRadians)
        assertNull(result.stepResult)
    }

    @Test
    fun findsNarrowContactWindowWhenNoCoarseAngleIsFeasible() {
        val sleeve = listOf(line(1.0, 0.0, 4.0, 0.0))
        val armhole = listOf(line(1.44, 1.5, 1.47, 1.5))
        val initial = state()
        val expectedAngle = 0.8
        val sampled = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = initial,
                sleeveCapPath = sleeve,
                armholePath = armhole,
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = expectedAngle
            )
        )
        assertEquals(PatternSleeveWalkingStepResolver.Status.ACCEPTED, sampled.status)
        val sleeveAdvance = sampled.sleeveProgressCm!! - initial.sleeveProgressCm
        val armholeAdvance = sampled.armholeProgressCm!! - initial.armholeProgressCm

        val result = PatternSleeveWalkingAngleSearchResolver.resolve(
            PatternSleeveWalkingAngleSearchResolver.Request(
                state = initial,
                sleeveCapPath = sleeve,
                armholePath = armhole,
                armholeTransform = PatternRigidTransform2D(),
                minimumDeltaRadians = 0.7,
                maximumDeltaRadians = 0.9,
                angularStepRadians = 0.2,
                targetSleeveAdvanceCm = sleeveAdvance,
                targetArmholeAdvanceCm = armholeAdvance,
                sleeveAdvanceToleranceCm = 1e-6,
                armholeAdvanceToleranceCm = 1e-6,
                maximumEvaluations = 8,
                refinementLevels = 1
            )
        )

        assertEquals(PatternSleeveWalkingAngleSearchResolver.Status.FOUND, result.status)
        assertEquals(expectedAngle, result.selectedDeltaRadians!!, 1e-9)
        assertTrue(result.evaluations >= 3)
    }

    @Test
    fun rejectsRefinementDepthOutsideSupportedBound() {
        val result = PatternSleeveWalkingAngleSearchResolver.resolve(
            PatternSleeveWalkingAngleSearchResolver.Request(
                state = state(),
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                minimumDeltaRadians = 0.0,
                maximumDeltaRadians = Math.PI,
                angularStepRadians = Math.PI / 2.0,
                targetSleeveAdvanceCm = 1.0,
                targetArmholeAdvanceCm = 1.0,
                refinementLevels = 9
            )
        )

        assertEquals(PatternSleeveWalkingAngleSearchResolver.Status.INVALID_INPUT, result.status)
        assertEquals(0, result.evaluations)
    }

    @Test
    fun rejectsSearchRangeThatExceedsEvaluationBudget() {
        val result = PatternSleeveWalkingAngleSearchResolver.resolve(
            PatternSleeveWalkingAngleSearchResolver.Request(
                state = state(),
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                minimumDeltaRadians = -Math.PI,
                maximumDeltaRadians = Math.PI,
                angularStepRadians = 0.01,
                targetSleeveAdvanceCm = 1.0,
                targetArmholeAdvanceCm = 1.0,
                maximumEvaluations = 10
            )
        )

        assertEquals(PatternSleeveWalkingAngleSearchResolver.Status.INVALID_INPUT, result.status)
        assertNull(result.stepResult)
    }
}
