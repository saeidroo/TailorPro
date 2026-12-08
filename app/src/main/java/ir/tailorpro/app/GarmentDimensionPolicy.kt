package ir.tailorpro.app

/**
 * سیاست اندازه‌های قابل تغییرِ خود لباس؛ این داده‌ها اندازه بدن مشتری نیستند.
 *
 * فقط ویژگی‌هایی که در پروفایل همان مدل ثبت شده‌اند باید کنترل «نرمال / دلخواه» داشته باشند.
 * پروفایل‌ها تا زمان تعیین مقدار نرمال معتبر برای هر مدل، عمداً خالی می‌مانند.
 */
enum class GarmentDimensionMode {
    NORMAL,
    CUSTOM
}

data class GarmentDimensionRule(
    val key: GarmentMeasurementKey,
    val normalValueCm: Double? = null,
    val customAllowed: Boolean = true
)

data class GarmentDimensionProfile(
    val garmentId: String,
    val rules: Map<GarmentMeasurementKey, GarmentDimensionRule>
) {
    val isVisible: Boolean get() = rules.isNotEmpty()
}

data class GarmentDimensionResolution(
    val valueCm: Double?,
    val error: String? = null
) {
    val isValid: Boolean get() = valueCm != null && error == null
}

/**
 * اعتبارسنجی و حل انتخاب اندازه نرمال/دلخواه برای یک مدل مشخص.
 *
 * این لایه مستقل از UI است؛ UI فقط وقتی profile.isVisible باشد بخش انتخاب را نشان می‌دهد.
 */
object GarmentDimensionPolicy {

    /**
     * فقط مدل‌هایی که پس از بررسی، گزینه‌های متغیر و مقدار نرمال معتبر دارند
     * در این فهرست ثبت می‌شوند. خالی‌بودن فعلی عمدی است و باعث مخفی‌ماندن بخش در UI می‌شود.
     */
    private val profiles: Map<String, Map<GarmentMeasurementKey, GarmentDimensionRule>> = emptyMap()

    fun profileFor(garment: GarmentDefinition): GarmentDimensionProfile {
        val profile = GarmentDimensionProfile(
            garmentId = garment.id,
            rules = profiles[garment.id].orEmpty()
        )
        return if (validateProfile(garment, profile).isEmpty()) {
            profile
        } else {
            GarmentDimensionProfile(garment.id, emptyMap())
        }
    }

    fun defaultMode(rule: GarmentDimensionRule): GarmentDimensionMode =
        if (rule.normalValueCm != null && rule.normalValueCm.isFinite() &&
            rule.normalValueCm > 0.0 && rule.normalValueCm <= 500.0
        ) {
            GarmentDimensionMode.NORMAL
        } else if (rule.customAllowed) {
            GarmentDimensionMode.CUSTOM
        } else {
            GarmentDimensionMode.NORMAL
        }

    fun validateProfile(
        garment: GarmentDefinition,
        profile: GarmentDimensionProfile
    ): List<String> {
        val errors = mutableListOf<String>()
        if (profile.garmentId != garment.id) {
            errors += "پروفایل اندازه به مدل لباس دیگری تعلق دارد."
        }
        profile.rules.forEach { (key, rule) ->
            if (key != rule.key) {
                errors += "کلید قانون اندازه با کلید نقشه یکسان نیست: $key"
            }
            if (key !in garment.measurementKeys) {
                errors += "ویژگی «${key.label}» در اندازه‌های این مدل تعریف نشده است."
            }
            if (MeasurementCatalog.definition(key).kind != MeasurementValueKind.GARMENT) {
                errors += "ویژگی «${key.label}» اندازه بدن است و نمی‌تواند گزینه اندازه لباس باشد."
            }
            rule.normalValueCm?.let { value ->
                if (!value.isFinite() || value <= 0.0 || value > 500.0) {
                    errors += "مقدار نرمال «${key.label}» باید بین صفر و ۵۰۰ سانتی‌متر باشد."
                }
            }
            val hasValidNormal = rule.normalValueCm?.let {
                it.isFinite() && it > 0.0 && it <= 500.0
            } == true
            if (!hasValidNormal && !rule.customAllowed) {
                errors += "برای «${key.label}» نه مقدار نرمال معتبر تعریف شده و نه ورود دلخواه مجاز است."
            }
        }
        return errors
    }

    /**
     * مقادیر نهایی فرم را می‌سازد؛ اندازه‌های بدنِ خام دست‌نخورده می‌مانند
     * و فقط کلیدهای صریحاً موجود در پروفایل لباس جایگزین می‌شوند.
     */
    fun resolveValues(
        rules: Map<GarmentMeasurementKey, GarmentDimensionRule>,
        modes: Map<GarmentMeasurementKey, GarmentDimensionMode>,
        enteredValuesCm: Map<GarmentMeasurementKey, Double>
    ): Map<GarmentMeasurementKey, Double> {
        val resolvedValues = enteredValuesCm.toMutableMap()
        rules.forEach { (key, rule) ->
            resolvedValues.remove(key)
            val mode = modes[key] ?: defaultMode(rule)
            val result = resolve(rule, mode, enteredValuesCm[key])
            if (result.isValid) resolvedValues[key] = requireNotNull(result.valueCm)
        }
        return resolvedValues
    }

    fun resolve(
        rule: GarmentDimensionRule,
        mode: GarmentDimensionMode,
        customValueCm: Double? = null
    ): GarmentDimensionResolution = when (mode) {
        GarmentDimensionMode.NORMAL -> {
            val normal = rule.normalValueCm
            if (normal != null && normal.isFinite() && normal > 0.0 && normal <= 500.0) {
                GarmentDimensionResolution(normal)
            } else {
                GarmentDimensionResolution(null, "مقدار نرمال این ویژگی هنوز برای مدل تعیین نشده است.")
            }
        }
        GarmentDimensionMode.CUSTOM -> {
            when {
                !rule.customAllowed ->
                    GarmentDimensionResolution(null, "برای این ویژگی اندازه دلخواه مجاز نیست.")
                customValueCm == null || !customValueCm.isFinite() ||
                    customValueCm <= 0.0 || customValueCm > 500.0 ->
                    GarmentDimensionResolution(null, "اندازه دلخواه باید عددی بین صفر و ۵۰۰ سانتی‌متر باشد.")
                else -> GarmentDimensionResolution(customValueCm)
            }
        }
    }
}
