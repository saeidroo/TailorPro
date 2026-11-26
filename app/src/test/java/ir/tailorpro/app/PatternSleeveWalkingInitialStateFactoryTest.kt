package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingInitialStateFactoryTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    @Test
    fun alignsStartPinsAndTangentsWithoutScaling() {
        val result = PatternSleeveWalkingInitialStateFactory.create(
            side = PatternSleeveWalkingSide.FRONT,
            sleeveCapPath = listOf(line(2.0, 3.0, 6.0, 3.0)),
            armholePath = listOf(line(10.0, 20.0, 10.0, 25.0))
        )
        assertEquals(PatternSleeveWalkingInitialStateFactory.Status.READY, result.status)
        val state = result.state!!
        val mappedPin = state.transform.transformPoint(state.activePivot.localPoint)
        assertEquals(0.0, mappedPin.distanceTo(state.activePivot.assemblyPoint), 1e-8)
        val mappedEnd = state.transform.transformPoint(PatternPointCm(6.0, 3.0))
        assertEquals(15.0, mappedEnd.x, 1e-8)
        assertEquals(20.0, mappedEnd.y, 1e-8)
        assertEquals(0.0, state.sleeveProgressCm, 0.0)
        assertEquals(0.0, state.armholeProgressCm, 0.0)
    }

    @Test
    fun reversesBezierControlPointsAndPathOrderForReverseTraversal() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 1.0), PatternPointCm(3.0, 1.0)
        )
        val result = PatternSleeveWalkingInitialStateFactory.create(
            PatternSleeveWalkingSide.BACK,
            listOf(curve),
            listOf(line(5.0, 5.0, 5.0, 8.0)),
            sleeveDirection = PatternWalkingArcPositionResolver.Direction.REVERSE
        )
        assertEquals(PatternSleeveWalkingInitialStateFactory.Status.READY, result.status)
        val reversed = result.sleeveCapPath.single() as PatternSegment.CubicBezier
        assertEquals(curve.end, reversed.start)
        assertEquals(curve.control2, reversed.control1)
        assertEquals(curve.control1, reversed.control2)
        assertEquals(curve.start, reversed.end)
    }

    @Test
    fun rejectsDisconnectedSeamPath() {
        val result = PatternSleeveWalkingInitialStateFactory.create(
            PatternSleeveWalkingSide.FRONT,
            listOf(line(0.0, 0.0, 1.0, 0.0), line(2.0, 0.0, 3.0, 0.0)),
            listOf(line(0.0, 1.0, 3.0, 1.0))
        )
        assertEquals(PatternSleeveWalkingInitialStateFactory.Status.DISCONNECTED_PATH, result.status)
        assertNull(result.state)
    }

    @Test
    fun rejectsZeroStartTangents() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 0.0)
        )
        val result = PatternSleeveWalkingInitialStateFactory.create(
            PatternSleeveWalkingSide.FRONT,
            listOf(curve),
            listOf(line(0.0, 1.0, 1.0, 1.0))
        )
        assertEquals(PatternSleeveWalkingInitialStateFactory.Status.ZERO_START_TANGENT, result.status)
        assertNull(result.state)
    }
}
