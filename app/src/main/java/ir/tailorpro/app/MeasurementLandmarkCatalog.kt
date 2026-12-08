package ir.tailorpro.app

/**
 * فرهنگ شناسه‌های نقاط بدن که نام و محل آن‌ها در راهنمای اندازه‌گیری فعلی صریحاً آمده است.
 *
 * این فهرست نام‌گذاری نقاط است، نه نقشه مختصات بدن و نه ادعای تعیین خودکار نقطه.
 * برای نقاطی که منبع یا دستورالعمل فعلی مبهم است، شناسه ساخته نشده است.
 */
data class MeasurementLandmarkDefinition(
    val id: String,
    val title: String,
    val anatomicalDescription: String
)

object MeasurementLandmarkCatalog {
    val landmarks: List<MeasurementLandmarkDefinition> = listOf(
        MeasurementLandmarkDefinition("head_top", "بالاترین نقطه سر", "بالاترین نقطه سر در اندازه‌گیری قد."),
        MeasurementLandmarkDefinition("floor", "سطح زمین", "سطح اتکای پاها در اندازه‌گیری قد بدون کفش."),
        MeasurementLandmarkDefinition("front_neck_point", "نقطه گردن جلو", "نقطه گردن در محل اتصال گردن و سرشانه در سمت جلو."),
        MeasurementLandmarkDefinition("back_neck_point", "نقطه گردن پشت", "نقطه گردن پشت در محل اتصال گردن و سرشانه."),
        MeasurementLandmarkDefinition("back_neck_center", "مرکز گردن پشت", "خط مرکزی پشت در محل گردن."),
        MeasurementLandmarkDefinition("left_neck_shoulder_junction", "اتصال گردن و سرشانه چپ", "محل اتصال گردن و سرشانه در سمت چپ بدن."),
        MeasurementLandmarkDefinition("right_neck_shoulder_junction", "اتصال گردن و سرشانه راست", "محل اتصال گردن و سرشانه در سمت راست بدن؛ بخش جلو/پشت در این شناسه عمومی تفکیک نشده است."),
        MeasurementLandmarkDefinition("left_front_neck_shoulder_junction", "اتصال گردن و سرشانه جلو چپ", "نقطه اتصال گردن و سرشانه در نمای جلو، سمت چپ بدن."),
        MeasurementLandmarkDefinition("right_front_neck_shoulder_junction", "اتصال گردن و سرشانه جلو راست", "نقطه اتصال گردن و سرشانه در نمای جلو، سمت راست بدن."),
        MeasurementLandmarkDefinition("left_back_neck_shoulder_junction", "اتصال گردن و سرشانه پشت چپ", "نقطه اتصال گردن و سرشانه در نمای پشت، سمت چپ بدن."),
        MeasurementLandmarkDefinition("right_back_neck_shoulder_junction", "اتصال گردن و سرشانه پشت راست", "نقطه اتصال گردن و سرشانه در نمای پشت، سمت راست بدن."),
        MeasurementLandmarkDefinition("left_shoulder_tip", "نوک سرشانه چپ", "نوک سرشانه در سمت چپ بدن."),
        MeasurementLandmarkDefinition("right_shoulder_tip", "نوک سرشانه راست", "نوک سرشانه در سمت راست بدن."),
        MeasurementLandmarkDefinition("left_bust_apex", "برجسته‌ترین نقطه سینه چپ", "نوک سینه چپ؛ نقطه مرجع عمق سینه و فاصله سینه."),
        MeasurementLandmarkDefinition("right_bust_apex", "برجسته‌ترین نقطه سینه راست", "نوک سینه راست؛ نقطه مرجع عمق سینه و فاصله سینه."),
        MeasurementLandmarkDefinition("front_waist_center", "مرکز خط کمر جلو", "خط مرکزی جلوی بدن در محل کمر طبیعی."),
        MeasurementLandmarkDefinition("back_waist_center", "مرکز خط کمر پشت", "خط مرکزی پشت در محل کمر طبیعی."),
        MeasurementLandmarkDefinition("left_waist_side", "نقطه کمر پهلو چپ", "محل خط طبیعی کمر در پهلوی چپ."),
        MeasurementLandmarkDefinition("right_waist_side", "نقطه کمر پهلو راست", "محل خط طبیعی کمر در پهلوی راست."),
        MeasurementLandmarkDefinition("left_underarm_side", "نقطه زیر بغل چپ", "علامت زیر صفحه بازو در پهلوی چپ."),
        MeasurementLandmarkDefinition("right_underarm_side", "نقطه زیر بغل راست", "علامت زیر صفحه بازو در پهلوی راست."),
        MeasurementLandmarkDefinition("left_elbow", "آرنج چپ", "مرکز آرنج چپ برای مسیر اندازه‌گیری آستین."),
        MeasurementLandmarkDefinition("right_elbow", "آرنج راست", "مرکز آرنج راست برای مسیر اندازه‌گیری آستین."),
        MeasurementLandmarkDefinition("left_wrist", "مچ دست چپ", "محل مچ دست چپ."),
        MeasurementLandmarkDefinition("right_wrist", "مچ دست راست", "محل مچ دست راست."),
        MeasurementLandmarkDefinition("crotch_level", "سطح فاق", "سطح مرجع فاق برای اندازه‌گیری عمق یا طول داخل پا."),
        MeasurementLandmarkDefinition("fullest_hip_level", "بیشترین برجستگی باسن", "تراز افقی برجسته‌ترین قسمت باسن.")
    )

    private val byId = landmarks.associateBy { it.id }

    fun definition(id: String): MeasurementLandmarkDefinition? = byId[id]

    fun isKnown(id: String): Boolean = id in byId
}
