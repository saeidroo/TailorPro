package ir.tailorpro.app

/**
 * ورودی قدیمی و ناقص؛ برای سازگاری خواندن نگه داشته شده است.
 * این ساختار همه اندازه‌های لازم برای بلوک پایه را ندارد و نباید مستقیماً
 * به موتور هندسه وصل شود. همه مقادیر بر حسب سانتی‌متر هستند.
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
    const val DESIGN_VERSION = "basic-top-facade-native-2"

    /**
     * مسیر قدیمی عمداً از تولید الگو خودداری می‌کند؛ چون DTO آن اندازه‌های
     * اختصاصی لازم برای ترسیم بالاتنه را ندارد. هیچ مقدار حدسی ساخته نمی‌شود.
     */
    @Deprecated(
        message = "از overload دارای measurementsCm یا CustomerPatternDraftAdapter استفاده کنید.",
        replaceWith = ReplaceWith("draft(garmentId, measurementsCm, garmentLengthCm, revision, bustEaseCm, seamAllowanceCm)")
    )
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

        val available = mapOf(
            GarmentMeasurementKey.BUST to measurements.bust,
            GarmentMeasurementKey.WAIST to measurements.waist,
            GarmentMeasurementKey.HIP to measurements.hip,
            GarmentMeasurementKey.WAIST_TO_HIP to requireNotNull(measurements.waistToHip),
            GarmentMeasurementKey.SLEEVE_LENGTH to measurements.sleeveLength,
            GarmentMeasurementKey.UPPER_ARM to measurements.upperArm,
            GarmentMeasurementKey.WRIST to measurements.wrist
        )
        val missing = CustomerPatternDraftAdapter.missingMeasurements(available)
        throw IllegalArgumentException(
            "این ورودی قدیمی برای ترسیم الگو کامل نیست؛ اندازه‌های واقعی زیر لازم‌اند: " +
                missing.joinToString("، ") { it.label } +
                ". از مسیر ثبت کامل اندازه‌های مشتری استفاده کنید."
        )
    }

    /** مسیر معتبر: فقط اندازه‌های کامل و واقعی ثبت‌شده به آداپتر اصلی سپرده می‌شوند. */
    fun draft(
        garmentId: String,
        measurementsCm: Map<GarmentMeasurementKey, Double>,
        garmentLengthCm: Double,
        revision: Int = 1,
        bustEaseCm: Double = 6.0,
        seamAllowanceCm: Double = 1.0
    ): TailorPatternDocument = CustomerPatternDraftAdapter.draft(
        garmentId = garmentId,
        measurementsCm = measurementsCm,
        garmentLengthCm = garmentLengthCm,
        revision = revision,
        bustEaseCm = bustEaseCm,
        seamAllowanceCm = seamAllowanceCm
    )

    val SUPPORTED_GARMENT_IDS = PatternDraftingEngine.SUPPORTED_GARMENT_IDS
}
