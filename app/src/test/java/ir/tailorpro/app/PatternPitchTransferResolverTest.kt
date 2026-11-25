package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternPitchTransferResolverTest {
    @Test
    fun transfersArcDistanceAlongIndependentReverseTargetDirection() {
        val source = PatternEdge(
            "sleeve-half",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)))
        )
        val target = PatternEdge(
            "armhole-half",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 10.0)))
        )

        val result = PatternPitchTransferResolver.resolve(
            PatternPitchTransferResolver.Request(
                sourceEdge = source,
                sourceDistanceFromTraversalStartCm = 2.0,
                sourceDirection = PatternPitchTransferResolver.TraversalDirection.REVERSE,
                targetEdge = target,
                targetStartDistanceFromTraversalStartCm = 1.0,
                targetDirection = PatternPitchTransferResolver.TraversalDirection.REVERSE
            )
        )

        assertEquals(PatternPitchTransferResolver.Status.TRANSFERRED, result.status)
        assertEquals(1.0, result.sourcePoint!!.x, 1e-9)
        assertEquals(0.0, result.sourcePoint!!.y, 1e-9)
        assertEquals(-1.0, result.sourceTangentX!!, 1e-9)
        assertEquals(0.0, result.sourceTangentY!!, 1e-9)
        assertEquals(7.0, result.targetOffsetFromBeginningCm!!, 1e-9)
        assertEquals(0.0, result.point!!.x, 1e-9)
        assertEquals(7.0, result.point!!.y, 1e-9)
        assertEquals(0.0, result.tangentX!!, 1e-9)
        assertEquals(-1.0, result.tangentY!!, 1e-9)
        assertEquals(2.0, result.transferredDistanceCm!!, 1e-9)
        assertEquals(10.0, result.targetTotalLengthCm!!, 1e-9)
    }

    @Test
    fun rejectsTransferThatDoesNotFitOnTargetInsteadOfClamping() {
        val edge = PatternEdge(
            "short-line",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 4.0)))
        )
        val result = PatternPitchTransferResolver.resolve(
            PatternPitchTransferResolver.Request(
                sourceEdge = edge,
                sourceDistanceFromTraversalStartCm = 2.0,
                sourceDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD,
                targetEdge = edge,
                targetStartDistanceFromTraversalStartCm = 3.0,
                targetDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD
            )
        )

        assertEquals(PatternPitchTransferResolver.Status.TARGET_DISTANCE_OUT_OF_RANGE, result.status)
        assertNull(result.point)
        assertNull(result.targetOffsetFromBeginningCm)
    }

    @Test
    fun rejectsNegativeSourceDistanceAsInvalidInput() {
        val edge = PatternEdge(
            "line",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)))
        )
        val result = PatternPitchTransferResolver.resolve(
            PatternPitchTransferResolver.Request(
                sourceEdge = edge,
                sourceDistanceFromTraversalStartCm = -1.0,
                sourceDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD,
                targetEdge = edge,
                targetStartDistanceFromTraversalStartCm = 0.0,
                targetDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD
            )
        )
        assertEquals(PatternPitchTransferResolver.Status.INVALID_INPUT, result.status)
        assertTrue(result.point == null)
    }


    @Test
    fun distinguishesSourceDistanceBeyondMeasuredEdge() {
        val edge = PatternEdge(
            "source",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)))
        )
        val result = PatternPitchTransferResolver.resolve(
            PatternPitchTransferResolver.Request(
                sourceEdge = edge,
                sourceDistanceFromTraversalStartCm = 3.1,
                sourceDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD,
                targetEdge = edge,
                targetStartDistanceFromTraversalStartCm = 0.0,
                targetDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD
            )
        )
        assertEquals(PatternPitchTransferResolver.Status.SOURCE_DISTANCE_OUT_OF_RANGE, result.status)
        assertNull(result.point)
    }

    @Test
    fun distinguishesTargetStartBeyondMeasuredEdge() {
        val edge = PatternEdge(
            "target",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0)))
        )
        val result = PatternPitchTransferResolver.resolve(
            PatternPitchTransferResolver.Request(
                sourceEdge = edge,
                sourceDistanceFromTraversalStartCm = 1.0,
                sourceDirection = PatternPitchTransferResolver.TraversalDirection.FORWARD,
                targetEdge = edge,
                targetStartDistanceFromTraversalStartCm = 4.1,
                targetDirection = PatternPitchTransferResolver.TraversalDirection.REVERSE
            )
        )
        assertEquals(PatternPitchTransferResolver.Status.TARGET_START_OUT_OF_RANGE, result.status)
        assertNull(result.point)
    }
}
