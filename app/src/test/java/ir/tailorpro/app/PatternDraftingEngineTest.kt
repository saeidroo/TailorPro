package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternDraftingEngineTest {
    private fun blouseMeasurements() = mapOf(
        GarmentMeasurementKey.BUST to 92.0,
        GarmentMeasurementKey.WAIST to 74.0,
        GarmentMeasurementKey.HIP to 98.0,
        GarmentMeasurementKey.WAIST_TO_HIP to 18.0,
        GarmentMeasurementKey.SHOULDER to 38.0,
        GarmentMeasurementKey.FRONT_CROSS to 32.0,
        GarmentMeasurementKey.BACK_CROSS to 36.0,
        GarmentMeasurementKey.BACK_BODICE_LENGTH to 40.0,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH to 42.0,
        GarmentMeasurementKey.SLEEVE_LENGTH to 58.0,
        GarmentMeasurementKey.UPPER_ARM to 30.0,
        GarmentMeasurementKey.WRIST to 17.0,
        GarmentMeasurementKey.DRESS_LENGTH to 65.0
    )

    @Test
    fun firstCatalogBlouseModelsProduceValidatedCentimetrePatternBlocks() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            assertTrue(document.validate().isEmpty())
            assertEquals(3, document.pieces.size)
            assertEquals(setOf("front", "back", "sleeve"), document.pieces.map { it.id }.toSet())
            assertEquals(2, document.pieces.first { it.id == "front" }.darts.size +
                document.pieces.first { it.id == "back" }.darts.size)
            assertEquals(2, document.pieces.first { it.id == "sleeve" }.label.cutQuantity)
            assertTrue(document.pieces.flatMap { it.edges }.flatMap { it.segments }
                .flatMap { segment -> listOf(segment.start, segment.end) }
                .all { it.isFinite() && it.x in -0.01..100.0 && it.y in -0.01..100.0 })
        }
    }



    @Test
    fun frontAndBackArmholesUseTheirOwnMeasuredCrossWidths() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val frontCurve = front.edges.single { it.id == "front-armhole" }
            .segments.single() as PatternSegment.CubicBezier
        val backCurve = back.edges.single { it.id == "back-armhole" }
            .segments.single() as PatternSegment.CubicBezier

        assertTrue(frontCurve.control1.x != backCurve.control1.x)
        assertTrue(frontCurve.control2.x != backCurve.control2.x)
        val frontLength = PatternGeometryMetrics.edgeLengthCm(front.edges.single { it.id == "front-armhole" })
        val backLength = PatternGeometryMetrics.edgeLengthCm(back.edges.single { it.id == "back-armhole" })
        assertTrue(kotlin.math.abs(frontLength - backLength) > 0.1)

        val changedFront = values.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_CROSS] = 34.0
        }
        val changedDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", changedFront)
        val changedFrontCurve = changedDocument.pieces.single { it.id == "front" }
            .edges.single { it.id == "front-armhole" }
            .segments.single() as PatternSegment.CubicBezier
        assertTrue(changedFrontCurve.control1.x != frontCurve.control1.x)
        assertEquals(backCurve.control1.x,
            (changedDocument.pieces.single { it.id == "back" }
                .edges.single { it.id == "back-armhole" }
                .segments.single() as PatternSegment.CubicBezier).control1.x,
            0.0001)

        val changedBack = values.toMutableMap().apply {
            this[GarmentMeasurementKey.BACK_CROSS] = 38.0
        }
        val changedBackDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", changedBack)
        val changedBackCurve = changedBackDocument.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-armhole" }
            .segments.single() as PatternSegment.CubicBezier
        assertTrue(changedBackCurve.control1.x != backCurve.control1.x)
        assertEquals(frontCurve.control1.x,
            (changedBackDocument.pieces.single { it.id == "front" }
                .edges.single { it.id == "front-armhole" }
                .segments.single() as PatternSegment.CubicBezier).control1.x,
            0.0001)
    }

    @Test
    fun nativeArmholeDraftRejectsCrossWidthThatExceedsQuarterBust() {
        val invalid = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_CROSS] = 60.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", invalid)
        }.isFailure)
    }

    @Test
    fun dartIntakeReturnsDraftedWaistWidthToTheMeasuredQuarterWaist() {
        val values = blouseMeasurements()
        val expectedQuarterWaist = (values.getValue(GarmentMeasurementKey.WAIST) + 6.0) / 4.0
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        document.pieces.filter { it.id == "front" || it.id == "back" }.forEach { piece ->
            assertTrue(piece.internalLines.any { it.id == "${piece.id}-waistline" })
            assertTrue(piece.internalLines.any { it.id == "${piece.id}-hipline" })
            val hipSide = (piece.edges.single { it.id.endsWith("side-waist-to-hip") }
                .segments.single() as PatternSegment.Line).end
            val expectedHipY = (if (piece.id == "front") 42.0 else 40.0) + 18.0
            assertEquals(expectedHipY, hipSide.y, 0.0001)
            val waistSide = (piece.edges.first { it.id.endsWith("side-upper") }
                .segments.single() as PatternSegment.Line).end
            val dart = piece.darts.single()
            val intake = dart.legEnd.x - dart.legStart.x
            assertEquals(expectedQuarterWaist, waistSide.x - intake, 0.0001)
        }
    }

    @Test
    fun blouseConnectsMeasuredSleeveCapAndArmholePathsWithExplicitEaseAndMatchingNotches() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val join = document.seamJoins.single()
        assertEquals("sleeve-cap-to-front-back-armhole", join.id)
        assertEquals(PatternDraftingEngine.SLEEVE_CAP_EASE_CM, join.expectedEaseCm, 0.0001)

        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val sleeve = document.pieces.single { it.id == "sleeve" }
        assertEquals(1, front.notches.size)
        assertEquals(2, back.notches.size)
        assertEquals(3, sleeve.notches.size)
        val sleeveCap = sleeve.edges.single { it.id == "sleeve-cap" }
        val frontCapLength = PatternGeometryMetrics.edgeLengthCm(
            sleeveCap.copy(segments = listOf(sleeveCap.segments.first()))
        )
        val backCapLength = PatternGeometryMetrics.edgeLengthCm(
            sleeveCap.copy(segments = listOf(sleeveCap.segments.last()))
        )
        val frontArmhole = front.edges.single { it.id == "front-armhole" }
        val backArmhole = back.edges.single { it.id == "back-armhole" }
        val frontSleeveNotch = sleeve.notches.single { it.id == "sleeve-cap-front-match" }
        val backSleeveNotches = sleeve.notches.filter { it.id.startsWith("sleeve-cap-back-double") }
            .sortedBy { it.offsetCm }
        assertEquals(
            front.notches.single().offsetCm / PatternGeometryMetrics.edgeLengthCm(frontArmhole),
            frontSleeveNotch.offsetCm / frontCapLength,
            0.0001
        )
        assertEquals(2, backSleeveNotches.size)
        assertEquals(
            back.notches.first().offsetCm / PatternGeometryMetrics.edgeLengthCm(backArmhole),
            (backSleeveNotches.first().offsetCm - frontCapLength) / backCapLength,
            0.0001
        )
        assertEquals(
            back.notches.last().offsetCm / PatternGeometryMetrics.edgeLengthCm(backArmhole),
            (backSleeveNotches.last().offsetCm - frontCapLength) / backCapLength,
            0.0001
        )
        listOf(front, back, sleeve).forEach { piece ->
            piece.notches.forEach { notch ->
                val edge = piece.edges.single { it.id == notch.edgeId }
                assertTrue(notch.offsetCm in 0.0..PatternGeometryMetrics.edgeLengthCm(edge))
            }
        }

        val check = PatternGeometryMetrics.checkSeamJoins(document).single()
        assertTrue(check.firstPathLengthCm > 0.0)
        assertTrue(check.secondPathLengthCm > 0.0)
        assertEquals(34.0, PatternGeometryMetrics.pieceBoundsCm(sleeve)!!.widthCm, 0.0001)
        assertEquals(
            check.secondPathLengthCm - check.firstPathLengthCm,
            check.actualEaseCm,
            0.0001
        )
        // The distinct measured armholes expose the current sleeve-cap mismatch.
        // Do not label this preliminary block as seam-compatible until cap geometry is calibrated.
        assertTrue(!check.withinTolerance)
        assertTrue(check.actualEaseCm > 0.0)
        assertTrue(kotlin.math.abs(
            check.actualEaseCm - PatternDraftingEngine.SLEEVE_CAP_EASE_CM
        ) > 0.3)
    }

    @Test
    fun sleeveCapFrontAndBackLengthsAreDiagnosedAgainstTheirMatchingArmholes() {
        val samples = listOf(
            Triple(78.0, 35.0, 25.0),
            Triple(92.0, 38.0, 30.0),
            Triple(105.0, 40.0, 34.0),
            Triple(120.0, 44.0, 38.0),
            Triple(130.0, 45.0, 42.0)
        )
        samples.forEach { sample ->
            val values = blouseMeasurements().toMutableMap().apply {
                this[GarmentMeasurementKey.BUST] = sample.first
                this[GarmentMeasurementKey.SHOULDER] = sample.second
                this[GarmentMeasurementKey.UPPER_ARM] = sample.third
            }
            val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            val frontArmhole = document.pieces.single { it.id == "front" }
                .edges.single { it.id == "front-armhole" }
            val backArmhole = document.pieces.single { it.id == "back" }
                .edges.single { it.id == "back-armhole" }
            val sleeveCap = document.pieces.single { it.id == "sleeve" }
                .edges.single { it.id == "sleeve-cap" }
            assertEquals(2, sleeveCap.segments.size)

            val frontCapLength = PatternGeometryMetrics.edgeLengthCm(
                sleeveCap.copy(segments = listOf(sleeveCap.segments[0]))
            )
            val backCapLength = PatternGeometryMetrics.edgeLengthCm(
                sleeveCap.copy(segments = listOf(sleeveCap.segments[1]))
            )
            val frontEase = frontCapLength - PatternGeometryMetrics.edgeLengthCm(frontArmhole)
            val backEase = backCapLength - PatternGeometryMetrics.edgeLengthCm(backArmhole)
            val totalEase = frontEase + backEase
            assertTrue(frontEase.isFinite() && backEase.isFinite())
            assertEquals(
                totalEase,
                PatternGeometryMetrics.checkSeamJoins(document).single().actualEaseCm,
                0.0001
            )
            // Each half is diagnosed independently; the total must not conceal
            // one overlong half and one short half that cancel each other out.
            assertTrue(kotlin.math.abs(frontEase - backEase) < 5.0)
        }
    }

    @Test
    fun nativeArmholeShapeDiagnosticsCoverAllThreeBaseBlocksAcrossSizes() {
        val samples = listOf(
            Triple(78.0, 35.0, 25.0),
            Triple(92.0, 38.0, 30.0),
            Triple(105.0, 40.0, 34.0),
            Triple(120.0, 44.0, 38.0),
            Triple(130.0, 45.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.SHOULDER] = sample.second
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                listOf("front", "back").forEach { pieceId ->
                    val edge = document.pieces.single { it.id == pieceId }
                        .edges.single { it.id == "$pieceId-armhole" }
                    val shape = PatternGeometryMetrics.edgeGeometryCheck(edge)!!
                    assertTrue(shape.arcLengthCm > 0.0)
                    assertTrue(shape.chordLengthCm > 0.0)
                    assertTrue(shape.arcLengthCm >= shape.chordLengthCm)
                    assertTrue(shape.verticalSpanCm.isFinite() && shape.verticalSpanCm > 0.0)
                    assertTrue(shape.horizontalSpanCm.isFinite() && shape.horizontalSpanCm > 0.0)
                }
            }
        }
    }

    @Test
    fun sleeveEaseDiagnosticsExposeSizeDependentMismatchInsteadOfHidingIt() {
        val samples = listOf(
            Triple(78.0, 35.0, 25.0) to true,
            Triple(92.0, 38.0, 30.0) to false,
            Triple(105.0, 40.0, 34.0) to false
        )
        samples.forEach { (sample, expectedWithinTolerance) ->
            val values = blouseMeasurements().toMutableMap().apply {
                this[GarmentMeasurementKey.BUST] = sample.first
                this[GarmentMeasurementKey.SHOULDER] = sample.second
                this[GarmentMeasurementKey.UPPER_ARM] = sample.third
            }
            val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            val check = PatternGeometryMetrics.checkSeamJoins(document).single()
            assertTrue(check.actualEaseCm.isFinite())
            assertEquals(expectedWithinTolerance, check.withinTolerance)
        }
    }

    @Test
    fun nativeEngineKeepsShirtPlacketTunicSlitAndCuttingInstructions() {
        val shirt = PatternDraftingEngine.draftBasicBlouse("w_shirt", blouseMeasurements())
        val shirtFront = shirt.pieces.first { it.id == "front" }
        assertEquals(2, shirtFront.label.cutQuantity)
        assertTrue(!shirtFront.label.cutOnFold)
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-fold" })
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-edge" })

        val blouse = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        assertTrue(blouse.pieces.first { it.id == "front" }.label.cutOnFold)

        val tunic = PatternDraftingEngine.draftBasicBlouse("w_tunic", blouseMeasurements())
        assertTrue(tunic.pieces.first { it.id == "front" }
            .internalLines.any { it.id == "front-side-slit-guide" })
        assertTrue(tunic.pieces.first { it.id == "back" }
            .internalLines.any { it.id == "back-side-slit-guide" })
    }

    @Test
    fun selectedSeamAllowanceIsAppliedToEveryEdge() {
        val document = PatternDraftingEngine.draftBasicBlouse(
            "w_blouse", blouseMeasurements(), seamAllowanceCm = 1.4
        )
        assertTrue(document.pieces.flatMap { it.edges }
            .all { it.seamAllowanceCm == 1.4 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun blouseDraftRejectsMissingMeasurementsInsteadOfInventingThem() {
        PatternDraftingEngine.draftBasicBlouse("w_blouse", mapOf(
            GarmentMeasurementKey.BUST to 92.0,
            GarmentMeasurementKey.WAIST to 74.0
        ))
    }

    @Test
    fun blouseDraftRejectsUnmeasuredOrOutOfRangeWaistToHipDepth() {
        val missing = blouseMeasurements().toMutableMap().apply {
            remove(GarmentMeasurementKey.WAIST_TO_HIP)
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", missing)
        }.isFailure)
        listOf(2.0, 40.0).forEach { depth ->
            val invalid = blouseMeasurements().toMutableMap().apply {
                this[GarmentMeasurementKey.WAIST_TO_HIP] = depth
            }
            assertTrue(runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", invalid)
            }.isFailure)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun blouseDraftRejectsUnsupportedGarmentId() {
        PatternDraftingEngine.draftBasicBlouse("w_trousers_straight", blouseMeasurements())
    }
}
