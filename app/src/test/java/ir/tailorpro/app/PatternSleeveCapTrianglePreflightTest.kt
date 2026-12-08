package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveCapTrianglePreflightTest {
    @Test
    fun derivesArmholeMarkFromMeasuredArmholeAndExplicitCapHeight() {
        val result = PatternSleeveCapTrianglePreflight.resolve(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            bicepsPatternWidthCm = 30.0,
            capHeightCm = 16.0
        )

        assertEquals(
            PatternSleeveCapTrianglePreflight.Status.MARKS_NEED_BALANCING,
            result.status
        )
        assertEquals(21.635, result.armholeMeasurementCm!!, 1e-9)
        assertEquals(16.0, result.capHeightCm!!, 1e-9)
        assertEquals(15.0, result.halfBicepsMarkCm!!, 1e-9)
        assertEquals(
            kotlin.math.sqrt(21.635 * 21.635 - 16.0 * 16.0),
            result.armholeMarkFromCenterCm!!,
            1e-9
        )
        assertEquals(
            result.armholeMarkFromCenterCm!!,
            result.bicepsLineMinimumOffsetCm!!,
            1e-9
        )
        assertEquals(15.0, result.bicepsLineMaximumOffsetCm!!, 1e-9)
        assertEquals(
            15.0 - result.armholeMarkFromCenterCm!!,
            result.signedMarkDifferenceCm!!,
            1e-9
        )
    }

    @Test
    fun coincidentMarksAreDetectedWithoutChoosingBicepsLine() {
        // (24.0 + 24.73) / 2 + 0.635 = 25.0; sqrt(25^2 - 20^2) = 15.
        val result = PatternSleeveCapTrianglePreflight.resolve(
            frontArmholeLengthCm = 24.0,
            backArmholeLengthCm = 24.73,
            bicepsPatternWidthCm = 30.0,
            capHeightCm = 20.0
        )

        assertEquals(PatternSleeveCapTrianglePreflight.Status.MARKS_COINCIDE, result.status)
        assertEquals(15.0, result.armholeMarkFromCenterCm!!, 1e-9)
        assertEquals(15.0, result.bicepsLineMinimumOffsetCm!!, 1e-9)
        assertEquals(15.0, result.bicepsLineMaximumOffsetCm!!, 1e-9)
    }

    @Test
    fun rejectsCapHeightThatCannotIntersectArmholeMeasurementRadius() {
        val result = PatternSleeveCapTrianglePreflight.resolve(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            bicepsPatternWidthCm = 30.0,
            capHeightCm = 22.0
        )

        assertEquals(
            PatternSleeveCapTrianglePreflight.Status.CAP_HEIGHT_EXCEEDS_ARMHOLE_MEASUREMENT,
            result.status
        )
        assertNull(result.armholeMarkFromCenterCm)
        assertNull(result.bicepsLineMinimumOffsetCm)
        assertNull(result.bicepsLineMaximumOffsetCm)
    }

    @Test
    fun rejectsInvalidInputsWithoutReturningFabricatedMarks() {
        val invalid = listOf(
            PatternSleeveCapTrianglePreflight.resolve(Double.NaN, 20.0, 30.0, 16.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, Double.POSITIVE_INFINITY, 30.0, 16.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, 20.0, 0.0, 16.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, 20.0, 30.0, -1.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, 20.0, 30.0, 16.0, -0.1)
        )

        assertTrue(invalid.all {
            it.status == PatternSleeveCapTrianglePreflight.Status.INVALID_INPUT
        })
        assertTrue(invalid.all { it.armholeMarkFromCenterCm == null })
    }
    @Test
    fun explicitChartGradeFeedsItsBicepsWidthAndCapHeightIntoTrianglePreflight() {
        val result = PatternSleeveCapTrianglePreflight.resolveForGrade(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            grade = 14
        )
        val grade = ArmstrongSleeveMeasurementChart.forGrade(14)!!

        assertEquals(PatternSleeveCapTrianglePreflight.Status.MARKS_NEED_BALANCING, result.status)
        assertEquals(14, result.sourceGrade)
        assertEquals(grade.capHeightCm, result.capHeightCm!!, 1e-9)
        assertEquals(grade.bicepsPatternWidthCm / 2.0, result.halfBicepsMarkCm!!, 1e-9)
        assertEquals(
            kotlin.math.sqrt(
                result.armholeMeasurementCm!! * result.armholeMeasurementCm -
                    grade.capHeightCm * grade.capHeightCm
            ),
            result.armholeMarkFromCenterCm!!,
            1e-9
        )
    }

    @Test
    fun chartGradeOverloadRejectsUnknownGradeWithoutGuessing() {
        val result = PatternSleeveCapTrianglePreflight.resolveForGrade(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            grade = 13
        )

        assertEquals(PatternSleeveCapTrianglePreflight.Status.INVALID_INPUT, result.status)
        assertNull(result.sourceGrade)
        assertNull(result.bicepsLineMinimumOffsetCm)
        assertNull(result.bicepsLineMaximumOffsetCm)
    }

}
