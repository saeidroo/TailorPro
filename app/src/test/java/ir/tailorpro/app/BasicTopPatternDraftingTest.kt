package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BasicTopPatternDraftingTest {
    private val measurements = BasicTopDraftMeasurementsCm(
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

    @Test
    fun blouseShirtAndTunicProduceClosedCmPatternDocuments() {
        BasicTopPatternDrafting.SUPPORTED_GARMENT_IDS.forEach { garmentId ->
            val document = BasicTopPatternDrafting.draft(garmentId, measurements)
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
    fun compatibilityFacadeProducesExactlyTheCanonicalEngineDocument() {
        val facade = BasicTopPatternDrafting.draft("w_blouse", measurements, revision = 4, seamAllowanceCm = 1.3)
        val native = PatternDraftingEngine.draftBasicBlouse(
            garmentId = "w_blouse",
            measurementsCm = mapOf(
                GarmentMeasurementKey.BUST to measurements.bust,
                GarmentMeasurementKey.WAIST to measurements.waist,
                GarmentMeasurementKey.HIP to measurements.hip,
                GarmentMeasurementKey.WAIST_TO_HIP to requireNotNull(measurements.waistToHip),
                GarmentMeasurementKey.SHOULDER to measurements.shoulder,
                GarmentMeasurementKey.BACK_BODICE_LENGTH to measurements.backLength,
                GarmentMeasurementKey.FRONT_BODICE_LENGTH to measurements.backLength + 2.0,
                GarmentMeasurementKey.SLEEVE_LENGTH to measurements.sleeveLength,
                GarmentMeasurementKey.UPPER_ARM to measurements.upperArm,
                GarmentMeasurementKey.WRIST to measurements.wrist,
                GarmentMeasurementKey.DRESS_LENGTH to measurements.garmentLength
            ),
            revision = 4,
            bustEaseCm = measurements.ease,
            seamAllowanceCm = 1.3
        )
        assertEquals(native, facade)
    }

    @Test
    fun draftRejectsUnsupportedGarmentAndImplausibleMeasurements() {
        val unsupportedRejected = runCatching {
            BasicTopPatternDrafting.draft("m_suit", measurements)
        }.isFailure
        assertTrue(unsupportedRejected)

        val invalid = measurements.copy(wrist = 36.0)
        assertTrue(invalid.validate().isNotEmpty())
        assertTrue(runCatching {
            BasicTopPatternDrafting.draft("w_blouse", invalid)
        }.isFailure)
    }

    @Test
    fun draftRetainsSeamAllowanceAndGrainlines() {
        val document = BasicTopPatternDrafting.draft("w_tunic", measurements, seamAllowanceCm = 1.2)
        assertTrue(document.pieces.flatMap { it.edges }.all { it.seamAllowanceCm == 1.2 })
        assertTrue(document.pieces.all { it.grainline != null })
        assertTrue(document.pieces.first().label.cutOnFold)
        assertEquals(2, document.pieces.last().label.cutQuantity)
    }

    @Test
    fun shirtAndTunicHaveGarmentSpecificConstructionDetails() {
        val shirt = BasicTopPatternDrafting.draft("w_shirt", measurements)
        val shirtFront = shirt.pieces.first { it.id == "front" }
        assertEquals(2, shirtFront.label.cutQuantity)
        assertTrue(!shirtFront.label.cutOnFold)
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-fold" })
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-edge" })

        val tunic = BasicTopPatternDrafting.draft("w_tunic", measurements)
        assertTrue(tunic.pieces.first { it.id == "front" }
            .internalLines.any { it.id == "front-side-slit-guide" })
    }

    @Test
    fun zeroDesignEaseIsAllowedButNegativeEaseIsRejected() {
        assertTrue(measurements.copy(ease = 0.0).validate().isEmpty())
        assertTrue(measurements.copy(ease = -0.1).validate().isNotEmpty())
        assertTrue(measurements.copy(waistToHip = null).validate().isNotEmpty())
    }

    @Test
    fun bodiceUsesMeasuredWaistWidthAndContainsWaistDarts() {
        val document = BasicTopPatternDrafting.draft("w_blouse", measurements)
        val expectedWaistWidth = (measurements.waist + measurements.ease) / 4.0
        document.pieces.filter { it.id == "front" || it.id == "back" }.forEach { piece ->
            val sideSeam = piece.edges.first { it.id.endsWith("side-upper") }.segments.single() as PatternSegment.Line
            assertEquals(1, piece.darts.size)
            val dart = piece.darts.single()
            assertEquals(expectedWaistWidth, sideSeam.end.x - (dart.legEnd.x - dart.legStart.x), 0.0001)
            assertTrue(dart.apex.y < dart.legStart.y)
            assertTrue(dart.apex.x > 0.0)
            assertTrue(dart.legStart.x < dart.apex.x)
            assertTrue(dart.legEnd.x > dart.apex.x)
        }
    }
}
