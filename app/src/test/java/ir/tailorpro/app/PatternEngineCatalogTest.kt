package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternEngineCatalogTest {

    @Test
    fun supportedSkirtProfileMapsOnlyItsOwnMeasurements() {
        val garment = requireNotNull(GarmentCatalog.findById("w_skirt_circle"))
        val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
        assertEquals("دامن کلوش (کامل)", profile.engineModel)

        val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
            garment,
            mapOf(
                GarmentMeasurementKey.WAIST to 72.0,
                GarmentMeasurementKey.HIP to 96.0,
                GarmentMeasurementKey.SKIRT_LENGTH to 85.0
            )
        ))
        assertEquals(mapOf("waist" to 72.0, "hip" to 96.0, "skirtLen" to 85.0), mapped)
    }

    @Test
    fun trouserProfileDoesNotInventMissingMeasurements() {
        val garment = requireNotNull(GarmentCatalog.findById("m_trousers"))
        val missingInseam = mapOf(
            GarmentMeasurementKey.WAIST to 84.0,
            GarmentMeasurementKey.HIP to 100.0,
            GarmentMeasurementKey.CROTCH_DEPTH to 27.0,
            GarmentMeasurementKey.HEM to 22.0
        )
        assertNull(PatternEngineCatalog.mapMeasurements(garment, missingInseam))
    }

    @Test
    fun jumpsuitAndPlaysuitUseCombinedBodiceAndTrouserEngineInputs() {
        val cases = mapOf(
            "w_jumpsuit" to "سرهمی زنانه",
            "w_playsuit" to "اورال شورت زنانه"
        )
        cases.forEach { (id, engineModel) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals(engineModel, profile.engineModel)
            assertTrue(profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.CROTCH_DEPTH))
            assertTrue(profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.TROUSER_INSEAM))
            val values = profile.requiredMeasurementKeys.associateWith { 80.0 }
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, values))
            assertTrue(mapped.keys.containsAll(setOf("bust", "back", "rise", "inseam", "hem")))
            assertTrue("A trouser one-piece must not request unused dress/skirt lengths",
                "skirtLen" !in mapped && "len" !in mapped)
        }
    }

    @Test
    fun childSuitSchoolUniformAndPajamasMapSeparateUpperAndLowerPieces() {
        val cases = mapOf(
            "k_boy_suit" to "کت‌وشلوار پسرانه",
            "k_school_uniform" to "لباس فرم مدرسه",
            "k_pajamas" to "لباس خواب کودک"
        )
        cases.forEach { (id, expectedModel) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals(expectedModel, profile.engineModel)
            assertTrue(profile.requiredMeasurementKeys.containsAll(setOf(
                GarmentMeasurementKey.BUST,
                GarmentMeasurementKey.SHOULDER,
                GarmentMeasurementKey.SLEEVE_LENGTH,
                GarmentMeasurementKey.TROUSER_INSEAM,
                GarmentMeasurementKey.CROTCH_DEPTH,
                GarmentMeasurementKey.HEM
            )))
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
                garment,
                profile.requiredMeasurementKeys.associateWith { 60.0 }
            ))
            assertTrue(mapped.keys.containsAll(setOf(
                "bust", "shoulder", "sleeve", "len", "rise", "inseam", "hem"
            )))
        }
    }

    @Test
    fun mensSuitAndThreePieceMapJacketAndTrouserMeasurements() {
        val cases = mapOf(
            "m_suit" to "کت‌وشلوار مردانه",
            "m_three_piece" to "کت‌وشلوار سه‌تکه"
        )
        cases.forEach { (id, expectedModel) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals(expectedModel, profile.engineModel)
            assertTrue(profile.requiredMeasurementKeys.containsAll(setOf(
                GarmentMeasurementKey.BUST,
                GarmentMeasurementKey.SHOULDER,
                GarmentMeasurementKey.SLEEVE_LENGTH,
                GarmentMeasurementKey.TROUSER_INSEAM,
                GarmentMeasurementKey.CROTCH_DEPTH,
                GarmentMeasurementKey.HEM
            )))
            val values = profile.requiredMeasurementKeys.associateWith { 90.0 }
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, values))
            assertTrue(mapped.keys.containsAll(setOf(
                "bust", "shoulder", "sleeve", "len", "rise", "inseam", "hem"
            )))
        }
    }

    @Test
    fun infantRomperAndSleepwearUseDedicatedOnePieceEngineModels() {
        val cases = mapOf(
            "k_romper" to "سرهمی نوزاد",
            "k_sleepwear_baby" to "لباس خواب نوزاد"
        )
        cases.forEach { (id, expectedModel) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals(expectedModel, profile.engineModel)
            assertTrue(profile.requiredMeasurementKeys.containsAll(setOf(
                GarmentMeasurementKey.CROTCH_DEPTH,
                GarmentMeasurementKey.DRESS_LENGTH
            )))
            val values = profile.requiredMeasurementKeys.associateWith { 55.0 }
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, values))
            assertTrue(mapped.keys.containsAll(setOf("bust", "back", "rise", "len")))
        }
        val romper = requireNotNull(PatternEngineCatalog.mapMeasurements(
            requireNotNull(GarmentCatalog.findById("k_romper")),
            PatternEngineCatalog.profileFor(requireNotNull(GarmentCatalog.findById("k_romper")))!!
                .requiredMeasurementKeys.associateWith { 45.0 }
        ))
        assertTrue("Romper needs its short-leg length", "skirtLen" in romper)
        val sleepwearProfile = requireNotNull(PatternEngineCatalog.profileFor(
            requireNotNull(GarmentCatalog.findById("k_sleepwear_baby"))
        ))
        assertTrue(sleepwearProfile.requiredMeasurementKeys.containsAll(setOf(
            GarmentMeasurementKey.SKIRT_LENGTH, GarmentMeasurementKey.HEM
        )))
        val sleepwearMapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
            requireNotNull(GarmentCatalog.findById("k_sleepwear_baby")),
            sleepwearProfile.requiredMeasurementKeys.associateWith { 45.0 }
        ))
        assertEquals(45.0, sleepwearMapped["inseam"])
    }

    @Test
    fun womenAndInfantBodysuitsMapBodiceAndCrotchMeasurements() {
        val cases = mapOf(
            "w_bodysuit" to "بادی زنانه",
            "k_bodysuit" to "بادی نوزاد"
        )
        cases.forEach { (id, engineModel) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals(engineModel, profile.engineModel)
            assertTrue(profile.requiredMeasurementKeys.containsAll(setOf(
                GarmentMeasurementKey.BUST,
                GarmentMeasurementKey.BACK_BODICE_LENGTH,
                GarmentMeasurementKey.CROTCH_DEPTH
            )))
            val values = profile.requiredMeasurementKeys.associateWith { 70.0 }
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, values))
            assertTrue(mapped.keys.containsAll(setOf("bust", "back", "rise")))
        }
    }

    @Test
    fun nativeBlouseModelsUseTheirDedicatedDraftAdapterInsteadOfLegacyJavascriptProfiles() {
        assertEquals(
            setOf("w_blouse", "w_shirt", "w_tunic"),
            CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS
        )
        CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS.forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue(
                "$id must expose all inputs consumed by its native drafting adapter",
                garment.measurementKeys.containsAll(
                    CustomerPatternDraftAdapter.missingMeasurements(emptyMap()).toSet()
                )
            )
            assertNull(PatternEngineCatalog.profileFor(garment))
        }
    }

    @Test
    fun onePieceProfileMapsHipRequiredByTheJavascriptDressBlock() {
        val garment = requireNotNull(GarmentCatalog.findById("w_dress_long"))
        val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
        assertTrue(profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.HIP))

        val values = profile.requiredMeasurementKeys.associateWith { key ->
            if (key == GarmentMeasurementKey.HIP) 102.0 else 70.0
        }
        val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, values))
        assertEquals(102.0, mapped["hip"])
        assertTrue("Sleeved dress blocks require sleeve length",
            profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.SLEEVE_LENGTH))
        assertTrue("Sleeved dress blocks require upper-arm circumference",
            profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.UPPER_ARM))
        assertTrue("Sleeved dress blocks require wrist circumference",
            profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.WRIST))
        assertTrue(mapped.keys.containsAll(setOf("sleeve", "arm", "wrist")))
    }

    @Test
    fun ambiguousShirtNamesAndCottonTrousersResolveToTheirCorrectEngineBlocks() {
        val expected = mapOf(
            "m_shirt_formal" to "پیراهن مردانه",
            "m_shirt_casual" to "پیراهن مردانه",
            "m_shirt_short" to "پیراهن آستین‌کوتاه مردانه",
            "m_chino" to "شلوار ساده (پارچه‌ای)",
            "k_boy_shirt" to "پیراهن پسرانه",
            "t_traditional_shirt" to "پیراهن سنتی"
        )
        expected.forEach { (id, engineModel) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals("$id engine model", engineModel, profile.engineModel)
            val sourceValues = profile.requiredMeasurementKeys.associateWith { 70.0 }
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, sourceValues))
            assertEquals("$id must map every engine input",
                profile.measurementMap.keys, mapped.keys)
        }
    }

    @Test
    fun traditionalRegionalOutfitsMapToSeparateGarmentPieces() {
        val womenSets = listOf(
            "t_kurdi_women", "t_kurdi_gown", "t_faghiane",
            "t_azari", "t_qashqai", "t_baluchi", "t_local_dress"
        )
        womenSets.forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals("لباس محلی زنانه (تقریبی)", profile.engineModel)
            assertTrue(profile.requiredMeasurementKeys.containsAll(setOf(
                GarmentMeasurementKey.BUST,
                GarmentMeasurementKey.SLEEVE_LENGTH,
                GarmentMeasurementKey.SKIRT_LENGTH
            )))
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
                garment, profile.requiredMeasurementKeys.associateWith { 75.0 }
            ))
            assertTrue(mapped.keys.containsAll(setOf("bust", "sleeve", "skirtLen")))
        }

        val mens = requireNotNull(GarmentCatalog.findById("t_kurdi_men"))
        val mensProfile = requireNotNull(PatternEngineCatalog.profileFor(mens))
        assertEquals("لباس کردی مردانه", mensProfile.engineModel)
        assertTrue(mensProfile.requiredMeasurementKeys.containsAll(setOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.TROUSER_INSEAM,
            GarmentMeasurementKey.CROTCH_DEPTH
        )))
        val mensMapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
            mens, mensProfile.requiredMeasurementKeys.associateWith { 85.0 }
        ))
        assertTrue(mensMapped.keys.containsAll(setOf("bust", "inseam", "rise", "hem")))
    }

    @Test
    fun everyWearableCatalogGarmentHasEitherLegacyOrDedicatedNativePatternSupport() {
        val nativeIds = CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS
        val unsupported = GarmentCatalog.garments
            .filter { it.id !in nativeIds && PatternEngineCatalog.profileFor(it) == null }
            .map { "${it.id}: ${it.name}" }
        val incorrectlyRoutedNative = nativeIds.filter { id ->
            PatternEngineCatalog.profileFor(requireNotNull(GarmentCatalog.findById(id))) != null
        }
        System.err.println("UNSUPPORTED_PATTERN_GARMENTS=${unsupported.joinToString("|")}")
        assertTrue("Garments without either pattern engine: ${unsupported.joinToString()}", unsupported.isEmpty())
        assertTrue("Native-only garments must not be routed through the legacy profile map: ${incorrectlyRoutedNative.joinToString()}",
            incorrectlyRoutedNative.isEmpty())
    }

    @Test
    fun outerwearMustNotBeMisclassifiedAsOnePieceDress() {
        listOf("w_manteau_simple", "w_manteau_coat", "m_jacket", "m_coat", "k_coat").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertTrue("$id must use an upper-body outerwear profile",
                profile.engineModel.contains("مانتو") || profile.engineModel.contains("کت") || profile.engineModel.contains("پالتو"))
        }
    }

    @Test
    fun onePieceGarmentsMustKeepSeparateBodiceAndSkirtLengths() {
        listOf("w_dress_long", "k_girl_dress").forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertTrue("$id needs dress length",
                profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.DRESS_LENGTH))
            assertTrue("$id needs skirt/leg length",
                profile.requiredMeasurementKeys.contains(GarmentMeasurementKey.SKIRT_LENGTH))
        }
    }

    @Test
    fun everyAccessoryHasDedicatedEngineMeasurements() {
        data class AccessoryCase(
            val engineModel: String,
            val sourceValues: Map<GarmentMeasurementKey, Double>,
            val engineValues: Map<String, Double>
        )
        val cases = mapOf(
            "k_hat" to AccessoryCase(
                "کلاه نوزاد",
                mapOf(GarmentMeasurementKey.HEAD_CIRCUMFERENCE to 48.0),
                mapOf("head" to 48.0)
            ),
            "k_mittens" to AccessoryCase(
                "دستکش نوزاد",
                mapOf(
                    GarmentMeasurementKey.PALM_CIRCUMFERENCE to 14.0,
                    GarmentMeasurementKey.WRIST to 11.0
                ),
                mapOf("hand" to 14.0, "wrist" to 11.0)
            ),
            "k_bib" to AccessoryCase(
                "پیش‌بند",
                mapOf(
                    GarmentMeasurementKey.NECK to 26.0,
                    GarmentMeasurementKey.DRESS_LENGTH to 24.0
                ),
                mapOf("neck" to 26.0, "len" to 24.0)
            ),
            "b_cape" to AccessoryCase(
                "شنل عروس",
                mapOf(
                    GarmentMeasurementKey.SHOULDER to 38.0,
                    GarmentMeasurementKey.DRESS_LENGTH to 90.0
                ),
                mapOf("shoulder" to 38.0, "len" to 90.0)
            ),
            "b_veil" to AccessoryCase(
                "تور عروس",
                mapOf(GarmentMeasurementKey.DRESS_LENGTH to 120.0),
                mapOf("len" to 120.0)
            )
        )
        cases.forEach { (id, expected) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals("$id engine model", expected.engineModel, profile.engineModel)
            assertEquals("$id measurement mapping", expected.engineValues,
                PatternEngineCatalog.mapMeasurements(garment, expected.sourceValues))
        }
    }

    @Test
    fun formalAndBridalGarmentsMapBodiceSkirtAndTrainMeasurements() {
        val sleevelessIds = listOf(
            "f_evening_simple", "f_evening_gown", "f_maxi", "f_princess",
            "f_mermaid", "f_train", "f_bandeau", "f_engagement",
            "f_formal_girl", "b_wedding", "b_mermaid", "b_princess", "b_civil"
        )
        sleevelessIds.forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertTrue("$id must map skirt length", GarmentMeasurementKey.SKIRT_LENGTH in profile.requiredMeasurementKeys)
            assertTrue("$id must map train length", GarmentMeasurementKey.TRAIN_LENGTH in profile.requiredMeasurementKeys)
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
                garment, profile.requiredMeasurementKeys.associateWith { 95.0 }
            ))
            assertTrue("$id mapped bodice/skirt/train", mapped.keys.containsAll(
                setOf("bust", "shoulder", "len", "skirtLen", "train")
            ))
        }
        val sleeved = requireNotNull(GarmentCatalog.findById("f_sleeved"))
        val sleevedProfile = requireNotNull(PatternEngineCatalog.profileFor(sleeved))
        assertTrue(GarmentMeasurementKey.SLEEVE_LENGTH in sleevedProfile.requiredMeasurementKeys)
        val sleevedMap = requireNotNull(PatternEngineCatalog.mapMeasurements(
            sleeved, sleevedProfile.requiredMeasurementKeys.associateWith { 95.0 }
        ))
        assertTrue(setOf("sleeve", "arm", "wrist").all { it in sleevedMap })
    }

    @Test
    fun specialPurposeGarmentsHaveDedicatedGeneratorsAndMeasurementMappings() {
        val cases = mapOf(
            "s_sportswear" to "ست ورزشی",
            "s_gym_set" to "ست باشگاهی",
            "s_pajamas" to "لباس خواب و راحتی",
            "s_robe" to "روبدوشامبر",
            "s_maternity" to "لباس بارداری",
            "s_plus_size" to "لباس سایز بزرگ",
            "s_uniform" to "لباس فرم اداری",
            "s_school" to "لباس مدرسه",
            "s_workwear" to "لباس کار",
            "s_chef" to "لباس آشپزی",
            "s_medical" to "روپوش پزشکی",
            "s_costume" to "لباس نمایش و تئاتر",
            "s_dance" to "لباس رقص",
            "s_religious" to "لباس مذهبی و پوشش بلند",
            "s_chador" to "چادر"
        )
        cases.forEach { (id, engineName) ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertEquals(engineName, profile.engineModel)
            assertTrue("$id source measurements cover profile",
                garment.measurementKeys.containsAll(profile.requiredMeasurementKeys))
            val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
                garment, profile.requiredMeasurementKeys.associateWith { 100.0 }
            ))
            assertTrue("$id maps to engine inputs", mapped.isNotEmpty())
        }
    }

    @Test
    fun allFormalAndBridalDressProfilesRetainTrainLengthInTheirMeasurementCatalog() {
        val ids = listOf(
            "f_evening_simple", "f_evening_gown", "f_maxi", "f_princess",
            "f_mermaid", "f_train", "f_bandeau", "f_sleeved", "f_engagement",
            "f_formal_girl", "b_wedding", "b_mermaid", "b_princess", "b_civil"
        )
        ids.forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            assertTrue("$id must expose skirt length",
                GarmentMeasurementKey.SKIRT_LENGTH in garment.measurementKeys)
            assertTrue("$id must expose train length",
                GarmentMeasurementKey.TRAIN_LENGTH in garment.measurementKeys)
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertTrue("$id must map skirt length",
                GarmentMeasurementKey.SKIRT_LENGTH in profile.requiredMeasurementKeys)
            assertTrue("$id must map train length",
                GarmentMeasurementKey.TRAIN_LENGTH in profile.requiredMeasurementKeys)
        }
    }

    @Test
    fun mensWorkUniformUsesTheCombinedWorkwearGenerator() {
        val garment = requireNotNull(GarmentCatalog.findById("m_work_uniform"))
        val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
        assertEquals("لباس کار", profile.engineModel)
        assertTrue(profile.requiredMeasurementKeys.containsAll(setOf(
            GarmentMeasurementKey.SLEEVE_LENGTH,
            GarmentMeasurementKey.TROUSER_INSEAM,
            GarmentMeasurementKey.CROTCH_DEPTH
        )))
        val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(
            garment, profile.requiredMeasurementKeys.associateWith { 100.0 }
        ))
        assertTrue(mapped.keys.containsAll(setOf("sleeve", "rise", "inseam", "hem")))
    }

    @Test
    fun everyCatalogGarmentHasACompleteMappingForItsAssignedPatternEngine() {
        val nativeIds = CustomerPatternDraftAdapter.SUPPORTED_GARMENT_IDS
        GarmentCatalog.garments.forEach { garment ->
            if (garment.id in nativeIds) {
                assertTrue(
                    "${garment.id} native measurement contract is incomplete",
                    garment.measurementKeys.containsAll(
                        CustomerPatternDraftAdapter.missingMeasurements(emptyMap()).toSet()
                    )
                )
                assertNull(PatternEngineCatalog.profileFor(garment))
            } else {
                val profile = requireNotNull(PatternEngineCatalog.profileFor(garment)) {
                    "${garment.id} (${garment.name}) has no usable pattern profile"
                }
                assertTrue("${garment.id} profile asks for unlisted measurements",
                    garment.measurementKeys.containsAll(profile.requiredMeasurementKeys))
                val values = profile.requiredMeasurementKeys.associateWith { 100.0 }
                val mapped = requireNotNull(PatternEngineCatalog.mapMeasurements(garment, values)) {
                    "${garment.id} could not map its required measurements"
                }
                assertTrue("${garment.id} produced no engine inputs", mapped.isNotEmpty())
                assertTrue("${garment.id} produced invalid cm values",
                    mapped.values.all { it.isFinite() && it > 0.0 && it <= 500.0 })
            }
        }
    }

    @Test
    fun everyDeclaredProfileHasAllSourceMeasurementsInItsGarmentCatalog() {
        val ids = listOf(
            "w_skirt_straight", "w_skirt_a_line", "w_skirt_circle", "w_skirt_pleated",
            "w_trousers_straight", "w_trousers_slim", "w_trousers_wide", "w_trousers_baggy",
            "w_trousers_flare", "w_jeans", "w_shorts", "m_trousers", "m_jeans",
            "m_baggy", "m_shorts", "k_trousers", "k_pants_baby", "k_skirt",
            "w_manteau_simple", "w_manteau_coat", "w_jacket", "m_jacket", "m_coat"
        )
        ids.forEach { id ->
            val garment = requireNotNull(GarmentCatalog.findById(id))
            val profile = requireNotNull(PatternEngineCatalog.profileFor(garment))
            assertTrue("$id must map only available catalog measurements",
                garment.measurementKeys.containsAll(profile.requiredMeasurementKeys))
        }
    }
}
