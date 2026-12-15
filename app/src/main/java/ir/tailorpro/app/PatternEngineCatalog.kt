package ir.tailorpro.app

/**
 * اتصال صریح و محافظه‌کارانهٔ مدل‌های کاتالوگ TailorPro به مدل‌های موجود در موتور رسم.
 * نام مشابه یا اندازهٔ پیش‌فرض به‌تنهایی مجوز اتصال ایجاد نمی‌کند.
 */
data class PatternEngineProfile(
    val engineModel: String,
    val measurementMap: Map<String, GarmentMeasurementKey>
) {
    val requiredMeasurementKeys: Set<GarmentMeasurementKey> = measurementMap.values.toSet()
}

object PatternEngineCatalog {
    private fun map(vararg pairs: Pair<String, GarmentMeasurementKey>) = linkedMapOf(*pairs)

    private val waistHipLength = map(
        "waist" to GarmentMeasurementKey.WAIST,
        "hip" to GarmentMeasurementKey.HIP,
        "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
    )
    private val trouser = map(
        "waist" to GarmentMeasurementKey.WAIST,
        "hip" to GarmentMeasurementKey.HIP,
        "rise" to GarmentMeasurementKey.CROTCH_DEPTH,
        "inseam" to GarmentMeasurementKey.TROUSER_INSEAM,
        "hem" to GarmentMeasurementKey.HEM
    )
    private val tailoredTop = map(
        "bust" to GarmentMeasurementKey.BUST,
        "waist" to GarmentMeasurementKey.WAIST,
        "hip" to GarmentMeasurementKey.HIP,
        "shoulder" to GarmentMeasurementKey.SHOULDER,
        "back" to GarmentMeasurementKey.BACK_BODICE_LENGTH,
        "sleeve" to GarmentMeasurementKey.SLEEVE_LENGTH,
        "arm" to GarmentMeasurementKey.UPPER_ARM,
        "wrist" to GarmentMeasurementKey.WRIST,
        "len" to GarmentMeasurementKey.DRESS_LENGTH
    )

    private val jumpsuitBodice = tailoredTop - "len"
    private val sleevelessTop = tailoredTop - setOf("sleeve", "arm", "wrist")

    private val profiles = mapOf(
        "w_skirt_straight" to PatternEngineProfile("دامن راسته", waistHipLength),
        "w_skirt_a_line" to PatternEngineProfile("دامن A-line", waistHipLength),
        "w_skirt_circle" to PatternEngineProfile("دامن کلوش (کامل)", waistHipLength),
        "w_skirt_pleated" to PatternEngineProfile("دامن چین‌دار", waistHipLength),
        "w_trousers_straight" to PatternEngineProfile("شلوار ساده (پارچه‌ای)", trouser),
        "w_trousers_slim" to PatternEngineProfile("شلوار پاچه‌تنگ", trouser),
        "w_trousers_wide" to PatternEngineProfile("شلوار پاچه‌گشاد", trouser),
        "w_trousers_baggy" to PatternEngineProfile("شلوار بگی (گشاد)", trouser),
        "w_trousers_flare" to PatternEngineProfile("شلوار دمپا", trouser),
        "w_jeans" to PatternEngineProfile("شلوار جین", trouser),
        "w_shorts" to PatternEngineProfile("شلوارک (شورت)", trouser),
        "m_trousers" to PatternEngineProfile("شلوار کلاسیک مردانه", trouser),
        "m_jeans" to PatternEngineProfile("شلوار جین مردانه", trouser),
        "m_baggy" to PatternEngineProfile("شلوار بگی (گشاد)", trouser),
        "m_shorts" to PatternEngineProfile("شلوارک (شورت)", trouser),
        "m_chino" to PatternEngineProfile("شلوار ساده (پارچه‌ای)", trouser),
        "m_suit" to PatternEngineProfile("کت‌وشلوار مردانه", tailoredTop + trouser),
        "m_three_piece" to PatternEngineProfile("کت‌وشلوار سه‌تکه", tailoredTop + trouser),
        "m_work_uniform" to PatternEngineProfile("لباس کار", tailoredTop + trouser),
        "k_boy_suit" to PatternEngineProfile("کت‌وشلوار پسرانه", tailoredTop + trouser),
        "k_school_uniform" to PatternEngineProfile("لباس فرم مدرسه", tailoredTop + trouser),
        "k_pajamas" to PatternEngineProfile("لباس خواب کودک", tailoredTop + trouser),
        "w_bodysuit" to PatternEngineProfile("بادی زنانه", tailoredTop + map("rise" to GarmentMeasurementKey.CROTCH_DEPTH)),
        "k_bodysuit" to PatternEngineProfile("بادی نوزاد", tailoredTop + map("rise" to GarmentMeasurementKey.CROTCH_DEPTH)),
        "k_romper" to PatternEngineProfile("سرهمی نوزاد", tailoredTop + map(
            "rise" to GarmentMeasurementKey.CROTCH_DEPTH,
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "k_sleepwear_baby" to PatternEngineProfile("لباس خواب نوزاد", tailoredTop + map(
            "rise" to GarmentMeasurementKey.CROTCH_DEPTH,
            "inseam" to GarmentMeasurementKey.SKIRT_LENGTH,
            "hem" to GarmentMeasurementKey.HEM
        )),
        "w_jumpsuit" to PatternEngineProfile("سرهمی زنانه", jumpsuitBodice + trouser),
        "w_playsuit" to PatternEngineProfile("اورال شورت زنانه", jumpsuitBodice + trouser),
        "m_shirt_formal" to PatternEngineProfile("پیراهن مردانه", tailoredTop),
        "m_shirt_casual" to PatternEngineProfile("پیراهن مردانه", tailoredTop),
        "m_shirt_short" to PatternEngineProfile("پیراهن آستین‌کوتاه مردانه", tailoredTop),
        "k_boy_shirt" to PatternEngineProfile("پیراهن پسرانه", tailoredTop),
        "t_traditional_shirt" to PatternEngineProfile("پیراهن سنتی", tailoredTop),
        "t_kurdi_men" to PatternEngineProfile("لباس کردی مردانه", tailoredTop + trouser),
        "t_kurdi_women" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "t_kurdi_gown" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "t_faghiane" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "t_azari" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "t_qashqai" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "t_baluchi" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "t_local_dress" to PatternEngineProfile("لباس محلی زنانه (تقریبی)", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "k_trousers" to PatternEngineProfile("شلوار بچگانه", trouser),
        "k_pants_baby" to PatternEngineProfile("شلوار نوزادی", trouser),
        "k_skirt" to PatternEngineProfile("دامن دخترانه", waistHipLength),
        "w_manteau_simple" to PatternEngineProfile("مانتو ساده (بدون یقه)", tailoredTop),
        "w_manteau_coat" to PatternEngineProfile("مانتو یقه‌دار", tailoredTop),
        "w_jacket" to PatternEngineProfile("کت زنانه", tailoredTop),
        "m_jacket" to PatternEngineProfile("کت مردانه (یقهٔ برگردان)", tailoredTop),
        "m_coat" to PatternEngineProfile("پالتو مردانه", tailoredTop),
        "k_hat" to PatternEngineProfile("کلاه نوزاد", map("head" to GarmentMeasurementKey.HEAD_CIRCUMFERENCE)),
        "k_mittens" to PatternEngineProfile("دستکش نوزاد", map(
            "hand" to GarmentMeasurementKey.PALM_CIRCUMFERENCE,
            "wrist" to GarmentMeasurementKey.WRIST
        )),
        "k_bib" to PatternEngineProfile("پیش‌بند", map(
            "neck" to GarmentMeasurementKey.NECK,
            "len" to GarmentMeasurementKey.DRESS_LENGTH
        )),
        "b_cape" to PatternEngineProfile("شنل عروس", map(
            "shoulder" to GarmentMeasurementKey.SHOULDER,
            "len" to GarmentMeasurementKey.DRESS_LENGTH
        )),

        "f_evening_simple" to PatternEngineProfile("لباس مجلسی ساده", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_evening_gown" to PatternEngineProfile("لباس شب", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_maxi" to PatternEngineProfile("لباس ماکسی", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_princess" to PatternEngineProfile("لباس پرنسسی", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_mermaid" to PatternEngineProfile("لباس ماهی", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_train" to PatternEngineProfile("لباس دنباله‌دار", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_bandeau" to PatternEngineProfile("لباس دکلته", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_sleeved" to PatternEngineProfile("لباس مجلسی آستین‌دار", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_engagement" to PatternEngineProfile("لباس نامزدی", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "f_formal_girl" to PatternEngineProfile("پیراهن مجلسی دخترانه", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "b_wedding" to PatternEngineProfile("لباس عروس", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "b_mermaid" to PatternEngineProfile("لباس عروس ماهی", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "b_princess" to PatternEngineProfile("لباس عروس پرنسسی", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),
        "b_civil" to PatternEngineProfile("لباس فرمالیته", sleevelessTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH,
            "train" to GarmentMeasurementKey.TRAIN_LENGTH
        )),

        "s_sportswear" to PatternEngineProfile("ست ورزشی", tailoredTop + trouser),
        "s_gym_set" to PatternEngineProfile("ست باشگاهی", tailoredTop + trouser),
        "s_pajamas" to PatternEngineProfile("لباس خواب و راحتی", tailoredTop + trouser),
        "s_robe" to PatternEngineProfile("روبدوشامبر", tailoredTop),
        "s_maternity" to PatternEngineProfile("لباس بارداری", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "s_plus_size" to PatternEngineProfile("لباس سایز بزرگ", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "s_uniform" to PatternEngineProfile("لباس فرم اداری", tailoredTop + trouser),
        "s_school" to PatternEngineProfile("لباس مدرسه", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "s_workwear" to PatternEngineProfile("لباس کار", tailoredTop + trouser),
        "s_chef" to PatternEngineProfile("لباس آشپزی", tailoredTop),
        "s_medical" to PatternEngineProfile("روپوش پزشکی", tailoredTop),
        "s_costume" to PatternEngineProfile("لباس نمایش و تئاتر", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "s_dance" to PatternEngineProfile("لباس رقص", tailoredTop + map(
            "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
        )),
        "s_religious" to PatternEngineProfile("لباس مذهبی و پوشش بلند", tailoredTop),
        "s_chador" to PatternEngineProfile("چادر", map(
            "shoulder" to GarmentMeasurementKey.SHOULDER,
            "len" to GarmentMeasurementKey.DRESS_LENGTH
        )),
        "b_veil" to PatternEngineProfile("تور عروس", map("len" to GarmentMeasurementKey.DRESS_LENGTH))
    )


    private val onePieceLength = map(
        "skirtLen" to GarmentMeasurementKey.SKIRT_LENGTH
    )
private fun inferredProfile(garment: GarmentDefinition): PatternEngineProfile? {
        val id = garment.id
        val text = (garment.name + " " + garment.subcategory).lowercase()
        val group = garment.group
        val isSkirt = id.contains("skirt") || text.contains("دامن")
        val isTrouser = id.contains("trouser") || id.contains("jeans") ||
            id.contains("chino") || id.contains("jogger") || id.contains("shorts") ||
            id == "t_jafi" || text.contains("شلوار")
        val isOnePiece = id.contains("dress") || id.contains("sundress") ||
            id.contains("jumpsuit") || id.contains("playsuit") || id.contains("romper") ||
            id.contains("sleepwear") ||
            id in setOf("t_kurdi_women", "t_kurdi_gown", "t_kras", "t_faghiane",
                "t_azari", "t_qashqai", "t_baluchi", "t_local_dress",
                "s_robe", "s_maternity", "s_plus_size", "s_costume", "s_dance",
                "s_religious", "s_chador") ||
            (!id.contains("shirt") && text.contains("پیراهن")) || text.contains("سارافون") || text.contains("سرهمی") ||
            text.contains("اورال") || text.contains("جامپسوت")
        val isOuterwear = id.contains("manteau") || id.contains("abaya") ||
            id.contains("coat") || id.contains("raincoat") || id.contains("jacket") ||
            id.contains("poncho") || text.contains("مانتو") || text.contains("پالتو") ||
            text.contains("کت ") || text.contains("کت‌") || text.contains("بارانی")
        val has = garment.measurementKeys
        // مدل‌های بدون آستین و لباس کودک ممکن است اندازهٔ آستین نداشته باشند؛
        // در این حالت فقط اندازه‌های واقعاً موجود را به پروفایل بالاتنه می‌فرستیم.
        val upperMap = if (has.containsAll(tailoredTop.values)) tailoredTop else sleevelessTop
        val profile = when {
            // کت، مانتو و پالتو باید پیش از لباس یک‌تکه تشخیص داده شوند؛
            // عنوان زیرگروه «لباس بیرونی» نباید آن‌ها را به پیراهن تبدیل کند.
            isOuterwear -> PatternEngineProfile(
                when (group) {
                    GarmentGroup.MENS -> "کت مردانه (یقهٔ برگردان)"
                    GarmentGroup.KIDS -> "مانتو دخترانه"
                    else -> "مانتو ساده (بدون یقه)"
                }, upperMap
            )
            isSkirt -> PatternEngineProfile(
                if (id.contains("circle") || id.contains("godet")) "دامن کلوش (کامل)" else "دامن راسته",
                waistHipLength
            )
            isTrouser -> PatternEngineProfile(
                when (group) {
                    GarmentGroup.KIDS -> "شلوار بچگانه"
                    GarmentGroup.MENS -> "شلوار کلاسیک مردانه"
                    else -> "شلوار ساده (پارچه‌ای)"
                }, trouser
            )
            isOnePiece -> PatternEngineProfile(
                when (group) {
                    GarmentGroup.KIDS -> "پیراهن دخترانه"
                    else -> "پیراهن بلند"
                }, upperMap + onePieceLength
            )
            !has.contains(GarmentMeasurementKey.SLEEVE_LENGTH) ->
                PatternEngineProfile("بلوز دکمه‌دار بی‌آستین", upperMap)
            group == GarmentGroup.MENS -> PatternEngineProfile("پیراهن مردانه", upperMap)
            group == GarmentGroup.KIDS -> PatternEngineProfile("بلوز دخترانه", upperMap)
            else -> PatternEngineProfile("بلوز ساده", upperMap)
        }
        return profile.takeIf { has.containsAll(it.requiredMeasurementKeys) }
    }

    fun profileFor(garment: GarmentDefinition): PatternEngineProfile? =
        profiles[garment.id]?.takeIf { garment.measurementKeys.containsAll(it.requiredMeasurementKeys) }
            ?: inferredProfile(garment)

    /** فقط ورودی‌های صریحاً نگاشت‌شده را می‌فرستد؛ هیچ مقدار پیش‌فرضی جای اندازهٔ مشتری نمی‌نشیند. */
    fun mapMeasurements(
        garment: GarmentDefinition,
        values: Map<GarmentMeasurementKey, Double>
    ): Map<String, Double>? {
        val profile = profileFor(garment) ?: return null
        val result = linkedMapOf<String, Double>()
        profile.measurementMap.forEach { (engineKey, sourceKey) ->
            val value = values[sourceKey] ?: return null
            if (!value.isFinite() || value <= 0.0 || value > 500.0) return null
            result[engineKey] = value
        }
        return result
    }
}
