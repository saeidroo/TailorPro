package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GarmentDimensionPolicyTest {

    private fun blouse() = requireNotNull(GarmentCatalog.findById("w_blouse"))

    @Test
    fun noDimensionOptionsMeansTheNormalCustomSectionStaysHidden() {
        val profile = GarmentDimensionProfile("w_blouse", emptyMap())
        assertFalse(profile.isVisible)
    }

    @Test
    fun onlyGarmentDimensionsBelongInAProfile() {
        val garment = blouse()
        val valid = GarmentDimensionProfile(
            garment.id,
            mapOf(
                GarmentMeasurementKey.DRESS_LENGTH to
                    GarmentDimensionRule(GarmentMeasurementKey.DRESS_LENGTH, 65.0)
            )
        )
        assertTrue(GarmentDimensionPolicy.validateProfile(garment, valid).isEmpty())

        val bodyDimension = valid.copy(
            rules = mapOf(
                GarmentMeasurementKey.WAIST to
                    GarmentDimensionRule(GarmentMeasurementKey.WAIST, 74.0)
            )
        )
        assertTrue(GarmentDimensionPolicy.validateProfile(garment, bodyDimension).isNotEmpty())
    }

    @Test
    fun profileCannotIntroduceADimensionNotUsedByItsGarment() {
        val garment = blouse()
        val profile = GarmentDimensionProfile(
            garment.id,
            mapOf(
                GarmentMeasurementKey.TRAIN_LENGTH to
                    GarmentDimensionRule(GarmentMeasurementKey.TRAIN_LENGTH, 30.0)
            )
        )
        assertTrue(GarmentDimensionPolicy.validateProfile(garment, profile).isNotEmpty())
    }

    @Test
    fun normalChoiceUsesTheModelsConfiguredValue() {
        val result = GarmentDimensionPolicy.resolve(
            GarmentDimensionRule(GarmentMeasurementKey.DRESS_LENGTH, 65.0),
            GarmentDimensionMode.NORMAL
        )
        assertTrue(result.isValid)
        assertEquals(65.0, result.valueCm!!, 0.0001)
    }

    @Test
    fun normalChoiceIsUnavailableUntilItsValueIsDefined() {
        val result = GarmentDimensionPolicy.resolve(
            GarmentDimensionRule(GarmentMeasurementKey.DRESS_LENGTH),
            GarmentDimensionMode.NORMAL
        )
        assertFalse(result.isValid)
    }

    @Test
    fun customChoiceAcceptsOnlyValidCentimeterValues() {
        val rule = GarmentDimensionRule(GarmentMeasurementKey.DRESS_LENGTH, 65.0)
        assertEquals(
            72.5,
            GarmentDimensionPolicy.resolve(rule, GarmentDimensionMode.CUSTOM, 72.5).valueCm!!,
            0.0001
        )
        assertFalse(GarmentDimensionPolicy.resolve(rule, GarmentDimensionMode.CUSTOM, 0.0).isValid)
        assertFalse(GarmentDimensionPolicy.resolve(rule, GarmentDimensionMode.CUSTOM, 501.0).isValid)
    }

    @Test
    fun customChoiceCanBeDisabledPerDimension() {
        val rule = GarmentDimensionRule(
            GarmentMeasurementKey.DRESS_LENGTH,
            normalValueCm = 65.0,
            customAllowed = false
        )
        assertFalse(
            GarmentDimensionPolicy.resolve(rule, GarmentDimensionMode.CUSTOM, 70.0).isValid
        )
    }

    @Test
    fun profileMustBelongToTheSelectedGarment() {
        val profile = GarmentDimensionProfile("w_dress_long", emptyMap())
        assertTrue(GarmentDimensionPolicy.validateProfile(blouse(), profile).isNotEmpty())
    }
}
