package ir.tailorpro.app

/**
 * قرارداد مشترک پروفایل سایزبندی استاندارد.
 *
 * اندازه‌های بدن مرجع از ورودی‌های اختصاصی الگوسازی جدا هستند.
 * هیچ پروفایلی صرف داشتن نام سایز یا سن، به‌طور خودکار فعال نمی‌شود.
 */
enum class StandardSizingGroup {
    WOMEN,
    MEN,
    GIRLS,
    BOYS,
    INFANTS
}

enum class StandardSizingGarmentType {
    TOP,
    SHIRT,
    BLOUSE,
    DRESS,
    SKIRT,
    TROUSERS,
    JACKET,
    COAT,
    SLEEPWEAR,
    HEADWEAR,
    SOCKS,
    GLOVES
}

enum class StandardSizingProfileStatus {
    DRAFT,
    VERIFIED,
    RETIRED
}

enum class StandardSizingRightsStatus {
    UNKNOWN,
    LICENSE_REQUIRED,
    LICENSE_CONFIRMED,
    PUBLICLY_REUSABLE
}

/** اندازه بدن مرجع؛ این مقادیر اندازه لباس دوخته‌شده نیستند. */
data class StandardBodyDimensions(
    val valuesCm: Map<GarmentMeasurementKey, Double>
)

/**
 * داده‌های آماده الگوسازی باید صریحاً از مرجع یا روش الگوسازی تأییدشده تهیه شوند.
 * این فیلد با اندازه‌های بدن مرجع یکی نیست و می‌تواند تا زمان تکمیل خالی بماند.
 */
data class StandardPatternInputs(
    val valuesCm: Map<GarmentMeasurementKey, Double>
)

data class StandardSizingProfile(
    val profileId: String,
    val version: Int,
    val group: StandardSizingGroup,
    val garmentTypes: Set<StandardSizingGarmentType>,
    val sourceSizeCode: String,
    val displaySizeLabel: String?,
    val ageMinYears: Int? = null,
    val ageMaxYears: Int? = null,
    val heightMinCm: Double? = null,
    val heightMaxCm: Double? = null,
    val sourceStandardId: String,
    val sourceEdition: String,
    val sourceUrl: String,
    val rightsStatus: StandardSizingRightsStatus = StandardSizingRightsStatus.UNKNOWN,
    val status: StandardSizingProfileStatus = StandardSizingProfileStatus.DRAFT,
    val bodyDimensions: StandardBodyDimensions,
    val patternInputs: StandardPatternInputs? = null
) {
    val isEligibleForSelection: Boolean
        get() = status == StandardSizingProfileStatus.VERIFIED &&
            sourceStandardId.isNotBlank() &&
            sourceEdition.isNotBlank() &&
            sourceUrl.isNotBlank() &&
            rightsStatus in setOf(
                StandardSizingRightsStatus.LICENSE_CONFIRMED,
                StandardSizingRightsStatus.PUBLICLY_REUSABLE
            )
}

data class StandardSizingQuery(
    val group: StandardSizingGroup,
    val garmentType: StandardSizingGarmentType,
    val ageYears: Int? = null,
    val heightCm: Double? = null
)

data class StandardSizingValidation(
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

object StandardSizingProfileValidator {
    fun validate(profile: StandardSizingProfile): StandardSizingValidation {
        val errors = mutableListOf<String>()
        if (profile.profileId.isBlank()) errors += "شناسه پروفایل نباید خالی باشد."
        if (profile.version <= 0) errors += "نسخه پروفایل باید مثبت باشد."
        if (profile.garmentTypes.isEmpty()) errors += "پروفایل باید دست‌کم یک نوع لباس داشته باشد."
        if (profile.sourceSizeCode.isBlank()) errors += "کد سایز منبع الزامی است."
        if (profile.sourceStandardId.isBlank()) errors += "شناسه استاندارد منبع الزامی است."
        if (profile.sourceEdition.isBlank()) errors += "ویرایش منبع الزامی است."
        if (profile.sourceUrl.isBlank()) errors += "نشانی منبع الزامی است."

        if ((profile.ageMinYears == null) != (profile.ageMaxYears == null)) {
            errors += "حداقل و حداکثر سن باید با هم تعریف شوند."
        } else if (profile.ageMinYears != null &&
            (profile.ageMinYears < 0 || profile.ageMaxYears!! < profile.ageMinYears)) {
            errors += "بازه سنی پروفایل معتبر نیست."
        }

        if ((profile.heightMinCm == null) != (profile.heightMaxCm == null)) {
            errors += "حداقل و حداکثر قد باید با هم تعریف شوند."
        } else if (profile.heightMinCm != null && profile.heightMaxCm != null) {
            val minimumHeight = profile.heightMinCm
            val maximumHeight = profile.heightMaxCm
            if (!minimumHeight.isFinite() || !maximumHeight.isFinite() ||
                minimumHeight <= 0.0 || maximumHeight < minimumHeight) {
                errors += "بازه قد پروفایل معتبر نیست."
            }
        }

        profile.bodyDimensions.valuesCm.forEach { (key, value) ->
            if (MeasurementCatalog.definition(key).kind != MeasurementValueKind.BODY) {
                errors += "ابعاد بدن مرجع نمی‌تواند شامل کلیدهای ابعاد لباس باشد."
            }
            if (!value.isFinite() || value <= 0.0 || value > 500.0) {
                errors += "تمام اندازه‌های بدن مرجع باید بین صفر و ۵۰۰ سانتی‌متر باشند."
            }
        }

        profile.patternInputs?.valuesCm?.forEach { (key, value) ->
            if (MeasurementCatalog.definition(key).kind != MeasurementValueKind.BODY) {
                errors += "ورودی الگوسازی باید با کلیدهای بدن تعریف‌شده در کاتالوگ سازگار باشد."
            }
            if (!value.isFinite() || value <= 0.0 || value > 500.0) {
                errors += "ورودی الگوسازی باید مقدار مثبت و معتبر داشته باشد."
            }
        }

        if (profile.status == StandardSizingProfileStatus.VERIFIED &&
            profile.rightsStatus !in setOf(
                StandardSizingRightsStatus.LICENSE_CONFIRMED,
                StandardSizingRightsStatus.PUBLICLY_REUSABLE
            )) {
            errors += "پروفایل بدون تعیین مجوز استفاده از جدول نمی‌تواند تأیید شود."
        }
        return StandardSizingValidation(errors.distinct())
    }
}

/**
 * مخزن اولیه عمداً خالی است تا داده‌های تجاری یا تأییدنشده فعال نشوند.
 * نسخه‌های بعدی فقط با منبع و مجوز روشن به این فهرست افزوده می‌شوند.
 */
object StandardSizingProfileCatalog {
    val profiles: List<StandardSizingProfile> = emptyList()

    fun findCandidates(query: StandardSizingQuery): List<StandardSizingProfile> =
        profiles.filter { profile ->
            profile.isEligibleForSelection &&
                StandardSizingProfileValidator.validate(profile).isValid &&
                profile.group == query.group &&
                query.garmentType in profile.garmentTypes &&
                (query.ageYears == null ||
                    profile.ageMinYears == null ||
                    query.ageYears in profile.ageMinYears..profile.ageMaxYears!!) &&
                (query.heightCm == null ||
                    profile.heightMinCm == null ||
                    query.heightCm in profile.heightMinCm..profile.heightMaxCm!!)
        }

    /** فقط یک تطبیق قطعی برمی‌گرداند؛ نتیجه مبهم یا خالی به انتخاب خودکار تبدیل نمی‌شود. */
    fun findUnique(query: StandardSizingQuery): StandardSizingProfile? =
        findCandidates(query).singleOrNull()

    /** موتور فعلی بلوز برای تولید الگو به ورودی‌های اختصاصی و کامل نیاز دارد. */
    fun missingBasicBlousePatternInputs(profile: StandardSizingProfile): List<GarmentMeasurementKey> =
        CustomerPatternDraftAdapter.missingMeasurements(profile.patternInputs?.valuesCm.orEmpty())

    fun canDraftBasicBlouse(profile: StandardSizingProfile): Boolean =
        profile.isEligibleForSelection &&
            profile.status == StandardSizingProfileStatus.VERIFIED &&
            profile.garmentTypes.any {
                it == StandardSizingGarmentType.BLOUSE ||
                    it == StandardSizingGarmentType.SHIRT
            } &&
            missingBasicBlousePatternInputs(profile).isEmpty()
}
