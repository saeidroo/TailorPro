package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveCapTrianglePreflightTest {
    @Test
    fun armholeReferenceUsesMeanOfFrontAndBackPlusQuarterInch() {
        val result = PatternSleeveCapTrianglePreflight.resolve(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            bicepsWidthCm = 30.0
        )

        assertEquals(PatternSleeveCapTrianglePreflight.Status.READY, result.status)
        assertEquals(21.635, result.armholeReferenceLengthCm!!, 1e-9)
        assertEquals(15.0, result.halfBicepsReferenceLengthCm!!, 1e-9)
        assertEquals(15.0 - 21.635, result.referenceGapCm!!, 1e-9)
        assertEquals(
            kotlin.math.sqrt(21.635 * 21.635 - 15.0 * 15.0),
            result.unadjustedCapRiseCm!!,
            1e-9
        )
    }

    @Test
    fun reportsBicepsMarkBeyondArmholeMarkWithoutInventingCapRise() {
        val result = PatternSleeveCapTrianglePreflight.resolve(
            frontArmholeLengthCm = 18.0,
            backArmholeLengthCm = 18.0,
            bicepsWidthCm = 40.0
        )

        assertEquals(
            PatternSleeveCapTrianglePreflight.Status.BICEPS_MARK_BEYOND_ARMHOLE_MARK,
            result.status
        )
        assertEquals(18.635, result.armholeReferenceLengthCm!!, 1e-9)
        assertEquals(20.0, result.halfBicepsReferenceLengthCm!!, 1e-9)
        assertEquals(1.365, result.referenceGapCm!!, 1e-9)
        assertNull(result.unadjustedCapRiseCm)
    }

    @Test
    fun coincidentReferenceMarksDoNotProducePositiveCapRise() {
        val result = PatternSleeveCapTrianglePreflight.resolve(
            frontArmholeLengthCm = 19.365,
            backArmholeLengthCm = 19.365,
            bicepsWidthCm = 40.0
        )

        assertEquals(PatternSleeveCapTrianglePreflight.Status.MARKS_COINCIDE, result.status)
        assertEquals(0.0, result.unadjustedCapRiseCm!!, 0.0)
    }

    @Test
    fun rejectsNonFiniteNonPositiveAndNegativeAllowanceInputs() {
        val invalid = listOf(
            PatternSleeveCapTrianglePreflight.resolve(Double.NaN, 20.0, 30.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, Double.POSITIVE_INFINITY, 30.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, 20.0, 0.0),
            PatternSleeveCapTrianglePreflight.resolve(20.0, 20.0, 30.0, -0.1)
        )

        assertTrue(invalid.all {
            it.status == PatternSleeveCapTrianglePreflight.Status.INVALID_INPUT
        })
        assertTrue(invalid.all { it.unadjustedCapRiseCm == null })
    }
}
