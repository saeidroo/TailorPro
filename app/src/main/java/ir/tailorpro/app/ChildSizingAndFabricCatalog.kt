package ir.tailorpro.app

/**
 * داده‌های مرجع کودک و تخمین متراژ.
 *
 * مقادیر این کاتالوگ از داده‌های ارسالی کاربر وارد شده‌اند؛
 * تا زمان تطبیق با الگوهای نمونه‌دوزی‌شده، مرجع آموزشی/تخمینی‌اند نه استاندارد قطعی.
 */
enum class SizingReferenceStatus {
    USER_SUPPLIED_UNVERIFIED,
    STANDARD_VERIFIED
}

data class ChildBodySizeReference(
    val ageYears: Int,
    val bustCm: Double,
    val waistCm: Double,
    val hipCm: Double,
    val backBodiceLengthCm: Double,
    val armholeDepthCm: Double,
    val headCircumferenceCm: Double,
    val referenceStatus: SizingReferenceStatus = SizingReferenceStatus.USER_SUPPLIED_UNVERIFIED,
    val sourceStandardId: String? = null
) {
    /**
     * داده فقط وقتی برای سفارش «سایز استاندارد» قابل استفاده است که
     * وضعیت تأییدشده و شناسه دقیق منبع استاندارد داشته باشد.
     */
    val eligibleForStandardSizing: Boolean
        get() = referenceStatus == SizingReferenceStatus.STANDARD_VERIFIED &&
            !sourceStandardId.isNullOrBlank()
}

data class ChildGarmentFabricEstimate(
    val garmentKey: String,
    val ageYears: Int,
    val metersAt150CmWidth: Double
)

data class NumericRange(val minimum: Double, val maximum: Double) {
    fun contains(value: Double): Boolean = value in minimum..maximum
}

enum class ChildEaseGarmentType {
    FITTED_STRETCH_TOP,
    EVERYDAY_TOP,
    HOODIE_OR_LIGHT_JACKET,
    WINTER_COAT
}

enum class FabricAdjustmentType {
    PATTERN_MATCHING,
    BIAS_CUT,
    NAP_OR_DIRECTIONAL_PILE,
    GATHERS_OR_DECORATION,
    NARROW_WIDTH_EXTRA,
    SAFETY_BUFFER
}

enum class ChildFabricType {
    COTTON,
    UNPREWASHED_COTTON,
    LINEN,
    JERSEY
}

enum class SeamAllowancePart {
    SIDE_SEAMS,
    SHOULDER_SEAMS,
    NECK_AND_ARMHOLE,
    HEM,
    ELASTIC_WAIST
}

object ChildSizingCatalog {
    val bodyReferences = listOf(
        ChildBodySizeReference(2, 53.0, 51.0, 53.0, 23.0, 11.5, 49.5),
        ChildBodySizeReference(4, 58.5, 53.5, 61.0, 25.5, 12.5, 50.5),
        ChildBodySizeReference(6, 63.5, 56.0, 66.0, 28.0, 13.5, 51.0),
        ChildBodySizeReference(8, 68.5, 58.5, 71.0, 30.5, 14.5, 52.0),
        ChildBodySizeReference(10, 73.5, 61.0, 76.0, 33.0, 15.5, 53.0),
        ChildBodySizeReference(12, 78.5, 63.5, 81.0, 35.5, 16.5, 54.0)
    )

    /** بازیابی داده تاریخی/آموزشی؛ به‌تنهایی به معنی سایز استاندارد نیست. */
    fun bodyReferenceForAge(ageYears: Int): ChildBodySizeReference? =
        bodyReferences.firstOrNull { it.ageYears == ageYears }

    /** فقط داده‌های دارای منبع استاندارد مشخص و تأییدشده را برای دوخت استاندارد برمی‌گرداند. */
    fun standardBodyReferenceForAge(ageYears: Int): ChildBodySizeReference? =
        bodyReferences.firstOrNull {
            it.ageYears == ageYears && it.eligibleForStandardSizing
        }

    /**
     * دامنه‌های فعلی آزادی، داده پیشنهادی/آموزشی قبلی‌اند و مرجع استاندارد نیستند.
     * تا زمان تطبیق با منبع روش و نمونه‌دوزی، نباید به‌عنوان آزادی قطعی سایز استاندارد استفاده شوند.
     */
    val easeByGarmentType: Map<ChildEaseGarmentType, NumericRange> = mapOf(
        ChildEaseGarmentType.FITTED_STRETCH_TOP to NumericRange(2.0, 4.0),
        ChildEaseGarmentType.EVERYDAY_TOP to NumericRange(4.0, 8.0),
        ChildEaseGarmentType.HOODIE_OR_LIGHT_JACKET to NumericRange(8.0, 15.0),
        ChildEaseGarmentType.WINTER_COAT to NumericRange(15.0, 20.0)
    )

    /** مقدار آزادی فقط به اندازه دور سینه الگو افزوده می‌شود؛ نه به متراژ پارچه. */
    fun finishedBustReference(bodyBustCm: Double, garmentType: ChildEaseGarmentType, selectedEaseCm: Double): Double? {
        if (!bodyBustCm.isFinite() || bodyBustCm <= 0.0) return null
        val allowed = easeByGarmentType[garmentType] ?: return null
        if (!selectedEaseCm.isFinite() || !allowed.contains(selectedEaseCm)) return null
        return bodyBustCm + selectedEaseCm
    }
}

object ChildFabricReferenceCatalog {
    val quickEstimatesAt150Cm = listOf(
        ChildGarmentFabricEstimate("trousers", 2, 0.50),
        ChildGarmentFabricEstimate("trousers", 6, 0.70),
        ChildGarmentFabricEstimate("trousers", 10, 0.90),
        ChildGarmentFabricEstimate("trousers", 14, 1.10),
        ChildGarmentFabricEstimate("short_sleeve_dress", 2, 0.90),
        ChildGarmentFabricEstimate("short_sleeve_dress", 6, 1.20),
        ChildGarmentFabricEstimate("short_sleeve_dress", 10, 1.40),
        ChildGarmentFabricEstimate("short_sleeve_dress", 14, 1.50),
        ChildGarmentFabricEstimate("skirt", 2, 0.40),
        ChildGarmentFabricEstimate("skirt", 6, 0.50),
        ChildGarmentFabricEstimate("skirt", 10, 0.60),
        ChildGarmentFabricEstimate("skirt", 14, 0.70),
        ChildGarmentFabricEstimate("blouse", 2, 0.50),
        ChildGarmentFabricEstimate("blouse", 6, 0.70),
        ChildGarmentFabricEstimate("blouse", 10, 0.90),
        ChildGarmentFabricEstimate("blouse", 14, 1.30),
        ChildGarmentFabricEstimate("pajama_set", 2, 1.10),
        ChildGarmentFabricEstimate("pajama_set", 6, 1.30),
        ChildGarmentFabricEstimate("pajama_set", 10, 1.50),
        ChildGarmentFabricEstimate("pajama_set", 14, 1.80)
    )

    /** برآورد کلی مدل ساده بر اساس داده ارسالی؛ برای خرید قطعی کافی نیست. */
    val ageBandEstimatesAt140Cm = mapOf(
        "0-2" to NumericRange(0.5, 0.8),
        "3-5" to NumericRange(0.8, 1.2),
        "6-9" to NumericRange(1.2, 1.5),
        "10-13" to NumericRange(1.5, 2.0)
    )

    fun quickEstimate(garmentKey: String, ageYears: Int): Double? =
        quickEstimatesAt150Cm.firstOrNull {
            it.garmentKey == garmentKey && it.ageYears == ageYears
        }?.metersAt150CmWidth

    /** فرمول کلاسیک ارسالی؛ صرفاً تخمین خام و بدون تضمین چیدمان قطعات. */
    fun classicEstimateMeters(
        largestGirthCm: Double,
        garmentLengthCm: Double,
        sleeveLengthCm: Double,
        fabricWidthCm: Double
    ): Double? {
        val inputs = listOf(largestGirthCm, garmentLengthCm, sleeveLengthCm, fabricWidthCm)
        if (inputs.any { !it.isFinite() || it <= 0.0 }) return null
        return ((largestGirthCm * 2.0) + garmentLengthCm + sleeveLengthCm) / fabricWidthCm
    }

    /** دامنه ضریب‌های پیشنهادی؛ انتخاب یک مقدار در دامنه با خیاط است. */
    val widthFactorByWidthCm: Map<String, NumericRange> = mapOf(
        "140" to NumericRange(1.05, 1.10),
        "110-120" to NumericRange(1.25, 1.40),
        "90-100" to NumericRange(1.50, 1.80)
    )

    val adjustmentPercentByType: Map<FabricAdjustmentType, NumericRange> = mapOf(
        FabricAdjustmentType.PATTERN_MATCHING to NumericRange(15.0, 30.0),
        FabricAdjustmentType.BIAS_CUT to NumericRange(25.0, 50.0),
        FabricAdjustmentType.NAP_OR_DIRECTIONAL_PILE to NumericRange(10.0, 20.0),
        FabricAdjustmentType.GATHERS_OR_DECORATION to NumericRange(20.0, 50.0),
        FabricAdjustmentType.NARROW_WIDTH_EXTRA to NumericRange(30.0, 50.0),
        FabricAdjustmentType.SAFETY_BUFFER to NumericRange(10.0, 15.0)
    )

    val shrinkagePercentByFabric: Map<ChildFabricType, NumericRange> = mapOf(
        ChildFabricType.COTTON to NumericRange(3.0, 5.0),
        ChildFabricType.UNPREWASHED_COTTON to NumericRange(5.0, 10.0),
        ChildFabricType.LINEN to NumericRange(4.0, 7.0),
        ChildFabricType.JERSEY to NumericRange(10.0, 15.0)
    )

    val seamAllowanceCm: Map<SeamAllowancePart, NumericRange> = mapOf(
        SeamAllowancePart.SIDE_SEAMS to NumericRange(1.0, 2.0),
        SeamAllowancePart.SHOULDER_SEAMS to NumericRange(1.0, 1.5),
        SeamAllowancePart.NECK_AND_ARMHOLE to NumericRange(1.0, 1.5),
        SeamAllowancePart.HEM to NumericRange(2.0, 4.0),
        SeamAllowancePart.ELASTIC_WAIST to NumericRange(2.0, 4.0)
    )

    /**
     * ضرایب عرض و اصلاحات نباید کورکورانه روی هم جمع شوند؛
     * چیدمان واقعی الگو بر هر ضریب عمومی اولویت دارد تا دوباره‌شماری نشود.
     */
    const val REFERENCE_FABRIC_WIDTH_CM = 150.0
}
