package ir.tailorpro.app

/**
 * Explicit bridge from saved/customer-entered centimetre measurements to the native
 * preliminary blouse block. Catalog membership alone does not imply production approval.
 */
object CustomerPatternDraftAdapter {
    // The current drafting engine produces a symmetric half-block and cannot
    // resolve side-specific observations into separate pattern geometry.
    private val unsupportedSideSpecificKeys = setOf(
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

    private val requiredKeys = setOf(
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

    /**
     * تاریخچه ورودی از دیتابیس از جدید به قدیم مرتب است.
     * هر کلید از تازه‌ترین جلسه‌ای گرفته می‌شود که آن اندازه را ثبت کرده؛
     * اندازه‌های ثبت‌نشده در جلسه جدید، از جلسات قبلی حفظ می‌شوند.
     */
    @Deprecated(
        message = "برای ورودی پیش‌فرض الگوسازی از latestSessionBodyValues استفاده کنید؛ ادغام چند جلسه فقط با انتخاب صریح کاربر مجاز است.",
        replaceWith = ReplaceWith("latestSessionBodyValues(newestFirst)")
    )
    fun mergeHistory(newestFirst: List<Map<GarmentMeasurementKey, Double>>): Map<GarmentMeasurementKey, Double> =
        buildMap {
            newestFirst.asReversed().forEach { sessionValues ->
                sessionValues
                    .filter { (key, value) ->
                        MeasurementCatalog.definition(key).kind == MeasurementValueKind.BODY &&
                            value.isFinite() && value > 0.0 && value <= 500.0
                    }
                    .forEach { (key, value) -> put(key, value) }
            }
        }

    /**
     * فقط آخرین جلسه را برای الگوسازی برمی‌گرداند؛ داده جلسه‌های قدیمی‌تر
     * نباید بی‌اطلاع کاربر با اندازه‌های جلسه جدید ترکیب شوند.
     * ورودی از دیتابیس با ترتیب newestFirst دریافت می‌شود.
     */
    fun latestSessionBodyValues(newestFirst: List<Map<GarmentMeasurementKey, Double>>): Map<GarmentMeasurementKey, Double> =
        newestFirst.firstOrNull().orEmpty().filter { (key, value) ->
            MeasurementCatalog.definition(key).kind == MeasurementValueKind.BODY &&
                value.isFinite() && value > 0.0 && value <= 500.0
        }

    fun missingMeasurements(valuesCm: Map<GarmentMeasurementKey, Double>): List<GarmentMeasurementKey> =
        requiredKeys.filter { key ->
            val value = valuesCm[key]
            value == null || !value.isFinite() ||
                when (key) {
                    GarmentMeasurementKey.WAIST_TO_HIP -> value !in 5.0..35.0
                    GarmentMeasurementKey.FRONT_CROSS,
                    GarmentMeasurementKey.BACK_CROSS -> value !in 18.0..60.0
                    GarmentMeasurementKey.BACK_NECK_WIDTH -> value !in 4.0..15.0
                    GarmentMeasurementKey.FRONT_ACROSS_SHOULDER,
                    GarmentMeasurementKey.BACK_ACROSS_SHOULDER -> value !in 15.0..35.0
                    GarmentMeasurementKey.FRONT_SHOULDER_SLOPE,
                    GarmentMeasurementKey.BACK_SHOULDER_SLOPE -> value !in 30.0..55.0
                    GarmentMeasurementKey.SHOULDER_LENGTH -> value !in 7.0..20.0
                    GarmentMeasurementKey.FRONT_BUST_ARC,
                    GarmentMeasurementKey.BACK_ARC -> value !in 15.0..40.0
                    GarmentMeasurementKey.FRONT_BUST_DEPTH -> value !in 15.0..40.0
                    GarmentMeasurementKey.FRONT_BUST_SPAN -> value !in 5.0..20.0
                    GarmentMeasurementKey.FRONT_WAIST_ARC,
                    GarmentMeasurementKey.BACK_WAIST_ARC -> value !in 10.0..35.0
                    GarmentMeasurementKey.FRONT_DART_PLACEMENT,
                    GarmentMeasurementKey.BACK_DART_PLACEMENT -> value !in 5.0..25.0
                    GarmentMeasurementKey.FRONT_STRAP -> value !in 25.0..55.0
                    GarmentMeasurementKey.SIDE_LENGTH -> value !in 10.0..35.0
                    else -> value !in 1.0..500.0
                }
        }.sortedBy { it.ordinal }

    fun draft(
        garmentId: String,
        savedMeasurement: TailorMeasurement,
        garmentLengthCm: Double,
        revision: Int = 1,
        bustEaseCm: Double = 6.0,
        seamAllowanceCm: Double = 1.0
    ): TailorPatternDocument = draft(
        garmentId = garmentId,
        measurementsCm = savedMeasurement.detailedValues(),
        garmentLengthCm = garmentLengthCm,
        revision = revision,
        bustEaseCm = bustEaseCm,
        seamAllowanceCm = seamAllowanceCm
    )

    fun draft(
        garmentId: String,
        measurementsCm: Map<GarmentMeasurementKey, Double>,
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
        val unsupportedSideValues = measurementsCm.keys
            .filter { it in unsupportedSideSpecificKeys }
            .sortedBy { it.ordinal }
        require(unsupportedSideValues.isEmpty()) {
            "الگوی فعلی هندسه نامتقارن چپ و راست را پشتیبانی نمی‌کند؛ اندازه‌های سمت‌دار " +
                "نباید نادیده گرفته شوند: " +
                unsupportedSideValues.joinToString("، ") { it.label }
        }
        val values = measurementsCm + (GarmentMeasurementKey.DRESS_LENGTH to garmentLengthCm)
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
