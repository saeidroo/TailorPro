package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerPatternDraftAdapterTest {
    private fun savedMeasurement(valuesJson: String = """{
        "BUST":92.0,"WAIST":74.0,"HIP":98.0,"WAIST_TO_HIP":18.0,"NECK":36.0,"BACK_NECK_WIDTH":8.255,
        "FRONT_ACROSS_SHOULDER":21.5,"BACK_ACROSS_SHOULDER":22.0,
        "FRONT_SHOULDER_SLOPE":44.5,"BACK_SHOULDER_SLOPE":44.5,"SHOULDER_LENGTH":14.5,
        "FRONT_BUST_ARC":25.4,"BACK_ARC":21.9075,"FRONT_BUST_DEPTH":24.0,"FRONT_BUST_SPAN":9.5,"FRONT_WAIST_ARC":17.78,"BACK_WAIST_ARC":16.8275,"FRONT_DART_PLACEMENT":8.255,"BACK_DART_PLACEMENT":8.255,"FRONT_STRAP":38.0,"SIDE_LENGTH":20.0,
        "FRONT_CROSS":32.0,"BACK_CROSS":36.0,"BACK_BODICE_LENGTH":42.5,"FRONT_BODICE_LENGTH":37.0,
        "FRONT_FULL_LENGTH":45.0,"BACK_FULL_LENGTH":44.5,
        "SLEEVE_LENGTH":58.0,"UPPER_ARM":30.0,"WRIST":17.0,"DRESS_LENGTH":65.0
    }""") = TailorMeasurement(
        id = 1L,
        customerId = 7L,
        measuredAt = 1L,
        bust = "",
        waist = "",
        hip = "",
        shoulder = "",
        sleeve = "",
        arm = "",
        neck = "",
        dressLength = "",
        notes = "",
        measurementValuesJson = valuesJson
    )

    @Test
    fun measurementParserAcceptsDecimalSeparatorsButRejectsGroupingAndInternalSpaces() {
        assertEquals(92.5, parseMeasurementCentimeters("۹۲٫۵")!!, 0.001)
        assertEquals(92.5, parseMeasurementCentimeters("92,5")!!, 0.001)
        assertEquals(92.5, parseMeasurementCentimeters(" 92.5 ")!!, 0.001)
        assertTrue(parseMeasurementCentimeters("9 2") == null)
        assertTrue(parseMeasurementCentimeters("۹٬۲") == null)
        assertTrue(parseMeasurementCentimeters("92٬500") == null)
        assertTrue(parseMeasurementCentimeters("92٫5٬0") == null)
    }

    @Test
    fun waistToHipIsVisibleAsARequiredBodyMeasurementForNativeBlouseModels() {
        val blouse = GarmentCatalog.garments.single { it.id == "w_blouse" }
        val shirt = GarmentCatalog.garments.single { it.id == "w_shirt" }
        val tunic = GarmentCatalog.garments.single { it.id == "w_tunic" }
        listOf(blouse, shirt, tunic).forEach { garment ->
            assertTrue(garment.measurementKeys.contains(GarmentMeasurementKey.WAIST_TO_HIP))
            assertTrue(MeasurementCatalog.fieldsFor(garment)
                .any { it.key == GarmentMeasurementKey.WAIST_TO_HIP })
            assertTrue(garment.measurementKeys.contains(GarmentMeasurementKey.FRONT_CROSS))
            assertTrue(garment.measurementKeys.contains(GarmentMeasurementKey.BACK_CROSS))
            assertTrue(garment.measurementKeys.contains(GarmentMeasurementKey.FRONT_BUST_ARC))
            assertTrue(garment.measurementKeys.contains(GarmentMeasurementKey.BACK_ARC))
            assertTrue(MeasurementCatalog.fieldsFor(garment)
                .any { it.key == GarmentMeasurementKey.FRONT_BUST_ARC })
            assertTrue(MeasurementCatalog.fieldsFor(garment)
                .any { it.key == GarmentMeasurementKey.BACK_ARC })
        }
        assertTrue(MeasurementCatalog.entryFields
            .any { it.key == GarmentMeasurementKey.WAIST_TO_HIP })
    }

    @Test
    fun waistToHipIsNotForcedOnUnrelatedWomenTops() {
        listOf("w_crop_top", "w_top", "w_tshirt").forEach { garmentId ->
            val garment = GarmentCatalog.garments.single { it.id == garmentId }
            assertTrue(!garment.measurementKeys.contains(GarmentMeasurementKey.WAIST_TO_HIP))
        }
    }

    @Test
    fun nativeBlouseCatalogMatchesEveryEngineInputWithoutUnusedArmholeMeasurement() {
        val engineInputs = setOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.WAIST_TO_HIP,
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER,
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER,
            GarmentMeasurementKey.FRONT_SHOULDER_SLOPE,
            GarmentMeasurementKey.BACK_SHOULDER_SLOPE,
            GarmentMeasurementKey.SHOULDER_LENGTH,
            GarmentMeasurementKey.FRONT_BUST_ARC,
            GarmentMeasurementKey.BACK_ARC,
            GarmentMeasurementKey.FRONT_BUST_DEPTH,
            GarmentMeasurementKey.FRONT_BUST_SPAN,
            GarmentMeasurementKey.FRONT_WAIST_ARC,
            GarmentMeasurementKey.BACK_WAIST_ARC,
            GarmentMeasurementKey.FRONT_DART_PLACEMENT,
            GarmentMeasurementKey.BACK_DART_PLACEMENT,
            GarmentMeasurementKey.FRONT_STRAP,
            GarmentMeasurementKey.SIDE_LENGTH,
            GarmentMeasurementKey.FRONT_CROSS,
            GarmentMeasurementKey.BACK_CROSS,
            GarmentMeasurementKey.BACK_BODICE_LENGTH,
            GarmentMeasurementKey.BACK_NECK_WIDTH,
            GarmentMeasurementKey.FRONT_BODICE_LENGTH,
            GarmentMeasurementKey.BACK_FULL_LENGTH,
            GarmentMeasurementKey.FRONT_FULL_LENGTH,
            GarmentMeasurementKey.SLEEVE_LENGTH,
            GarmentMeasurementKey.UPPER_ARM,
            GarmentMeasurementKey.WRIST,
            GarmentMeasurementKey.DRESS_LENGTH
        )

        CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS.forEach { garmentId ->
            val garment = requireNotNull(GarmentCatalog.findById(garmentId))
            assertEquals("$garmentId catalog must match native engine inputs",
                engineInputs, garment.measurementKeys)
            assertEquals("$garmentId visible fields must match its catalog",
                engineInputs, MeasurementCatalog.fieldsFor(garment).map { it.key }.toSet())
            assertTrue("$garmentId must not request unused armhole circumference",
                GarmentMeasurementKey.ARMHOLE !in garment.measurementKeys)
            assertTrue("$garmentId must not require generic neck circumference; Back Neck (#12) is separate",
                GarmentMeasurementKey.NECK !in garment.measurementKeys)
            assertTrue("$garmentId must not request legacy full-span shoulder",
                GarmentMeasurementKey.SHOULDER !in garment.measurementKeys)
        }
    }

    @Test
    fun savedCustomerMeasurementsGenerateNativePatternForSupportedModels() {
        CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS.forEach { garmentId ->
            val document = CustomerPatternDraftAdapter.draft(
                garmentId, savedMeasurement(), garmentLengthCm = 65.0, revision = 3
            )
            assertTrue(document.validate().isEmpty())
            assertEquals(garmentId, document.garmentId)
            assertEquals(3, document.revision)
            assertEquals(3, document.pieces.size)
        }
    }

    @Test
    fun missingRequiredMeasurementsAreReportedWithoutInventingValues() {
        val missing = CustomerPatternDraftAdapter.missingMeasurements(
            mapOf(GarmentMeasurementKey.BUST to 92.0)
        )
        assertTrue(missing.contains(GarmentMeasurementKey.WAIST))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_BODICE_LENGTH))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_BODICE_LENGTH))
        assertTrue(missing.contains(GarmentMeasurementKey.WAIST_TO_HIP))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_CROSS))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_CROSS))
        assertTrue(!missing.contains(GarmentMeasurementKey.NECK))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_ACROSS_SHOULDER))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_SHOULDER_SLOPE))
        assertTrue(missing.contains(GarmentMeasurementKey.SHOULDER_LENGTH))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_FULL_LENGTH))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_FULL_LENGTH))
        assertTrue(!missing.contains(GarmentMeasurementKey.BUST))
    }

    @Test
    fun legacyCustomerRecordsRemainReadableButRequireNewArcAndBustGeometryMeasurements() {
        val values = savedMeasurement().detailedValues().filterKeys {
            it != GarmentMeasurementKey.FRONT_BUST_ARC &&
                it != GarmentMeasurementKey.BACK_ARC &&
                it != GarmentMeasurementKey.FRONT_BUST_DEPTH &&
                it != GarmentMeasurementKey.FRONT_BUST_SPAN &&
                it != GarmentMeasurementKey.FRONT_WAIST_ARC &&
                it != GarmentMeasurementKey.BACK_WAIST_ARC &&
                it != GarmentMeasurementKey.FRONT_DART_PLACEMENT &&
                it != GarmentMeasurementKey.BACK_DART_PLACEMENT &&
                it != GarmentMeasurementKey.FRONT_STRAP &&
                it != GarmentMeasurementKey.SIDE_LENGTH
        }
        val missing = CustomerPatternDraftAdapter.missingMeasurements(values)
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_BUST_ARC))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_ARC))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_BUST_DEPTH))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_BUST_SPAN))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_WAIST_ARC))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_WAIST_ARC))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_DART_PLACEMENT))
        assertTrue(missing.contains(GarmentMeasurementKey.BACK_DART_PLACEMENT))
        assertTrue(missing.contains(GarmentMeasurementKey.FRONT_STRAP))
        assertTrue(missing.contains(GarmentMeasurementKey.SIDE_LENGTH))
        assertTrue(values.containsKey(GarmentMeasurementKey.BUST))
        assertTrue(values.containsKey(GarmentMeasurementKey.NECK))
    }

    @Test
    fun adapterRequiresAndValidatesBothSourceArcMeasurements() {
        val values = savedMeasurement().detailedValues().toMutableMap()
        values.remove(GarmentMeasurementKey.FRONT_BUST_ARC)
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_BUST_ARC))
        values[GarmentMeasurementKey.FRONT_BUST_ARC] = 25.4
        values[GarmentMeasurementKey.BACK_ARC] = 12.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.BACK_ARC))
        values[GarmentMeasurementKey.BACK_ARC] = 21.9
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values).isEmpty())
    }


    @Test
    fun adapterRequiresAndValidatesIndependentBustDepthAndHalfSpan() {
        val values = savedMeasurement().detailedValues().toMutableMap()
        values.remove(GarmentMeasurementKey.FRONT_BUST_DEPTH)
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_BUST_DEPTH))
        values[GarmentMeasurementKey.FRONT_BUST_DEPTH] = 24.0
        values[GarmentMeasurementKey.FRONT_BUST_SPAN] = 4.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_BUST_SPAN))
        values[GarmentMeasurementKey.FRONT_BUST_SPAN] = 9.5
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values).isEmpty())
    }


    @Test
    fun adapterRequiresAndValidatesSeparateWaistArcsAndDartPlacements() {
        val values = savedMeasurement().detailedValues().toMutableMap()
        listOf(
            GarmentMeasurementKey.FRONT_WAIST_ARC,
            GarmentMeasurementKey.BACK_WAIST_ARC,
            GarmentMeasurementKey.FRONT_DART_PLACEMENT,
            GarmentMeasurementKey.BACK_DART_PLACEMENT
        ).forEach { key ->
            values.remove(key)
            assertTrue("$key باید الزامی باشد",
                CustomerPatternDraftAdapter.missingMeasurements(values).contains(key))
            values[key] = when (key) {
                GarmentMeasurementKey.FRONT_WAIST_ARC -> 17.78
                GarmentMeasurementKey.BACK_WAIST_ARC -> 16.8275
                else -> 8.255
            }
        }
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values).isEmpty())
    }


    @Test
    fun adapterRequiresAndValidatesFrontStrapAndSideLength() {
        val values = savedMeasurement().detailedValues().toMutableMap()
        values.remove(GarmentMeasurementKey.FRONT_STRAP)
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_STRAP))
        values[GarmentMeasurementKey.FRONT_STRAP] = 24.0
        values[GarmentMeasurementKey.SIDE_LENGTH] = 20.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_STRAP))
        values[GarmentMeasurementKey.FRONT_STRAP] = 38.0
        values[GarmentMeasurementKey.SIDE_LENGTH] = 8.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.SIDE_LENGTH))
        values[GarmentMeasurementKey.SIDE_LENGTH] = 20.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values).isEmpty())
    }

    @Test
    fun adapterRejectsOutOfRangeShoulderMeasurements() {
        val values = savedMeasurement().detailedValues().toMutableMap()
        values[GarmentMeasurementKey.FRONT_ACROSS_SHOULDER] = 60.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER))
        values[GarmentMeasurementKey.FRONT_ACROSS_SHOULDER] = 21.5
        values[GarmentMeasurementKey.BACK_SHOULDER_SLOPE] = 12.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.BACK_SHOULDER_SLOPE))
        values[GarmentMeasurementKey.BACK_SHOULDER_SLOPE] = 44.5
        values[GarmentMeasurementKey.SHOULDER_LENGTH] = 40.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.SHOULDER_LENGTH))
    }

    @Test
    fun adapterRejectsImplausibleWaistToHipDepthInsteadOfPassingItToGeometry() {
        val values = savedMeasurement().detailedValues().toMutableMap()
        values[GarmentMeasurementKey.WAIST_TO_HIP] = 2.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.WAIST_TO_HIP))
        values[GarmentMeasurementKey.WAIST_TO_HIP] = 40.0
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.WAIST_TO_HIP))
    }

    @Test
    fun legacyCustomerMeasurementColumnsRemainUsable() {
        val legacy = savedMeasurement("{}").copy(
            bust = "۹۲",
            waist = "۷۴",
            hip = "۹۸",
            shoulder = "۳۸",
            sleeve = "۵۸",
            arm = "۳۰",
            dressLength = "۶۵"
        )
        val values = legacy.detailedValues()
        assertEquals(92.0, values[GarmentMeasurementKey.BUST]!!, 0.001)
        assertEquals(74.0, values[GarmentMeasurementKey.WAIST]!!, 0.001)
        // رشته عددی JSON نباید با optDouble به‌اشتباه به عدد معتبر تبدیل شود؛
        // در اینجا مقدار ستون قدیمیِ معتبر باید بازیابی شود.
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.BACK_BODICE_LENGTH))
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_BODICE_LENGTH))
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.WAIST_TO_HIP))
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.FRONT_CROSS))
        assertTrue(CustomerPatternDraftAdapter.missingMeasurements(values)
            .contains(GarmentMeasurementKey.BACK_CROSS))
    }

    @Test
    fun sparseMeasurementSessionsKeepOlderKeysAndPreferNewestValuePerKey() {
        val oldest = mapOf(
            GarmentMeasurementKey.BUST to 90.0,
            GarmentMeasurementKey.WAIST to 72.0,
            GarmentMeasurementKey.HIP to 96.0
        )
        val middle = mapOf(
            GarmentMeasurementKey.BUST to 91.0,
            GarmentMeasurementKey.NECK to 35.0
        )
        val newest = mapOf(GarmentMeasurementKey.BUST to 92.0)

        val merged = CustomerPatternDraftAdapter.mergeHistory(
            listOf(newest, middle, oldest)
        )

        assertEquals(92.0, merged[GarmentMeasurementKey.BUST]!!, 0.001)
        assertEquals(72.0, merged[GarmentMeasurementKey.WAIST]!!, 0.001)
        assertEquals(96.0, merged[GarmentMeasurementKey.HIP]!!, 0.001)
        assertEquals(35.0, merged[GarmentMeasurementKey.NECK]!!, 0.001)
    }

    @Test
    fun patternInputUsesOnlyLatestSessionAndDoesNotBackfillFromOlderSessions() {
        val newest = mapOf(
            GarmentMeasurementKey.BUST to 92.0,
            GarmentMeasurementKey.WAIST to Double.NaN,
            GarmentMeasurementKey.DRESS_LENGTH to 65.0
        )
        val older = mapOf(
            GarmentMeasurementKey.BUST to 90.0,
            GarmentMeasurementKey.WAIST to 72.0,
            GarmentMeasurementKey.HIP to 96.0
        )

        val latestOnly = CustomerPatternDraftAdapter.latestSessionBodyValues(
            listOf(newest, older)
        )

        assertEquals(mapOf(GarmentMeasurementKey.BUST to 92.0), latestOnly)
        assertFalse(latestOnly.containsKey(GarmentMeasurementKey.WAIST))
        assertFalse(latestOnly.containsKey(GarmentMeasurementKey.HIP))
        assertFalse(latestOnly.containsKey(GarmentMeasurementKey.DRESS_LENGTH))
    }

    @Test
    fun latestKnownBodyValuesReuseNewestValuePerKeyAcrossGarmentSessions() {
        val newest = mapOf(
            GarmentMeasurementKey.BUST to 94.0,
            GarmentMeasurementKey.WAIST to Double.NaN,
            GarmentMeasurementKey.DRESS_LENGTH to 68.0
        )
        val older = mapOf(
            GarmentMeasurementKey.BUST to 90.0,
            GarmentMeasurementKey.WAIST to 72.0,
            GarmentMeasurementKey.HIP to 98.0,
            GarmentMeasurementKey.HEM to 120.0
        )

        val reused = CustomerPatternDraftAdapter.latestKnownBodyValues(listOf(newest, older))

        assertEquals(94.0, reused[GarmentMeasurementKey.BUST]!!, 0.001)
        assertEquals(72.0, reused[GarmentMeasurementKey.WAIST]!!, 0.001)
        assertEquals(98.0, reused[GarmentMeasurementKey.HIP]!!, 0.001)
        assertFalse(reused.containsKey(GarmentMeasurementKey.DRESS_LENGTH))
        assertFalse(reused.containsKey(GarmentMeasurementKey.HEM))
    }

    @Test
    fun latestKnownBodyValuesFromNoSessionsIsEmpty() {
        assertTrue(CustomerPatternDraftAdapter.latestKnownBodyValues(emptyList()).isEmpty())
    }

    @Test
    fun patternInputFromNoSessionsIsEmpty() {
        assertTrue(CustomerPatternDraftAdapter.latestSessionBodyValues(emptyList()).isEmpty())
    }

    @Test
    fun garmentDimensionsNeverEnterMergedBodyMeasurementHistory() {
        val sessions = listOf(
            mapOf(
                GarmentMeasurementKey.BUST to 92.0,
                GarmentMeasurementKey.DRESS_LENGTH to 65.0,
                GarmentMeasurementKey.HEM to 120.0
            )
        )

        val merged = CustomerPatternDraftAdapter.mergeHistory(sessions)

        assertEquals(mapOf(GarmentMeasurementKey.BUST to 92.0), merged)
        assertFalse(merged.containsKey(GarmentMeasurementKey.DRESS_LENGTH))
        assertFalse(merged.containsKey(GarmentMeasurementKey.HEM))
    }

    @Test
    fun invalidNewestHistoryValuesDoNotMaskOlderValidMeasurements() {
        val older = mapOf(
            GarmentMeasurementKey.BUST to 90.0,
            GarmentMeasurementKey.WAIST to 72.0,
            GarmentMeasurementKey.HIP to 96.0
        )
        val newer = mapOf(
            GarmentMeasurementKey.BUST to Double.NaN,
            GarmentMeasurementKey.WAIST to 0.0,
            GarmentMeasurementKey.HIP to 501.0,
            GarmentMeasurementKey.NECK to Double.POSITIVE_INFINITY
        )

        val merged = CustomerPatternDraftAdapter.mergeHistory(listOf(newer, older))

        assertEquals(90.0, merged[GarmentMeasurementKey.BUST]!!, 0.001)
        assertEquals(72.0, merged[GarmentMeasurementKey.WAIST]!!, 0.001)
        assertEquals(96.0, merged[GarmentMeasurementKey.HIP]!!, 0.001)
        assertFalse(merged.containsKey(GarmentMeasurementKey.NECK))
    }

    @Test
    fun onlyEditedValidBodyMeasurementsAreAddedToCustomerHistory() {
        val edited = setOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.DRESS_LENGTH,
            GarmentMeasurementKey.FRONT_CROSS_BACK,
            GarmentMeasurementKey.HIP
        )
        val values = mapOf(
            GarmentMeasurementKey.BUST to 92.0,
            GarmentMeasurementKey.WAIST to 74.0,
            GarmentMeasurementKey.DRESS_LENGTH to 65.0,
            GarmentMeasurementKey.FRONT_CROSS_BACK to 38.0,
            GarmentMeasurementKey.HIP to Double.NaN,
            GarmentMeasurementKey.NECK to 36.0
        )

        assertEquals(
            mapOf(GarmentMeasurementKey.BUST to 92.0, GarmentMeasurementKey.WAIST to 74.0),
            MeasurementCatalog.bodyValuesChangedForSave(edited, values)
        )
    }

    @Test
    fun invalidDetailedJsonValuesFallBackToValidLegacyColumns() {
        val legacy = savedMeasurement(
            """{"BUST":null,"WAIST":"74","HIP":600,"SHOULDER":21.5,"NECK":-1,"SLEEVE_LENGTH":0,"UPPER_ARM":"Infinity","BACK_BODICE_LENGTH":false,"FRONT_BODICE_LENGTH":{},"WAIST_TO_HIP":[]}"""
        ).copy(
            bust = "92",
            // مقدار legacy عمداً با رشته JSON متفاوت است تا fallback واقعاً آزموده شود.
            waist = "76",
            hip = "98",
            shoulder = "38",
            neck = "36",
            sleeve = "58",
            arm = "30"
        )

        val values = legacy.detailedValues()

        assertEquals(92.0, values[GarmentMeasurementKey.BUST]!!, 0.001)
        assertEquals(76.0, values[GarmentMeasurementKey.WAIST]!!, 0.001)
        assertEquals(98.0, values[GarmentMeasurementKey.HIP]!!, 0.001)
        // مقدار JSON معتبر همچنان بر مقدار قدیمی اولویت دارد.
        assertEquals(21.5, values[GarmentMeasurementKey.SHOULDER]!!, 0.001)
        assertEquals(36.0, values[GarmentMeasurementKey.NECK]!!, 0.001)
        assertEquals(58.0, values[GarmentMeasurementKey.SLEEVE_LENGTH]!!, 0.001)
        assertEquals(30.0, values[GarmentMeasurementKey.UPPER_ARM]!!, 0.001)
        assertFalse(values.containsKey(GarmentMeasurementKey.BACK_BODICE_LENGTH))
        assertFalse(values.containsKey(GarmentMeasurementKey.FRONT_BODICE_LENGTH))
        assertFalse(values.containsKey(GarmentMeasurementKey.WAIST_TO_HIP))
    }

    @Test
    fun malformedOrUnknownDetailedJsonDoesNotHideLegacyMeasurements() {
        val malformed = savedMeasurement("{broken-json").copy(bust = "۹۲")
        assertEquals(
            92.0,
            malformed.detailedValues()[GarmentMeasurementKey.BUST]!!,
            0.001
        )

        val withUnknownKey = savedMeasurement(
            """{"BUST":94.0,"FUTURE_MEASUREMENT":120.0}"""
        )
        assertEquals(
            94.0,
            withUnknownKey.detailedValues()[GarmentMeasurementKey.BUST]!!,
            0.001
        )
        assertTrue(withUnknownKey.detailedValues().keys.none { it.name == "FUTURE_MEASUREMENT" })
    }

    @Test
    fun activeMeasurementMapCanBeDraftedWithoutFabricatingCustomerHistory() {
        val document = CustomerPatternDraftAdapter.draft(
            "w_blouse", savedMeasurement().detailedValues(), garmentLengthCm = 65.0
        )
        assertTrue(document.validate().isEmpty())
    }

    @Test
    fun adapterPassesDesignEaseAndSeamAllowanceToNativeEngine() {
        val document = CustomerPatternDraftAdapter.draft(
            "w_blouse", savedMeasurement(), garmentLengthCm = 65.0,
            bustEaseCm = 4.0, seamAllowanceCm = 1.6
        )
        assertTrue(document.pieces.flatMap { it.edges }.all { it.seamAllowanceCm == 1.6 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun adapterRejectsInvalidGarmentLength() {
        CustomerPatternDraftAdapter.draft("w_blouse", savedMeasurement(), garmentLengthCm = 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun adapterRejectsModelsWithoutAnImplementedNativeBlock() {
        CustomerPatternDraftAdapter.draft("m_shirt_formal", savedMeasurement(), garmentLengthCm = 65.0)
    }

    @Test
    fun legacyBustMeasurementsAreNotMislabelledAsArmstrongBustDepthOrSpan() {
        val spacing = MeasurementCatalog.fields.single {
            it.key == GarmentMeasurementKey.BUST_POINT_DISTANCE
        }.instruction
        val height = MeasurementCatalog.fields.single {
            it.key == GarmentMeasurementKey.BUST_HEIGHT
        }.instruction

        assertTrue(spacing.contains("فاصله کامل"))
        assertTrue(spacing.contains("نیم‌فاصله سینه (#10)"))
        assertTrue(height.contains("عمق سینه (#9)"))
        assertTrue(height.contains("نوک سرشانه تا نوک سینه"))
    }

    @Test
    fun childArmholeDepthInstructionSeparatesUnderarmDepthFromNeckAndMidArmhole() {
        val definition = MeasurementCatalog.definition(GarmentMeasurementKey.ARMHOLE_DEPTH)

        assertEquals(MeasurementSection.CHILD, definition.section)
        assertTrue(definition.instruction.contains("از کنار گردن اندازه نگیرید"))
        assertTrue(definition.instruction.contains("صفحه حلقه"))
        assertTrue(definition.instruction.contains("وسط حلقه"))
        assertTrue(definition.instruction.contains("پرو شود"))
    }



    @Test
    fun adapterRejectsEachSideSpecificMeasurementWithoutDiscardingSavedValues() {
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
            val values = savedMeasurement().detailedValues() + (key to 44.0)
            val failure = runCatching {
                CustomerPatternDraftAdapter.draft(
                    "w_blouse", values, garmentLengthCm = 65.0
                )
            }.exceptionOrNull()
            assertTrue("$key must stop drafting", failure is IllegalArgumentException)
            assertTrue("$key must be identified in the error", failure!!.message!!.contains(key.label))
            assertEquals(44.0, values[key]!!, 0.001)
        }
    }


}
