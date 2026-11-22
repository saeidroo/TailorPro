package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogValidationTest {

    @Test
    fun everyMeasurementKeyHasExactlyOneDefinition() {
        val keys = GarmentMeasurementKey.entries.toSet()
        val definedKeys = MeasurementCatalog.fields.map { it.key }

        assertEquals(keys, definedKeys.toSet())
        assertEquals(definedKeys.size, definedKeys.toSet().size)
    }

    @Test
    fun everyCategoryAndGarmentHasAUsableMeasurementMapping() {
        assertTrue(GarmentCatalog.categories.all { GarmentCatalog.inGroup(it).isNotEmpty() })
        assertEquals(
            GarmentCatalog.garments.size,
            GarmentCatalog.garments.map { it.id }.toSet().size
        )
        assertTrue(GarmentCatalog.garments.all { it.measurementKeys.isNotEmpty() })
        GarmentCatalog.garments.forEach { garment ->
            assertEquals(
                garment.measurementKeys,
                MeasurementCatalog.fieldsFor(garment).map { it.key }.toSet()
            )
        }
    }

    @Test
    fun trousersDoNotAskForDuplicateSeatCircumference() {
        listOf("w_trousers_straight", "m_trousers", "t_jafi").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertFalse(GarmentMeasurementKey.SEAT in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.HIP in garment.measurementKeys)
        }
    }

    @Test
    fun sleevelessVestsDoNotRequireSleeveMeasurements() {
        listOf("w_vest", "m_vest", "t_local_vest", "t_sakhmeh").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertFalse(GarmentMeasurementKey.SLEEVE_LENGTH in garment.measurementKeys)
            assertFalse(GarmentMeasurementKey.UPPER_ARM in garment.measurementKeys)
        }
    }

    @Test
    fun coordinatedOutfitsIncludeGarmentBodyLength() {
        listOf("m_suit", "m_three_piece", "m_work_uniform", "t_kurdi_men").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue(GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
        }
    }

    @Test
    fun measurementValidationRejectsInvalidNumbers() {
        val garment = requireNotNull(GarmentCatalog.findById("w_blouse"))
        val values = garment.measurementKeys.associateWith { 50.0 }.toMutableMap()
        values[garment.measurementKeys.first()] = Double.NaN

        assertTrue(MeasurementCatalog.validate(garment, values).isNotEmpty())
    }
    @Test
    fun validatedResultRequiresSewTestedPatternAndLayerLayout() {
        val withoutLayout = FabricCalculationResult(
            garmentId = "w_blouse",
            layerTotals = listOf(
                FabricLayerTotal(
                    layer = FabricLayer.MAIN,
                    baseMeters = 2.0,
                    shrinkageMeters = 0.1,
                    cuttingAllowanceMeters = 0.1,
                    finalMeters = 2.2
                )
            ),
            totalMeters = 2.2,
            accuracy = FabricResultAccuracy.VALIDATED,
            warnings = emptyList(),
            patternProfileId = "blouse-basic",
            patternRevision = 1,
            patternValidationStatus = PatternValidationStatus.SEW_TESTED
        )

        assertTrue(withoutLayout.validate().isNotEmpty())

        val withLayout = withoutLayout.copy(
            layerTotals = listOf(
                FabricLayerTotal(
                    layer = FabricLayer.MAIN,
                    baseMeters = 2.0,
                    shrinkageMeters = 0.1,
                    cuttingAllowanceMeters = 0.1,
                    finalMeters = 2.2,
                    layout = FabricLayerLayout(
                        layer = FabricLayer.MAIN,
                        fabricWidthCm = 150.0,
                        usedLengthCm = 200.0,
                        placedPieceIds = listOf("front")
                    )
                )
            )
        )

        assertTrue(withLayout.validate().isEmpty())
    }

    @Test
    fun childBodysuitDoesNotRequireSeparateTrouserMeasurements() {
        val garment = requireNotNull(GarmentCatalog.findById("k_bodysuit"))
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in garment.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_OUTSEAM in garment.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
    }

    @Test
    fun emptyPatternLayoutCannotBeAccepted() {
        val layout = FabricLayerLayout(
            layer = FabricLayer.MAIN,
            fabricWidthCm = 150.0,
            usedLengthCm = 0.0,
            placedPieceIds = emptyList()
        )
        assertTrue(layout.validate().isNotEmpty())
    }

    @Test
    fun photoDetectionCannotSilentlyDisagreeWithSelectedGarment() {
        val garment = requireNotNull(GarmentCatalog.findById("w_blouse"))
        val request = FabricCalculationRequest(
            garmentId = garment.id,
            inputMode = GarmentInputMode.PHOTO_SCAN,
            measurements = GarmentMeasurementValues(
                garment.measurementKeys.associateWith { 50.0 }
            ),
            sizeQuantities = listOf(GarmentSizeQuantity("M", 1)),
            mainFabric = FabricMaterialSpec("پارچه", 150.0),
            photoScan = PhotoScanReference(
                imageUri = "content://photo",
                detectedGarmentId = "m_shirt",
                confidence = 0.95
            )
        )
        assertTrue(request.validate(garment).any { it.contains("مطابقت ندارد") })
    }

}
