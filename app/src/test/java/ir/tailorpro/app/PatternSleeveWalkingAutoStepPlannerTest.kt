package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingAutoStepPlannerTest {
    private fun line(length: Double) = listOf(
        PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(length, 0.0))
    )

    private fun context(
        side: PatternSleeveWalkingSide,
        sleeveLength: Double,
        armholeLength: Double,
        sleeveProgress: Double = 0.0,
        armholeProgress: Double = 0.0
    ) = PatternSleeveWalkingDraftingIntegrator.HalfContext(
        state = PatternSleeveWalkingState(
            side = side,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            ),
            sleeveProgressCm = sleeveProgress,
            armholeProgressCm = armholeProgress
        ),
        sleeveCapPath = line(sleeveLength),
        armholePath = line(armholeLength),
        expectedTotalEaseCm = sleeveLength - armholeLength
    )

    @Test
    fun derivesStepTargetsFromRemainingMeasuredPathsWithoutAllocatingEase() {
        val result = PatternSleeveWalkingAutoStepPlanner.resolve(
            front = context(PatternSleeveWalkingSide.FRONT, 12.0, 10.0, 2.0, 1.0),
            back = context(PatternSleeveWalkingSide.BACK, 14.0, 11.0, 4.0, 3.0),
            stepIndex = 0,
            maximumSteps = 4,
            endpointToleranceCm = 0.01
        )

        assertEquals(PatternSleeveWalkingAutoStepPlanner.Status.READY, result.status)
        val plan = result.plan!!
        assertEquals(2.5, plan.front.targetSleeveAdvanceCm, 1e-9)
        assertEquals(2.25, plan.front.targetArmholeAdvanceCm, 1e-9)
        assertEquals(2.5, plan.back.targetSleeveAdvanceCm, 1e-9)
        assertEquals(2.0, plan.back.targetArmholeAdvanceCm, 1e-9)
        assertNull(plan.front.expectedEaseAdvanceCm)
        assertNull(plan.back.expectedEaseAdvanceCm)
    }

    @Test
    fun reportsCompleteOnlyWhenAllFourPathsReachTheirEndpoints() {
        val result = PatternSleeveWalkingAutoStepPlanner.resolve(
            front = context(PatternSleeveWalkingSide.FRONT, 10.0, 9.0, 10.0, 9.0),
            back = context(PatternSleeveWalkingSide.BACK, 12.0, 11.0, 12.0, 11.0),
            stepIndex = 3,
            maximumSteps = 4,
            endpointToleranceCm = 0.01
        )
        assertEquals(PatternSleeveWalkingAutoStepPlanner.Status.TRAVERSAL_COMPLETE, result.status)
        assertNull(result.plan)
    }

    @Test
    fun refusesToInventStepWhenOneOfFourPathsHasAlreadyEnded() {
        val result = PatternSleeveWalkingAutoStepPlanner.resolve(
            front = context(PatternSleeveWalkingSide.FRONT, 10.0, 9.0, 10.0, 8.0),
            back = context(PatternSleeveWalkingSide.BACK, 12.0, 11.0, 9.0, 8.0),
            stepIndex = 0,
            maximumSteps = 4,
            endpointToleranceCm = 0.01
        )
        assertEquals(
            PatternSleeveWalkingAutoStepPlanner.Status.ONE_OR_MORE_PATHS_EXHAUSTED,
            result.status
        )
        assertNull(result.plan)
    }

    @Test
    fun rejectsInvalidAngleSearchPolicy() {
        val result = PatternSleeveWalkingAutoStepPlanner.resolve(
            front = context(PatternSleeveWalkingSide.FRONT, 12.0, 10.0),
            back = context(PatternSleeveWalkingSide.BACK, 14.0, 11.0),
            stepIndex = 0,
            maximumSteps = 4,
            endpointToleranceCm = 0.01,
            policy = PatternSleeveWalkingAutoStepPlanner.Policy(
                minimumDeltaRadians = 1.0,
                maximumDeltaRadians = -1.0
            )
        )
        assertEquals(PatternSleeveWalkingAutoStepPlanner.Status.INVALID_INPUT, result.status)
        assertNull(result.plan)
    }
}
