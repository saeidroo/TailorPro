package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSubdivisionSeamJoinLengthComparatorTest {
    private fun document(expectedEaseCm: Double = 1.5) = TailorPatternDocument(
        id = "doc",
        garmentId = "blouse",
        designVersion = "1",
        revision = 1,
        pieces = emptyList(),
        seamJoins = listOf(
            PatternSeamJoin(
                id = "armhole",
                firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "front-edge"))),
                secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "sleeve-edge"))),
                expectedEaseCm = expectedEaseCm
            )
        )
    )

    private fun measurements(first: Double, second: Double) = listOf(
        PatternSubdivisionSeamLengthMeasurement(
            "seam-join:armhole:first:0", "front", "front-edge", first, 1
        ),
        PatternSubdivisionSeamLengthMeasurement(
            "seam-join:armhole:second:0", "front", "sleeve-edge", second, 1
        )
    )

    @Test
    fun reportsSignedActualEaseAndExpectedEaseDeviation() {
        val result = PatternSubdivisionSeamJoinLengthComparator.compareLocalJoins(
            document(), "front", measurements(14.0, 15.6), toleranceCm = 0.11
        ).single()
        assertEquals(1.6, result.actualEaseCm, 1e-10)
        assertEquals(1.5, result.expectedEaseCm, 1e-10)
        assertEquals(0.1, result.easeDeviationCm, 1e-10)
        assertTrue(result.isWithinTolerance)
    }

    @Test
    fun flagsEaseOutsideToleranceWithoutChangingGeometry() {
        val result = PatternSubdivisionSeamJoinLengthComparator.compareLocalJoins(
            document(), "front", measurements(14.0, 16.0), toleranceCm = 0.1
        ).single()
        assertEquals(2.0, result.actualEaseCm, 1e-10)
        assertEquals(0.5, result.easeDeviationCm, 1e-10)
        assertFalse(result.isWithinTolerance)
    }

    @Test
    fun skipsJoinSpanningMultiplePiecesInLocalComparison() {
        val multiPiece = document().copy(
            seamJoins = listOf(
                PatternSeamJoin(
                    id = "multi",
                    firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "a"))),
                    secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("back", "b"))),
                    expectedEaseCm = 0.0
                )
            )
        )
        assertTrue(
            PatternSubdivisionSeamJoinLengthComparator.compareLocalJoins(
                multiPiece, "front", emptyList()
            ).isEmpty()
        )
    }
}
