package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PatternWalkingContactProgressResolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    private fun contact(
        sleeveParameter: Double,
        armholeParameter: Double
    ) = PatternWalkingContact(
        point = PatternPointCm(5.0, 0.0),
        firstSegmentIndex = 0,
        secondSegmentIndex = 0,
        firstParameter = sleeveParameter,
        secondParameter = armholeParameter,
        status = PatternWalkingContactStatus.CROSSING
    )

    private val sleeve = listOf(line(0.0, 0.0, 10.0, 0.0))
    private val armhole = listOf(line(5.0, -5.0, 5.0, 5.0))

    @Test
    fun acceptsContactOnlyWhenBothSeamsAdvance() {
        val result = PatternWalkingContactProgressResolver.resolve(
            PatternWalkingContactProgressResolver.Request(
                contact = contact(0.5, 0.5),
                sleeveCapPath = sleeve,
                armholePath = armhole,
                sleeveDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                armholeDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                previousSleeveProgressCm = 1.0,
                previousArmholeProgressCm = 1.0,
                minimumProgressCm = 0.1
            )
        )

        assertEquals(PatternWalkingContactProgressResolver.Status.ACCEPTED, result.status)
        assertEquals(5.0, result.sleeveProgressCm!!, 1e-8)
        assertEquals(5.0, result.armholeProgressCm!!, 1e-8)
    }

    @Test
    fun rejectsContactThatDoesNotAdvanceSleeveSeam() {
        val result = PatternWalkingContactProgressResolver.resolve(
            PatternWalkingContactProgressResolver.Request(
                contact = contact(0.5, 0.8),
                sleeveCapPath = sleeve,
                armholePath = armhole,
                sleeveDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                armholeDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                previousSleeveProgressCm = 5.0,
                previousArmholeProgressCm = 1.0,
                minimumProgressCm = 0.1
            )
        )

        assertEquals(
            PatternWalkingContactProgressResolver.Status.SLEEVE_NOT_ADVANCED,
            result.status
        )
    }

    @Test
    fun supportsOppositeTraversalDirectionsForTheTwoSeams() {
        val result = PatternWalkingContactProgressResolver.resolve(
            PatternWalkingContactProgressResolver.Request(
                contact = contact(0.5, 0.5),
                sleeveCapPath = sleeve,
                armholePath = armhole,
                sleeveDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                armholeDirection = PatternWalkingArcPositionResolver.Direction.REVERSE,
                previousSleeveProgressCm = 0.0,
                previousArmholeProgressCm = 0.0,
                minimumProgressCm = 0.1
            )
        )

        assertEquals(PatternWalkingContactProgressResolver.Status.ACCEPTED, result.status)
        assertEquals(5.0, result.sleeveProgressCm!!, 1e-8)
        assertEquals(5.0, result.armholeProgressCm!!, 1e-8)
    }

    @Test
    fun rejectsAmbiguousContacts() {
        val result = PatternWalkingContactProgressResolver.resolve(
            PatternWalkingContactProgressResolver.Request(
                contact = contact(0.5, 0.5).copy(
                    status = PatternWalkingContactStatus.AMBIGUOUS
                ),
                sleeveCapPath = sleeve,
                armholePath = armhole,
                sleeveDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                armholeDirection = PatternWalkingArcPositionResolver.Direction.FORWARD,
                previousSleeveProgressCm = 0.0,
                previousArmholeProgressCm = 0.0
            )
        )

        assertEquals(PatternWalkingContactProgressResolver.Status.INVALID_INPUT, result.status)
    }
}
