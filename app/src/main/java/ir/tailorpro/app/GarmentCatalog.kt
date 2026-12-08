package ir.tailorpro.app

/**
 * کاتالوگ دامنه‌ای لباس برای محاسبه‌گر متراژ.
 *
 * این فایل فقط هویت و دسته‌بندی مدل‌ها را تعریف می‌کند؛
 * وجود یک مدل در کاتالوگ به معنی آماده‌بودن الگوی تأییدشده یا محاسبه قطعی آن نیست.
 */
enum class GarmentGroup(val title: String) {
    WOMENS("زنانه"),
    MENS("مردانه"),
    KIDS("بچگانه")
}

/** روش ورود مدل به محاسبه‌گر؛ اسکن عکس یک روش انتخاب است، نه یک نوع لباس مستقل. */
enum class GarmentInputMode {
    CATALOG,
    CUSTOM
}

enum class GarmentMeasurementKey(val label: String) {
    HEIGHT("قد"),
    BUST("دور سینه"),
    WAIST("دور کمر"),
    HIP("دور باسن"),
    SHOULDER("سرشانه"),
    NECK("دور گردن"),
    FRONT_BODICE_LENGTH("طول مرکزی جلو (#5)"),
    BACK_BODICE_LENGTH("طول مرکزی پشت (#5)"),
    BUST_POINT_DISTANCE("فاصله سینه"),
    BUST_HEIGHT("بلندی سینه"),
    FRONT_CROSS_BACK("کارور جلو و پشت"),
    FRONT_CROSS("عرض سینه جلو (#15)"),
    BACK_CROSS("عرض پشت (#16)"),
    NECK_TO_WAIST("قد کنار گردن تا کمر (عمومی)"),
    WAIST_TO_HIP("فاصله کمر تا باسن"),
    WAIST_TO_FLOOR("قد کمر تا زمین"),
    SEAT("دور نشیمنگاه"),
    ANKLE("دور مچ پا"),
    SLEEVE_LENGTH("قد آستین"),
    UPPER_ARM("دور بازو"),
    WRIST("دور مچ"),
    ARMHOLE("دور حلقه آستین"),
    ARMHOLE_DEPTH("عمق حلقه آستین"),
    TROUSER_OUTSEAM("قد بیرون پا"),
    TROUSER_INSEAM("قد داخل پا"),
    CROTCH_DEPTH("بلندی فاق"),
    THIGH("دور ران"),
    KNEE("دور زانو"),
    HEM("دور دمپا"),
    SKIRT_LENGTH("قد دامن"),
    DRESS_LENGTH("قد لباس"),
    TRAIN_LENGTH("قد دنباله"),
    HEAD_CIRCUMFERENCE("دور سر"),
    PALM_CIRCUMFERENCE("دور کف دست"),
    CHILD_HEIGHT("قد کودک"),
    // Appended to preserve existing enum ordinals and legacy ordering.
    FRONT_FULL_LENGTH("قد کامل جلو (#6)"),
    BACK_FULL_LENGTH("قد کامل پشت (#6)"),
    FRONT_ACROSS_SHOULDER("عرض سرشانه جلو (#14)"),
    BACK_ACROSS_SHOULDER("عرض سرشانه پشت (#14)"),
    FRONT_SHOULDER_SLOPE("شیب سرشانه جلو (#7)"),
    BACK_SHOULDER_SLOPE("شیب سرشانه پشت (#7)"),
    SHOULDER_LENGTH("طول سرشانه (#13)"),
    FRONT_BUST_ARC("قوس سینه جلو (#17)"),
    BACK_ARC("قوس پشت (#18)"),
    FRONT_BUST_DEPTH("عمق سینه جلو (#9)"),
    FRONT_BUST_SPAN("نیم‌فاصله سینه جلو (#10)"),
    FRONT_WAIST_ARC("قوس کمر جلو (#19)"),
    BACK_WAIST_ARC("قوس کمر پشت (#19)"),
    FRONT_DART_PLACEMENT("محل پنس جلو (#20)"),
    BACK_DART_PLACEMENT("محل پنس پشت (#20)"),
    FRONT_STRAP("بند جلو (#8)"),
    SIDE_LENGTH("طول پهلو (#11)"),
    BACK_NECK_WIDTH("عرض گردن پشت (#12)"),
    // ورودی‌های مستقل چپ/راست؛ کلیدهای قبلی برای سازگاری تاریخی حفظ شده‌اند.
    FRONT_SHOULDER_SLOPE_LEFT("شیب سرشانه جلو - چپ"),
    FRONT_SHOULDER_SLOPE_RIGHT("شیب سرشانه جلو - راست"),
    BACK_SHOULDER_SLOPE_LEFT("شیب سرشانه پشت - چپ"),
    BACK_SHOULDER_SLOPE_RIGHT("شیب سرشانه پشت - راست"),
    FRONT_STRAP_LEFT("طول بند جلو - چپ"),
    FRONT_STRAP_RIGHT("طول بند جلو - راست"),
    SIDE_LENGTH_LEFT("طول پهلو - چپ"),
    SIDE_LENGTH_RIGHT("طول پهلو - راست"),
    FRONT_ACROSS_SHOULDER_LEFT("عرض سرشانه جلو - چپ"),
    FRONT_ACROSS_SHOULDER_RIGHT("عرض سرشانه جلو - راست"),
    BACK_ACROSS_SHOULDER_LEFT("عرض سرشانه پشت - چپ"),
    BACK_ACROSS_SHOULDER_RIGHT("عرض سرشانه پشت - راست"),
    SHOULDER_LENGTH_LEFT("طول سرشانه - چپ"),
    SHOULDER_LENGTH_RIGHT("طول سرشانه - راست")
}

enum class GarmentFeature {
    LINING, INTERFACING, PLEATS, GATHERS, CIRCULAR_SKIRT, TRAIN,
    HOOD, COLLAR, CUFF, BUTTON_PLACKET, ZIPPER, POCKETS,
    ASYMMETRIC, LAYERED, EMBROIDERY, LACE, SEQUINS, TRADITIONAL_DETAILS
}

data class GarmentDefinition(
    val id: String,
    val name: String,
    val group: GarmentGroup,
    val subcategory: String,
    val measurementKeys: Set<GarmentMeasurementKey>,
    val features: Set<GarmentFeature> = emptySet(),
    /** شناسه پروفایل الگو؛ null یعنی هنوز الگوی مهندسی‌شده به آن متصل نشده است. */
    val patternProfileId: String? = null
) {
    /** وجود شناسه پروفایل به معنی تأیید فنی یا نمونه‌دوزی‌شده بودن الگو نیست. */
    val hasPatternProfile: Boolean get() = !patternProfileId.isNullOrBlank()
}

object GarmentCatalog {
    private val upperBody = setOf(
        GarmentMeasurementKey.BUST, GarmentMeasurementKey.WAIST, GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.SHOULDER, GarmentMeasurementKey.NECK,
        GarmentMeasurementKey.SLEEVE_LENGTH, GarmentMeasurementKey.UPPER_ARM,
        GarmentMeasurementKey.WRIST, GarmentMeasurementKey.ARMHOLE,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH, GarmentMeasurementKey.BACK_BODICE_LENGTH
    )
    private val lowerBody = setOf(
        GarmentMeasurementKey.WAIST, GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.TROUSER_OUTSEAM, GarmentMeasurementKey.TROUSER_INSEAM,
        GarmentMeasurementKey.CROTCH_DEPTH, GarmentMeasurementKey.THIGH,
        GarmentMeasurementKey.KNEE, GarmentMeasurementKey.HEM
    )
    private val dressBody = upperBody + setOf(
        GarmentMeasurementKey.HIP, GarmentMeasurementKey.DRESS_LENGTH,
        GarmentMeasurementKey.SKIRT_LENGTH,
        GarmentMeasurementKey.BUST_POINT_DISTANCE, GarmentMeasurementKey.BUST_HEIGHT
    )

    val categories: List<GarmentGroup> = GarmentGroup.entries

    private val upperBodyMeasurements = setOf(
        GarmentMeasurementKey.BUST,
        GarmentMeasurementKey.WAIST,
        GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.SHOULDER,
        GarmentMeasurementKey.FRONT_CROSS,
        GarmentMeasurementKey.BACK_CROSS,
        GarmentMeasurementKey.SLEEVE_LENGTH,
        GarmentMeasurementKey.UPPER_ARM,
        GarmentMeasurementKey.WRIST,
        GarmentMeasurementKey.BACK_BODICE_LENGTH,
        GarmentMeasurementKey.DRESS_LENGTH
    )
    private val sleevelessVestMeasurements = setOf(
        GarmentMeasurementKey.BUST,
        GarmentMeasurementKey.WAIST,
        GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.SHOULDER,
        GarmentMeasurementKey.NECK,
        GarmentMeasurementKey.FRONT_CROSS,
        GarmentMeasurementKey.BACK_CROSS,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH,
        GarmentMeasurementKey.BACK_BODICE_LENGTH,
        GarmentMeasurementKey.ARMHOLE,
        GarmentMeasurementKey.DRESS_LENGTH
    )
    private val fittedBodiceMeasurements = upperBodyMeasurements + setOf(
        GarmentMeasurementKey.NECK_TO_WAIST,
        GarmentMeasurementKey.NECK,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH,
        GarmentMeasurementKey.BACK_BODICE_LENGTH,
        GarmentMeasurementKey.BUST_POINT_DISTANCE,
        GarmentMeasurementKey.BUST_HEIGHT,
        GarmentMeasurementKey.ARMHOLE,
        GarmentMeasurementKey.WRIST
    )
    private val trouserMeasurements = setOf(
        GarmentMeasurementKey.WAIST,
        GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.WAIST_TO_HIP,
        GarmentMeasurementKey.TROUSER_OUTSEAM,
        GarmentMeasurementKey.TROUSER_INSEAM,
        GarmentMeasurementKey.CROTCH_DEPTH,
        GarmentMeasurementKey.THIGH,
        GarmentMeasurementKey.KNEE,
        GarmentMeasurementKey.ANKLE,
        GarmentMeasurementKey.HEM
    )
    /** شلوارک: قدهای داخل/بیرون پا حفظ می‌شوند، اما اندازه زانو و مچ لازم نیست. */
    private val shortsMeasurements = trouserMeasurements - setOf(
        GarmentMeasurementKey.KNEE,
        GarmentMeasurementKey.ANKLE
    )
    /** اندازه‌های پایه برای کت و لباس بیرونی مردانه، بدون اندازه‌های تخصصی فرم‌دهی سینه. */
    private val mensTailoredUpperBodyMeasurements = upperBodyMeasurements + setOf(
        GarmentMeasurementKey.NECK,
        GarmentMeasurementKey.ARMHOLE,
        GarmentMeasurementKey.WRIST,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH,
        GarmentMeasurementKey.BACK_BODICE_LENGTH,
        GarmentMeasurementKey.DRESS_LENGTH
    )
    /** اندازه‌های لازم برای شومیز و بلوز؛ بدون اندازه‌های تخصصی ساسون سینه. */
    private val womensShirtMeasurements = upperBodyMeasurements + setOf(
        GarmentMeasurementKey.NECK,
        GarmentMeasurementKey.WRIST,
        GarmentMeasurementKey.ARMHOLE
    )
    /** Only native blouse blocks currently require the measured waist-to-hip depth. */
    // WAIST_TO_HIP is intentionally limited to the three models with native drafting support.
    private val nativeBlouseMeasurements = (womensShirtMeasurements -
        setOf(
            // Native drafting uses source-specific shoulder and Back Neck (#12)
            // widths; the legacy full-span shoulder, general neck circumference,
            // and measured armhole circumference are not drafting prerequisites.
            GarmentMeasurementKey.ARMHOLE,
            GarmentMeasurementKey.SHOULDER,
            GarmentMeasurementKey.NECK
        )) + setOf(
        GarmentMeasurementKey.FRONT_ACROSS_SHOULDER,
        GarmentMeasurementKey.BACK_ACROSS_SHOULDER,
        GarmentMeasurementKey.FRONT_SHOULDER_SLOPE,
        GarmentMeasurementKey.BACK_SHOULDER_SLOPE,
        GarmentMeasurementKey.SHOULDER_LENGTH,
        GarmentMeasurementKey.BACK_NECK_WIDTH,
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
        GarmentMeasurementKey.WAIST_TO_HIP,
        // The engine drafts its own preliminary armscye geometry; a measured armhole
        // circumference is not consumed and must not be presented as a required input.
        // The engine requires separate front/back Center Length (#5) and Full Length (#6).
        GarmentMeasurementKey.FRONT_BODICE_LENGTH,
        GarmentMeasurementKey.FRONT_FULL_LENGTH,
        GarmentMeasurementKey.BACK_FULL_LENGTH
    )
    /** اندازه‌های پایه تی‌شرت مردانه؛ بدون اندازه‌های اختصاصی لباس‌های جذب زنانه. */
    private val mensTshirtMeasurements = (upperBodyMeasurements - GarmentMeasurementKey.WRIST) + setOf(
        GarmentMeasurementKey.NECK,
        GarmentMeasurementKey.ARMHOLE,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH,
        GarmentMeasurementKey.BACK_BODICE_LENGTH
    )
    /** اندازه‌های پیراهن مردانه با یقه و سرآستین. */
    private val mensShirtMeasurements = mensTshirtMeasurements + setOf(
        GarmentMeasurementKey.WRIST
    )
    private val skirtMeasurements = setOf(
        GarmentMeasurementKey.WAIST,
        GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.WAIST_TO_HIP,
        GarmentMeasurementKey.SKIRT_LENGTH
    )
    private val dressMeasurements = fittedBodiceMeasurements + setOf(
        GarmentMeasurementKey.HIP,
        GarmentMeasurementKey.DRESS_LENGTH,
        GarmentMeasurementKey.SKIRT_LENGTH
    )

    private fun measurementsFor(garment: GarmentDefinition): Set<GarmentMeasurementKey> {
        val id = garment.id
        val childUpper = setOf(
            GarmentMeasurementKey.CHILD_HEIGHT,
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.SHOULDER,
            GarmentMeasurementKey.NECK,
            GarmentMeasurementKey.SLEEVE_LENGTH,
            GarmentMeasurementKey.BACK_BODICE_LENGTH,
            GarmentMeasurementKey.ARMHOLE_DEPTH,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.UPPER_ARM,
            GarmentMeasurementKey.WRIST,
            GarmentMeasurementKey.DRESS_LENGTH
        )
        val childLower = setOf(
            GarmentMeasurementKey.CHILD_HEIGHT,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.WAIST_TO_HIP,
            GarmentMeasurementKey.TROUSER_OUTSEAM,
            GarmentMeasurementKey.TROUSER_INSEAM,
            GarmentMeasurementKey.CROTCH_DEPTH,
            GarmentMeasurementKey.THIGH,
            GarmentMeasurementKey.KNEE,
            GarmentMeasurementKey.ANKLE,
            GarmentMeasurementKey.HEM
        )
        // سرهمی و لباس یک‌تکه کودک: قد لباس و فاق لازم است، نه قد داخل/بیرون شلوار.
        val childOnePiece = childUpper + setOf(
            GarmentMeasurementKey.NECK,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.CROTCH_DEPTH,
            GarmentMeasurementKey.DRESS_LENGTH,
            GarmentMeasurementKey.SKIRT_LENGTH,
            GarmentMeasurementKey.HEM
        )
        val childDress = childUpper + setOf(
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.DRESS_LENGTH,
            GarmentMeasurementKey.SKIRT_LENGTH
        )
        val childSkirt = setOf(
            GarmentMeasurementKey.CHILD_HEIGHT,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP,
            GarmentMeasurementKey.SKIRT_LENGTH
        )

        return when {
            id == "k_hat" -> setOf(GarmentMeasurementKey.HEAD_CIRCUMFERENCE)
            id == "k_mittens" -> setOf(GarmentMeasurementKey.PALM_CIRCUMFERENCE, GarmentMeasurementKey.WRIST)
            id == "k_bib" -> setOf(GarmentMeasurementKey.NECK, GarmentMeasurementKey.DRESS_LENGTH)
            id == "b_cape" -> setOf(GarmentMeasurementKey.HEIGHT, GarmentMeasurementKey.SHOULDER, GarmentMeasurementKey.DRESS_LENGTH)
            id == "b_veil" -> setOf(GarmentMeasurementKey.HEIGHT, GarmentMeasurementKey.DRESS_LENGTH)
            id == "k_skirt" -> childSkirt
            id.startsWith("k_") -> when {
                id.contains("pants") || id.contains("trousers") -> childLower
                id.contains("bodysuit") ->
                    childUpper + setOf(GarmentMeasurementKey.NECK, GarmentMeasurementKey.CROTCH_DEPTH)
                id == "k_romper" || id == "k_sleepwear_baby" -> childOnePiece
                id == "k_boy_suit" || id == "k_school_uniform" || id == "k_pajamas" ->
                    childUpper + childLower + setOf(
                        GarmentMeasurementKey.DRESS_LENGTH, GarmentMeasurementKey.SKIRT_LENGTH
                    )
                id.contains("dress") || id.contains("sundress") || id.contains("manteau") ||
                    id == "k_coat" -> childDress
                id.contains("shirt") || id.contains("top") ->
                    childUpper + setOf(GarmentMeasurementKey.NECK, GarmentMeasurementKey.DRESS_LENGTH)
                else -> childUpper
            }
            id.contains("skirt") ->
                skirtMeasurements
            id.contains("shorts") ->
                shortsMeasurements
            id.contains("trousers") || id.contains("jeans") || id.contains("chino") ||
                id.contains("jogger") || id.contains("baggy") || id.contains("kurdi_trousers") ->
                trouserMeasurements
            id == "t_jafi" ->
                trouserMeasurements
            id == "w_vest" || id == "m_vest" || id == "t_local_vest" || id == "t_sakhmeh" ->
                sleevelessVestMeasurements
            id == "m_tshirt" || id == "m_polo" || id == "m_hoodie" ||
                id == "m_sweatshirt" || id == "m_sweater" ->
                mensTshirtMeasurements
            id == "m_work_uniform" ->
                mensTailoredUpperBodyMeasurements + trouserMeasurements
            id == "m_suit" || id == "m_three_piece" ->
                mensTailoredUpperBodyMeasurements + trouserMeasurements
            id == "t_traditional_skirt" ->
                skirtMeasurements
            id == "w_blouse" || id == "w_shirt" || id == "w_tunic" ->
                nativeBlouseMeasurements
            id == "w_crop_top" || id == "w_top" || id == "w_tshirt" ->
                womensShirtMeasurements
            id == "w_bodysuit" ->
                womensShirtMeasurements + GarmentMeasurementKey.CROTCH_DEPTH
            // جامپسوت تمام‌قد و اورال کوتاه پروفایل پایین‌تنه متفاوت دارند؛
            // این شرط باید پیش از contains("suit") باشد چون هر دو شناسه شامل suit هستند.
            id == "w_jumpsuit" ->
                dressMeasurements + trouserMeasurements
            id == "w_playsuit" ->
                dressMeasurements + shortsMeasurements
            id.contains("suit") || id.contains("three_piece") ->
                fittedBodiceMeasurements + trouserMeasurements + GarmentMeasurementKey.DRESS_LENGTH
            id.contains("shirt_formal") || id.contains("shirt_casual") ||
                id.contains("shirt_short") || id == "t_traditional_shirt" ->
                mensShirtMeasurements
            id.contains("tshirt") || id.contains("polo") || id.contains("hoodie") ||
                id.contains("sweatshirt") || id.contains("sweater") || id.contains("top") ||
                id == "t_sakhmeh" || id == "t_local_vest" ->
                upperBodyMeasurements
            id == "t_kras" ->
                dressMeasurements
            id.startsWith("w_") && (id.contains("jumpsuit") || id.contains("playsuit")) ->
                dressMeasurements + trouserMeasurements
            id.startsWith("w_") && (id.contains("dress") || id.contains("sundress")) ->
                dressMeasurements
            id == "f_formal_girl" ->
                childDress + GarmentMeasurementKey.TRAIN_LENGTH
            id == "f_train" ->
                dressMeasurements + setOf(GarmentMeasurementKey.TRAIN_LENGTH, GarmentMeasurementKey.WAIST_TO_FLOOR)
            id.startsWith("f_") || id.startsWith("b_") ->
                dressMeasurements + setOf(
                    GarmentMeasurementKey.TRAIN_LENGTH,
                    GarmentMeasurementKey.WAIST_TO_FLOOR
                )
            id == "t_kurdi_men" ->
                mensTailoredUpperBodyMeasurements + trouserMeasurements
            id == "t_kurdi_women" || id == "t_kurdi_gown" ||
                id == "t_faghiane" || id == "t_azari" || id == "t_qashqai" ||
                id == "t_baluchi" || id == "t_local_dress" ->
                dressMeasurements
            id.startsWith("t_") ->
                upperBodyMeasurements
            id.startsWith("m_") && (id.contains("jacket") || id.contains("coat") ||
                id.contains("raincoat") || id.contains("uniform")) ->
                mensTailoredUpperBodyMeasurements
            id.startsWith("w_") && (id.contains("manteau") || id.contains("abaya") ||
                id.contains("coat") || id.contains("raincoat") || id.contains("jacket") ||
                id.contains("poncho")) ->
                dressMeasurements
            id == "s_school" ->
                childDress
            id == "s_uniform" || id == "s_workwear" ->
                fittedBodiceMeasurements + trouserMeasurements + GarmentMeasurementKey.DRESS_LENGTH
            id == "s_chef" || id == "s_medical" ->
                upperBodyMeasurements + setOf(
                    GarmentMeasurementKey.NECK,
                    GarmentMeasurementKey.ARMHOLE,
                    GarmentMeasurementKey.WRIST,
                    GarmentMeasurementKey.DRESS_LENGTH
                )
            id == "s_sportswear" || id == "s_gym_set" ->
                fittedBodiceMeasurements + trouserMeasurements + GarmentMeasurementKey.DRESS_LENGTH
            id == "s_pajamas" ->
                upperBodyMeasurements + trouserMeasurements + GarmentMeasurementKey.DRESS_LENGTH
            id == "s_robe" || id == "s_maternity" || id == "s_plus_size" ||
                id == "s_costume" || id == "s_dance" || id == "s_religious" || id == "s_chador" ->
                dressMeasurements
            id.startsWith("s_") ->
                dressMeasurements
            else ->
                fittedBodiceMeasurements
        }
    }

    val garments: List<GarmentDefinition> = buildList {
        fun addItems(
            group: GarmentGroup,
            subcategory: String,
            names: List<Pair<String, String>>,
            measurements: Set<GarmentMeasurementKey>,
            features: Set<GarmentFeature> = emptySet()
        ) {
            names.forEach { (id, name) ->
                add(GarmentDefinition(id, name, group, subcategory, measurements, features))
            }
        }

        // زنانه: بالاتنه
        addItems(GarmentGroup.WOMENS, "بلوز و بالاتنه", listOf(
            "w_blouse" to "بلوز", "w_shirt" to "شومیز", "w_tunic" to "تونیک",
            "w_crop_top" to "کراپ‌تاپ", "w_top" to "تاپ", "w_bodysuit" to "بادی زنانه",
            "w_tshirt" to "تی‌شرت زنانه", "w_vest" to "جلیقه زنانه"
        ), upperBody, setOf(GarmentFeature.COLLAR, GarmentFeature.CUFF, GarmentFeature.BUTTON_PLACKET))

        // زنانه: پایین‌تنه
        addItems(GarmentGroup.WOMENS, "شلوار و دامن", listOf(
            "w_trousers_straight" to "شلوار راسته", "w_trousers_slim" to "شلوار جذب",
            "w_trousers_wide" to "شلوار گشاد", "w_trousers_baggy" to "شلوار بگ",
            "w_trousers_flare" to "شلوار دمپا", "w_jeans" to "شلوار جین",
            "w_shorts" to "شلوارک زنانه", "w_skirt_straight" to "دامن راسته",
            "w_skirt_a_line" to "دامن فون", "w_skirt_circle" to "دامن کلوش",
            "w_skirt_pleated" to "دامن پلیسه", "w_skirt_godet" to "دامن ترک",
            "w_skirt_gathered" to "دامن چین‌دار", "w_skirt_pencil" to "دامن مدادی"
        ), lowerBody, setOf(GarmentFeature.PLEATS, GarmentFeature.GATHERS, GarmentFeature.CIRCULAR_SKIRT))

        // زنانه: یک‌تکه و بیرونی
        addItems(GarmentGroup.WOMENS, "پیراهن و یک‌تکه", listOf(
            "w_dress_short" to "پیراهن کوتاه", "w_dress_long" to "پیراهن بلند",
            "w_dress_straight" to "پیراهن راسته", "w_dress_a_line" to "پیراهن فون",
            "w_dress_circle" to "پیراهن کلوش", "w_dress_gathered" to "پیراهن چین‌دار",
            "w_dress_doll" to "پیراهن عروسکی", "w_dress_beach" to "پیراهن ساحلی",
            "w_sundress" to "سارافون", "w_jumpsuit" to "جامپسوت", "w_playsuit" to "اورال زنانه"
        ), dressBody, setOf(GarmentFeature.ZIPPER, GarmentFeature.GATHERS))
        addItems(GarmentGroup.WOMENS, "مانتو و لباس بیرونی", listOf(
            "w_manteau_simple" to "مانتو ساده", "w_manteau_coat" to "مانتو کتی",
            "w_manteau_abaya" to "مانتو عبایی", "w_manteau_poncho" to "مانتو پانچ",
            "w_manteau_open" to "مانتو جلو باز", "w_manteau_belted" to "مانتو کمردار",
            "w_manteau_flared" to "مانتو کلوش", "w_abaya" to "عبا",
            "w_poncho" to "پانچو", "w_coat" to "پالتو زنانه",
            "w_raincoat" to "بارانی زنانه", "w_jacket" to "کت زنانه"
        ), dressBody, setOf(GarmentFeature.LINING, GarmentFeature.INTERFACING, GarmentFeature.POCKETS))

        // مردانه
        addItems(GarmentGroup.MENS, "بالاتنه", listOf(
            "m_tshirt" to "تی‌شرت مردانه", "m_polo" to "پولوشرت",
            "m_shirt_formal" to "پیراهن رسمی مردانه", "m_shirt_casual" to "پیراهن اسپرت مردانه",
            "m_shirt_short" to "پیراهن آستین کوتاه", "m_hoodie" to "هودی",
            "m_sweatshirt" to "سویشرت", "m_sweater" to "دورس",
            "m_vest" to "جلیقه مردانه"
        ), upperBody, setOf(GarmentFeature.COLLAR, GarmentFeature.CUFF, GarmentFeature.BUTTON_PLACKET, GarmentFeature.HOOD))
        addItems(GarmentGroup.MENS, "شلوار", listOf(
            "m_trousers" to "شلوار پارچه‌ای مردانه", "m_jeans" to "شلوار جین مردانه",
            "m_chino" to "شلوار کتان", "m_jogger" to "شلوار اسلش",
            "m_baggy" to "شلوار بگ مردانه", "m_shorts" to "شلوارک مردانه",
            "m_kurdi_trousers" to "شلوار کردی مردانه"
        ), lowerBody, setOf(GarmentFeature.POCKETS))
        addItems(GarmentGroup.MENS, "کت و لباس بیرونی", listOf(
            "m_jacket" to "کت تک", "m_suit" to "کت‌وشلوار مردانه",
            "m_three_piece" to "کت‌وشلوار سه‌تکه", "m_coat" to "پالتو مردانه",
            "m_raincoat" to "بارانی مردانه", "m_work_uniform" to "لباس فرم مردانه"
        ), upperBody + lowerBody, setOf(GarmentFeature.LINING, GarmentFeature.INTERFACING, GarmentFeature.POCKETS))

        // بچگانه و نوزادی
        addItems(GarmentGroup.KIDS, "نوزادی", listOf(
            "k_bodysuit" to "بادی نوزاد", "k_romper" to "سرهمی نوزاد",
            "k_sleepwear_baby" to "لباس خواب نوزاد", "k_pants_baby" to "شلوار نوزادی",
            "k_top_baby" to "بلوز نوزادی", "k_bib" to "پیش‌بند",
            "k_hat" to "کلاه نوزاد", "k_mittens" to "دستکش نوزاد"
        ), setOf(GarmentMeasurementKey.CHILD_HEIGHT, GarmentMeasurementKey.BUST, GarmentMeasurementKey.HEIGHT))
        addItems(GarmentGroup.KIDS, "دخترانه و پسرانه", listOf(
            "k_girl_dress" to "پیراهن دخترانه", "k_sundress" to "سارافون بچگانه",
            "k_skirt" to "دامن بچگانه", "k_manteau" to "مانتو بچگانه",
            "k_trousers" to "شلوار بچگانه", "k_boy_suit" to "کت‌وشلوار پسرانه",
            "k_boy_shirt" to "پیراهن پسرانه", "k_formal_dress" to "لباس مجلسی کودک",
            "k_school_uniform" to "لباس مدرسه", "k_pajamas" to "لباس خواب کودک",
            "k_coat" to "کاپشن و پالتو بچگانه"
        ), setOf(GarmentMeasurementKey.CHILD_HEIGHT, GarmentMeasurementKey.BUST, GarmentMeasurementKey.WAIST, GarmentMeasurementKey.HIP, GarmentMeasurementKey.DRESS_LENGTH))

        // مجلسی و عروس؛ عمداً در کاتالوگ محاسبه متراژ حفظ شده‌اند.
        addItems(GarmentGroup.WOMENS, "مجلسی", listOf(
            "f_evening_simple" to "لباس مجلسی ساده", "f_evening_gown" to "لباس شب",
            "f_maxi" to "لباس ماکسی", "f_princess" to "لباس پرنسسی",
            "f_mermaid" to "لباس ماهی", "f_train" to "لباس دنباله‌دار",
            "f_bandeau" to "لباس دکلته", "f_sleeved" to "لباس مجلسی آستین‌دار",
            "f_engagement" to "لباس نامزدی", "f_formal_girl" to "پیراهن مجلسی دخترانه"
        ), dressBody + setOf(GarmentMeasurementKey.TRAIN_LENGTH),
            setOf(GarmentFeature.LINING, GarmentFeature.LAYERED, GarmentFeature.LACE, GarmentFeature.TRAIN))
        addItems(GarmentGroup.WOMENS, "عروس", listOf(
            "b_wedding" to "لباس عروس", "b_mermaid" to "لباس عروس ماهی",
            "b_princess" to "لباس عروس پرنسسی", "b_civil" to "لباس فرمالیته",
            "b_cape" to "شنل عروس", "b_veil" to "تور عروس"
        ), dressBody + setOf(GarmentMeasurementKey.TRAIN_LENGTH),
            setOf(GarmentFeature.LINING, GarmentFeature.LAYERED, GarmentFeature.LACE, GarmentFeature.TRAIN))

        // محلی و سنتی
        addItems(GarmentGroup.WOMENS, "کردی و محلی", listOf(
            "t_kurdi_women" to "لباس کردی زنانه", "t_kurdi_gown" to "لباس کردی مجلسی",
            "t_kras" to "کراس", "t_sakhmeh" to "سخمه", "t_faghiane" to "فقیانه",
            "t_jafi" to "جافی", "t_kurdi_men" to "لباس کردی مردانه",
            "t_local_vest" to "جلیقه محلی"
        ), dressBody + lowerBody, setOf(GarmentFeature.TRADITIONAL_DETAILS, GarmentFeature.LAYERED))
        addItems(GarmentGroup.WOMENS, "سایر پوشش‌های سنتی", listOf(
            "t_azari" to "لباس آذری و ترکی", "t_qashqai" to "لباس قشقایی",
            "t_baluchi" to "لباس بلوچی", "t_local_dress" to "لباس محلی زنانه",
            "t_traditional_shirt" to "پیراهن سنتی", "t_traditional_skirt" to "دامن سنتی چین‌دار"
        ), dressBody, setOf(GarmentFeature.TRADITIONAL_DETAILS, GarmentFeature.GATHERS))

        // خاص و سفارشی
        addItems(GarmentGroup.WOMENS, "ورزشی و راحتی", listOf(
            "s_sportswear" to "لباس ورزشی", "s_gym_set" to "ست باشگاهی",
            "s_pajamas" to "لباس خواب و راحتی", "s_robe" to "روبدوشامبر",
            "s_maternity" to "لباس بارداری", "s_plus_size" to "لباس سایز بزرگ"
        ), dressBody, setOf(GarmentFeature.LAYERED))
        addItems(GarmentGroup.WOMENS, "فرم و کار", listOf(
            "s_uniform" to "لباس فرم اداری", "s_school" to "لباس مدرسه",
            "s_workwear" to "لباس کار", "s_chef" to "لباس آشپزی",
            "s_medical" to "روپوش پزشکی", "s_costume" to "لباس نمایش و تئاتر",
            "s_dance" to "لباس رقص", "s_religious" to "لباس مذهبی و پوشش بلند",
            "s_chador" to "چادر"
        ), dressBody, setOf(GarmentFeature.LINING, GarmentFeature.INTERFACING))
    }.map { garment ->
        // دسته اصلی فقط جنسیت/گروه سنی است؛ مجلسی، عروس، محلی و سفارشی زیرگروه باقی می‌مانند.
        val primaryGroup = when (garment.id) {
            "f_formal_girl", "s_school" -> GarmentGroup.KIDS
            "t_kurdi_men", "t_jafi", "t_traditional_shirt", "s_uniform", "s_workwear",
            "s_chef", "s_medical" -> GarmentGroup.MENS
            else -> garment.group
        }
        garment.copy(group = primaryGroup, measurementKeys = measurementsFor(garment))
    }

    fun inGroup(group: GarmentGroup): List<GarmentDefinition> =
        garments.filter { it.group == group }

    fun search(query: String): List<GarmentDefinition> {
        val normalized = query.trim()
        if (normalized.isEmpty()) return emptyList()
        return garments.filter { it.name.contains(normalized, ignoreCase = true) }
    }

    fun findById(id: String): GarmentDefinition? =
        garments.firstOrNull { it.id == id }

    fun subcategories(group: GarmentGroup): List<String> =
        inGroup(group).map { it.subcategory }.distinct()
}
