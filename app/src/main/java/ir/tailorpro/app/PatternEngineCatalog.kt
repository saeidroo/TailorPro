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
        "shoulder" to GarmentMeasurementKey.SHOULDER,
        "back" to GarmentMeasurementKey.BACK_BODICE_LENGTH,
        "sleeve" to GarmentMeasurementKey.SLEEVE_LENGTH,
        "arm" to GarmentMeasurementKey.UPPER_ARM,
        "wrist" to GarmentMeasurementKey.WRIST,
        "len" to GarmentMeasurementKey.DRESS_LENGTH
    )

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
        "k_trousers" to PatternEngineProfile("شلوار بچگانه", trouser),
        "k_pants_baby" to PatternEngineProfile("شلوار نوزادی", trouser),
        "k_skirt" to PatternEngineProfile("دامن دخترانه", waistHipLength),
        "w_manteau_simple" to PatternEngineProfile("مانتو ساده (بدون یقه)", tailoredTop),
        "w_manteau_coat" to PatternEngineProfile("مانتو یقه‌دار", tailoredTop),
        "w_jacket" to PatternEngineProfile("کت زنانه", tailoredTop),
        "m_jacket" to PatternEngineProfile("کت مردانه (یقهٔ برگردان)", tailoredTop),
        "m_coat" to PatternEngineProfile("پالتو مردانه", tailoredTop)
    )

    fun profileFor(garment: GarmentDefinition): PatternEngineProfile? {
        val profile = profiles[garment.id] ?: return null
        return profile.takeIf { garment.measurementKeys.containsAll(it.requiredMeasurementKeys) }
    }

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
