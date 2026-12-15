package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BasicTopPatternDraftingTest {
    private val legacyMeasurements = BasicTopDraftMeasurementsCm(
        bust = 92.0,
        waist = 74.0,
        hip = 98.0,
        shoulder = 38.0,
        backLength = 40.0,
        garmentLength = 66.0,
        sleeveLength = 58.0,
        upperArm = 30.0,
        wrist = 18.0,
        waistToHip = 18.0,
        ease = 8.0
    )

    private val completeMeasurements = mapOf(
        GarmentMeasurementKey.BUST to 92.0,
        GarmentMeasurementKey.WAIST to 74.0,
        GarmentMeasurementKey.HIP to 98.0,
        GarmentMeasurementKey.WAIST_TO_HIP to 18.0,
        GarmentMeasurementKey.BACK_NECK_WIDTH to 7.5,
        GarmentMeasurementKey.FRONT_ACROSS_SHOULDER to 21.5,
        GarmentMeasurementKey.BACK_ACROSS_SHOULDER to 22.0,
        GarmentMeasurementKey.FRONT_SHOULDER_SLOPE to 44.5,
        GarmentMeasurementKey.BACK_SHOULDER_SLOPE to 44.5,
        GarmentMeasurementKey.SHOULDER_LENGTH to 14.5,
        GarmentMeasurementKey.FRONT_BUST_ARC to 25.4,
        GarmentMeasurementKey.BACK_ARC to 21.9075,
        GarmentMeasurementKey.FRONT_BUST_DEPTH to 24.0,
        GarmentMeasurementKey.FRONT_BUST_SPAN to 9.5,
        GarmentMeasurementKey.FRONT_WAIST_ARC to 17.78,
        GarmentMeasurementKey.BACK_WAIST_ARC to 16.8275,
        GarmentMeasurementKey.FRONT_DART_PLACEMENT to 8.255,
        GarmentMeasurementKey.BACK_DART_PLACEMENT to 8.255,
        GarmentMeasurementKey.FRONT_STRAP to 38.0,
        GarmentMeasurementKey.SIDE_LENGTH to 20.0,
        GarmentMeasurementKey.FRONT_CROSS to 32.0,
        GarmentMeasurementKey.BACK_CROSS to 36.0,
        GarmentMeasurementKey.BACK_BODICE_LENGTH to 42.5,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH to 37.0,
        GarmentMeasurementKey.FRONT_FULL_LENGTH to 45.0,
        GarmentMeasurementKey.BACK_FULL_LENGTH to 44.5,
        GarmentMeasurementKey.SLEEVE_LENGTH to 58.0,
        GarmentMeasurementKey.UPPER_ARM to 30.0,
        GarmentMeasurementKey.WRIST to 17.0
    )

    @Test
    fun incompleteLegacyFacadeRejectsDraftInsteadOfInventingConstructionMeasurements() {
        val error = runCatching {
            BasicTopPatternDrafting.draft("w_blouse", legacyMeasurements)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertTrue(requireNotNull(error).message.orEmpty().contains("عرض گردن پشت"))
        assertTrue(requireNotNull(error).message.orEmpty().contains("قوس سینه جلو"))
    }

    @Test
    fun completeMeasurementMapDelegatesToCanonicalAdapterForAllThreeModels() {
        BasicTopPatternDrafting.SUPPORTED_GARMENT_IDS.forEach { garmentId ->
            val facade = BasicTopPatternDrafting.draft(
                garmentId = garmentId,
                measurementsCm = completeMeasurements,
                garmentLengthCm = 65.0,
                revision = 4,
                bustEaseCm = 6.0,
                seamAllowanceCm = 1.3
            )
            val canonical = CustomerPatternDraftAdapter.draft(
                garmentId = garmentId,
                measurementsCm = completeMeasurements,
                garmentLengthCm = 65.0,
                revision = 4,
                bustEaseCm = 6.0,
                seamAllowanceCm = 1.3
            )
            assertEquals(canonical, facade)
            assertTrue(facade.validate().isEmpty())
            assertEquals(setOf("front", "back", "sleeve"), facade.pieces.map { it.id }.toSet())
        }
    }

    @Test
    fun incompleteDetailedMapAndUnsupportedGarmentAreRejected() {
        assertTrue(runCatching {
            BasicTopPatternDrafting.draft(
                garmentId = "w_blouse",
                measurementsCm = mapOf(GarmentMeasurementKey.BUST to 92.0),
                garmentLengthCm = 65.0
            )
        }.isFailure)
        assertTrue(runCatching {
            BasicTopPatternDrafting.draft(
                garmentId = "m_suit",
                measurementsCm = completeMeasurements,
                garmentLengthCm = 65.0
            )
        }.isFailure)
    }

    @Test
    fun allThreeModelsKeepClosedCmSvgAndPieceStructure() {
        BasicTopPatternDrafting.SUPPORTED_GARMENT_IDS.forEach { garmentId ->
            val document = BasicTopPatternDrafting.draft(
                garmentId, completeMeasurements, garmentLengthCm = 65.0
            )
            assertTrue("$garmentId: ${document.validate()}", document.validate().isEmpty())
            assertEquals(3, document.pieces.size)
            assertEquals(setOf("front", "back", "sleeve"), document.pieces.map { it.id }.toSet())
            val svg = PatternSvgRenderer.render(document)
            assertTrue(svg.contains("width=\""))
            assertTrue(svg.contains("cm\""))
            assertTrue(svg.contains("units=cm"))
        }
    }

    @Test
    fun seamAllowanceGrainlinesAndModelSpecificDetailsAreRetained() {
        val tunic = BasicTopPatternDrafting.draft(
            "w_tunic", completeMeasurements, garmentLengthCm = 65.0, seamAllowanceCm = 1.2
        )
        assertTrue(tunic.pieces.flatMap { it.edges }.all { it.seamAllowanceCm == 1.2 })
        assertTrue(tunic.pieces.all { it.grainline != null })
        assertTrue(tunic.pieces.first { it.id == "front" }.label.cutOnFold)
        assertEquals(2, tunic.pieces.last { it.id == "sleeve" }.label.cutQuantity)
        assertTrue(tunic.pieces.first { it.id == "front" }
            .internalLines.any { it.id == "front-side-slit-guide" })

        val shirt = BasicTopPatternDrafting.draft(
            "w_shirt", completeMeasurements, garmentLengthCm = 65.0
        )
        val shirtFront = shirt.pieces.first { it.id == "front" }
        assertEquals(2, shirtFront.label.cutQuantity)
        assertTrue(!shirtFront.label.cutOnFold)
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-fold" })
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-edge" })
    }

    @Test
    fun measuredBodiceDartsRemainPresentOnFrontAndBack() {
        val document = BasicTopPatternDrafting.draft(
            "w_blouse", completeMeasurements, garmentLengthCm = 65.0
        )
        document.pieces.filter { it.id == "front" || it.id == "back" }.forEach { piece ->
            assertEquals(1, piece.darts.size)
            val dart = piece.darts.single()
            assertTrue(dart.apex.y < dart.legStart.y)
            assertTrue(dart.apex.x > 0.0)
            assertTrue(dart.legStart.x < dart.apex.x)
            assertTrue(dart.legEnd.x > dart.apex.x)
        }
    }

    @Test
    fun legacyInputValidationStillRejectsInvalidValues() {
        assertTrue(legacyMeasurements.copy(wrist = 36.0).validate().isNotEmpty())
        assertTrue(legacyMeasurements.copy(ease = -0.1).validate().isNotEmpty())
        assertTrue(legacyMeasurements.copy(waistToHip = null).validate().isNotEmpty())
    }
}
