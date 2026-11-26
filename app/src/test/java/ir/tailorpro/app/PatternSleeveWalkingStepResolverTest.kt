package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingStepResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    @Test
    fun acceptsOneSupportedContactAndMovesThePinWithoutDriftingTheSleeve() {
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.FRONT,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            )
        )
        val result = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = state,
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = Math.PI / 2.0
            )
        )

        assertEquals(PatternSleeveWalkingStepResolver.Status.ACCEPTED, result.status)
        assertNotNull(result.contact)
        assertNotNull(result.nextState)
        assertEquals(0.0, result.contact!!.point.x, 1e-8)
        assertEquals(2.0, result.contact!!.point.y, 1e-8)
        assertEquals(2.0, result.contactLocalPoint!!.x, 1e-8)
        assertEquals(0.0, result.contactLocalPoint!!.y, 1e-8)
        assertEquals(1, result.nextState!!.stepIndex)
        assertEquals(1.0, result.nextState!!.sleeveProgressCm, 1e-8)
        assertEquals(1.0, result.nextState!!.armholeProgressCm, 1e-8)
        assertEquals(0.0,
            result.nextState.transform.transformPoint(result.nextState.activePivot.localPoint)
                .distanceTo(result.nextState.activePivot.assemblyPoint), 1e-8
        )
        assertEquals(0, state.stepIndex)
    }

    @Test
    fun rejectsMultipleContactsWithoutAdvancingState() {
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.BACK,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            )
        )
        val result = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = state,
                sleeveCapPath = listOf(
                    PatternSegment.CubicBezier(
                        PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 4.0),
                        PatternPointCm(4.0, 4.0), PatternPointCm(4.0, 0.0)
                    )
                ),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = 0.0
            )
        )

        assertEquals(PatternSleeveWalkingStepResolver.Status.MULTIPLE_CONTACTS, result.status)
        assertNull(result.nextState)
        assertNull(result.contact)
        assertEquals(0, state.stepIndex)
    }

    @Test
    fun ignoresAlreadyConsumedActivePivotAndAcceptsTheNextUniqueContact() {
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.FRONT,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            )
        )
        val result = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = state,
                sleeveCapPath = listOf(line(0.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(
                    line(0.0, 0.0, 2.0, 2.0),
                    line(2.0, 2.0, 0.0, 4.0)
                ),
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = Math.PI / 2.0
            )
        )

        assertEquals(PatternSleeveWalkingStepResolver.Status.ACCEPTED, result.status)
        assertEquals(2, result.contactResult!!.contacts.size)
        assertEquals(0.0, result.contact!!.point.x, 1e-8)
        assertEquals(4.0, result.contact!!.point.y, 1e-8)
        assertEquals(4.0, result.contactLocalPoint!!.x, 1e-8)
        assertEquals(0.0, result.contactLocalPoint!!.y, 1e-8)
        assertEquals(1, result.nextState!!.stepIndex)
    }

    @Test
    fun rejectsNoContactWithoutInventingANewPin() {
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.FRONT,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            )
        )
        val result = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = state,
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 5.0, 5.0, 5.0)),
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = Math.PI / 2.0
            )
        )

        assertEquals(PatternSleeveWalkingStepResolver.Status.NO_CONTACT, result.status)
        assertNull(result.nextState)
        assertNull(result.contactLocalPoint)
    }
    @Test
    fun refusesContactThatDoesNotAdvanceBothSeamsAndKeepsOriginalState() {
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.FRONT,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            ),
            sleeveProgressCm = 1.0,
            armholeProgressCm = 0.0
        )
        val result = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = state,
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = Math.PI / 2.0
            )
        )

        assertEquals(
            PatternSleeveWalkingStepResolver.Status.SLEEVE_NOT_ADVANCED,
            result.status
        )
        assertNull(result.nextState)
        assertEquals(1.0, state.sleeveProgressCm, 0.0)
        assertEquals(0.0, state.armholeProgressCm, 0.0)
    }

    @Test
    fun persistsBothCumulativeProgressValuesAfterAnAcceptedStep() {
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.BACK,
            transform = PatternRigidTransform2D(),
            activePivot = PatternWalkingPivot(
                PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
            )
        )
        val result = PatternSleeveWalkingStepResolver.resolve(
            PatternSleeveWalkingStepResolver.Request(
                state = state,
                sleeveCapPath = listOf(line(1.0, 0.0, 4.0, 0.0)),
                armholePath = listOf(line(-1.0, 2.0, 5.0, 2.0)),
                armholeTransform = PatternRigidTransform2D(),
                proposedDeltaRadians = Math.PI / 2.0
            )
        )

        assertEquals(PatternSleeveWalkingStepResolver.Status.ACCEPTED, result.status)
        assertEquals(1.0, result.nextState!!.sleeveProgressCm, 1e-8)
        assertEquals(1.0, result.nextState!!.armholeProgressCm, 1e-8)
        assertEquals(0.0, state.sleeveProgressCm, 0.0)
        assertEquals(0.0, state.armholeProgressCm, 0.0)
    }

}
