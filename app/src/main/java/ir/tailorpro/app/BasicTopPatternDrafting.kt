package ir.tailorpro.app

/**
 * Backwards-compatible input facade for the canonical native blouse drafting engine.
 * No independent geometry formulas live here: all supported tops are drafted by
 * PatternDraftingEngine so the app cannot silently produce two different blocks.
 * All inputs and generated coordinates are centimetres.
 */
data class BasicTopDraftMeasurementsCm(
    val bust: Double,
    val waist: Double,
    val shoulder: Double,
    val backLength: Double,
    val garmentLength: Double,
    val sleeveLength: Double,
    val upperArm: Double,
    val wrist: Double,
    val hip: Double,
    val waistToHip: Double? = null,
    val ease: Double = 8.0
) {
    fun validate(): List<String> = buildList {
        val values = listOf(
            bust, waist, shoulder, backLength, garmentLength,
            sleeveLength, upperArm, wrist, hip
        )
        if (waistToHip == null || !waistToHip.isFinite() || waistToHip !in 5.0..35.0) {
            add("فاصله عمودی کمر تا باسن باید با متر و بر حسب سانتی‌متر ثبت شود.")
        }
        if (values.any { !it.isFinite() || it <= 0.0 } || !ease.isFinite() || ease < 0.0) {
            add("اندازه‌های بدن باید معتبر و مثبت باشند و آزادی لباس نمی‌تواند منفی باشد.")
        }
        if (bust !in 50.0..200.0 || waist !in 40.0..200.0 ||
            shoulder !in 20.0..80.0 || backLength !in 20.0..80.0 ||
            garmentLength !in 25.0..160.0 || sleeveLength !in 5.0..100.0 ||
            upperArm !in 10.0..80.0 || wrist !in 8.0..50.0 ||
            hip !in 50.0..220.0 || ease !in 0.0..40.0) {
            add("یک یا چند اندازه خارج از محدوده قابل پشتیبانی این بلوک است.")
        }
        if (waistToHip != null && waistToHip.isFinite() &&
            garmentLength <= backLength + waistToHip) {
            add("قد لباس باید از خط باسنِ اندازه‌گیری‌شده پایین‌تر باشد.")
        }
        if (hip < waist * 0.85) add("اندازه باسن نسبت به کمر ناسازگار است.")
        if (wrist > upperArm) add("دور مچ نباید از دور بازو بزرگ‌تر باشد.")
    }
}

object BasicTopPatternDrafting {
    const val DESIGN_VERSION = "basic-top-facade-native-1"

    fun draft(
        garmentId: String,
        measurements: BasicTopDraftMeasurementsCm,
        revision: Int = 1,
        seamAllowanceCm: Double = 1.0
    ): TailorPatternDocument {
        require(garmentId in SUPPORTED_GARMENT_IDS) {
            "این اتصال فقط برای بلوز، شومیز و تونیک پایه فعال است."
        }
        val errors = measurements.validate()
        require(errors.isEmpty()) { errors.joinToString("؛ ") }
        val m = measurements
        return PatternDraftingEngine.draftBasicBlouse(
            garmentId = garmentId,
            measurementsCm = mapOf(
                GarmentMeasurementKey.BUST to m.bust,
                GarmentMeasurementKey.WAIST to m.waist,
                GarmentMeasurementKey.HIP to m.hip,
                GarmentMeasurementKey.WAIST_TO_HIP to requireNotNull(m.waistToHip),
                GarmentMeasurementKey.SHOULDER to m.shoulder,
                GarmentMeasurementKey.BACK_BODICE_LENGTH to m.backLength,
                GarmentMeasurementKey.FRONT_BODICE_LENGTH to (m.backLength + 2.0),
                GarmentMeasurementKey.SLEEVE_LENGTH to m.sleeveLength,
                GarmentMeasurementKey.UPPER_ARM to m.upperArm,
                GarmentMeasurementKey.WRIST to m.wrist,
                GarmentMeasurementKey.DRESS_LENGTH to m.garmentLength
            ),
            revision = revision,
            bustEaseCm = m.ease,
            seamAllowanceCm = seamAllowanceCm
        )
    }

    val SUPPORTED_GARMENT_IDS = PatternDraftingEngine.SUPPORTED_GARMENT_IDS
}
