package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingStateTest {
    @Test
    fun walkingRotatesAroundActivePinThenSwitchesToNextPinWithoutMovingPiece() {
        val transform = PatternRigidTransform2D(
            translateXcm = 10.0,
            translateYcm = 4.0
        )
        val firstPin = PatternPointCm(2.0, 3.0)
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.FRONT,
            transform = transform,
            activePivot = PatternWalkingPivot(
                localPoint = firstPin,
                assemblyPoint = transform.transformPoint(firstPin)
            )
        )

        val rotated = state.rotateAroundActivePivot(Math.PI / 2.0)
        val firstPinAfterRotation = rotated.transform.transformPoint(firstPin)
        assertEquals(state.activePivot.assemblyPoint.x, firstPinAfterRotation.x, 1e-9)
        assertEquals(state.activePivot.assemblyPoint.y, firstPinAfterRotation.y, 1e-9)

        val nextLocalPin = PatternPointCm(5.0, 3.0)
        val nextPinBeforeSwitch = rotated.transform.transformPoint(nextLocalPin)
        val switched = rotated.switchToNextPivot(nextLocalPin)
        val nextPinAfterSwitch = switched.transform.transformPoint(nextLocalPin)

        assertEquals(nextPinBeforeSwitch.x, switched.activePivot.assemblyPoint.x, 1e-9)
        assertEquals(nextPinBeforeSwitch.y, switched.activePivot.assemblyPoint.y, 1e-9)
        assertEquals(nextPinBeforeSwitch.x, nextPinAfterSwitch.x, 1e-9)
        assertEquals(nextPinBeforeSwitch.y, nextPinAfterSwitch.y, 1e-9)
        assertEquals(2, switched.stepIndex)
        assertEquals(Math.PI / 2.0, switched.accumulatedRotationRadians, 1e-9)
        assertEquals(PatternSleeveWalkingSide.FRONT, switched.side)
    }

    @Test
    fun walkingStateRejectsPivotNotAlignedWithAssemblyPosition() {
        val failure = runCatching {
            PatternSleeveWalkingState(
                side = PatternSleeveWalkingSide.BACK,
                transform = PatternRigidTransform2D(),
                activePivot = PatternWalkingPivot(
                    localPoint = PatternPointCm(2.0, 0.0),
                    assemblyPoint = PatternPointCm(3.0, 0.0)
                )
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("منطبق نیست"))
    }

    @Test
    fun walkingStateRejectsNonFiniteRotationStep() {
        val transform = PatternRigidTransform2D()
        val pin = PatternPointCm(0.0, 0.0)
        val state = PatternSleeveWalkingState(
            side = PatternSleeveWalkingSide.BACK,
            transform = transform,
            activePivot = PatternWalkingPivot(pin, pin)
        )

        val failure = runCatching {
            state.rotateAroundActivePivot(Double.NaN)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }
}
