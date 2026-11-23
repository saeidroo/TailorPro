package ir.tailorpro.app

/**
 * Explicit bridge from a customer's saved centimetre measurements to the native
 * preliminary blouse block. Catalog membership alone does not imply that a
 * production-approved pattern exists.
 */
object CustomerPatternDraftAdapter {
    private val requiredKeys = setOf(
        GarmentMeasurementKey.BUST,
        GarmentMeasurementKey.WAIST,
        GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.SHOULDER,
        GarmentMeasurementKey.BACK_BODICE_LENGTH,
        GarmentMeasurementKey.SLEEVE_LENGTH,
        GarmentMeasurementKey.UPPER_ARM,
        GarmentMeasurementKey.WRIST
    )

    fun missingMeasurements(valuesCm: Map<GarmentMeasurementKey, Double>): List<GarmentMeasurementKey> =
        requiredKeys.filter { key ->
            val value = valuesCm[key]
            value == null || !value.isFinite() || value !in 1.0..500.0
        }.sortedBy { it.ordinal }

    fun draft(
        garmentId: String,
        savedMeasurement: TailorMeasurement,
        garmentLengthCm: Double,
        revision: Int = 1,
        bustEaseCm: Double = 6.0,
        seamAllowanceCm: Double = 1.0
    ): TailorPatternDocument {
        require(garmentId in SUPPORTED_GARMENT_IDS) {
            "این اتصال فعلاً فقط برای بلوز، شومیز و تونیک پایه فعال است."
        }
        require(garmentLengthCm.isFinite() && garmentLengthCm in 1.0..500.0) {
            "قد نهایی لباس باید جداگانه و بر حسب سانتی‌متر مشخص شود."
        }
        val values = savedMeasurement.detailedValues() +
            (GarmentMeasurementKey.DRESS_LENGTH to garmentLengthCm)
        val missing = missingMeasurements(values)
        require(missing.isEmpty()) {
            "اندازه‌های لازم برای الگوسازی ثبت نشده‌اند: " +
                missing.joinToString("، ") { it.label }
        }
        return PatternDraftingEngine.draftBasicBlouse(
            garmentId = garmentId,
            measurementsCm = values,
            revision = revision,
            bustEaseCm = bustEaseCm,
            seamAllowanceCm = seamAllowanceCm
        )
    }

    val SUPPORTED_GARMENT_IDS = setOf("w_blouse", "w_shirt", "w_tunic")
}
