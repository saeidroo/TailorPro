package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternDraftingEngineTest {
    @Test
    fun measurementCatalogHasUniqueKeysAndDefinesEveryNativeUpperBodyInput() {
        val definitions = MeasurementCatalog.fields.associateBy { it.key }
        assertEquals(MeasurementCatalog.fields.size, definitions.size)

        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val garment = GarmentCatalog.findById(garmentId)
                ?: error("Native garment $garmentId must exist")
            assertTrue("$garmentId has an undefined measurement key",
                garment.measurementKeys.all { it in definitions })
            assertTrue("$garmentId must require its independent Back Neck (#12)",
                GarmentMeasurementKey.BACK_NECK_WIDTH in garment.measurementKeys)
            assertTrue("$garmentId must not require unused general neck circumference",
                GarmentMeasurementKey.NECK !in garment.measurementKeys)
        }
        assertTrue(MeasurementCatalog.entryFields.none {
            it.kind == MeasurementValueKind.LEGACY
        })
        assertTrue(
            definitions.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT)
                .instruction.contains("پنس کمر پشت")
        )
        assertTrue(
            definitions.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT)
                .instruction.contains("پنس سرشانه پشت")
        )
    }

    private fun blouseMeasurements() = mapOf(
        GarmentMeasurementKey.BUST to 92.0,
        GarmentMeasurementKey.WAIST to 74.0,
        GarmentMeasurementKey.HIP to 98.0,
        GarmentMeasurementKey.WAIST_TO_HIP to 18.0,
        GarmentMeasurementKey.NECK to 36.0,
        GarmentMeasurementKey.BACK_NECK_WIDTH to 8.255,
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
        GarmentMeasurementKey.WRIST to 17.0,
        GarmentMeasurementKey.DRESS_LENGTH to 65.0
    )

    @Test
    fun nativeBackNeckUsesItsOwnMeasuredWidthInsteadOfDividingNeckCircumference() {
        val values = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.NECK] = 54.0
            this[GarmentMeasurementKey.BACK_NECK_WIDTH] = 7.0
        }
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val neckEdge = document.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-neck" }
        assertEquals(
            7.0 + BodiceShoulderLandmarks.BACK_NECK_ALLOWANCE_CM,
            neckEdge.segments.last().end.x,
            0.0001
        )
    }

    @Test
    fun backNeckGeometryIsIndependentOfGeneralNeckCircumference() {
        val firstValues = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.NECK] = 36.0
            this[GarmentMeasurementKey.BACK_NECK_WIDTH] = 8.0
        }
        val secondValues = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.NECK] = 54.0
            this[GarmentMeasurementKey.BACK_NECK_WIDTH] = 8.0
        }
        val first = PatternDraftingEngine.draftBasicBlouse("w_blouse", firstValues)
        val second = PatternDraftingEngine.draftBasicBlouse("w_blouse", secondValues)
        val firstNeck = first.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-neck" }.segments.single()
        val secondNeck = second.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-neck" }.segments.single()

        assertEquals(firstNeck.start, secondNeck.start)
        assertEquals(firstNeck.end, secondNeck.end)
    }

    @Test
    fun generalNeckCircumferenceIsOptionalForNativeBackNeckDrafting() {
        val values = blouseMeasurements().toMutableMap().apply {
            remove(GarmentMeasurementKey.NECK)
        }
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val neckEdge = document.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-neck" }
        assertEquals(
            8.255 + BodiceShoulderLandmarks.BACK_NECK_ALLOWANCE_CM,
            neckEdge.segments.last().end.x,
            0.0001
        )
    }

    @Test
    fun nativeBackNeckMeasurementIsRequiredAndValidated() {
        val missing = blouseMeasurements().toMutableMap().apply {
            remove(GarmentMeasurementKey.BACK_NECK_WIDTH)
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", missing)
        }.isFailure)

        listOf(2.0, 16.0, Double.NaN).forEach { invalidWidth ->
            val values = blouseMeasurements().toMutableMap().apply {
                this[GarmentMeasurementKey.BACK_NECK_WIDTH] = invalidWidth
            }
            assertTrue(runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            }.isFailure)
        }
    }

    @Test
    fun nativeBodiceDraftRejectsMissingFrontLengthInsteadOfInferringFromBack() {
        val values = blouseMeasurements().toMutableMap().apply {
            remove(GarmentMeasurementKey.FRONT_BODICE_LENGTH)
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        }.isFailure)
    }

    @Test
    fun nativeBodiceDraftRejectsMissingFullLengthSixInputs() {
        listOf(
            GarmentMeasurementKey.FRONT_FULL_LENGTH,
            GarmentMeasurementKey.BACK_FULL_LENGTH
        ).forEach { key ->
            val values = blouseMeasurements().toMutableMap().apply { remove(key) }
            assertTrue("$key must be required by the native engine", runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            }.isFailure)
        }
    }

    @Test
    fun nativeBodiceDraftRejectsEachMissingSourceShoulderMeasurement() {
        listOf(
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER,
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER,
            GarmentMeasurementKey.FRONT_SHOULDER_SLOPE,
            GarmentMeasurementKey.BACK_SHOULDER_SLOPE,
            GarmentMeasurementKey.SHOULDER_LENGTH
        ).forEach { key ->
            val values = blouseMeasurements().toMutableMap().apply { remove(key) }
            assertTrue("$key must be required by the native engine", runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            }.isFailure)
        }
    }


    @Test
    fun frontDartApexAndFinalLegsFollowTheFigureFourConstruction() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val values = blouseMeasurements()
            val front = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                .pieces.single { it.id == "front" }

            val depthGuide = front.internalLines.single { it.id == "front-bust-depth-9" }.points
            val spanGuide = front.internalLines.single { it.id == "front-bust-span-10-j-k" }.points
            val kToF = front.internalLines.single { it.id == "front-dart-equal-leg-k-f" }.points
            val kToR = front.internalLines.single { it.id == "front-dart-equal-leg-k-r" }.points
            val kToQ = front.internalLines.single { it.id == "front-waist-dart-k-q" }.points
            val apexOffset = front.internalLines.single { it.id == "front-dart-apex-offset-5-8" }.points
            val pToF = front.internalLines.single { it.id == "front-waistline-p-f" }.points
            val pToQ = front.internalLines.single { it.id == "front-waist-allocation-p-q" }.points
            val dart = front.darts.single()

            val pointH = depthGuide.last()
            val pointK = spanGuide.last()
            val pointB = front.internalLines.single { it.id == "front-waist-arc-19" }.points.first()
            val towardWaistX = pointB.x - pointK.x
            val towardWaistY = pointB.y - pointK.y
            val apexVectorX = dart.apex.x - pointK.x
            val apexVectorY = dart.apex.y - pointK.y

            assertEquals(values.getValue(GarmentMeasurementKey.FRONT_BUST_DEPTH),
                depthGuide.first().distanceTo(pointH), 0.0001)
            assertEquals(values.getValue(GarmentMeasurementKey.FRONT_BUST_SPAN) + 0.635,
                spanGuide.first().distanceTo(pointK), 0.0001)
            assertEquals(1.5875, pointK.distanceTo(dart.apex), 0.000001)
            assertTrue(apexVectorX * towardWaistX + apexVectorY * towardWaistY > 0.0)
            assertEquals(pointK, apexOffset.first())
            assertEquals(dart.apex, apexOffset.last())

            // K–F and K–R are equal-length construction references.
            assertEquals(kToF.first().distanceTo(kToF.last()),
                kToR.first().distanceTo(kToR.last()), 0.000001)
            // F remains the source waist landmark. R remains the equal-radius
            // K-centred construction guide, while the final R leg is recomputed
            // on the K-to-Q ray so the shifted apex has equal final leg lengths.
            assertEquals(kToF.last(), dart.legStart)
            assertTrue(kToR.last().distanceTo(dart.legEnd) > 0.000001)
            assertEquals(
                dart.apex.distanceTo(dart.legStart),
                dart.apex.distanceTo(dart.legEnd),
                0.000001
            )
            assertEquals(pointK, kToQ.first())
            val q = kToQ.last()
            val r = kToR.last()
            // Figure 3 establishes P–F as the construction line for Q in Figure 4.
            assertEquals(2, pToF.size)
            assertEquals(2, pToQ.size)
            assertEquals(pToF.first(), pToQ.first())
            assertEquals(q, pToQ.last())
            val pToFx = pToF.last().x - pToF.first().x
            val pToFy = pToF.last().y - pToF.first().y
            val pToQx = q.x - pToF.first().x
            val pToQy = q.y - pToF.first().y
            assertEquals(0.0, pToFx * pToQy - pToFy * pToQx, 0.000001)
            val qOnPf = (pToQx * pToFx + pToQy * pToFy) /
                (pToFx * pToFx + pToFy * pToFy)
            assertTrue(qOnPf > 0.0 && qOnPf < 1.0)
            assertEquals(
                values.getValue(GarmentMeasurementKey.FRONT_WAIST_ARC) +
                    FrontWaistDartConstruction.WAIST_EASE_CM -
                    pointB.distanceTo(pToF.last()),
                pToQ.first().distanceTo(pToQ.last()),
                0.0001
            )
            val kToQx = q.x - pointK.x
            val kToQy = q.y - pointK.y
            val kToRx = r.x - pointK.x
            val kToRy = r.y - pointK.y
            // R must lie on the forward K→Q ray, not merely on its infinite line.
            assertEquals(0.0, kToQx * kToRy - kToQy * kToRx, 0.000001)
            assertTrue(kToQx * kToRx + kToQy * kToRy > 0.0)
            assertEquals(kToF.last().distanceTo(pointK),
                pointK.distanceTo(r), 0.000001)
        }
    }

    @Test
    fun largeTunicFrontDartRebuildsTheSecondLegFromTheShiftedFinalApex() {
        // Source-derived coordinates for PatternDraftingBaselineGuardTest's
        // w_tunic/large fixture (bust 105, front cross 30, upper arm 34).
        // These values isolate the dart geometry from the independent sleeve-cap solver.
        val k = PatternPointCm(10.135, 26.971950810181024)
        val f = PatternPointCm(8.255, 45.79375)
        val q = PatternPointCm(20.44900025677667, 38.638559083559244)
        val constructionR = PatternPointCm(22.663484613490155, 41.14345736493415)
        val finalApex = PatternPointCm(9.36734151097932, 28.36150350591965)
        val construction = FrontWaistDartConstruction(
            pointQ = q,
            pointR = constructionR,
            pToQDistanceCm = 0.0,
            dartLegLengthCm = k.distanceTo(f)
        )

        assertEquals(k.distanceTo(f), k.distanceTo(constructionR), 0.000001)
        assertTrue(
            kotlin.math.abs(finalApex.distanceTo(f) - finalApex.distanceTo(constructionR)) > 0.9
        )

        val finalR = construction.finalDartLegEnd(
            bustPointK = k,
            finalApex = finalApex,
            pointF = f
        )
        assertEquals(finalApex.distanceTo(f), finalApex.distanceTo(finalR), 0.000001)
        assertTrue(constructionR.distanceTo(finalR) > 0.5)
    }

    @Test
    fun nativeDraftRejectsMissingOrImpossibleBustDepthAndSpan() {
        listOf(
            GarmentMeasurementKey.FRONT_BUST_DEPTH,
            GarmentMeasurementKey.FRONT_BUST_SPAN
        ).forEach { key ->
            val values = blouseMeasurements().toMutableMap().apply { remove(key) }
            assertTrue("$key باید الزامی باشد", runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            }.isFailure)
        }
        val tooDeep = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BUST_DEPTH] = 45.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", tooDeep)
        }.isFailure)
        val spanOutsideFrontArc = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BUST_SPAN] = 30.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", spanOutsideFrontArc)
        }.isFailure)
    }


    @Test
    fun waistArcsAndDartPlacementsSetIndependentFrontAndBackWaistGeometry() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val frontArc = front.internalLines.single { it.id == "front-waist-arc-19" }.points
        val backArc = back.internalLines.single { it.id == "back-waist-arc-19" }.points
        val frontPlacement = front.internalLines.single { it.id == "front-dart-placement-20" }.points
        val backPlacement = back.internalLines.single { it.id == "back-dart-placement-20" }.points
        val frontDart = front.darts.single()
        val backDart = back.darts.single()

        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_WAIST_ARC),
            frontArc.last().x, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.BACK_WAIST_ARC),
            backArc.last().x, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_DART_PLACEMENT),
            frontPlacement.last().x, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT),
            backPlacement.last().x, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_DART_PLACEMENT),
            frontDart.legStart.x, 0.0001)
        // Figure 8: هر ساق پشت از I یا K به‌اندازه ۱/۸ اینچ عبور می‌کند.
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT) - 0.3175,
            backDart.legStart.x, 0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT) + 3.81 + 0.3175,
            backDart.legEnd.x, 0.0001
        )
        assertEquals(4.445, backDart.legEnd.x - backDart.legStart.x, 0.0001)
        val measuredIntakeMarks = document.pieces.single { it.id == "back" }
            .internalLines.single { it.id == "back-dart-intake-i-k" }.points
        assertEquals(values.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT),
            measuredIntakeMarks.first().x, 0.0001)
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT) + 3.81,
            measuredIntakeMarks.last().x, 0.0001
        )
    }

    @Test
    fun backWaistDartUsesFigureEightIntakeAndLegExtensionsForAllModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val values = blouseMeasurements()
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
            val back = document.pieces.single { it.id == "back" }
            val dart = back.darts.single()
            val intakeGuide = back.internalLines.single {
                it.id == "back-dart-intake-i-k"
            }.points
            val waistline = back.internalLines.single {
                it.id == "back-waistline"
            }.points
            val placement = values.getValue(GarmentMeasurementKey.BACK_DART_PLACEMENT)
            val expectedStartX = placement - PatternDraftingEngine.BACK_DART_LEG_EXTENSION_CM
            val expectedEndX = placement +
                PatternDraftingEngine.BACK_WAIST_DART_INTAKE_CM +
                PatternDraftingEngine.BACK_DART_LEG_EXTENSION_CM
            val expectedApexX = placement +
                PatternDraftingEngine.BACK_WAIST_DART_INTAKE_CM / 2.0
            val expectedApexRise = values.getValue(GarmentMeasurementKey.SIDE_LENGTH) -
                PatternDraftingEngine.BACK_DART_APEX_SIDE_LENGTH_OFFSET_CM

            assertEquals(
                PatternDraftingEngine.BACK_WAIST_DART_INTAKE_CM,
                intakeGuide.first().distanceTo(intakeGuide.last()),
                0.000001
            )
            assertEquals(expectedStartX, dart.legStart.x, 0.000001)
            assertEquals(expectedEndX, dart.legEnd.x, 0.000001)
            assertEquals(waistline.first().y, dart.legStart.y, 0.000001)
            assertEquals(waistline.first().y, dart.legEnd.y, 0.000001)
            assertEquals(expectedApexX, dart.apex.x, 0.000001)
            assertEquals(expectedApexRise, waistline.first().y - dart.apex.y, 0.000001)
        }
    }


    @Test
    fun subdivisionFactoryExtractsRealBackBlockContourWithoutTreatingWaistGuideAsCut() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            val back = document.pieces.single { it.id == "back" }
            val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
            val validation = PatternSubdivisionGraphValidator.validate(graph)
            assertTrue("$garmentId: ${validation.errors.joinToString()}", validation.isValid)
            assertEquals(back.edges.sumOf { it.segments.size }, graph.edges.size)
            assertEquals(1, graph.faces.size)
            assertTrue(graph.edges.all { it.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE })
            assertTrue(graph.edges.none { it.source.sourceId == "back-waistline" })
            val waistGuide = graph.guides.single { it.id == "internal-line:back-waistline" }
            assertEquals(2, waistGuide.segments.size)
            assertTrue(waistGuide.segments.all {
                it.source.kind == PatternSubdivisionSourceKind.INTERNAL_LINE &&
                    it.source.sourceId == "back-waistline"
            })

            val dart = back.darts.single()
            val anchors = requireNotNull(dart.internalLineAnchors)
            val resolved = PatternDartInternalLineAnchorResolver.resolve(
                back, dart.id, anchors.legStart, anchors.legEnd
            )
            assertEquals(anchors.legStart, resolved.legStart)
            assertEquals(anchors.legEnd, resolved.legEnd)
            assertEquals("back-waistline", resolved.lineId)

            val graphAnchors = PatternSubdivisionDartGuideAnchorResolver.resolve(
                piece = back,
                graph = graph,
                dartId = dart.id
            )
            assertEquals("internal-line:back-waistline", graphAnchors.legStart.guideId)
            assertEquals("internal-line:back-waistline", graphAnchors.legEnd.guideId)
            assertEquals(0, graphAnchors.legStart.segmentIndex)
            assertEquals(0, graphAnchors.legEnd.segmentIndex)
            assertTrue(graphAnchors.legStart.point.distanceTo(dart.legStart) < 1e-7)
            assertTrue(graphAnchors.legEnd.point.distanceTo(dart.legEnd) < 1e-7)
        }
    }


    @Test
    fun dartGuideAnchorResolverRejectsGraphWithoutTheReferencedWaistGuide() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val completeGraph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val graph = completeGraph.copy(
            guides = completeGraph.guides.filterNot {
                it.id == "internal-line:back-waistline"
            }
        )

        val error = runCatching {
            PatternSubdivisionDartGuideAnchorResolver.resolve(back, graph, dart.id)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("در subdivision پیدا نشد") == true)
    }



    @Test
    fun backWaistDartApexUsesArmstrongFigureEightSideLengthConstructionForAllModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val values = blouseMeasurements()
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
            val front = document.pieces.single { it.id == "front" }
            val frontCurve = front.edges.single { it.id == "front-armhole" }
                .segments.first() as PatternSegment.CubicBezier
            val pointM = front.internalLines.single {
                it.id == "front-across-chest-15-l-m"
            }.points.last()
            assertEquals("$garmentId: front armhole must end at M", pointM, frontCurve.end)
            assertEquals("$garmentId: M must use independent front width",
                values.getValue(GarmentMeasurementKey.FRONT_CROSS) / 2.0 + 0.635,
                pointM.x, 0.0001)

            val back = document.pieces.single { it.id == "back" }
            val dart = back.darts.single()
            val waistline = back.internalLines.single { it.id == "back-waistline" }.points
            val pointJ = waistline[1]
            val midpointX = (dart.legStart.x + dart.legEnd.x) / 2.0
            val expectedRise = values.getValue(GarmentMeasurementKey.SIDE_LENGTH) - 2.54

            assertEquals(midpointX, dart.apex.x, 0.0001)
            assertEquals(pointJ.y, dart.legStart.y, 0.0001)
            assertEquals(expectedRise, pointJ.y - dart.apex.y, 0.0001)
        }
    }

    @Test
    fun nativeDraftRejectsMissingOrInvalidWaistArcAndDartPlacementInputs() {
        listOf(
            GarmentMeasurementKey.FRONT_WAIST_ARC,
            GarmentMeasurementKey.BACK_WAIST_ARC,
            GarmentMeasurementKey.FRONT_DART_PLACEMENT,
            GarmentMeasurementKey.BACK_DART_PLACEMENT
        ).forEach { key ->
            val values = blouseMeasurements().toMutableMap().apply { remove(key) }
            assertTrue("$key باید الزامی باشد", runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            }.isFailure)
        }
        val misplaced = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_DART_PLACEMENT] = 30.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", misplaced)
        }.isFailure)
    }


    @Test
    fun frontStrapAndSideLengthControlUnderarmAndSideSeamGeometry() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }

        val strapGuide = front.internalLines.single { it.id == "front-strap-8" }.points
        val frontSideGuide = front.internalLines.single { it.id == "front-side-length-11" }.points
        val backSideGuide = back.internalLines.single { it.id == "back-side-length-11" }.points
        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_STRAP) + 0.3175,
            strapGuide.first().distanceTo(strapGuide.last()), 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_BUST_ARC) + 0.635,
            strapGuide.last().x, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            front.internalLines.single { it.id == "front-side-length-construction-11" }
                .points.let { it.first().distanceTo(it.last()) }, 0.0001)
        assertEquals(0.47625,
            back.internalLines.single { it.id == "back-side-square-down-3-16" }
                .points.let { it.first().distanceTo(it.last()) }, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            frontSideGuide.first().distanceTo(frontSideGuide.last()), 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            backSideGuide.first().distanceTo(backSideGuide.last()), 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.BACK_ARC) + 1.905,
            backSideGuide.first().x, 0.0001)
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_WAIST_ARC) + 0.635 + 3.81,
            backSideGuide.last().x, 0.0001
        )
        assertEquals(0.47625,
            backSideGuide.last().y -
                back.internalLines.single { it.id == "back-waistline" }.points.first().y,
            0.0001)
        val frontSideEdge = front.edges.single { it.id == "front-side-upper" }
            .segments.single() as PatternSegment.Line
        val backSideEdge = back.edges.single { it.id == "back-side-upper" }
            .segments.single() as PatternSegment.Line
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            frontSideEdge.start.distanceTo(frontSideEdge.end), 0.0001)
        assertEquals(frontSideGuide.first(), frontSideEdge.start)
        assertEquals(frontSideGuide.last(), frontSideEdge.end)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            backSideEdge.start.distanceTo(backSideEdge.end), 0.0001)
        assertEquals(backSideGuide.first(), backSideEdge.start)
        assertEquals(backSideGuide.last(), backSideEdge.end)

        val frontWaist = front.internalLines.single { it.id == "front-waistline" }.points
        val backWaist = back.internalLines.single { it.id == "back-waistline" }.points
        assertTrue(frontWaist.last().y != frontWaist.first().y)
        assertTrue(backWaist.last().y != backWaist.first().y)
    }

    @Test
    fun frontStrapAndSideLengthFollowArmstrongFrontConstruction() {
        val values = blouseMeasurements()
        val first = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            .pieces.single { it.id == "front" }
        val strap = first.internalLines.single { it.id == "front-strap-8" }.points
        val nToO = first.internalLines.single {
            it.id == "front-side-length-construction-11"
        }.points
        val nToP = first.internalLines.single { it.id == "front-side-offset-1-25" }.points
        val oToP = first.internalLines.single { it.id == "front-side-length-11" }.points
        val pToF = first.internalLines.single { it.id == "front-waistline-p-f" }.points
        val waistline = first.internalLines.single { it.id == "front-waistline" }.points

        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_STRAP) + 0.3175,
            strap.first().distanceTo(strap.last()), 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_BUST_ARC) + 0.635,
            strap.last().x, 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            nToO.first().distanceTo(nToO.last()), 0.0001)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            oToP.first().distanceTo(oToP.last()), 0.0001)
        assertEquals(nToO.last(), oToP.first())
        assertEquals(3.175, nToP.first().distanceTo(nToP.last()), 0.0001)
        // شکل ۳ نقطه P را در سمت بیرونی N نشان می‌دهد؛ با قرارداد مختصات موتور،
        // بیرون در x مثبت و جهت بالای صفحه در y کوچک‌تر است.
        assertTrue(nToP.last().x > nToP.first().x)
        assertTrue(nToP.last().y < nToP.first().y)
        assertEquals(oToP.last(), waistline.last())
        assertEquals(oToP.last(), pToF.first())
        assertEquals(values.getValue(GarmentMeasurementKey.FRONT_DART_PLACEMENT),
            pToF.last().x, 0.0001)
        assertEquals(0.47625, pToF.last().y - waistline.first().y, 0.0001)

        val longerStrapValues = values.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_STRAP] =
                getValue(GarmentMeasurementKey.FRONT_STRAP) + 1.0
        }
        val longerFront = PatternDraftingEngine.draftBasicBlouse("w_blouse", longerStrapValues)
            .pieces.single { it.id == "front" }
        val longerStrap = longerFront.internalLines.single { it.id == "front-strap-8" }.points
        val longerSide = longerFront.internalLines.single {
            it.id == "front-side-length-11"
        }.points
        assertTrue(longerStrap.last().y > strap.last().y)
        assertEquals(values.getValue(GarmentMeasurementKey.SIDE_LENGTH),
            longerSide.first().distanceTo(longerSide.last()), 0.0001)
    }

    @Test
    fun frontStrapLandmarkIntersectsElevenInchEConstructionLine() {
        val pointI = PatternPointCm(4.0, 0.0)
        val landmark = BodiceFrontStrapLandmark.locateN(
            pointI = pointI,
            eLineX = 20.0,
            newStrapCm = 30.0,
            waistlineY = 40.0
        )

        assertEquals(20.0, landmark.pointN.x, 0.0001)
        assertEquals(30.0 + 0.3175,
            pointI.distanceTo(landmark.pointN), 0.0001)
        assertTrue(landmark.pointN.y in (40.0 - 27.94)..40.0)
    }

    @Test
    fun frontStrapLandmarkRejectsUnreachableOrOutOfGuideIntersections() {
        assertTrue(runCatching {
            BodiceFrontStrapLandmark.locateN(
                pointI = PatternPointCm(4.0, 0.0),
                eLineX = 20.0,
                newStrapCm = 10.0,
                waistlineY = 40.0
            )
        }.isFailure)
        assertTrue(runCatching {
            BodiceFrontStrapLandmark.locateN(
                pointI = PatternPointCm(4.0, 0.0),
                eLineX = 20.0,
                newStrapCm = 50.0,
                waistlineY = 40.0
            )
        }.isFailure)
    }

    @Test
    fun backDartLegsFollowTheSourceWaistlineSegments() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val backWaistline = back.internalLines.single { it.id == "back-waistline" }.points
        val frontDart = front.darts.single()
        val backDart = back.darts.single()

        // اتصال ساق‌های جلویی هنوز قرارداد هندسی معتبر و مشترک ندارد.
        assertEquals(null, frontDart.attachmentLineId)

        assertEquals(3, backWaistline.size)
        assertEquals(backWaistline.first().y, backWaistline[1].y, 0.0001)
        assertEquals(0.47625, backWaistline[2].y - backWaistline[1].y, 0.0001)
        assertEquals(backWaistline.first().y, backDart.legStart.y, 0.0001)
        assertEquals(backWaistline.first().y, backDart.legEnd.y, 0.0001)
    }

    @Test
    fun nativeWaistDartAttachmentDiagnosticMeasuresTheSourceConstructionPolylineForAllModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            val checks = PatternGeometryMetrics.dartAttachmentChecks(document)

            assertEquals("$garmentId must expose one waist dart per bodice piece", 2, checks.size)
            val front = checks.single { it.pieceId == "front" }
            val back = checks.single { it.pieceId == "back" }
            assertFalse("$garmentId front must not claim an unverified attachment", front.lineFound)
            assertTrue("$garmentId back attachment must resolve", back.lineFound)
            assertEquals(0.0, requireNotNull(back.legStartDistanceCm), 0.000001)
            assertEquals(0.0, requireNotNull(back.legEndDistanceCm), 0.000001)
        }
    }

    @Test
    fun nativeDartDiagnosticsReportTheRawGeometryWithoutAssumingEqualLegs() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val checks = PatternGeometryMetrics.dartGeometryChecks(document).associateBy { it.dartId }

        document.pieces.forEach { piece ->
            val dart = piece.darts.single()
            val check = checks.getValue(dart.id)
            assertEquals(dart.apex.distanceTo(dart.legStart), check.firstLegLengthCm, 0.000001)
            assertEquals(dart.apex.distanceTo(dart.legEnd), check.secondLegLengthCm, 0.000001)
            assertEquals(
                kotlin.math.abs(check.firstLegLengthCm - check.secondLegLengthCm),
                check.legLengthDifferenceCm,
                0.000001
            )
            // خط کمر فعلی خط سازنده داخلی است، نه مرز برش قطعه.
            assertTrue(piece.internalLines.any { it.id == "${piece.id}-waistline" })
            assertTrue(piece.edges.none { it.id == "${piece.id}-waistline" })
        }
    }

    @Test
    fun nativeWaistDartsCarryTheDocumentedArmstrongFoldInstructionsForAllModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            document.pieces.forEach { piece ->
                val dart = piece.darts.single()
                assertEquals(PatternDartFoldDirection.TOWARD_CENTERLINE, dart.foldDirection)
                assertEquals(PatternDartExcessSide.BACK_SIDE_OF_PATTERN, dart.excessSide)
                assertEquals(
                    PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM,
                    dart.foldMethod
                )
            }
        }
    }

    @Test
    fun legacyDartsKeepUnspecifiedFoldSemanticsByDefault() {
        val legacy = PatternDart(
            id = "legacy",
            apex = PatternPointCm(2.0, 3.0),
            legStart = PatternPointCm(1.0, 0.0),
            legEnd = PatternPointCm(3.0, 0.0)
        )
        assertEquals(PatternDartFoldDirection.UNSPECIFIED, legacy.foldDirection)
        assertEquals(PatternDartExcessSide.UNSPECIFIED, legacy.excessSide)
        assertEquals(PatternDartFoldMethod.UNSPECIFIED, legacy.foldMethod)
    }

    @Test
    fun nativeDraftRejectsMissingOrImpossibleStrapAndSideLength() {
        listOf(
            GarmentMeasurementKey.FRONT_STRAP,
            GarmentMeasurementKey.SIDE_LENGTH
        ).forEach { key ->
            val values = blouseMeasurements().toMutableMap().apply { remove(key) }
            assertTrue("$key باید الزامی باشد", runCatching {
                PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            }.isFailure)
        }
        val impossible = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.SIDE_LENGTH] = 5.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", impossible)
        }.isFailure)
        val tooLong = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.SIDE_LENGTH] = 35.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", tooLong)
        }.isFailure)
    }

    @Test
    fun firstCatalogBlouseModelsProduceValidatedCentimetrePatternBlocks() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            assertTrue(document.validate().isEmpty())
            assertEquals(3, document.pieces.size)
            assertEquals(setOf("front", "back", "sleeve"), document.pieces.map { it.id }.toSet())
            assertEquals(2, document.pieces.first { it.id == "front" }.darts.size +
                document.pieces.first { it.id == "back" }.darts.size)
            val attachmentChecks = PatternGeometryMetrics.dartAttachmentChecks(document)
            assertEquals(2, attachmentChecks.size)
            val frontDart = document.pieces.single { it.id == "front" }.darts.single()
            val backDart = document.pieces.single { it.id == "back" }.darts.single()
            assertEquals(null, frontDart.attachmentLineId)
            assertEquals("back-waistline", backDart.attachmentLineId)
            val backAttachment = attachmentChecks.single { it.pieceId == "back" }
            assertTrue(backAttachment.lineFound)
            assertTrue(
                backAttachment.legStartDistanceCm != null &&
                    backAttachment.legEndDistanceCm != null &&
                    backAttachment.legStartDistanceCm!! <= 0.3 &&
                    backAttachment.legEndDistanceCm!! <= 0.3
            )
            assertFalse(attachmentChecks.single { it.pieceId == "front" }.lineFound)
            assertEquals(2, document.pieces.first { it.id == "sleeve" }.label.cutQuantity)
            assertTrue(document.pieces.flatMap { it.edges }.flatMap { it.segments }
                .flatMap { segment -> listOf(segment.start, segment.end) }
                .all { it.isFinite() && it.x in -0.01..100.0 && it.y in -0.01..100.0 })
        }
    }



    @Test
    fun fullLengthSixControlsWaistAndCenterLengthFiveControlsNecklineEndpointD() {
        val baseline = blouseMeasurements()
        val baselineDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", baseline)
        val baselineFront = baselineDocument.pieces.single { it.id == "front" }
        val baselineFrontHipY = (baselineFront.edges.single { it.id == "front-side-waist-to-hip" }
            .segments.single() as PatternSegment.Line).end.y
        val baselineFrontD = (baselineFront.edges.single { it.id == "front-center" }
            .segments.single() as PatternSegment.Line).end

        val changedCenterLengths = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BODICE_LENGTH] = 39.0
            this[GarmentMeasurementKey.BACK_BODICE_LENGTH] = 43.5
        }
        val centerLengthDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", changedCenterLengths)
        val changedFront = centerLengthDocument.pieces.single { it.id == "front" }
        val changedFrontHipY = (changedFront.edges.single { it.id == "front-side-waist-to-hip" }
            .segments.single() as PatternSegment.Line).end.y
        val changedFrontD = (changedFront.edges.single { it.id == "front-center" }
            .segments.single() as PatternSegment.Line).end

        // #5 moves D and therefore the center-front neckline endpoint, not the waist.
        assertEquals(baselineFrontHipY, changedFrontHipY, 0.0001)
        assertEquals(baselineFrontD.y + 2.0, changedFrontD.y, 0.0001)
        assertEquals(0.0, changedFrontD.x, 0.0001)

        val baselineBack = baselineDocument.pieces.single { it.id == "back" }
        val changedBack = centerLengthDocument.pieces.single { it.id == "back" }
        val baselineBackD = (baselineBack.edges.single { it.id == "back-center" }
            .segments.single() as PatternSegment.Line).end
        val changedBackD = (changedBack.edges.single { it.id == "back-center" }
            .segments.single() as PatternSegment.Line).end
        assertEquals(baselineBackD.y - 1.0, changedBackD.y, 0.0001)

        val changedFullLength = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_FULL_LENGTH] = 48.0
        }
        val fullLengthDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", changedFullLength)
        val fullLengthFront = fullLengthDocument.pieces.single { it.id == "front" }
        val fullLengthFrontHipY = (fullLengthFront.edges.single { it.id == "front-side-waist-to-hip" }
            .segments.single() as PatternSegment.Line).end.y
        val fullLengthFrontD = (fullLengthFront.edges.single { it.id == "front-center" }
            .segments.single() as PatternSegment.Line).end
        // #6 moves both the waist and D together; the B–D distance (#5) stays fixed.
        assertEquals(baselineFrontHipY + 3.0, fullLengthFrontHipY, 0.0001)
        assertEquals(baselineFrontD.y + 3.0, fullLengthFrontD.y, 0.0001)
    }

    @Test
    fun nativeEngineUsesArmstrongSizeTenCenterlineLandmarksForBothBodices() {
        val inch = 2.54
        val values = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BODICE_LENGTH] = 14.625 * inch
            this[GarmentMeasurementKey.FRONT_FULL_LENGTH] = 17.625 * inch
            this[GarmentMeasurementKey.BACK_BODICE_LENGTH] = 16.75 * inch
            this[GarmentMeasurementKey.BACK_FULL_LENGTH] = 17.5 * inch
        }
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)

        fun centerEndpoint(pieceId: String): PatternPointCm =
            (document.pieces.single { it.id == pieceId }.edges.single { it.id == "$pieceId-center" }
                .segments.single() as PatternSegment.Line).end

        fun waistlineY(pieceId: String): Double =
            document.pieces.single { it.id == pieceId }.internalLines
                .single { it.id == "$pieceId-waistline" }.points.last().y

        assertEquals(3.125 * inch, centerEndpoint("front").y, 0.0001)
        assertEquals(0.75 * inch, centerEndpoint("back").y, 0.0001)
        assertEquals(17.625 * inch + 0.125 * inch, waistlineY("front"), 0.0001)
        assertEquals(17.5 * inch, waistlineY("back"), 0.0001)
    }

    @Test
    fun sourceShoulderLandmarksUseIndependentFrontAndBackMeasurements() {
        val values = blouseMeasurements()
        val frontCenter = BodiceCenterlineLandmarks.front(
            values.getValue(GarmentMeasurementKey.FRONT_FULL_LENGTH),
            values.getValue(GarmentMeasurementKey.FRONT_BODICE_LENGTH)
        )
        val backCenter = BodiceCenterlineLandmarks.back(
            values.getValue(GarmentMeasurementKey.BACK_FULL_LENGTH),
            values.getValue(GarmentMeasurementKey.BACK_BODICE_LENGTH)
        )
        val front = BodiceShoulderLandmarks.front(
            frontCenter,
            values.getValue(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER),
            values.getValue(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE),
            values.getValue(GarmentMeasurementKey.SHOULDER_LENGTH)
        )
        val back = BodiceShoulderLandmarks.back(
            backCenter,
            values.getValue(GarmentMeasurementKey.BACK_ACROSS_SHOULDER),
            values.getValue(GarmentMeasurementKey.BACK_SHOULDER_SLOPE),
            values.getValue(GarmentMeasurementKey.SHOULDER_LENGTH),
            values.getValue(GarmentMeasurementKey.BACK_NECK_WIDTH)
        )

        assertEquals(
            values.getValue(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE) + 0.3175,
            frontCenter.pointB.distanceTo(front.slopePoint), 0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER) - 0.3175,
            front.acrossShoulderGuide.x, 0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.SHOULDER_LENGTH),
            front.neckPoint.distanceTo(front.shoulderTip), 0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_SHOULDER_SLOPE) + 0.3175,
            backCenter.pointB.distanceTo(back.slopePoint), 0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_ACROSS_SHOULDER),
            back.acrossShoulderGuide.x, 0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.SHOULDER_LENGTH) + 1.27,
            back.neckPoint.distanceTo(back.shoulderTip), 0.0001
        )
        assertEquals(
            back.neckPoint.distanceTo(back.shoulderTip),
            back.neckPoint.distanceTo(back.slopePoint) +
                back.slopePoint.distanceTo(back.shoulderTip),
            0.0001
        )
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_NECK_WIDTH) + 0.3175,
            back.neckPoint.x, 0.0001
        )
    }

    @Test
    fun nativeEngineUsesMeasuredShoulderAndNeckEndpointsForFrontAndBack() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val frontShoulder = document.pieces.single { it.id == "front" }
            .edges.single { it.id == "front-shoulder" }.segments.single() as PatternSegment.Line
        val backShoulder = document.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-shoulder" }.segments.single() as PatternSegment.Line

        val frontCenter = BodiceCenterlineLandmarks.front(
            values.getValue(GarmentMeasurementKey.FRONT_FULL_LENGTH),
            values.getValue(GarmentMeasurementKey.FRONT_BODICE_LENGTH)
        )
        val backCenter = BodiceCenterlineLandmarks.back(
            values.getValue(GarmentMeasurementKey.BACK_FULL_LENGTH),
            values.getValue(GarmentMeasurementKey.BACK_BODICE_LENGTH)
        )
        val expectedFront = BodiceShoulderLandmarks.front(
            frontCenter,
            values.getValue(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER),
            values.getValue(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE),
            values.getValue(GarmentMeasurementKey.SHOULDER_LENGTH)
        )
        val expectedBack = BodiceShoulderLandmarks.back(
            backCenter,
            values.getValue(GarmentMeasurementKey.BACK_ACROSS_SHOULDER),
            values.getValue(GarmentMeasurementKey.BACK_SHOULDER_SLOPE),
            values.getValue(GarmentMeasurementKey.SHOULDER_LENGTH),
            values.getValue(GarmentMeasurementKey.BACK_NECK_WIDTH)
        )

        assertEquals(expectedFront.neckPoint, frontShoulder.start)
        assertEquals(expectedFront.shoulderTip, frontShoulder.end)
        assertEquals(expectedBack.neckPoint, backShoulder.start)
        assertEquals(expectedBack.shoulderTip, backShoulder.end)
    }

    @Test
    fun nativeShoulderInputsAffectOnlyTheirMatchingBodiceAndIgnoreLegacySpan() {
        val baseline = blouseMeasurements()
        fun shoulderEdge(values: Map<GarmentMeasurementKey, Double>, pieceId: String): PatternSegment.Line =
            PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
                .pieces.single { it.id == pieceId }
                .edges.single { it.id == "$pieceId-shoulder" }
                .segments.single() as PatternSegment.Line

        val baseFront = shoulderEdge(baseline, "front")
        val baseBack = shoulderEdge(baseline, "back")

        val changedLegacy = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.SHOULDER] = 55.0
        }
        assertEquals(baseFront, shoulderEdge(changedLegacy, "front"))
        assertEquals(baseBack, shoulderEdge(changedLegacy, "back"))

        val changedFrontAcross = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_ACROSS_SHOULDER] = 22.5
        }
        assertTrue(baseFront != shoulderEdge(changedFrontAcross, "front"))
        assertEquals(baseBack, shoulderEdge(changedFrontAcross, "back"))

        val changedBackSlope = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.BACK_SHOULDER_SLOPE] = 45.0
        }
        assertEquals(baseFront, shoulderEdge(changedBackSlope, "front"))
        assertTrue(baseBack != shoulderEdge(changedBackSlope, "back"))
    }

    @Test
    fun sourceBustAndBackArcsSetIndependentUpperBodiceWidthsWithArmstrongAllowances() {
        val values = blouseMeasurements()
        fun underarmX(input: Map<GarmentMeasurementKey, Double>, pieceId: String): Double {
            val piece = PatternDraftingEngine.draftBasicBlouse("w_blouse", input)
                .pieces.single { it.id == pieceId }
            return if (pieceId == "front") {
                // پس از اصلاح منبع‌محور، انتهای حلقه جلو M است؛ نقطه زیر بغل O
                // در ابتدای ادامه پهلو قرار دارد و باید عرض قوس سینه را حفظ کند.
                (piece.edges.single { it.id == "front-side-upper" }
                    .segments.first() as PatternSegment.Line).end.x
            } else {
                (piece.edges.single { it.id == "back-armhole" }
                    .segments.first() as PatternSegment.CubicBezier).end.x
            }
        }

        // Armstrong size 10: #17 = 10 in, #18 = 8 5/8 in.
        val frontExpected = 10.0 * 2.54 + 0.635
        val backExpected = 8.625 * 2.54 + 1.905
        assertEquals(frontExpected, underarmX(values, "front"), 0.0001)
        assertEquals(backExpected, underarmX(values, "back"), 0.0001)

        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val frontGuide = document.pieces.single { it.id == "front" }.internalLines
            .single { it.id == "front-bust-arc-square-up" }.points
        val backGuide = document.pieces.single { it.id == "back" }.internalLines
            .single { it.id == "back-bust-arc-square-up" }.points
        val frontWaistY = frontGuide.first().y
        val backWaistY = backGuide.first().y
        assertEquals(frontExpected, frontGuide.first().x, 0.0001)
        assertEquals(frontExpected, frontGuide.last().x, 0.0001)
        assertEquals(27.94, frontWaistY - frontGuide.last().y, 0.0001)
        assertEquals(backExpected, backGuide.first().x, 0.0001)
        assertEquals(backExpected, backGuide.last().x, 0.0001)
        assertEquals(27.94, backWaistY - backGuide.last().y, 0.0001)

        val changedFrontArc = values.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BUST_ARC] = 26.0
        }
        assertEquals(26.0 + 0.635, underarmX(changedFrontArc, "front"), 0.0001)
        assertEquals(backExpected, underarmX(changedFrontArc, "back"), 0.0001)

        val changedBackArc = values.toMutableMap().apply {
            this[GarmentMeasurementKey.BACK_ARC] = 23.0
        }
        assertEquals(frontExpected, underarmX(changedBackArc, "front"), 0.0001)
        assertEquals(23.0 + 1.905, underarmX(changedBackArc, "back"), 0.0001)
    }

    @Test
    fun sourceShoulderLandmarksRejectImpossibleShoulderGeometry() {
        val values = blouseMeasurements()
        val center = BodiceCenterlineLandmarks.front(
            values.getValue(GarmentMeasurementKey.FRONT_FULL_LENGTH),
            values.getValue(GarmentMeasurementKey.FRONT_BODICE_LENGTH)
        )
        assertTrue(runCatching {
            BodiceShoulderLandmarks.front(
                center,
                acrossShoulderCm = 30.0,
                shoulderSlopeCm = 30.0,
                shoulderLengthCm = 8.0
            )
        }.isFailure)
    }

    @Test
    fun frontAndBackArmholesUseTheirOwnMeasuredCrossWidths() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val frontCurve = front.edges.single { it.id == "front-armhole" }
            .segments.first() as PatternSegment.CubicBezier
        val backCurve = back.edges.single { it.id == "back-armhole" }
            .segments.first() as PatternSegment.CubicBezier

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
            .segments.first() as PatternSegment.CubicBezier
        assertTrue(changedFrontCurve.control1.x != frontCurve.control1.x)
        assertEquals(backCurve.control1.x,
            (changedDocument.pieces.single { it.id == "back" }
                .edges.single { it.id == "back-armhole" }
                .segments.first() as PatternSegment.CubicBezier).control1.x,
            0.0001)

        val changedBack = values.toMutableMap().apply {
            this[GarmentMeasurementKey.BACK_CROSS] = 38.0
        }
        val changedBackDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", changedBack)
        val changedBackCurve = changedBackDocument.pieces.single { it.id == "back" }
            .edges.single { it.id == "back-armhole" }
            .segments.first() as PatternSegment.CubicBezier
        assertTrue(changedBackCurve.control1.x != backCurve.control1.x)
        assertEquals(frontCurve.control1.x,
            (changedBackDocument.pieces.single { it.id == "front" }
                .edges.single { it.id == "front-armhole" }
                .segments.first() as PatternSegment.CubicBezier).control1.x,
            0.0001)
    }

    @Test
    fun acrossChestAndBackGuidesIncludeTheSourceQuarterInchAllowance() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val frontArmhole = front.edges.single { it.id == "front-armhole" }
            .segments.first() as PatternSegment.CubicBezier
        val backArmhole = back.edges.single { it.id == "back-armhole" }
            .segments.first() as PatternSegment.CubicBezier
        val frontShoulderTip = frontArmhole.start
        val backShoulderTip = backArmhole.start
        val frontGuide = values.getValue(GarmentMeasurementKey.FRONT_CROSS) / 2.0 + 0.635
        val backGuide = values.getValue(GarmentMeasurementKey.BACK_CROSS) / 2.0 + 0.635
        val frontBustWidth = values.getValue(GarmentMeasurementKey.FRONT_BUST_ARC) + 0.635
        val backBustWidth = values.getValue(GarmentMeasurementKey.BACK_ARC) + 1.905

        val frontM = front.internalLines.single {
            it.id == "front-across-chest-15-l-m"
        }.points.last()
        val backT = back.internalLines.single {
            it.id == "back-across-16-s-t"
        }.points.last()
        assertEquals(frontGuide, frontM.x, 0.0001)
        assertEquals(backGuide, backT.x, 0.0001)
        assertEquals(frontM, frontArmhole.end)
        val frontSideUpper = front.edges.single { it.id == "front-side-upper" }
        val frontSideJoin = frontSideUpper.segments.first() as PatternSegment.Line
        assertEquals("The front side seam must continue from M", frontM, frontSideJoin.start)
        assertEquals("The M-to-O transition must meet the measured side construction",
            frontSideJoin.end,
            front.internalLines.single {
                it.id == "front-side-length-construction-11"
            }.points.last())
        assertEquals(frontShoulderTip, frontArmhole.start)
        assertEquals(backShoulderTip, backArmhole.start)
        assertEquals(backArmhole.end,
            back.internalLines.single { it.id == "back-side-length-11" }.points.first())
        assertTrue(frontArmhole.control1.x in frontShoulderTip.x..frontGuide)
        assertEquals(frontGuide, frontArmhole.control2.x, 0.0001)
        assertTrue(backArmhole.control1.x.isFinite() && backArmhole.control2.x.isFinite())
        assertTrue(frontBustWidth > frontGuide && backBustWidth > backGuide)
    }

    @Test
    fun backArmscyePassesThroughMeasuredPointTWithVerticalTangentForAllBaseModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val values = blouseMeasurements()
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
            val back = document.pieces.single { it.id == "back" }
            val curve = back.edges.single { it.id == "back-armhole" }
                .segments.first() as PatternSegment.CubicBezier
            val pointT = back.internalLines.single {
                it.id == "back-across-16-s-t"
            }.points.last()

            // نقطه بزیه در t=0.5 باید دقیقاً روی T قرار بگیرد.
            val midpoint = PatternPointCm(
                (curve.start.x + 3.0 * curve.control1.x +
                    3.0 * curve.control2.x + curve.end.x) / 8.0,
                (curve.start.y + 3.0 * curve.control1.y +
                    3.0 * curve.control2.y + curve.end.y) / 8.0
            )
            assertEquals("$garmentId: curve must pass through T (x)", pointT.x, midpoint.x, 0.0001)
            assertEquals("$garmentId: curve must pass through T (y)", pointT.y, midpoint.y, 0.0001)

            // مشتق افقی در t=0.5 صفر است؛ مماس در T عمودی خواهد بود.
            val horizontalDerivative = 0.75 * (
                curve.control1.x - curve.start.x +
                    2.0 * (curve.control2.x - curve.control1.x) +
                    curve.end.x - curve.control2.x
                )
            assertEquals("$garmentId: tangent at T must be vertical", 0.0,
                horizontalDerivative, 0.0001)

            // تغییر مستقل عرض پشت باید T و منحنی متناظر را جابه‌جا کند.
            val changedValues = values.toMutableMap().apply {
                this[GarmentMeasurementKey.BACK_CROSS] =
                    values.getValue(GarmentMeasurementKey.BACK_CROSS) + 2.0
            }
            val changedBack = PatternDraftingEngine.draftBasicBlouse(garmentId, changedValues)
                .pieces.single { it.id == "back" }
            val changedCurve = changedBack.edges.single { it.id == "back-armhole" }
                .segments.first() as PatternSegment.CubicBezier
            val changedT = changedBack.internalLines.single {
                it.id == "back-across-16-s-t"
            }.points.last()
            val changedMidpointX = (
                changedCurve.start.x + 3.0 * changedCurve.control1.x +
                    3.0 * changedCurve.control2.x + changedCurve.end.x
                ) / 8.0
            assertEquals("$garmentId: changed curve must still pass through changed T",
                changedT.x, changedMidpointX, 0.0001)
            assertEquals("$garmentId: T must follow independent back width",
                1.0, changedT.x - pointT.x, 0.0001)
        }
    }

    @Test
    fun frontBustSpanDoesNotStandInForAcrossChestArmscyeLandmark() {
        val values = blouseMeasurements()
        val changedBustSpan = values.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BUST_SPAN] =
                values.getValue(GarmentMeasurementKey.FRONT_BUST_SPAN) + 2.0
        }

        fun frontArmholeControls(measurements: Map<GarmentMeasurementKey, Double>) =
            PatternDraftingEngine.draftBasicBlouse("w_blouse", measurements)
                .pieces.single { it.id == "front" }
                .edges.single { it.id == "front-armhole" }
                .segments.first() as PatternSegment.CubicBezier

        val originalDocument = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        val original = originalDocument.pieces.single { it.id == "front" }
            .edges.single { it.id == "front-armhole" }
            .segments.first() as PatternSegment.CubicBezier
        val changed = frontArmholeControls(changedBustSpan)
        val frontInternalLineIds = originalDocument.pieces.single { it.id == "front" }
            .internalLines.map { it.id }.toSet()

        assertTrue("front-bust-depth-9" in frontInternalLineIds)
        assertFalse("front-bust-span-10" in frontInternalLineIds)

        // In the source draft, #10 locates K; M is located from L using #15.
        // Until the complete L/M construction is implemented, #10 must not
        // masquerade as the across-chest control used to shape the armscye.
        assertEquals(original.control1.x, changed.control1.x, 0.0001)
        assertEquals(original.control2.x, changed.control2.x, 0.0001)
        assertEquals(original.control1.y, changed.control1.y, 0.0001)
        assertEquals(original.control2.y, changed.control2.y, 0.0001)
    }

    @Test
    fun frontBodiceDraftBuildsSourceJkLmConstructionFromIndependentMeasurements() {
        val values = blouseMeasurements()
        val front = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            .pieces.single { it.id == "front" }
        val lines = front.internalLines.associateBy { it.id }

        val jk = lines.getValue("front-bust-span-10-j-k").points
        val gh = lines.getValue("front-bust-depth-9").points
        val dl = lines.getValue("front-center-half-d-j").points
        val lm = lines.getValue("front-across-chest-15-l-m").points
        val square = lines.getValue("front-across-chest-square-guide").points

        assertEquals(2, jk.size)
        assertEquals(2, gh.size)
        assertEquals(jk[0].y, gh[1].y, 0.0001)
        assertTrue(jk[1].x > jk[0].x)
        assertEquals(2, dl.size)
        assertEquals(2, lm.size)
        assertEquals(
            values.getValue(GarmentMeasurementKey.FRONT_BUST_SPAN) + 0.635,
            jk[0].distanceTo(jk[1]),
            0.0001
        )
        assertEquals(dl[0].distanceTo(dl[1]), dl[1].distanceTo(jk[0]), 0.0001)
        assertEquals(dl[0].y, lm[0].y, 0.0001)
        assertEquals(
            values.getValue(GarmentMeasurementKey.FRONT_CROSS) / 2.0 + 0.635,
            lm[0].distanceTo(lm[1]),
            0.0001
        )
        assertEquals(2, square.size)
        assertEquals(square[0].x, square[1].x, 0.0001)
        assertTrue(square[0].y < lm[1].y)
        assertTrue(square[1].y > lm[1].y)
    }

    @Test
    fun frontBustSpanAndAcrossChestMoveOnlyTheirOwnConstructionLandmarks() {
        val originalValues = blouseMeasurements()
        val changedSpan = originalValues.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BUST_SPAN] =
                originalValues.getValue(GarmentMeasurementKey.FRONT_BUST_SPAN) + 2.0
        }
        val changedCross = originalValues.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_CROSS] =
                originalValues.getValue(GarmentMeasurementKey.FRONT_CROSS) + 2.0
        }

        fun points(values: Map<GarmentMeasurementKey, Double>, id: String) =
            PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
                .pieces.single { it.id == "front" }
                .internalLines.single { it.id == id }.points

        val baseJk = points(originalValues, "front-bust-span-10-j-k")
        val spanJk = points(changedSpan, "front-bust-span-10-j-k")
        val baseLm = points(originalValues, "front-across-chest-15-l-m")
        val spanLm = points(changedSpan, "front-across-chest-15-l-m")
        val crossJk = points(changedCross, "front-bust-span-10-j-k")
        val crossLm = points(changedCross, "front-across-chest-15-l-m")

        assertEquals(baseJk[0].x, spanJk[0].x, 0.0001)
        assertEquals(baseJk[0].y, spanJk[0].y, 0.0001)
        assertEquals(baseJk[1].x + 2.0, spanJk[1].x, 0.0001)
        assertEquals(baseLm[1].x, spanLm[1].x, 0.0001)
        assertEquals(baseLm[1].y, spanLm[1].y, 0.0001)
        assertEquals(baseJk[1].x, crossJk[1].x, 0.0001)
        assertEquals(baseJk[1].y, crossJk[1].y, 0.0001)
        assertEquals(baseLm[1].x + 1.0, crossLm[1].x, 0.0001)
    }

    @Test
    fun backBodiceDraftBuildsSourceStConstructionFromAcrossBackMeasurement() {
        val values = blouseMeasurements()
        val back = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            .pieces.single { it.id == "back" }
        val lines = back.internalLines.associateBy { it.id }
        val ds = lines.getValue("back-center-quarter-d-b").points
        val st = lines.getValue("back-across-16-s-t").points
        val square = lines.getValue("back-across-square-guide").points
        val centerline = BodiceCenterlineLandmarks.back(
            values.getValue(GarmentMeasurementKey.BACK_FULL_LENGTH),
            values.getValue(GarmentMeasurementKey.BACK_BODICE_LENGTH)
        )

        assertEquals(2, ds.size)
        assertEquals(2, st.size)
        assertEquals(
            centerline.pointD.distanceTo(centerline.pointB) / 4.0,
            ds[0].distanceTo(ds[1]),
            0.0001
        )
        assertEquals(ds[1].x, st[0].x, 0.0001)
        assertEquals(ds[1].y, st[0].y, 0.0001)
        assertEquals(
            values.getValue(GarmentMeasurementKey.BACK_CROSS) / 2.0 + 0.635,
            st[0].distanceTo(st[1]),
            0.0001
        )
        assertEquals(2, square.size)
        assertEquals(square[0].x, square[1].x, 0.0001)
        assertTrue(square[0].y < st[1].y)
        assertTrue(square[1].y > st[1].y)
    }

    @Test
    fun nativeArmholeDraftRejectsAcrossBodyGuideWiderThanItsCorrespondingBustArc() {
        val invalid = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_CROSS] = 60.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", invalid)
        }.isFailure)

        val invalidBack = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.BACK_CROSS] = 60.0
        }
        assertTrue(runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", invalidBack)
        }.isFailure)
    }

    @Test
    fun measuredWaistArcAndDartIntakeSetTheFrontAndBackWaistWidths() {
        val values = blouseMeasurements()
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        document.pieces.filter { it.id == "front" || it.id == "back" }.forEach { piece ->
            assertTrue(piece.internalLines.any { it.id == "${piece.id}-waistline" })
            assertTrue(piece.internalLines.any { it.id == "${piece.id}-hipline" })
            val hipSide = (piece.edges.single { it.id.endsWith("side-waist-to-hip") }
                .segments.single() as PatternSegment.Line).end
            val expectedHipY = (if (piece.id == "front") 40.0 else 38.0) + 18.0
            assertEquals(expectedHipY, hipSide.y, 0.0001)
            val waistSide = (piece.edges.first { it.id.endsWith("side-upper") }
                .segments.single() as PatternSegment.Line).end
            val dart = piece.darts.single()
            val intake = dart.legEnd.x - dart.legStart.x
            val expectedWaistWidth = if (piece.id == "front") {
                values.getValue(GarmentMeasurementKey.FRONT_WAIST_ARC) + 0.635
            } else {
                values.getValue(GarmentMeasurementKey.BACK_WAIST_ARC) + 0.635 + 3.81
            }
            assertEquals(expectedWaistWidth, waistSide.x, 0.0001)
            assertTrue(dart.legEnd.x < waistSide.x)
            assertTrue(intake > 0.0)
        }
    }

    @Test
    fun heuristicSleeveCapLengthTargetsAndProportionalNotchesRemainConsistent() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val checks = PatternGeometryMetrics.checkSeamJoinArcLengths(document)
        assertEquals(2, checks.size)
        checks.forEach { check ->
            assertTrue(check.withinTolerance)
            assertEquals(PatternDraftingEngine.SLEEVE_CAP_HALF_EASE_CM, check.actualEaseCm, 0.01)
            assertEquals(PatternDraftingEngine.SLEEVE_CAP_HALF_EASE_CM, check.expectedEaseCm, 0.0001)
        }
        assertEquals(PatternDraftingEngine.SLEEVE_CAP_EASE_CM,
            checks.sumOf { it.actualEaseCm }, 0.01)

        val front = document.pieces.single { it.id == "front" }
        val back = document.pieces.single { it.id == "back" }
        val sleeve = document.pieces.single { it.id == "sleeve" }
        assertEquals(1, front.notches.size)
        assertEquals(2, back.notches.size)
        assertEquals(4, sleeve.notches.size)

        val frontCap = sleeve.edges.single { it.id == "sleeve-cap-front" }
        val backCap = sleeve.edges.single { it.id == "sleeve-cap-back" }
        fun adaptiveLength(edge: PatternEdge): Double {
            val result = PatternGeometryMetrics.edgeArcLengthMeasurementCm(edge)
            assertTrue("Adaptive measurement must converge for ${edge.id}", result.converged)
            assertTrue("Adaptive measurement error must be finite for ${edge.id}",
                result.estimatedAbsoluteErrorCm.isFinite())
            return result.lengthCm
        }
        val frontCapLength = adaptiveLength(frontCap)
        val backCapLength = adaptiveLength(backCap)
        val frontArmhole = front.edges.single { it.id == "front-armhole" }
        val backArmhole = back.edges.single { it.id == "back-armhole" }
        val frontArmholeLength = adaptiveLength(frontArmhole)
        val backArmholeLength = adaptiveLength(backArmhole)
        // این assertها فقط یکسان‌بودن نسبت‌های طولیِ موقت را می‌سنجند؛ محل چرت‌ها با walking واقعی تأیید نشده است.
        val frontSleeveNotch = sleeve.notches.single { it.id == "sleeve-cap-front-match" }
        val backSleeveNotches = sleeve.notches.filter { it.id.startsWith("sleeve-cap-back-double") }
            .sortedBy { it.offsetCm }

        assertEquals(
            front.notches.single().offsetCm / frontArmholeLength,
            frontSleeveNotch.offsetCm / frontCapLength,
            0.0001
        )
        assertEquals(2, backSleeveNotches.size)
        assertEquals(
            back.notches.first().offsetCm / backArmholeLength,
            backSleeveNotches.first().offsetCm / backCapLength,
            0.0001
        )
        assertEquals(
            back.notches.last().offsetCm / backArmholeLength,
            backSleeveNotches.last().offsetCm / backCapLength,
            0.0001
        )
        assertEquals(frontCapLength, sleeve.notches.single { it.id == "sleeve-cap-center" }.offsetCm, 0.0001)
        listOf(front, back, sleeve).forEach { piece ->
            piece.notches.forEach { notch ->
                val edge = piece.edges.single { it.id == notch.edgeId }
                assertTrue(notch.offsetCm in 0.0..adaptiveLength(edge))
            }
        }

        val frontCurve = frontCap.segments.first() as PatternSegment.CubicBezier
        val backCurve = backCap.segments.first() as PatternSegment.CubicBezier
        assertEquals(frontCurve.end, backCurve.start)
        assertEquals(0.0, frontCurve.end.y - frontCurve.control2.y, 0.0001)
        assertEquals(0.0, backCurve.control1.y - backCurve.start.y, 0.0001)
        assertTrue(frontCurve.control1.y >= frontCurve.end.y)
        assertTrue(backCurve.control2.y >= backCurve.start.y)
        assertTrue(backCurve.control1.x > backCurve.start.x)
        assertTrue(frontCurve.end.x > frontCurve.control2.x)

        val sleeveLeftUnderarm = (frontCap.segments.first() as PatternSegment.CubicBezier).start
        val sleeveRightUnderarm = (backCap.segments.first() as PatternSegment.CubicBezier).end
        assertEquals(
            blouseMeasurements().getValue(GarmentMeasurementKey.UPPER_ARM) +
                PatternDraftingEngine.SLEEVE_BICEP_EASE_CM,
            sleeveRightUnderarm.x - sleeveLeftUnderarm.x,
            0.0001
        )
    }

    @Test
    fun sleeveCapEaseAndCurveMatchingRemainStableAcrossSupportedSizesAndBaseBlocks() {
        val samples = listOf(
            // هر نمونه: دور سینه، عرض کامل کارور جلو؛ کارور پشت ۴ سانتی‌متر بیشتر است، سپس دور بازو.
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                val checks = PatternGeometryMetrics.checkSeamJoins(document)
                assertEquals(2, checks.size)
                checks.forEach { check ->
                    assertTrue(check.actualEaseCm.isFinite())
                    assertEquals(PatternDraftingEngine.SLEEVE_CAP_HALF_EASE_CM,
                        check.actualEaseCm, 0.01)
                    assertTrue(check.withinTolerance)
                }
                val sleeve = document.pieces.single { it.id == "sleeve" }
                val frontCap = sleeve.edges.single { it.id == "sleeve-cap-front" }
                    .segments.first() as PatternSegment.CubicBezier
                val backCap = sleeve.edges.single { it.id == "sleeve-cap-back" }
                    .segments.first() as PatternSegment.CubicBezier
                assertEquals(sample.third + PatternDraftingEngine.SLEEVE_BICEP_EASE_CM,
                    backCap.end.x - frontCap.start.x, 0.0001)
                val bounds = PatternGeometryMetrics.pieceBoundsCm(sleeve)!!
                assertTrue(bounds.minX >= -0.2 && bounds.maxX <= sample.third +
                    PatternDraftingEngine.SLEEVE_BICEP_EASE_CM + 0.2)
            }
        }
    }

    @Test
    fun armholeCurvesPassThroughRequiredSourceLandmarksAcrossSizes() {
        val samples = listOf(
            // هر نمونه: دور سینه، عرض کامل کارور جلو؛ کارور پشت ۴ سانتی‌متر بیشتر است، سپس دور بازو.
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        val frontDistances = mutableListOf<Double>()
        val backDistances = mutableListOf<Double>()

        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                val front = document.pieces.single { it.id == "front" }
                val back = document.pieces.single { it.id == "back" }
                val frontLandmark = front.internalLines.single {
                    it.id == "front-across-chest-15-l-m"
                }.points.last()
                val backLandmark = back.internalLines.single {
                    it.id == "back-across-16-s-t"
                }.points.last()

                frontDistances += PatternCurveSampler.approximateDistanceToPointCm(
                    front.edges.single { it.id == "front-armhole" }, frontLandmark
                )
                backDistances += PatternCurveSampler.approximateDistanceToPointCm(
                    back.edges.single { it.id == "back-armhole" }, backLandmark
                )
            }
        }

        assertEquals(15, frontDistances.size)
        assertEquals(15, backDistances.size)
        assertTrue(frontDistances.all { it.isFinite() && it >= 0.0 })
        assertTrue(backDistances.all { it.isFinite() && it >= 0.0 })

        // قوس جلو باید دقیقاً به M ختم شود و قوس پشت باید از T عبور کند.
        assertTrue("Front armhole must pass through M", frontDistances.all { it < 0.01 })
        assertTrue("Back armhole must pass through T", backDistances.all { it < 0.01 })
    }

    @Test
    fun armholeGuideIntersectionsMatchRequiredSourceLandmarksAcrossSizes() {
        val samples = listOf(
            // هر نمونه: دور سینه، عرض کامل کارور جلو؛ کارور پشت ۴ سانتی‌متر بیشتر است، سپس دور بازو.
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        val frontIntersectionCount = mutableListOf<Int>()
        val backIntersectionCount = mutableListOf<Int>()
        val frontIntersectionToM = mutableListOf<Double>()
        val backIntersectionToT = mutableListOf<Double>()

        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                val front = document.pieces.single { it.id == "front" }
                val back = document.pieces.single { it.id == "back" }
                val frontM = front.internalLines.single {
                    it.id == "front-across-chest-15-l-m"
                }.points.last()
                val backT = back.internalLines.single {
                    it.id == "back-across-16-s-t"
                }.points.last()
                val frontGuide = front.internalLines.single {
                    it.id == "front-across-chest-square-guide"
                }.points
                val backGuide = back.internalLines.single {
                    it.id == "back-across-square-guide"
                }.points
                val frontEdge = front.edges.single { it.id == "front-armhole" }
                val backEdge = back.edges.single { it.id == "back-armhole" }

                val frontHits = PatternCurveSampler.intersectionsWithVerticalGuideCm(
                    frontEdge, frontGuide.first().x
                )
                val backHits = PatternCurveSampler.intersectionsWithVerticalGuideCm(
                    backEdge, backGuide.first().x
                )

                // تقاطع‌ها به خط نامتناهی محاسبه می‌شوند؛ فقط بازه واقعی A–B را می‌سنجیم.
                val frontGuideHits = frontHits.filter {
                    kotlin.math.abs(it.x - frontGuide.first().x) <= 1e-7 &&
                        it.y in minOf(frontGuide.first().y, frontGuide.last().y) - 1e-7..
                            maxOf(frontGuide.first().y, frontGuide.last().y) + 1e-7
                }
                val backGuideHits = backHits.filter {
                    kotlin.math.abs(it.x - backGuide.first().x) <= 1e-7 &&
                        it.y in minOf(backGuide.first().y, backGuide.last().y) - 1e-7..
                            maxOf(backGuide.first().y, backGuide.last().y) + 1e-7
                }
                assertTrue(frontHits.all { it.isFinite() })
                assertTrue(backHits.all { it.isFinite() })

                frontIntersectionCount += frontGuideHits.size
                backIntersectionCount += backGuideHits.size
                frontIntersectionToM += frontGuideHits.map { it.distanceTo(frontM) }
                backIntersectionToT += backGuideHits.map { it.distanceTo(backT) }
            }
        }

        assertEquals(15, frontIntersectionCount.size)
        assertEquals(15, backIntersectionCount.size)
        assertTrue("Front armhole should meet its square guide only at M", frontIntersectionCount.all { it == 1 })
        assertTrue("Back armhole should touch its square guide only at T", backIntersectionCount.all { it == 1 })
        assertTrue(frontIntersectionToM.all { it.isFinite() && it < 0.01 })
        assertTrue(backIntersectionToT.all { it.isFinite() && it < 0.01 })
    }

    @Test
    fun frontArmholeStopsAtMAndDoesNotCrossItsSquareGuideAcrossAllBaseBlocksAndSizes() {
        val samples = listOf(
            // هر نمونه: دور سینه، عرض کامل کارور جلو؛ کارور پشت ۴ سانتی‌متر بیشتر است، سپس دور بازو.
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val front = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                    .pieces.single { it.id == "front" }
                val curve = front.edges.single { it.id == "front-armhole" }
                    .segments.first() as PatternSegment.CubicBezier
                val guideX = front.internalLines.single {
                    it.id == "front-across-chest-square-guide"
                }.points.first().x

                assertTrue("G must remain outside M's vertical guide",
                    curve.start.x > guideX)
                assertEquals("M must be the front armhole endpoint",
                    guideX, curve.end.x, 1e-8)
                assertEquals("The front curve must touch the guide at M",
                    0.0, 3.0 * (curve.end.x - curve.control2.x), 1e-8)

                for (step in 0..100) {
                    val u = step / 100.0
                    val v = 1.0 - u
                    val x = v * v * v * curve.start.x +
                        3.0 * v * v * u * curve.control1.x +
                        3.0 * v * u * u * curve.control2.x +
                        u * u * u * curve.end.x
                    assertTrue("Front armhole must not cross inward past its square guide",
                        x >= guideX - 1e-7)
                }
            }
        }
    }

    @Test
    fun backArmholeTouchesTheSquareGuideWithoutCrossingItAcrossAllBaseBlocksAndSizes() {
        val samples = listOf(
            // هر نمونه: دور سینه، عرض کامل کارور جلو؛ کارور پشت ۴ سانتی‌متر بیشتر است، سپس دور بازو.
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val back = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                    .pieces.single { it.id == "back" }
                val curve = back.edges.single { it.id == "back-armhole" }
                    .segments.first() as PatternSegment.CubicBezier
                val guideX = back.internalLines.single {
                    it.id == "back-across-square-guide"
                }.points.first().x

                assertTrue("H and N must remain on the same side of the guide",
                    (curve.start.x - guideX) * (curve.end.x - guideX) > 0.0)
                val horizontalDerivativeAtT = 0.75 * (curve.control1.x - curve.start.x) +
                    1.5 * (curve.control2.x - curve.control1.x) +
                    0.75 * (curve.end.x - curve.control2.x)
                assertEquals("The curve must be tangent to the vertical guide at T",
                    0.0, horizontalDerivativeAtT, 1e-8)

                for (step in 0..100) {
                    val u = step / 100.0
                    val v = 1.0 - u
                    val x = v * v * v * curve.start.x +
                        3.0 * v * v * u * curve.control1.x +
                        3.0 * v * u * u * curve.control2.x +
                        u * u * u * curve.end.x
                    assertTrue("Back armhole must not cross its square guide",
                        if (curve.start.x > guideX) x >= guideX - 1e-7
                        else x <= guideX + 1e-7)
                }
            }
        }
    }

    @Test
    fun nativeArmholeCurvesHaveFiniteNondegenerateGeometryAcrossAllBaseBlocksAndSizes() {
        val samples = listOf(
            // هر نمونه: دور سینه، عرض کامل کارور جلو؛ کارور پشت ۴ سانتی‌متر بیشتر است، سپس دور بازو.
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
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
    fun sleeveEaseDiagnosticsConfirmIndependentFrontAndBackMatching() {
        val samples = listOf(
            Triple(78.0, 28.0, 25.0) to true,
            Triple(92.0, 29.0, 30.0) to true,
            Triple(105.0, 30.0, 34.0) to true,
            Triple(120.0, 31.0, 38.0) to true,
            Triple(130.0, 32.0, 42.0) to true
        )
        samples.forEach { (sample, expectedWithinTolerance) ->
            val values = blouseMeasurements().toMutableMap().apply {
                this[GarmentMeasurementKey.BUST] = sample.first
                this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                this[GarmentMeasurementKey.UPPER_ARM] = sample.third
            }
            val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
            val checks = PatternGeometryMetrics.checkSeamJoins(document)
            assertEquals(2, checks.size)
            assertTrue(checks.all { it.actualEaseCm.isFinite() })
            assertEquals(expectedWithinTolerance, checks.all { it.withinTolerance })
        }
    }

    @Test
    fun allPatternBoundariesAreClosedAndEveryNotchReferencesAnExistingEdge() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())

        document.pieces.forEach { piece ->
            assertTrue("Piece ${piece.id} must contain boundary edges", piece.edges.isNotEmpty())
            piece.edges.zipWithNext().forEach { (current, next) ->
                assertEquals(
                    "Boundary gap between ${current.id} and ${next.id}",
                    current.segments.last().end,
                    next.segments.first().start
                )
            }
            assertEquals(
                "Piece ${piece.id} boundary must close",
                piece.edges.last().segments.last().end,
                piece.edges.first().segments.first().start
            )

            piece.notches.forEach { notch ->
                val matchingEdges = piece.edges.filter { it.id == notch.edgeId }
                assertEquals("Notch ${notch.id} must resolve to exactly one edge", 1, matchingEdges.size)
                val edgeLength = PatternGeometryMetrics.edgeLengthCm(matchingEdges.single())
                assertTrue("Notch ${notch.id} must lie on its edge", notch.offsetCm in 0.0..edgeLength)
            }
        }

        val sleeve = document.pieces.single { it.id == "sleeve" }
        assertEquals(
            listOf("sleeve-cap-front", "sleeve-cap-back", "sleeve-right", "sleeve-hem", "sleeve-left"),
            sleeve.edges.map { it.id }
        )
        assertTrue(sleeve.edges.none { it.id == "sleeve-cap" })
    }


    @Test
    fun nativeBlouseDraftRunsThroughAutomaticSleeveWalkingAndPublishesValidatedNotches() {
        val source = PatternDraftingEngine.draftBasicBlouse(
            garmentId = "w_blouse",
            measurementsCm = blouseMeasurements()
        )
        val result = PatternSleeveWalkingDraftingIntegrator.applyAutomatically(
            document = source,
            maximumSteps = 128
        )

        assertEquals(
            "Real native blouse geometry must complete sleeve walking: ${result.message}",
            PatternSleeveWalkingDraftingIntegrator.Status.APPLIED,
            result.status
        )
        val updated = result.document ?: error("Successful walking must return an updated document")
        assertTrue(updated.validate().isEmpty())
        assertEquals(source.pieces.map { it.id }, updated.pieces.map { it.id })
        assertTrue(result.walking != null)
        assertEquals(
            PatternSleeveWalkingNotchResolver.Status.RESOLVED,
            result.notches?.status
        )
        assertEquals(
            PatternSleeveWalkingPatternIntegrator.Status.APPLIED,
            result.integration?.status
        )
        assertTrue(result.integration!!.seamChecks.all { it.withinTolerance })

        val front = updated.pieces.single { it.id == "front" }
        val back = updated.pieces.single { it.id == "back" }
        val sleeve = updated.pieces.single { it.id == "sleeve" }
        assertTrue(front.notches.any { it.id.startsWith("front-armhole-walk-") })
        assertTrue(back.notches.any { it.id.startsWith("back-armhole-walk-") })
        assertTrue(sleeve.notches.any { it.id.startsWith("front-sleeve-cap-walk-") })
        assertTrue(sleeve.notches.any { it.id.startsWith("back-sleeve-cap-walk-") })
        assertFalse(front.notches.any { it.id == "front-armhole-single" })
        assertFalse(back.notches.any { it.id == "back-armhole-double-1" })
    }

    @Test
    fun nativeEngineUsesCorrectCutQuantityAndFoldForFrontAndBack() {
        listOf("w_blouse", "w_tunic", "w_shirt").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            val front = document.pieces.single { it.id == "front" }.label
            val back = document.pieces.single { it.id == "back" }.label
            val isButtonFront = garmentId == "w_shirt"

            assertEquals(if (isButtonFront) 2 else 1, front.cutQuantity)
            assertEquals(!isButtonFront, front.cutOnFold)
            assertEquals(1, back.cutQuantity)
            assertTrue("Back of $garmentId must be cut on fold", back.cutOnFold)
        }

        val shirt = PatternDraftingEngine.draftBasicBlouse("w_shirt", blouseMeasurements())
        val shirtFront = shirt.pieces.single { it.id == "front" }
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-fold" })
        assertTrue(shirtFront.internalLines.any { it.id == "button-placket-edge" })

        val tunic = PatternDraftingEngine.draftBasicBlouse("w_tunic", blouseMeasurements())
        assertTrue(tunic.pieces.single { it.id == "front" }
            .internalLines.any { it.id == "front-side-slit-guide" })
        assertTrue(tunic.pieces.single { it.id == "back" }
            .internalLines.any { it.id == "back-side-slit-guide" })
    }

    @Test
    fun selectedSeamAllowanceIsOmittedOnlyOnFoldEdges() {
        listOf("w_blouse", "w_tunic", "w_shirt").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(
                garmentId, blouseMeasurements(), seamAllowanceCm = 1.4
            )
            document.pieces.forEach { piece ->
                piece.edges.forEach { edge ->
                    val expected = if (edge.id == "${piece.id}-center" &&
                        !(garmentId == "w_shirt" && piece.id == "front")) 0.0 else 1.4
                    assertEquals("${garmentId}/${edge.id}", expected, edge.seamAllowanceCm, 0.0001)
                }
            }
        }
    }

    @Test
    fun sleeveHemMustRemainBelowBothCapUnderarmEndpoints() {
        val values = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.BUST] = 150.0
            this[GarmentMeasurementKey.SLEEVE_LENGTH] = 10.1
        }
        val failure = runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message?.contains("must extend below both sleeve-cap") == true)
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

    @Test
    fun sourceCenterlineLandmarksKeepFullLengthAndCenterLengthAsSeparateSegments() {
        val front = BodiceCenterlineLandmarks.front(
            fullLengthCm = 40.0,
            centerLengthCm = 30.0
        )
        assertEquals(0.0, front.pointA.distanceTo(PatternPointCm(0.0, 0.0)), 0.0001)
        assertEquals(40.3175, front.pointA.distanceTo(front.pointB), 0.0001)
        assertEquals(30.0, front.pointB.distanceTo(front.pointD), 0.0001)
        assertEquals(10.3175, front.pointD.y, 0.0001)
        assertEquals(10.16, front.pointD.distanceTo(front.squareOutEnd), 0.0001)

        val back = BodiceCenterlineLandmarks.back(
            fullLengthCm = 38.0,
            centerLengthCm = 28.0
        )
        assertEquals(38.0, back.pointA.distanceTo(back.pointB), 0.0001)
        assertEquals(28.0, back.pointB.distanceTo(back.pointD), 0.0001)
        assertEquals(10.0, back.pointD.y, 0.0001)
        assertEquals(10.16, back.pointD.distanceTo(back.squareOutEnd), 0.0001)
    }

    @Test
    fun sourceCenterlineLandmarksMatchArmstrongSizeTenMeasurementChart() {
        // Armstrong, 5th ed., Chapter 2 standard chart, size 10:
        // front #5 = 14 5/8 in, front #6 = 17 5/8 in;
        // back #5 = 16 3/4 in, back #6 = 17 1/2 in.
        val inch = 2.54
        val front = BodiceCenterlineLandmarks.front(
            fullLengthCm = 17.625 * inch,
            centerLengthCm = 14.625 * inch
        )
        assertEquals(17.625 * inch + 0.3175,
            front.pointA.distanceTo(front.pointB), 0.0001)
        assertEquals(14.625 * inch,
            front.pointB.distanceTo(front.pointD), 0.0001)
        assertEquals(10.16,
            front.pointD.distanceTo(front.squareOutEnd), 0.0001)

        val back = BodiceCenterlineLandmarks.back(
            fullLengthCm = 17.5 * inch,
            centerLengthCm = 16.75 * inch
        )
        assertEquals(17.5 * inch,
            back.pointA.distanceTo(back.pointB), 0.0001)
        assertEquals(16.75 * inch,
            back.pointB.distanceTo(back.pointD), 0.0001)
        assertEquals(10.16,
            back.pointD.distanceTo(back.squareOutEnd), 0.0001)
    }

    @Test
    fun sourceCenterlineLandmarksRejectCenterLengthThatCannotLocatePointDOnAB() {
        assertTrue(runCatching {
            BodiceCenterlineLandmarks.front(fullLengthCm = 30.0, centerLengthCm = 31.0)
        }.isFailure)
        assertTrue(runCatching {
            BodiceCenterlineLandmarks.back(fullLengthCm = Double.NaN, centerLengthCm = 20.0)
        }.isFailure)
    }



    @Test
    fun sleeveCapHalvesMeetWithHorizontalTangentAndMonotoneCrownDirectionAcrossBaseBlocksAndSizes() {
        val samples = listOf(
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val sleeve = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                    .pieces.single { it.id == "sleeve" }
                val front = sleeve.edges.single { it.id == "sleeve-cap-front" }
                    .segments.first() as PatternSegment.CubicBezier
                val back = sleeve.edges.single { it.id == "sleeve-cap-back" }
                    .segments.first() as PatternSegment.CubicBezier

                // دو نیمه در تاج به یک نقطه می‌رسند و مماس افقی مشترک دارند.
                assertEquals(front.end, back.start)
                assertEquals(front.end.y, front.control2.y, 1e-9)
                assertEquals(back.start.y, back.control1.y, 1e-9)
                assertTrue(front.end.x - front.control2.x > 0.0)
                assertTrue(back.control1.x - back.start.x > 0.0)

                // در دو انتهای زیر بغل، مماس‌ها عمودی‌اند و منحنی‌ها جهت عمودی درست دارند.
                assertEquals(front.start.x, front.control1.x, 1e-9)
                assertEquals(back.end.x, back.control2.x, 1e-9)
                assertTrue(front.control1.y < front.start.y)
                assertTrue(back.end.y > back.control2.y)

                // کنترل‌پوینت‌های تاج نباید از مرکز تاج عبور کنند و انحنای معکوس بسازند.
                assertTrue(front.control2.x < front.end.x)
                assertTrue(back.control1.x > back.start.x)
            }
        }
    }


    @Test
    fun armholeAndSleeveCapArcLengthsConvergeWithFinerSamplingAcrossBaseBlocksAndSizes() {
        val samples = listOf(
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                val edges = listOf(
                    document.pieces.single { it.id == "front" }.edges.single { it.id == "front-armhole" },
                    document.pieces.single { it.id == "back" }.edges.single { it.id == "back-armhole" },
                    document.pieces.single { it.id == "sleeve" }.edges.single { it.id == "sleeve-cap-front" },
                    document.pieces.single { it.id == "sleeve" }.edges.single { it.id == "sleeve-cap-back" }
                )
                edges.forEach { edge ->
                    val coarse = PatternGeometryMetrics.edgeLengthCm(edge, curveSteps = 128)
                    val fine = PatternGeometryMetrics.edgeLengthCm(edge, curveSteps = 512)
                    assertTrue("Length must remain finite for ${edge.id}", fine.isFinite())
                    assertTrue("Refined sampling must not shorten ${edge.id}", fine + 1e-8 >= coarse)
                    assertTrue(
                        "Arc-length estimate must converge for ${garmentId}/${edge.id}: coarse=$coarse fine=$fine",
                        fine - coarse <= 0.01
                    )
                }
            }
        }
    }


    @Test
    fun draftedArmholesAndSleeveCapsHaveNoInteriorStationaryPointsAcrossBaseBlocksAndSizes() {
        val samples = listOf(
            Triple(78.0, 28.0, 25.0), Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0), Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                val edges = listOf(
                    document.pieces.single { it.id == "front" }.edges.single { it.id == "front-armhole" },
                    document.pieces.single { it.id == "back" }.edges.single { it.id == "back-armhole" },
                    document.pieces.single { it.id == "sleeve" }.edges.single { it.id == "sleeve-cap-front" },
                    document.pieces.single { it.id == "sleeve" }.edges.single { it.id == "sleeve-cap-back" }
                )
                edges.forEach { edge ->
                    val curve = edge.segments.first() as PatternSegment.CubicBezier
                    val shape = PatternGeometryMetrics.cubicCurveShapeCheck(curve)
                    assertTrue(
                        "$garmentId/${edge.id} contains an interior zero-speed point: ${shape.stationaryParameters}",
                        shape.stationaryParameters.isEmpty()
                    )
                    assertTrue(shape.inflectionParameters.all { it > 0.0 && it < 1.0 })
                }
            }
        }
    }
    @Test
    fun armholeAndSleeveCapCurvesFollowTheirExpectedHorizontalDirectionAcrossBaseBlocksAndSizes() {
        val samples = listOf(
            Triple(78.0, 28.0, 25.0),
            Triple(92.0, 29.0, 30.0),
            Triple(105.0, 30.0, 34.0),
            Triple(120.0, 31.0, 38.0),
            Triple(130.0, 32.0, 42.0)
        )
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            samples.forEach { sample ->
                val values = blouseMeasurements().toMutableMap().apply {
                    this[GarmentMeasurementKey.BUST] = sample.first
                    this[GarmentMeasurementKey.FRONT_CROSS] = sample.second
                    this[GarmentMeasurementKey.BACK_CROSS] = sample.second + 4.0
                    this[GarmentMeasurementKey.UPPER_ARM] = sample.third
                }
                val document = PatternDraftingEngine.draftBasicBlouse(garmentId, values)
                val curves = listOf(
                    "front-armhole" to document.pieces.single { it.id == "front" }
                        .edges.single { it.id == "front-armhole" },
                    "back-armhole" to document.pieces.single { it.id == "back" }
                        .edges.single { it.id == "back-armhole" },
                    "sleeve-cap-front" to document.pieces.single { it.id == "sleeve" }
                        .edges.single { it.id == "sleeve-cap-front" },
                    "sleeve-cap-back" to document.pieces.single { it.id == "sleeve" }
                        .edges.single { it.id == "sleeve-cap-back" }
                )
                curves.forEach { (id, edge) ->
                    val curve = edge.segments.first() as PatternSegment.CubicBezier
                    val xs = (0..256).map { index ->
                        val t = index / 256.0
                        val u = 1.0 - t
                        u * u * u * curve.start.x +
                            3.0 * u * u * t * curve.control1.x +
                            3.0 * u * t * t * curve.control2.x +
                            t * t * t * curve.end.x
                    }
                    if (id == "back-armhole") {
                        // منحنی پشت باید در T به خط راهنما برسد و در همان نقطه جهت افقی را عوض کند.
                        val firstDirection = xs[128].compareTo(xs.first())
                        val secondDirection = xs.last().compareTo(xs[128])
                        assertTrue("Back armhole must reach a distinct guide extremum", firstDirection != 0)
                        assertTrue("Back armhole must leave the guide toward its endpoint", secondDirection != 0)
                        xs.zipWithNext().forEachIndexed { index, (previous, current) ->
                            val direction = if (index < 128) firstDirection else secondDirection
                            assertTrue(
                                "$garmentId/$id has an extra horizontal reversal at sample $index",
                                (current - previous) * direction >= -1e-8
                            )
                        }
                    } else {
                        val direction = curve.end.x.compareTo(curve.start.x)
                        assertTrue("Curve $id must have nonzero horizontal span", direction != 0)
                        xs.zipWithNext().forEachIndexed { index, (previous, current) ->
                            assertTrue(
                                "$garmentId/$id reverses horizontal direction at sample $index",
                                (current - previous) * direction >= -1e-8
                            )
                        }
                    }
                }
            }
        }
    }


    @Test
    fun frontWaistConstructionUsesMeasuredArcAndEqualizesTheSourceDartLegs() {
        val b = PatternPointCm(0.0, 0.0)
        val f = PatternPointCm(8.0, 0.2)
        val p = PatternPointCm(24.0, -4.0)
        val k = PatternPointCm(9.0, -18.0)
        val arc = 17.0

        val construction = FrontWaistDartConstruction.calculate(b, f, p, k, arc)
        assertEquals(
            arc + FrontWaistDartConstruction.WAIST_EASE_CM - b.distanceTo(f),
            construction.pToQDistanceCm,
            0.000001
        )
        assertEquals(construction.pToQDistanceCm, p.distanceTo(construction.pointQ), 0.000001)
        assertEquals(construction.dartLegLengthCm, k.distanceTo(f), 0.000001)
        assertEquals(k.distanceTo(f), k.distanceTo(construction.pointR), 0.000001)
        assertTrue(construction.pointR.isFinite())
    }

    @Test
    fun changingFrontWaistArcMovesQAndTheEqualLengthSecondDartLeg() {
        val b = PatternPointCm(0.0, 0.0)
        val f = PatternPointCm(8.0, 0.2)
        val p = PatternPointCm(24.0, -4.0)
        val k = PatternPointCm(9.0, -18.0)

        val smaller = FrontWaistDartConstruction.calculate(b, f, p, k, 16.0)
        val larger = FrontWaistDartConstruction.calculate(b, f, p, k, 18.0)

        assertTrue(p.distanceTo(larger.pointQ) > p.distanceTo(smaller.pointQ))
        assertTrue(smaller.pointQ.distanceTo(larger.pointQ) > 0.5)
        assertTrue(smaller.pointR.distanceTo(larger.pointR) > 0.1)
        assertEquals(k.distanceTo(f), k.distanceTo(smaller.pointR), 0.000001)
        assertEquals(k.distanceTo(f), k.distanceTo(larger.pointR), 0.000001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun frontWaistConstructionRejectsArcThatCannotFitOnThePToFConstructionLine() {
        FrontWaistDartConstruction.calculate(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(5.0, 0.0),
            PatternPointCm(6.0, 0.0),
            PatternPointCm(5.0, -10.0),
            20.0
        )
    }



    @Test
    fun nativeFrontDraftExposesWaistArcAllocationLandmarksAndKeepsFigureThreeSidePoint() {
        val firstValues = blouseMeasurements().toMutableMap()
        val secondValues = blouseMeasurements().toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_WAIST_ARC] = 18.78
        }
        val first = PatternDraftingEngine.draftBasicBlouse("w_blouse", firstValues)
            .pieces.single { it.id == "front" }
        val second = PatternDraftingEngine.draftBasicBlouse("w_blouse", secondValues)
            .pieces.single { it.id == "front" }

        fun line(piece: PatternPieceGeometry, id: String) =
            piece.internalLines.single { it.id == id }.points

        val firstPq = line(first, "front-waist-allocation-p-q")
        val secondPq = line(second, "front-waist-allocation-p-q")
        val firstPf = line(first, "front-waistline-p-f")
        val secondPf = line(second, "front-waistline-p-f")

        assertEquals(firstPf.first(), secondPf.first())
        assertEquals(firstPf.last(), secondPf.last())
        assertEquals(2, firstPq.size)
        assertEquals(2, secondPq.size)
        assertTrue(firstPq.last().distanceTo(secondPq.last()) > 0.1)
        val firstLeg = line(first, "front-dart-equal-leg-k-f")
        val secondLeg = line(first, "front-dart-equal-leg-k-r")
        assertEquals(
            firstLeg.first().distanceTo(firstLeg.last()),
            secondLeg.first().distanceTo(secondLeg.last()),
            0.000001
        )
        val apexOffset = line(first, "front-dart-apex-offset-5-8")
        assertEquals(1.5875, apexOffset.first().distanceTo(apexOffset.last()), 0.000001)
        val waistCenter = line(first, "front-waist-arc-19").first()
        val towardWaistX = waistCenter.x - apexOffset.first().x
        val towardWaistY = waistCenter.y - apexOffset.first().y
        val apexVectorX = apexOffset.last().x - apexOffset.first().x
        val apexVectorY = apexOffset.last().y - apexOffset.first().y
        assertTrue(apexVectorX * towardWaistX + apexVectorY * towardWaistY > 0.0)
    }


    @Test
    fun frontArmholePointMTracksFrontCrossButNotFrontBustArc() {
        fun armholeEnd(values: Map<GarmentMeasurementKey, Double>): PatternPointCm {
            val front = PatternDraftingEngine.draftBasicBlouse("w_blouse", values)
                .pieces.single { it.id == "front" }
            return (front.edges.single { it.id == "front-armhole" }
                .segments.first() as PatternSegment.CubicBezier).end
        }

        val baseline = blouseMeasurements()
        val baselineM = armholeEnd(baseline)

        val widerAcrossChest = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_CROSS] =
                baseline.getValue(GarmentMeasurementKey.FRONT_CROSS) + 2.0
        }
        val widerAcrossM = armholeEnd(widerAcrossChest)
        assertEquals(1.0, widerAcrossM.x - baselineM.x, 0.0001)
        assertEquals(baselineM.y, widerAcrossM.y, 0.0001)

        val widerBustArcOnly = baseline.toMutableMap().apply {
            this[GarmentMeasurementKey.FRONT_BUST_ARC] =
                baseline.getValue(GarmentMeasurementKey.FRONT_BUST_ARC) + 2.0
        }
        val widerBustArcM = armholeEnd(widerBustArcOnly)
        assertEquals(baselineM, widerBustArcM)
    }

    @Test
    fun backArmholePassesThroughIndependentAcrossBackPointTForAllModels() {
        fun pointAt(curve: PatternSegment.CubicBezier, t: Double): PatternPointCm {
            val u = 1.0 - t
            return PatternPointCm(
                u * u * u * curve.start.x +
                    3.0 * u * u * t * curve.control1.x +
                    3.0 * u * t * t * curve.control2.x +
                    t * t * t * curve.end.x,
                u * u * u * curve.start.y +
                    3.0 * u * u * t * curve.control1.y +
                    3.0 * u * t * t * curve.control2.y +
                    t * t * t * curve.end.y
            )
        }
        fun pointAtHalf(curve: PatternSegment.CubicBezier) = pointAt(curve, 0.5)

        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val baseline = blouseMeasurements()
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, baseline)
            val back = document.pieces.single { it.id == "back" }
            val curve = back.edges.single { it.id == "back-armhole" }
                .segments.first() as PatternSegment.CubicBezier
            val constructionST = back.internalLines.single { it.id == "back-across-16-s-t" }.points
            val expectedT = constructionST.last()
            val actualT = pointAtHalf(curve)
            assertEquals("$garmentId: curve must pass through T (x)", expectedT.x, actualT.x, 1e-9)
            assertEquals("$garmentId: curve must pass through T (y)", expectedT.y, actualT.y, 1e-9)
            val tangentXAtT = 0.75 * (
                curve.control2.x - curve.control1.x +
                    curve.end.x - curve.start.x
            )
            assertEquals("$garmentId: curve must be vertical-tangent at T", 0.0, tangentXAtT, 1e-9)

            // The guide is touched, not crossed: both armscye endpoints must
            // remain on the same side of T throughout the cubic.
            val sideOfGuide = kotlin.math.sign(curve.start.x - expectedT.x)
            val verticalDirection = kotlin.math.sign(curve.end.y - curve.start.y)
            assertTrue("$garmentId: both endpoints must be on the same side of T",
                sideOfGuide != 0.0 &&
                    sideOfGuide == kotlin.math.sign(curve.end.x - expectedT.x))
            assertTrue("$garmentId: armhole must have a nonzero vertical direction",
                verticalDirection != 0.0)
            var previous = curve.start
            for (step in 1..200) {
                val current = pointAt(curve, step / 200.0)
                assertTrue("$garmentId: armscye must not cross its T guide",
                    (current.x - expectedT.x) * sideOfGuide >= -1e-8)
                assertTrue("$garmentId: armscye must not reverse vertically",
                    (current.y - previous.y) * verticalDirection >= -1e-8)
                previous = current
            }

            val widerBackCross = baseline.toMutableMap().apply {
                this[GarmentMeasurementKey.BACK_CROSS] =
                    getValue(GarmentMeasurementKey.BACK_CROSS) + 2.0
            }
            val changedCurve = PatternDraftingEngine.draftBasicBlouse(garmentId, widerBackCross)
                .pieces.single { it.id == "back" }
                .edges.single { it.id == "back-armhole" }
                .segments.first() as PatternSegment.CubicBezier
            assertEquals(1.0,
                pointAtHalf(changedCurve).x - pointAtHalf(curve).x, 0.0001)
            assertEquals(pointAtHalf(curve).y, pointAtHalf(changedCurve).y, 0.0001)

            val changedBackArc = baseline.toMutableMap().apply {
                this[GarmentMeasurementKey.BACK_ARC] =
                    getValue(GarmentMeasurementKey.BACK_ARC) + 2.0
            }
            val arcOnlyCurve = PatternDraftingEngine.draftBasicBlouse(garmentId, changedBackArc)
                .pieces.single { it.id == "back" }
                .edges.single { it.id == "back-armhole" }
                .segments.first() as PatternSegment.CubicBezier
            assertEquals(pointAtHalf(curve), pointAtHalf(arcOnlyCurve))
        }
    }


    @Test
    fun legacyBustEaseDoesNotChangeHipGeometry() {
        val measurements = blouseMeasurements()
        val noLegacyEase = PatternDraftingEngine.draftBasicBlouse(
            "w_blouse", measurements, bustEaseCm = 0.0
        )
        val highLegacyEase = PatternDraftingEngine.draftBasicBlouse(
            "w_blouse", measurements, bustEaseCm = 12.0
        )
        val expectedQuarterHip = measurements.getValue(GarmentMeasurementKey.HIP) / 4.0

        listOf("front", "back").forEach { pieceId ->
            val noEaseHipline = noLegacyEase.pieces.single { it.id == pieceId }
                .internalLines.single { it.id == "$pieceId-hipline" }.points
            val highEaseHipline = highLegacyEase.pieces.single { it.id == pieceId }
                .internalLines.single { it.id == "$pieceId-hipline" }.points

            assertEquals(
                "Legacy bust ease must not be silently applied to $pieceId hip width",
                expectedQuarterHip,
                noEaseHipline.last().x,
                0.0001
            )
            assertEquals(noEaseHipline, highEaseHipline)
        }
    }



    @Test
    fun generatedFrontAndBackDartsDeclareAndSatisfyRigidFoldGeometryForAllBaseModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(
                garmentId, blouseMeasurements()
            )
            listOf("front", "back").forEach { pieceId ->
                val dart = document.pieces.single { it.id == pieceId }.darts.single()
                assertTrue("$garmentId/$pieceId must declare a fold direction",
                    dart.foldDirection != PatternDartFoldDirection.UNSPECIFIED)
                assertTrue("$garmentId/$pieceId must declare the excess side",
                    dart.excessSide != PatternDartExcessSide.UNSPECIFIED)
                assertEquals(
                    "$garmentId/$pieceId must declare the intended seam treatment",
                    PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM,
                    dart.foldMethod
                )

                val transform = PatternDartFoldTransform.from(dart)
                val foldedMovingLeg = transform.fold(dart.legEnd)
                assertEquals(dart.legStart.x, foldedMovingLeg.x, 1e-6)
                assertEquals(dart.legStart.y, foldedMovingLeg.y, 1e-6)
                assertEquals(
                    dart.apex.distanceTo(dart.legEnd),
                    dart.apex.distanceTo(dart.legStart),
                    1e-6
                )
                val probe = PatternPointCm(3.7, 11.2)
                val restoredProbe = transform.unfold(transform.fold(probe))
                assertEquals(probe.x, restoredProbe.x, 1e-6)
                assertEquals(probe.y, restoredProbe.y, 1e-6)
            }
        }
    }

    @Test
    fun engineRejectsEverySideSpecificMeasurementUntilAsymmetricDraftingExists() {
        val sideSpecificKeys = listOf(
            GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_LEFT,
            GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_RIGHT,
            GarmentMeasurementKey.BACK_SHOULDER_SLOPE_LEFT,
            GarmentMeasurementKey.BACK_SHOULDER_SLOPE_RIGHT,
            GarmentMeasurementKey.FRONT_STRAP_LEFT,
            GarmentMeasurementKey.FRONT_STRAP_RIGHT,
            GarmentMeasurementKey.SIDE_LENGTH_LEFT,
            GarmentMeasurementKey.SIDE_LENGTH_RIGHT,
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_LEFT,
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_RIGHT,
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER_LEFT,
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER_RIGHT,
            GarmentMeasurementKey.SHOULDER_LENGTH_LEFT,
            GarmentMeasurementKey.SHOULDER_LENGTH_RIGHT
        )

        sideSpecificKeys.forEach { key ->
            val failure = runCatching {
                PatternDraftingEngine.draftBasicBlouse(
                    "w_blouse", blouseMeasurements() + (key to 44.0)
                )
            }.exceptionOrNull()
            assertTrue("$key must not be silently ignored", failure is IllegalArgumentException)
            assertTrue(
                "$key must explain the unsupported asymmetric geometry",
                failure!!.message!!.contains("هندسه نامتقارن")
            )
        }
    }


    @Test
    fun internalCurvedPathsResolveEachDartLegAgainstItsOwnIndependentPath() {
        val firstCurve = PatternSegment.CubicBezier(
            start = PatternPointCm(0.0, 0.0),
            control1 = PatternPointCm(3.0, -1.0),
            control2 = PatternPointCm(7.0, -1.0),
            end = PatternPointCm(10.0, 0.0)
        )
        val secondCurve = PatternSegment.CubicBezier(
            start = PatternPointCm(0.0, 10.0),
            control1 = PatternPointCm(3.0, 11.0),
            control2 = PatternPointCm(7.0, 11.0),
            end = PatternPointCm(10.0, 10.0)
        )
        val firstPoint = PatternSegmentOperations.splitAt(firstCurve, 0.5).splitPoint
        val secondPoint = PatternSegmentOperations.splitAt(secondCurve, 0.5).splitPoint
        val anchors = PatternDartInternalPathAnchorPair(
            legStart = PatternInternalPathAnchor("waist-left-curve", 0, 0.5),
            legEnd = PatternInternalPathAnchor("waist-right-curve", 0, 0.5)
        )
        val dart = PatternDart(
            id = "front-waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = firstPoint,
            legEnd = secondPoint,
            internalPathAnchors = anchors
        )
        val edgeA = PatternPointCm(0.0, 0.0)
        val edgeB = PatternPointCm(10.0, 0.0)
        val edgeC = PatternPointCm(10.0, 10.0)
        val piece = PatternPieceGeometry(
            id = "front",
            title = "پیش",
            edges = listOf(
                PatternEdge("e1", listOf(PatternSegment.Line(edgeA, edgeB))),
                PatternEdge("e2", listOf(PatternSegment.Line(edgeB, edgeC))),
                PatternEdge("e3", listOf(PatternSegment.Line(edgeC, edgeA)))
            ),
            darts = listOf(dart),
            label = PatternLabel("آزمون"),
            internalPaths = listOf(
                PatternInternalPath("waist-left-curve", listOf(firstCurve)),
                PatternInternalPath("waist-right-curve", listOf(secondCurve))
            )
        )

        val resolved = PatternDartInternalPathAnchorResolver.resolve(
            piece = piece,
            dartId = dart.id,
            legStart = anchors.legStart,
            legEnd = anchors.legEnd,
            toleranceCm = 1e-9
        )

        assertEquals("waist-left-curve", resolved.legStart.pathId)
        assertEquals("waist-right-curve", resolved.legEnd.pathId)
        assertEquals(firstPoint.x, resolved.legStartPoint.x, 1e-12)
        assertEquals(firstPoint.y, resolved.legStartPoint.y, 1e-12)
        assertEquals(secondPoint.x, resolved.legEndPoint.x, 1e-12)
        assertEquals(secondPoint.y, resolved.legEndPoint.y, 1e-12)
        assertTrue(
            TailorPatternDocument(
                id = "curved-dart",
                garmentId = "test",
                designVersion = "1",
                revision = 1,
                pieces = listOf(piece)
            ).validate().isEmpty()
        )

        assertTrue(runCatching {
            PatternDartInternalPathAnchorResolver.resolve(
                piece = piece,
                dartId = dart.id,
                legStart = PatternInternalPathAnchor("waist-left-curve", 0, 0.0),
                legEnd = PatternInternalPathAnchor("waist-right-curve", 0, 0.5)
            )
        }.isFailure)
        assertTrue(runCatching {
            PatternDartInternalPathAnchorResolver.resolve(
                piece = piece,
                dartId = dart.id,
                legStart = PatternInternalPathAnchor("missing-path", 0, 0.5),
                legEnd = PatternInternalPathAnchor("waist-right-curve", 0, 0.5)
            )
        }.isFailure)
    }

    @Test
    fun patternDocumentRejectsDisconnectedOrDuplicateInternalCurvedPaths() {
        val a = PatternPointCm(0.0, 0.0)
        val b = PatternPointCm(10.0, 0.0)
        val c = PatternPointCm(10.0, 10.0)
        val triangle = listOf(
            PatternEdge("e1", listOf(PatternSegment.Line(a, b))),
            PatternEdge("e2", listOf(PatternSegment.Line(b, c))),
            PatternEdge("e3", listOf(PatternSegment.Line(c, a)))
        )
        val disconnected = PatternInternalPath(
            "waist-left",
            listOf(
                PatternSegment.Line(PatternPointCm(1.0, 1.0), PatternPointCm(3.0, 1.0)),
                PatternSegment.Line(PatternPointCm(4.0, 1.0), PatternPointCm(6.0, 1.0))
            )
        )
        val basePiece = PatternPieceGeometry(
            id = "front",
            title = "پیش",
            edges = triangle,
            label = PatternLabel("آزمون")
        )
        val disconnectedDocument = TailorPatternDocument(
            id = "test-disconnected",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(basePiece.copy(internalPaths = listOf(disconnected)))
        )
        assertTrue(disconnectedDocument.validate().any {
            it.contains("قطعات مسیر داخلی waist-left")
        })

        val first = PatternInternalPath(
            "duplicate",
            listOf(PatternSegment.Line(PatternPointCm(1.0, 1.0), PatternPointCm(3.0, 1.0)))
        )
        val second = first.copy(
            segments = listOf(PatternSegment.Line(PatternPointCm(3.0, 1.0), PatternPointCm(5.0, 1.0)))
        )
        val duplicateDocument = TailorPatternDocument(
            id = "test-duplicate",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(basePiece.copy(internalPaths = listOf(first, second)))
        )
        assertTrue(duplicateDocument.validate().any {
            it.contains("شناسه مسیرهای داخلی")
        })
    }

    @Test
    fun realBackDraftWaistDartLegsResolveToExplicitInternalLineAnchorsForAllModels() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())

            document.pieces.filter { it.id == "back" }.forEach { piece ->
                val dart = piece.darts.single()
                val line = piece.internalLines.single {
                    it.id == requireNotNull(dart.attachmentLineId)
                }

                fun exactAnchor(point: PatternPointCm): PatternInternalLineAnchor {
                    val matches = line.points.zipWithNext().mapIndexedNotNull { index, pair ->
                        val start = pair.first
                        val end = pair.second
                        val dx = end.x - start.x
                        val dy = end.y - start.y
                        if (kotlin.math.abs(dx) <= 1e-12 && kotlin.math.abs(dy) <= 1e-12) {
                            return@mapIndexedNotNull null
                        }
                        val t = if (kotlin.math.abs(dx) >= kotlin.math.abs(dy)) {
                            (point.x - start.x) / dx
                        } else {
                            (point.y - start.y) / dy
                        }
                        if (!t.isFinite() || t <= 0.0 || t >= 1.0) {
                            return@mapIndexedNotNull null
                        }
                        val projected = PatternPointCm(
                            start.x + dx * t,
                            start.y + dy * t
                        )
                        if (projected.distanceTo(point) <= 1e-6) {
                            PatternInternalLineAnchor(line.id, index, t)
                        } else {
                            null
                        }
                    }
                    assertEquals(
                        "$garmentId/${piece.id}: each dart leg must lie on exactly one source segment",
                        1, matches.size
                    )
                    return matches.single()
                }

                val persistedAnchors = requireNotNull(dart.internalLineAnchors)
                assertEquals(exactAnchor(dart.legStart), persistedAnchors.legStart)
                assertEquals(exactAnchor(dart.legEnd), persistedAnchors.legEnd)
                val resolved = PatternDartInternalLineAnchorResolver.resolve(
                    piece = piece,
                    dartId = dart.id,
                    legStart = persistedAnchors.legStart,
                    legEnd = persistedAnchors.legEnd,
                    toleranceCm = 1e-6
                )
                assertEquals("$garmentId/${piece.id}", line.id, resolved.lineId)
                assertEquals(0, resolved.legStart.segmentIndex)
                assertEquals(0, resolved.legEnd.segmentIndex)
            }
        }
    }


    @Test
    fun sleeveCapSolverVerifiesResidualForIndependentFrontAndBackHalves() {
        val start = PatternPointCm(0.0, 7.0)
        val crown = PatternPointCm(14.0, 0.0)
        val targetLengthCm = 19.75

        listOf(true, false).forEach { frontHalf ->
            val curve = PatternDraftingEngine.fitSleeveCapHalf(
                start = start,
                crown = crown,
                widthCm = 28.0,
                targetLengthCm = targetLengthCm,
                frontHalf = frontHalf
            )
            val measurement = PatternGeometryMetrics.edgeArcLengthMeasurementCm(
                PatternEdge("synthetic-cap", listOf(curve))
            )
            assertTrue("Arc measurement must converge", measurement.converged)
            assertTrue("Arc measurement must be finite", measurement.lengthCm.isFinite())
            assertTrue(
                "Solver residual must be within its declared tolerance",
                kotlin.math.abs(measurement.lengthCm - targetLengthCm) <=
                    PatternDraftingEngine.SLEEVE_CAP_SOLVER_LENGTH_TOLERANCE_CM +
                    measurement.estimatedAbsoluteErrorCm
            )
            if (frontHalf) {
                assertEquals(start, curve.start)
                assertEquals(crown, curve.end)
            } else {
                assertEquals(crown, curve.start)
                assertEquals(start, curve.end)
            }
        }
    }

    @Test
    fun sleeveCapSolverRejectsTargetBelowGeometricChord() {
        val failure = runCatching {
            PatternDraftingEngine.fitSleeveCapHalf(
                start = PatternPointCm(0.0, 7.0),
                crown = PatternPointCm(14.0, 0.0),
                widthCm = 28.0,
                targetLengthCm = 10.0,
                frontHalf = true
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure?.message.orEmpty().contains("straight-line lower bound"))
    }

    @Test
    fun sleeveCapFailureReportsGeometricChordLowerBound() {
        val failure = runCatching {
            PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        }.exceptionOrNull()

        assertTrue("Baseline draft must expose the known sleeve-cap geometry blocker",
            failure is IllegalArgumentException)
        assertTrue("Failure must report the underarm-to-crown straight-line lower bound",
            failure?.message?.contains("straight-line lower bound") == true)
        assertTrue("Failure must explain why a shorter cap is impossible",
            failure?.message?.contains("cannot be shorter than this distance") == true)
    }


    @Test
    fun outOfRangeSleeveCapFitCarriesStructuredDiagnosticsAndPersianMessage() {
        val error = runCatching {
            PatternDraftingEngine.fitSleeveCapHalf(
                start = PatternPointCm(0.0, 10.0),
                crown = PatternPointCm(18.0, 0.0),
                widthCm = 36.0,
                targetLengthCm = 40.0,
                frontHalf = true
            )
        }.exceptionOrNull()

        assertTrue(error is PatternSleeveCapFitOutOfRangeException)
        val diagnostic = error as PatternSleeveCapFitOutOfRangeException
        assertTrue(diagnostic.frontHalf)
        assertEquals(40.0, diagnostic.targetLengthCm, 0.0001)
        assertTrue(diagnostic.maximumSupportedLengthCm < diagnostic.targetLengthCm)
        assertTrue(diagnostic.toPersianUserMessage().contains("جلو"))
        assertTrue(diagnostic.toPersianUserMessage().contains("الگو"))
    }

}
