package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogValidationTest {

    @Test
    fun onlyEditedBodyMeasurementsAreWrittenToANewHistoryRecord() {
        val values = mapOf(
            GarmentMeasurementKey.BUST to 92.0,
            GarmentMeasurementKey.WAIST to 74.0,
            GarmentMeasurementKey.DRESS_LENGTH to 65.0,
            GarmentMeasurementKey.FRONT_CROSS to 32.0
        )
        val changed = MeasurementCatalog.bodyValuesChangedForSave(
            setOf(GarmentMeasurementKey.WAIST, GarmentMeasurementKey.DRESS_LENGTH),
            values
        )
        assertEquals(mapOf(GarmentMeasurementKey.WAIST to 74.0), changed)
    }

    @Test
    fun unchangedAndGarmentOnlyValuesDoNotCreateBodyMeasurementHistory() {
        val values = mapOf(
            GarmentMeasurementKey.BUST to 92.0,
            GarmentMeasurementKey.DRESS_LENGTH to 65.0
        )
        assertTrue(MeasurementCatalog.bodyValuesChangedForSave(emptySet(), values).isEmpty())
        assertTrue(MeasurementCatalog.bodyValuesChangedForSave(
            setOf(GarmentMeasurementKey.DRESS_LENGTH), values
        ).isEmpty())
    }


    @Test
    fun bodiceLengthFieldsUseArmstrongCenterLengthLandmarks() {
        val front = MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_BODICE_LENGTH).instruction
        val back = MeasurementCatalog.definition(GarmentMeasurementKey.BACK_BODICE_LENGTH).instruction
        assertTrue(front.contains("نقطه گردن"))
        assertTrue(front.contains("برجستگی سینه"))
        assertTrue(front.contains("Full length شماره ۶"))
        assertTrue(front.contains("تفاوت دارد"))
        assertTrue(front.contains("اندازه کانتوری است"))
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_FULL_LENGTH).instruction.contains("موازی خط مرکزی جلو"))
        assertFalse(front.contains("کنار گردن"))
        assertTrue(back.contains("نقطه گردن پشت"))
        assertTrue(back.contains("خط کمر پشت"))
        assertTrue(back.contains("با Full length شماره ۶ تفاوت دارد"))
        assertEquals("طول مرکزی جلو (#5)", MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_BODICE_LENGTH).key.label)
        assertEquals("طول مرکزی پشت (#5)", MeasurementCatalog.definition(GarmentMeasurementKey.BACK_BODICE_LENGTH).key.label)
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_FULL_LENGTH).instruction.contains("قد کامل جلو"))
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.BACK_FULL_LENGTH).instruction.contains("قد کامل پشت"))
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_BODICE_LENGTH).instruction.contains("over bridge"))
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.BACK_BODICE_LENGTH).instruction.contains("over bridge"))
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_FULL_LENGTH).instruction.contains("موازی خط مرکزی جلو"))
        assertTrue(MeasurementCatalog.definition(GarmentMeasurementKey.BACK_FULL_LENGTH).instruction.contains("موازی خط مرکزی پشت"))
    }

    @Test
    fun genericNeckToWaistIsNotClaimedAsArmstrongFullLengthPair() {
        val field = MeasurementCatalog.definition(GarmentMeasurementKey.NECK_TO_WAIST)
        assertTrue(field.instruction.contains("یک مقدار مشترک است"))
        assertTrue(field.instruction.contains("جایگزین Full Length (#6) مستقل جلو و پشت"))
        assertEquals("قد کنار گردن تا کمر (عمومی)", field.key.label)
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id requires front Full Length (#6)",
                GarmentMeasurementKey.FRONT_FULL_LENGTH in garment.measurementKeys)
            assertTrue("$id requires back Full Length (#6)",
                GarmentMeasurementKey.BACK_FULL_LENGTH in garment.measurementKeys)
        }
    }

    @Test
    fun shoulderSpanIsNotPresentedAsArmstrongFrontAndBackAcrossShoulder() {
        val instruction = MeasurementCatalog.definition(GarmentMeasurementKey.SHOULDER).instruction
        assertTrue(instruction.contains("عرض کامل دو سرشانه"))
        assertTrue(instruction.contains("Across Shoulder جلو و پشت"))
        assertTrue(instruction.contains("یکی نیست"))
    }

    @Test
    fun crossWidthInstructionsUseTheOneInchAboveMidArmholeLandmark() {
        val front = MeasurementCatalog.definition(GarmentMeasurementKey.FRONT_CROSS).instruction
        val back = MeasurementCatalog.definition(GarmentMeasurementKey.BACK_CROSS).instruction
        assertTrue(front.contains("۲٫۵۴ سانتی‌متر"))
        assertTrue(front.contains("وسط حلقه آستین جلو"))
        assertTrue(back.contains("۲٫۵۴ سانتی‌متر"))
        assertTrue(back.contains("وسط حلقه آستین پشت"))
        assertTrue(front.contains("بر ۲ تقسیم"))
        assertTrue(back.contains("بر ۲ تقسیم"))
        assertTrue(front.contains("خط مرکزی جلو دقیقاً وسط"))
        assertTrue(back.contains("خط مرکزی پشت دقیقاً وسط"))
    }

    @Test
    fun measurementParserAcceptsPersianDigitsAndDecimalSeparator() {
        assertEquals(123.5, parseMeasurementCentimeters("۱۲۳٫۵")!!, 0.0001)
        assertEquals(45.0, parseMeasurementCentimeters("۴۵")!!, 0.0001)
    }

    @Test
    fun measurementParserRejectsTextAndMalformedDecimals() {
        assertEquals(null, parseMeasurementCentimeters("۵۰ سانتی‌متر"))
        assertEquals(null, parseMeasurementCentimeters("abc50"))
        assertEquals(null, parseMeasurementCentimeters("12.3.4"))
        assertEquals(null, parseMeasurementCentimeters("501"))
    }

    @Test
    fun legacyMeasurementRecordsRemainReadableThroughDetailedValues() {
        val measurement = TailorMeasurement(
            id = 1L,
            customerId = 2L,
            measuredAt = 3L,
            bust = "۹۲٫۵",
            waist = "۷۴",
            hip = "۱۰۱",
            shoulder = "",
            sleeve = "",
            arm = "",
            neck = "",
            dressLength = "",
            notes = "",
            measurementValuesJson = """{"FRONT_FULL_LENGTH":41.5,"BACK_FULL_LENGTH":39.5}"""
        )

        assertEquals(92.5, measurement.detailedValues()[GarmentMeasurementKey.BUST]!!, 0.0001)
        assertEquals(74.0, measurement.detailedValues()[GarmentMeasurementKey.WAIST]!!, 0.0001)
        assertEquals(101.0, measurement.detailedValues()[GarmentMeasurementKey.HIP]!!, 0.0001)
        assertEquals(41.5, measurement.detailedValues()[GarmentMeasurementKey.FRONT_FULL_LENGTH]!!, 0.0001)
        assertEquals(39.5, measurement.detailedValues()[GarmentMeasurementKey.BACK_FULL_LENGTH]!!, 0.0001)
    }

    @Test
    fun measurementCatalogKeepsBodyGarmentAndLegacyKindsExplicitlySeparated() {
        assertEquals(67, MeasurementCatalog.fields.size)
        assertEquals(62, MeasurementCatalog.fields.count { it.kind == MeasurementValueKind.BODY })
        assertEquals(4, MeasurementCatalog.fields.count { it.kind == MeasurementValueKind.GARMENT })
        assertEquals(1, MeasurementCatalog.fields.count { it.kind == MeasurementValueKind.LEGACY })
    }

    @Test
    fun activeMeasurementEntryCatalogExcludesLegacyOnlyCombinedField() {
        assertTrue(MeasurementCatalog.entryFields.all { it.kind == MeasurementValueKind.BODY })
        assertFalse(MeasurementCatalog.entryFields.any {
            it.kind != MeasurementValueKind.BODY
        })
        listOf(
            GarmentMeasurementKey.HEM,
            GarmentMeasurementKey.SKIRT_LENGTH,
            GarmentMeasurementKey.DRESS_LENGTH,
            GarmentMeasurementKey.TRAIN_LENGTH
        ).forEach { key ->
            assertTrue(MeasurementCatalog.fields.single { it.key == key }.kind == MeasurementValueKind.GARMENT)
            assertFalse(MeasurementCatalog.entryFields.any { it.key == key })
        }
        assertTrue(MeasurementCatalog.fields.single {
            it.key == GarmentMeasurementKey.FRONT_CROSS_BACK
        }.kind == MeasurementValueKind.LEGACY)
    }

    @Test
    fun everyMeasurementKeyHasExactlyOneDefinition() {
        val keys = GarmentMeasurementKey.entries.toSet()
        val definedKeys = MeasurementCatalog.fields.map { it.key }

        assertEquals(keys, definedKeys.toSet())
        assertEquals(definedKeys.size, definedKeys.toSet().size)
    }

    @Test
    fun primaryGarmentGroupsAreOnlyWomenMenAndChildren() {
        assertEquals(
            setOf(GarmentGroup.WOMENS, GarmentGroup.MENS, GarmentGroup.KIDS),
            GarmentCatalog.categories.toSet()
        )
        assertEquals(GarmentGroup.KIDS, requireNotNull(GarmentCatalog.findById("f_formal_girl")).group)
        assertEquals(GarmentGroup.MENS, requireNotNull(GarmentCatalog.findById("t_kurdi_men")).group)
        assertEquals(GarmentGroup.MENS, requireNotNull(GarmentCatalog.findById("t_jafi")).group)
        assertTrue(GarmentCatalog.subcategories(GarmentGroup.WOMENS).contains("عروس"))
        assertTrue(GarmentCatalog.subcategories(GarmentGroup.WOMENS).contains("مجلسی"))
        assertTrue(GarmentCatalog.subcategories(GarmentGroup.WOMENS).contains("کردی و محلی"))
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
    fun shortsUseLegOpeningMeasurementsWithoutKneeOrAnkleCircumference() {
        listOf("w_shorts", "m_shorts").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs inseam", GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
            assertTrue("$id needs outseam", GarmentMeasurementKey.TROUSER_OUTSEAM in garment.measurementKeys)
            assertTrue("$id needs finished hem circumference", GarmentMeasurementKey.HEM in garment.measurementKeys)
            assertFalse("$id should not request knee circumference", GarmentMeasurementKey.KNEE in garment.measurementKeys)
            assertFalse("$id should not request ankle circumference", GarmentMeasurementKey.ANKLE in garment.measurementKeys)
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
        val kurdiMens = requireNotNull(GarmentCatalog.findById("t_kurdi_men"))
        listOf(
            GarmentMeasurementKey.TROUSER_OUTSEAM,
            GarmentMeasurementKey.TROUSER_INSEAM,
            GarmentMeasurementKey.CROTCH_DEPTH,
            GarmentMeasurementKey.THIGH
        ).forEach { key -> assertTrue(key in kurdiMens.measurementKeys) }
    }

    @Test
    fun mensTshirtUsesBasicUpperBodyMeasurements() {
        val tshirt = requireNotNull(GarmentCatalog.findById("m_tshirt"))
        listOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.SHOULDER,
            GarmentMeasurementKey.NECK,
            GarmentMeasurementKey.SLEEVE_LENGTH,
            GarmentMeasurementKey.UPPER_ARM,
            GarmentMeasurementKey.ARMHOLE,
            GarmentMeasurementKey.FRONT_BODICE_LENGTH,
            GarmentMeasurementKey.BACK_BODICE_LENGTH
        ).forEach { assertTrue(it in tshirt.measurementKeys) }
        assertFalse(GarmentMeasurementKey.WRIST in tshirt.measurementKeys)
        assertFalse(GarmentMeasurementKey.BUST_POINT_DISTANCE in tshirt.measurementKeys)
        assertFalse(GarmentMeasurementKey.BUST_HEIGHT in tshirt.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in tshirt.measurementKeys)
    }

    @Test
    fun mensCasualTopsUseConsistentBasicUpperBodyMeasurements() {
        listOf("m_tshirt", "m_polo", "m_hoodie", "m_sweatshirt", "m_sweater").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            listOf(
                GarmentMeasurementKey.BUST,
                GarmentMeasurementKey.WAIST,
                GarmentMeasurementKey.SHOULDER,
                GarmentMeasurementKey.NECK,
                GarmentMeasurementKey.SLEEVE_LENGTH,
                GarmentMeasurementKey.UPPER_ARM,
                GarmentMeasurementKey.ARMHOLE,
                GarmentMeasurementKey.FRONT_BODICE_LENGTH,
                GarmentMeasurementKey.BACK_BODICE_LENGTH
            ).forEach { assertTrue("$id should include $it", it in garment.measurementKeys) }
            assertFalse("$id should not request wrist circumference", GarmentMeasurementKey.WRIST in garment.measurementKeys)
            assertFalse("$id should not request bust-point distance", GarmentMeasurementKey.BUST_POINT_DISTANCE in garment.measurementKeys)
            assertFalse("$id should not request bust height", GarmentMeasurementKey.BUST_HEIGHT in garment.measurementKeys)
            assertFalse("$id should not request trouser inseam", GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
        }
    }

    @Test
    fun mensShirtsIncludeBodyLengthsAndCuffMeasurements() {
        listOf("m_shirt_formal", "m_shirt_casual", "m_shirt_short", "t_traditional_shirt").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            listOf(
                GarmentMeasurementKey.NECK,
                GarmentMeasurementKey.WRIST,
                GarmentMeasurementKey.ARMHOLE,
                GarmentMeasurementKey.FRONT_BODICE_LENGTH,
                GarmentMeasurementKey.BACK_BODICE_LENGTH
            ).forEach { assertTrue("$id should include $it", it in garment.measurementKeys) }
            assertFalse("$id should not request bust shaping", GarmentMeasurementKey.BUST_POINT_DISTANCE in garment.measurementKeys)
            assertFalse("$id should not request trouser inseam", GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
        }
    }

    @Test
    fun tailoredMenswearIncludesFrontAndBackLengthsWithoutBustDartMeasurements() {
        listOf("m_jacket", "m_coat", "m_raincoat", "m_suit", "m_three_piece", "m_work_uniform")
            .forEach { id ->
                val garment = requireNotNull(GarmentCatalog.findById(id))
                assertTrue(GarmentMeasurementKey.FRONT_BODICE_LENGTH in garment.measurementKeys)
                assertTrue(GarmentMeasurementKey.BACK_BODICE_LENGTH in garment.measurementKeys)
                assertTrue(GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
                assertFalse(GarmentMeasurementKey.BUST_POINT_DISTANCE in garment.measurementKeys)
                assertFalse(GarmentMeasurementKey.BUST_HEIGHT in garment.measurementKeys)
            }
        listOf("m_suit", "m_three_piece", "m_work_uniform").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in garment.measurementKeys)
        }
    }

    @Test
    fun womensTopsAndOuterwearUseGarmentAppropriateMeasurements() {
        listOf("w_blouse", "w_shirt", "w_tunic", "w_crop_top", "w_top", "w_tshirt")
            .forEach { id ->
                val garment = requireNotNull(GarmentCatalog.findById(id))
                assertTrue(GarmentMeasurementKey.WRIST in garment.measurementKeys)
                if (id in setOf("w_blouse", "w_shirt", "w_tunic")) {
                    assertTrue(GarmentMeasurementKey.BACK_NECK_WIDTH in garment.measurementKeys)
                    assertFalse(GarmentMeasurementKey.NECK in garment.measurementKeys)
                    assertFalse(GarmentMeasurementKey.ARMHOLE in garment.measurementKeys)
                    assertTrue(GarmentMeasurementKey.FRONT_BODICE_LENGTH in garment.measurementKeys)
                } else {
                    assertTrue(GarmentMeasurementKey.NECK in garment.measurementKeys)
                    assertTrue(GarmentMeasurementKey.ARMHOLE in garment.measurementKeys)
                }
                assertFalse(GarmentMeasurementKey.BUST_POINT_DISTANCE in garment.measurementKeys)
                assertFalse(GarmentMeasurementKey.BUST_HEIGHT in garment.measurementKeys)
            }

        val bodysuit = requireNotNull(GarmentCatalog.findById("w_bodysuit"))
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in bodysuit.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in bodysuit.measurementKeys)

        listOf(
            "w_manteau_simple", "w_manteau_coat", "w_manteau_abaya",
            "w_manteau_poncho", "w_manteau_open", "w_manteau_belted",
            "w_manteau_flared", "w_abaya", "w_poncho", "w_coat",
            "w_raincoat", "w_jacket"
        ).forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs hip circumference", GarmentMeasurementKey.HIP in garment.measurementKeys)
            assertTrue("$id needs finished length", GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
            assertFalse("$id is not a trouser garment",
                GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
        }
    }

    @Test
    fun localAndKurdishGarmentsUseComponentAppropriateMeasurements() {
        listOf("t_kurdi_women", "t_kurdi_gown", "t_kras", "t_faghiane",
            "t_azari", "t_qashqai", "t_baluchi", "t_local_dress").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue(GarmentMeasurementKey.BUST in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.HIP in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
        }

        val mensKurdi = requireNotNull(GarmentCatalog.findById("t_kurdi_men"))
        assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in mensKurdi.measurementKeys)
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in mensKurdi.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in mensKurdi.measurementKeys)
        listOf(
            GarmentMeasurementKey.NECK,
            GarmentMeasurementKey.ARMHOLE,
            GarmentMeasurementKey.WRIST,
            GarmentMeasurementKey.FRONT_BODICE_LENGTH,
            GarmentMeasurementKey.BACK_BODICE_LENGTH
        ).forEach { key -> assertTrue(key in mensKurdi.measurementKeys) }

        listOf("t_sakhmeh", "t_local_vest").forEach { id ->
            val vest = requireNotNull(GarmentCatalog.findById(id))
            assertTrue(GarmentMeasurementKey.BUST in vest.measurementKeys)
            assertTrue(GarmentMeasurementKey.ARMHOLE in vest.measurementKeys)
            assertFalse(GarmentMeasurementKey.SLEEVE_LENGTH in vest.measurementKeys)
        }

        val jafi = requireNotNull(GarmentCatalog.findById("t_jafi"))
        assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in jafi.measurementKeys)
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in jafi.measurementKeys)

        val traditionalShirt = requireNotNull(GarmentCatalog.findById("t_traditional_shirt"))
        assertTrue(GarmentMeasurementKey.NECK in traditionalShirt.measurementKeys)
        assertTrue(GarmentMeasurementKey.SLEEVE_LENGTH in traditionalShirt.measurementKeys)

        val traditionalSkirt = requireNotNull(GarmentCatalog.findById("t_traditional_skirt"))
        assertTrue(GarmentMeasurementKey.SKIRT_LENGTH in traditionalSkirt.measurementKeys)
        assertTrue(GarmentMeasurementKey.WAIST_TO_HIP in traditionalSkirt.measurementKeys)
    }

    @Test
    fun womensSkirtsDressesAndOnePieceGarmentsHaveDistinctProfiles() {
        listOf(
            "w_skirt_straight", "w_skirt_a_line", "w_skirt_circle",
            "w_skirt_pleated", "w_skirt_godet", "w_skirt_gathered", "w_skirt_pencil"
        ).forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertEquals(
                setOf(
                    GarmentMeasurementKey.WAIST,
                    GarmentMeasurementKey.HIP,
                    GarmentMeasurementKey.WAIST_TO_HIP,
                    GarmentMeasurementKey.SKIRT_LENGTH
                ),
                garment.measurementKeys
            )
        }

        listOf(
            "w_dress_short", "w_dress_long", "w_dress_straight", "w_dress_a_line",
            "w_dress_circle", "w_dress_gathered", "w_dress_doll", "w_dress_beach", "w_sundress"
        ).forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue(GarmentMeasurementKey.BUST in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.BUST_POINT_DISTANCE in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.BUST_HEIGHT in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.HIP in garment.measurementKeys)
            assertTrue(GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
            assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
        }

        val jumpsuit = requireNotNull(GarmentCatalog.findById("w_jumpsuit"))
        assertTrue(GarmentMeasurementKey.BUST_POINT_DISTANCE in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.HIP in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.TROUSER_OUTSEAM in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.KNEE in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.ANKLE in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in jumpsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in jumpsuit.measurementKeys)

        val playsuit = requireNotNull(GarmentCatalog.findById("w_playsuit"))
        assertTrue(GarmentMeasurementKey.BUST_POINT_DISTANCE in playsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.HIP in playsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in playsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.TROUSER_OUTSEAM in playsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in playsuit.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in playsuit.measurementKeys)
        assertFalse("a short playsuit must not request knee circumference",
            GarmentMeasurementKey.KNEE in playsuit.measurementKeys)
        assertFalse("a short playsuit must not request ankle circumference",
            GarmentMeasurementKey.ANKLE in playsuit.measurementKeys)
    }

    @Test
    fun womensFormalBridalCapeAndVeilProfilesKeepDistinctLengthRequirements() {
        listOf(
            "f_evening_simple", "f_evening_gown", "f_maxi", "f_princess",
            "f_mermaid", "f_bandeau", "f_sleeved", "f_engagement",
            "b_wedding", "b_mermaid", "b_princess", "b_civil"
        ).forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs waist-to-floor body length",
                GarmentMeasurementKey.WAIST_TO_FLOOR in garment.measurementKeys)
            assertTrue("$id needs finished dress length",
                GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
            assertTrue("$id needs bust shaping measurements",
                GarmentMeasurementKey.BUST_POINT_DISTANCE in garment.measurementKeys)
        }

        val trainDress = requireNotNull(GarmentCatalog.findById("f_train"))
        assertTrue(GarmentMeasurementKey.TRAIN_LENGTH in trainDress.measurementKeys)
        assertTrue(GarmentMeasurementKey.WAIST_TO_FLOOR in trainDress.measurementKeys)

        val cape = requireNotNull(GarmentCatalog.findById("b_cape"))
        assertEquals(
            setOf(
                GarmentMeasurementKey.HEIGHT,
                GarmentMeasurementKey.SHOULDER,
                GarmentMeasurementKey.DRESS_LENGTH
            ),
            cape.measurementKeys
        )
        val veil = requireNotNull(GarmentCatalog.findById("b_veil"))
        assertEquals(
            setOf(GarmentMeasurementKey.HEIGHT, GarmentMeasurementKey.DRESS_LENGTH),
            veil.measurementKeys
        )

        val girlsFormal = requireNotNull(GarmentCatalog.findById("f_formal_girl"))
        assertTrue(GarmentMeasurementKey.CHILD_HEIGHT in girlsFormal.measurementKeys)
        assertFalse(GarmentMeasurementKey.BUST_POINT_DISTANCE in girlsFormal.measurementKeys)
        assertFalse(GarmentMeasurementKey.WAIST_TO_FLOOR in girlsFormal.measurementKeys)
    }

    @Test
    fun specialGarmentModelsUseTheirOwnMeasurementProfiles() {
        val school = requireNotNull(GarmentCatalog.findById("s_school"))
        assertTrue(GarmentMeasurementKey.CHILD_HEIGHT in school.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in school.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in school.measurementKeys)

        val workwear = requireNotNull(GarmentCatalog.findById("s_workwear"))
        assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in workwear.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in workwear.measurementKeys)

        val medical = requireNotNull(GarmentCatalog.findById("s_medical"))
        assertTrue(GarmentMeasurementKey.SLEEVE_LENGTH in medical.measurementKeys)
        assertTrue(GarmentMeasurementKey.NECK in medical.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in medical.measurementKeys)
    }

    @Test
    fun measurementCatalogDefinesEveryKeyExactlyOnce() {
        val definedKeys = MeasurementCatalog.fields.map { it.key }
        assertEquals(GarmentMeasurementKey.entries.toSet(), definedKeys.toSet())
        assertEquals("measurement definitions must not be duplicated",
            definedKeys.size, definedKeys.toSet().size)
    }

    @Test
    fun customerMeasurementFieldsExcludeGarmentDimensionsAndLegacyKeys() {
        assertTrue(MeasurementCatalog.entryFields.all {
            it.kind == MeasurementValueKind.BODY
        })
        listOf(
            GarmentMeasurementKey.HEM,
            GarmentMeasurementKey.SKIRT_LENGTH,
            GarmentMeasurementKey.DRESS_LENGTH,
            GarmentMeasurementKey.TRAIN_LENGTH,
            GarmentMeasurementKey.FRONT_CROSS_BACK
        ).forEach { key ->
            assertFalse("$key must not be saved as a body measurement",
                MeasurementCatalog.entryFields.any { it.key == key })
        }
    }

    @Test
    fun everyGarmentMeasurementKeyResolvesToOneFieldDefinition() {
        GarmentCatalog.garments.forEach { garment ->
            val resolved = MeasurementCatalog.fieldsFor(garment)
            assertEquals("unresolved or duplicate fields for ${garment.id}",
                garment.measurementKeys.size, resolved.size)
            assertEquals(garment.measurementKeys, resolved.map { it.key }.toSet())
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
    fun childSchoolAndCoordinatedOutfitsIncludeCollarAndBodiceMeasurements() {
        listOf("k_school_uniform", "k_boy_suit", "k_pajamas").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs neck circumference", GarmentMeasurementKey.NECK in garment.measurementKeys)
            assertTrue("$id needs back bodice length",
                GarmentMeasurementKey.BACK_BODICE_LENGTH in garment.measurementKeys)
            assertTrue("$id needs armhole depth",
                GarmentMeasurementKey.ARMHOLE_DEPTH in garment.measurementKeys)
        }
    }

    @Test
    fun childUpperBodyProfilesIncludeBackLengthAndArmholeDepth() {
        listOf(
            "k_top_baby", "k_boy_shirt", "k_girl_dress",
            "k_bodysuit", "k_romper", "k_manteau"
        ).forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs child back bodice length",
                GarmentMeasurementKey.BACK_BODICE_LENGTH in garment.measurementKeys)
            assertTrue("$id needs child armhole depth",
                GarmentMeasurementKey.ARMHOLE_DEPTH in garment.measurementKeys)
        }
    }

    @Test
    fun childOnePieceSleepwearAndRomperDoNotAskForSeparateTrouserLegLengths() {
        listOf("k_romper", "k_sleepwear_baby").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs crotch depth", GarmentMeasurementKey.CROTCH_DEPTH in garment.measurementKeys)
            assertTrue("$id needs finished garment length", GarmentMeasurementKey.DRESS_LENGTH in garment.measurementKeys)
            assertFalse("$id must not ask for trouser inseam", GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
            assertFalse("$id must not ask for trouser outseam", GarmentMeasurementKey.TROUSER_OUTSEAM in garment.measurementKeys)
            assertFalse("$id must not ask for ankle circumference", GarmentMeasurementKey.ANKLE in garment.measurementKeys)
        }
    }

    @Test
    fun childFullLengthTrousersIncludeKneeAndAnkleCircumferences() {
        listOf("k_pants_baby", "k_trousers").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id needs knee circumference", GarmentMeasurementKey.KNEE in garment.measurementKeys)
            assertTrue("$id needs ankle circumference", GarmentMeasurementKey.ANKLE in garment.measurementKeys)
            assertTrue("$id needs inseam", GarmentMeasurementKey.TROUSER_INSEAM in garment.measurementKeys)
        }
    }

    @Test
    fun childShirtsDressesAndTwoPieceSleepwearHaveDistinctProfiles() {
        val shirt = requireNotNull(GarmentCatalog.findById("k_boy_shirt"))
        assertTrue(GarmentMeasurementKey.NECK in shirt.measurementKeys)
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in shirt.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in shirt.measurementKeys)

        val dress = requireNotNull(GarmentCatalog.findById("k_girl_dress"))
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in dress.measurementKeys)
        assertFalse(GarmentMeasurementKey.TROUSER_INSEAM in dress.measurementKeys)

        val pajamas = requireNotNull(GarmentCatalog.findById("k_pajamas"))
        assertTrue(GarmentMeasurementKey.DRESS_LENGTH in pajamas.measurementKeys)
        assertTrue(GarmentMeasurementKey.TROUSER_INSEAM in pajamas.measurementKeys)
        assertTrue(GarmentMeasurementKey.CROTCH_DEPTH in pajamas.measurementKeys)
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
    fun childBodyReferenceTableContainsOnlySuppliedAgesAndValidMeasurements() {
        assertEquals(listOf(2, 4, 6, 8, 10, 12), ChildSizingCatalog.bodyReferences.map { it.ageYears })
        assertTrue(ChildSizingCatalog.bodyReferences.all {
            listOf(it.bustCm, it.waistCm, it.hipCm, it.backBodiceLengthCm,
                it.armholeDepthCm, it.headCircumferenceCm).all { value -> value > 0.0 }
        })
        assertEquals(null, ChildSizingCatalog.bodyReferenceForAge(14))
    }

    @Test
    fun childEaseMustStayWithinGarmentSpecificRange() {
        assertEquals(62.0, ChildSizingCatalog.finishedBustReference(
            58.0, ChildEaseGarmentType.EVERYDAY_TOP, 4.0
        )!!, 0.0001)
        assertEquals(null, ChildSizingCatalog.finishedBustReference(
            58.0, ChildEaseGarmentType.EVERYDAY_TOP, 12.0
        ))
    }

    @Test
    fun childQuickFabricEstimatesAreSeparateFromBodyMeasurements() {
        assertEquals(0.70, ChildFabricReferenceCatalog.quickEstimate("trousers", 6)!!, 0.0001)
        assertEquals(1.80, ChildFabricReferenceCatalog.quickEstimate("pajama_set", 14)!!, 0.0001)
        assertEquals(null, ChildFabricReferenceCatalog.quickEstimate("trousers", 5))
        assertEquals(150.0, ChildFabricReferenceCatalog.REFERENCE_FABRIC_WIDTH_CM, 0.0001)
    }

    @Test
    fun classicChildFabricFormulaRejectsInvalidInputs() {
        assertEquals(1.4, ChildFabricReferenceCatalog.classicEstimateMeters(
            60.0, 60.0, 30.0, 150.0
        )!!, 0.0001)
        assertEquals(null, ChildFabricReferenceCatalog.classicEstimateMeters(
            60.0, 60.0, 30.0, 0.0
        ))
    }

    @Test
    fun childFabricAdjustmentAndSeamReferenceRangesAreComplete() {
        assertEquals(FabricAdjustmentType.entries.toSet(),
            ChildFabricReferenceCatalog.adjustmentPercentByType.keys)
        assertEquals(ChildFabricType.entries.toSet(),
            ChildFabricReferenceCatalog.shrinkagePercentByFabric.keys)
        assertEquals(SeamAllowancePart.entries.toSet(),
            ChildFabricReferenceCatalog.seamAllowanceCm.keys)
    }


    @Test
    fun blouseAdapterKeepsItsExplicitTwentyNineRequiredInputs() {
        val expected = setOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.BACK_NECK_WIDTH,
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
            GarmentMeasurementKey.FRONT_BODICE_LENGTH,
            GarmentMeasurementKey.FRONT_FULL_LENGTH,
            GarmentMeasurementKey.BACK_FULL_LENGTH,
            GarmentMeasurementKey.WAIST_TO_HIP,
            GarmentMeasurementKey.SLEEVE_LENGTH,
            GarmentMeasurementKey.UPPER_ARM,
            GarmentMeasurementKey.WRIST
        )
        val reportedMissing = CustomerPatternDraftAdapter.missingMeasurements(emptyMap())
        assertEquals(expected.size, reportedMissing.size)
        assertEquals(expected, reportedMissing.toSet())
        assertFalse(GarmentMeasurementKey.DRESS_LENGTH in expected)
    }

    @Test
    fun pairedLeftAndRightMeasurementsAreIndependentActiveBodyFields() {
        val pairedKeys = listOf(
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
        assertEquals(pairedKeys.size, pairedKeys.toSet().size)
        pairedKeys.forEach { key ->
            assertTrue("$key must have a catalog definition", MeasurementCatalog.fields.any { it.key == key })
            assertTrue("$key must be available for new body records", MeasurementCatalog.entryFields.any { it.key == key })
            assertEquals(MeasurementValueKind.BODY, MeasurementCatalog.definition(key).kind)
        }
    }

    @Test
    fun pairedSideMeasurementsKeepDifferentValuesInHistoryJson() {
        val left = GarmentMeasurementKey.SIDE_LENGTH_LEFT
        val right = GarmentMeasurementKey.SIDE_LENGTH_RIGHT
        val measurement = TailorMeasurement(
            id = 10L,
            customerId = 20L,
            measuredAt = 30L,
            bust = "",
            waist = "",
            hip = "",
            shoulder = "",
            sleeve = "",
            arm = "",
            neck = "",
            dressLength = "",
            notes = "",
            measurementValuesJson = """{"$left":41.2,"$right":43.8}"""
        )
        val values = measurement.detailedValues()
        assertEquals(41.2, values[left]!!, 0.0001)
        assertEquals(43.8, values[right]!!, 0.0001)
        assertFalse(values[left] == values[right])
    }

}
