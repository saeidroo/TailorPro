package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmstrongSleeveMeasurementChartTest {
    @Test
    fun preservesAllSevenSourceGradesAndConvertsInchesToCentimetres() {
        val expected = listOf(
            Triple(6, 5.5, 12.25),
            Triple(8, 5.625, 12.625),
            Triple(10, 5.75, 13.0),
            Triple(12, 5.875, 13.5),
            Triple(14, 6.0, 14.0),
            Triple(16, 6.125, 14.5),
            Triple(18, 6.25, 15.125)
        )

        assertEquals(7, ArmstrongSleeveMeasurementChart.grades.size)
        expected.forEach { (grade, capHeightIn, bicepsIn) ->
            val row = ArmstrongSleeveMeasurementChart.forGrade(grade)!!
            assertEquals(capHeightIn * 2.54, row.capHeightCm, 1e-9)
            assertEquals(bicepsIn * 2.54, row.bicepsPatternWidthCm, 1e-9)
        }
    }

    @Test
    fun preservesSleeveLengthChartAndIncreasingGradeOrder() {
        val expectedSleeveLengthsIn = listOf(
            21.5, 21.75, 22.0, 22.25, 22.5, 22.75, 23.0
        )
        val rows = ArmstrongSleeveMeasurementChart.grades

        assertEquals(listOf(6, 8, 10, 12, 14, 16, 18), rows.map { it.grade })
        rows.zip(expectedSleeveLengthsIn).forEach { (row, inches) ->
            assertEquals(inches * 2.54, row.sleeveLengthCm, 1e-9)
        }
        assertTrue(rows.zipWithNext().all { (a, b) ->
            b.capHeightCm > a.capHeightCm &&
                b.bicepsPatternWidthCm > a.bicepsPatternWidthCm
        })
    }

    @Test
    fun doesNotInventOrExtrapolateUnsupportedGrade() {
        listOf(0, 4, 7, 20, -2).forEach { grade ->
            assertNull(ArmstrongSleeveMeasurementChart.forGrade(grade))
        }
    }
}
