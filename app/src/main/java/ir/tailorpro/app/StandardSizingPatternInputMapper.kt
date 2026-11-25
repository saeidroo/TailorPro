package ir.tailorpro.app

/**
 * نتیجه نگاشت محافظه‌کارانه ابعاد بدن استاندارد به ورودی موتور فعلی.
 * فقط تطبیق‌هایی مجازند که تعریف اندازه در کاتالوگ فعلی هم‌معنا و هم‌واحد است.
 */
data class StandardPatternInputMapping(
    val mappedValuesCm: Map<GarmentMeasurementKey, Double>,
    val unresolvedKeys: Set<GarmentMeasurementKey>,
    val designInputsRequired: Set<GarmentMeasurementKey>
) {
    val isCompleteForCurrentBlouseEngine: Boolean
        get() = unresolvedKeys.isEmpty() && designInputsRequired.isEmpty()
}

/**
 * نگاشت نسخه اول عمداً بسیار محدود است.
 *
 * دور سینه، دور کمر و دور باسن اندازه‌های محیطی با تعریف هم‌نام در کاتالوگ‌اند.
 * بقیه ورودی‌های موتور یا landmark/روش متفاوت دارند، یا اندازه‌های اختصاصی جلو/پشت،
 * یا وابسته به مدل و طراحی هستند؛ از روی برچسب سایز و جدول عمومی قابل حدس نیستند.
 */
object StandardSizingPatternInputMapper {
    private val exactBodyDimensionKeys = setOf(
        GarmentMeasurementKey.BUST,
        GarmentMeasurementKey.WAIST,
        GarmentMeasurementKey.HIP
    )

    private val designInputKeys = setOf(GarmentMeasurementKey.DRESS_LENGTH)

    fun map(profile: StandardSizingProfile): StandardPatternInputMapping {
        val allEngineInputs = CustomerPatternDraftAdapter.missingMeasurements(emptyMap()).toSet()
        val profileIsUsable = profile.isEligibleForSelection &&
            profile.group == StandardSizingGroup.WOMEN &&
            StandardSizingGarmentType.BLOUSE in profile.garmentTypes &&
            StandardSizingProfileValidator.validate(profile).isValid
        if (!profileIsUsable) {
            return StandardPatternInputMapping(
                mappedValuesCm = emptyMap(),
                unresolvedKeys = allEngineInputs,
                designInputsRequired = designInputKeys
            )
        }

        val source = profile.bodyDimensions.valuesCm
        val mapped = exactBodyDimensionKeys.mapNotNull { key ->
            source[key]?.takeIf { it.isFinite() && it > 0.0 && it <= 500.0 }?.let { key to it }
        }.toMap()

        val unresolved = allEngineInputs - mapped.keys
        return StandardPatternInputMapping(
            mappedValuesCm = mapped,
            unresolvedKeys = unresolved,
            designInputsRequired = designInputKeys
        )
    }

    /** ورودی‌های مستقیم را به پروفایل برمی‌گرداند؛ هیچ تبدیل یا تکمیل خودکاری انجام نمی‌شود. */
    fun attachExactMappings(profile: StandardSizingProfile): StandardSizingProfile {
        val mapping = map(profile)
        val preservedInputs = profile.patternInputs?.valuesCm.orEmpty()
        return profile.copy(
            patternInputs = StandardPatternInputs(mapping.mappedValuesCm + preservedInputs)
        )
    }
}
