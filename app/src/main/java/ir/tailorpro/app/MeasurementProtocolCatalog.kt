package ir.tailorpro.app

/**
 * قرارداد هندسی برداشت هر اندازه.
 *
 * تعریف نقطه ابتدا/انتها فقط وقتی ثبت می‌شود که دستورالعمل فعلی آن را روشن کند.
 * برای اندازه‌های دوری، مسیر دور کامل است و دو نقطه انتهایی به‌تنهایی تعریف کافی نیست.
 * موارد نامشخص عمداً با NEEDS_SOURCE_REVIEW برگردانده می‌شوند.
 */
enum class MeasurementGeometryKind {
    CIRCUMFERENCE,
    LINEAR,
    CONTOUR,
    WIDTH,
    DEPTH,
    OFFSET,
    UNRESOLVED,
    NOT_APPLICABLE
}

enum class MeasurementProtocolStatus {
    DOCUMENTED_ENDPOINTS,
    DOCUMENTED_GEOMETRY_ONLY,
    NEEDS_SOURCE_REVIEW,
    NOT_APPLICABLE
}

data class MeasurementProtocolDefinition(
    val key: GarmentMeasurementKey,
    val geometry: MeasurementGeometryKind,
    val status: MeasurementProtocolStatus,
    val startLandmarkId: String? = null,
    val endLandmarkId: String? = null,
    val techniqueId: String? = null,
    val note: String
) {
    init {
        require((startLandmarkId == null) == (endLandmarkId == null)) {
            "نقاط ابتدا و انتها باید با هم تعریف شوند."
        }
        require(
            status != MeasurementProtocolStatus.DOCUMENTED_ENDPOINTS ||
                (startLandmarkId != null && endLandmarkId != null)
        ) {
            "وضعیت نقاط مستند نیازمند هر دو نقطه ابتدا و انتها است."
        }
    }
}

object MeasurementProtocolCatalog {
    private fun endpoints(
        key: GarmentMeasurementKey,
        geometry: MeasurementGeometryKind,
        start: String,
        end: String,
        technique: String,
        note: String
    ) = MeasurementProtocolDefinition(
        key = key,
        geometry = geometry,
        status = MeasurementProtocolStatus.DOCUMENTED_ENDPOINTS,
        startLandmarkId = start,
        endLandmarkId = end,
        techniqueId = technique,
        note = note
    )

    private fun geometryOnly(
        key: GarmentMeasurementKey,
        geometry: MeasurementGeometryKind,
        technique: String,
        note: String
    ) = MeasurementProtocolDefinition(
        key = key,
        geometry = geometry,
        status = MeasurementProtocolStatus.DOCUMENTED_GEOMETRY_ONLY,
        techniqueId = technique,
        note = note
    )

    private val documented = listOf(
        endpoints(
            GarmentMeasurementKey.HEIGHT, MeasurementGeometryKind.LINEAR,
            "head_top", "floor", "vertical_standing",
            "قد بدون کفش از بالاترین نقطه سر تا سطح زمین."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_BODICE_LENGTH, MeasurementGeometryKind.CONTOUR,
            "front_neck_point", "front_waist_center", "front_center_contour_over_bust",
            "مسیر کانتوری جلو از نقطه گردن تا خط کمر، عبوری از روی برجستگی سینه."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_BODICE_LENGTH, MeasurementGeometryKind.CONTOUR,
            "back_neck_point", "back_waist_center", "back_center_contour",
            "مسیر کانتوری پشت از نقطه گردن پشت تا خط کمر پشت."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_FULL_LENGTH, MeasurementGeometryKind.LINEAR,
            "front_neck_point", "front_waist_center", "front_center_vertical",
            "قد کامل جلو موازی خط مرکزی بدن؛ با مسیر کانتوری اندازه‌گیری نشود."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_FULL_LENGTH, MeasurementGeometryKind.LINEAR,
            "back_neck_point", "back_waist_center", "back_center_vertical",
            "قد کامل پشت موازی خط مرکزی بدن."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_LEFT, MeasurementGeometryKind.LINEAR,
            "front_waist_center", "left_shoulder_tip", "front_shoulder_diagonal_left",
            "مسیر مورب از خط مرکزی کمر جلو تا نوک سرشانه چپ؛ تعریف فعلی منبع."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_RIGHT, MeasurementGeometryKind.LINEAR,
            "front_waist_center", "right_shoulder_tip", "front_shoulder_diagonal_right",
            "مسیر مورب از خط مرکزی کمر جلو تا نوک سرشانه راست؛ تعریف فعلی منبع."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_SHOULDER_SLOPE_LEFT, MeasurementGeometryKind.LINEAR,
            "back_waist_center", "left_shoulder_tip", "back_shoulder_diagonal_left",
            "مسیر مورب از خط مرکزی کمر پشت تا نوک سرشانه چپ؛ تعریف فعلی منبع."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_SHOULDER_SLOPE_RIGHT, MeasurementGeometryKind.LINEAR,
            "back_waist_center", "right_shoulder_tip", "back_shoulder_diagonal_right",
            "مسیر مورب از خط مرکزی کمر پشت تا نوک سرشانه راست؛ تعریف فعلی منبع."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_LEFT, MeasurementGeometryKind.LINEAR,
            "left_front_neck_shoulder_junction", "left_shoulder_tip", "front_across_shoulder_left",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه جلو تا نوک سرشانه چپ."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_RIGHT, MeasurementGeometryKind.LINEAR,
            "right_front_neck_shoulder_junction", "right_shoulder_tip", "front_across_shoulder_right",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه جلو تا نوک سرشانه راست."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER_LEFT, MeasurementGeometryKind.LINEAR,
            "left_back_neck_shoulder_junction", "left_shoulder_tip", "back_across_shoulder_left",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه پشت تا نوک سرشانه چپ."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER_RIGHT, MeasurementGeometryKind.LINEAR,
            "right_back_neck_shoulder_junction", "right_shoulder_tip", "back_across_shoulder_right",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه پشت تا نوک سرشانه راست."
        ),
        endpoints(
            GarmentMeasurementKey.SHOULDER_LENGTH_LEFT, MeasurementGeometryKind.LINEAR,
            "left_neck_shoulder_junction", "left_shoulder_tip", "shoulder_length_left",
            "طول سرشانه چپ از اتصال گردن و سرشانه تا نوک سرشانه."
        ),
        endpoints(
            GarmentMeasurementKey.SHOULDER_LENGTH_RIGHT, MeasurementGeometryKind.LINEAR,
            "right_neck_shoulder_junction", "right_shoulder_tip", "shoulder_length_right",
            "طول سرشانه راست از اتصال گردن و سرشانه تا نوک سرشانه."
        ),
        endpoints(
            GarmentMeasurementKey.SIDE_LENGTH_LEFT, MeasurementGeometryKind.CONTOUR,
            "left_underarm_side", "left_waist_side", "side_contour_left",
            "مسیر خط پهلوی چپ از علامت زیر صفحه بازو تا نقطه کمر پهلو."
        ),
        endpoints(
            GarmentMeasurementKey.SIDE_LENGTH_RIGHT, MeasurementGeometryKind.CONTOUR,
            "right_underarm_side", "right_waist_side", "side_contour_right",
            "مسیر خط پهلوی راست از علامت زیر صفحه بازو تا نقطه کمر پهلو."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_BUST_SPAN, MeasurementGeometryKind.WIDTH,
            "left_bust_apex", "right_bust_apex", "bust_span_half",
            "فاصله دو نوک سینه اندازه‌گیری و نصف آن ثبت می‌شود؛ این کلید نیم‌فاصله را نگه می‌دارد."
        ),
        geometryOnly(
            GarmentMeasurementKey.BUST, MeasurementGeometryKind.CIRCUMFERENCE,
            "horizontal_bust_circumference",
            "دور افقی برجسته‌ترین قسمت سینه؛ مسیر بسته است و نقطه ابتدا/انتها به‌تنهایی کافی نیست."
        ),
        geometryOnly(
            GarmentMeasurementKey.WAIST, MeasurementGeometryKind.CIRCUMFERENCE,
            "natural_waist_circumference",
            "دور خط طبیعی کمر؛ محل دقیق خط کمر باید در جلسه علامت‌گذاری شود."
        ),
        geometryOnly(
            GarmentMeasurementKey.HIP, MeasurementGeometryKind.CIRCUMFERENCE,
            "full_hip_circumference",
            "دور برجسته‌ترین قسمت باسن؛ ارتفاع صفحه اندازه‌گیری باید در پروتکل بدن ثبت شود."
        ),
        geometryOnly(
            GarmentMeasurementKey.NECK, MeasurementGeometryKind.CIRCUMFERENCE,
            "neck_base_circumference",
            "دور گردن در محل اتصال گردن و سرشانه؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.BACK_NECK_WIDTH, MeasurementGeometryKind.WIDTH,
            "back_neck_width_center_to_side",
            "عرض گردن پشت از خط مرکزی پشت در محل گردن تا اتصال گردن و سرشانه در یک سمت؛ کلید فعلی سمت را مستقل نگه نمی‌دارد."
        ),
        geometryOnly(
            GarmentMeasurementKey.FRONT_BUST_DEPTH, MeasurementGeometryKind.DEPTH,
            "front_shoulder_tip_to_bust_apex",
            "عمق سینه جلو از نوک سرشانه تا برجسته‌ترین نقطه همان سینه؛ کلید فعلی سمت را مستقل نگه نمی‌دارد."
        ),
        geometryOnly(
            GarmentMeasurementKey.FRONT_BUST_ARC, MeasurementGeometryKind.CONTOUR,
            "front_center_over_bust_to_side_below_underarm_5cm",
            "قوس جلو از خط مرکزی روی برجستگی سینه تا نقطه ۵٫۰۸ سانتی‌متر پایین‌تر از زیر صفحه بازو در پهلو."
        ),
        geometryOnly(
            GarmentMeasurementKey.BACK_ARC, MeasurementGeometryKind.CONTOUR,
            "back_center_to_side_below_underarm",
            "قوس پشت از خط مرکزی پشت تا پایین صفحه بازو در پهلو."
        ),
        geometryOnly(
            GarmentMeasurementKey.FRONT_WAIST_ARC, MeasurementGeometryKind.CONTOUR,
            "front_waist_center_to_side",
            "قوس کمر جلو از خط مرکزی جلو روی خط طبیعی کمر تا درز پهلو."
        ),
        geometryOnly(
            GarmentMeasurementKey.BACK_WAIST_ARC, MeasurementGeometryKind.CONTOUR,
            "back_waist_center_to_side",
            "قوس کمر پشت از خط مرکزی پشت روی خط طبیعی کمر تا درز پهلو."
        ),
        geometryOnly(
            GarmentMeasurementKey.FRONT_DART_PLACEMENT, MeasurementGeometryKind.WIDTH,
            "front_waist_center_to_dart_or_princess_line",
            "فاصله افقی از خط مرکزی جلو در محل کمر تا خط پهلو یا خط پرنسسیِ تعیین‌کننده محل پنس."
        ),
        geometryOnly(
            GarmentMeasurementKey.BACK_DART_PLACEMENT, MeasurementGeometryKind.WIDTH,
            "back_waist_center_to_waist_dart",
            "فاصله افقی از خط مرکزی پشت در محل کمر تا محل پنس کمر پشت."
        ),
        geometryOnly(
            GarmentMeasurementKey.FRONT_CROSS, MeasurementGeometryKind.WIDTH,
            "front_cross_full_bilateral_then_half",
            "عرض کامل دوطرفه جلو در نقطه راهنمای ۲٫۵۴ سانتی‌متر بالاتر از وسط حلقه؛ موتور مقدار را نصف می‌کند."
        ),
        geometryOnly(
            GarmentMeasurementKey.BACK_CROSS, MeasurementGeometryKind.WIDTH,
            "back_cross_full_bilateral_then_half",
            "عرض کامل دوطرفه پشت در نقطه راهنمای ۲٫۵۴ سانتی‌متر بالاتر از وسط حلقه؛ موتور مقدار را نصف می‌کند."
        ),
        geometryOnly(
            GarmentMeasurementKey.BUST_POINT_DISTANCE, MeasurementGeometryKind.WIDTH,
            "bust_apex_to_apex_full_distance",
            "فاصله کامل بین دو نوک سینه؛ با نیم‌فاصله سینه که در کلید جداگانه ثبت می‌شود یکی نیست."
        ),
        geometryOnly(
            GarmentMeasurementKey.SLEEVE_LENGTH, MeasurementGeometryKind.CONTOUR,
            "shoulder_to_wrist_over_natural_elbow",
            "طول آستین از سرشانه تا مچ با عبور از خمیدگی طبیعی آرنج."
        ),
        geometryOnly(
            GarmentMeasurementKey.HEAD_CIRCUMFERENCE, MeasurementGeometryKind.CIRCUMFERENCE,
            "head_circumference_forehead_to_occiput",
            "دور سر از پیشانی و برجسته‌ترین قسمت پشت سر؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.PALM_CIRCUMFERENCE, MeasurementGeometryKind.CIRCUMFERENCE,
            "palm_circumference_without_thumb",
            "دور پهن‌ترین قسمت کف دست بدون انگشت شست؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.SEAT, MeasurementGeometryKind.CIRCUMFERENCE,
            "seat_circumference_fullest_level",
            "دور برجسته‌ترین بخش نشیمنگاه در حالت ایستاده؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.ANKLE, MeasurementGeometryKind.CIRCUMFERENCE,
            "ankle_circumference_at_hem_level",
            "دور مچ پا در محل لبه موردنظر شلوار؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.UPPER_ARM, MeasurementGeometryKind.CIRCUMFERENCE,
            "upper_arm_fullest_circumference",
            "دور پرترین قسمت بازو؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.WRIST, MeasurementGeometryKind.CIRCUMFERENCE,
            "wrist_circumference",
            "دور مچ دست؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.ARMHOLE, MeasurementGeometryKind.CIRCUMFERENCE,
            "armhole_body_circumference",
            "دور حلقه آستین روی خط اتصال تنه و آستین؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.THIGH, MeasurementGeometryKind.CIRCUMFERENCE,
            "thigh_fullest_circumference",
            "دور پرترین قسمت ران؛ مسیر بسته."
        ),
        geometryOnly(
            GarmentMeasurementKey.KNEE, MeasurementGeometryKind.CIRCUMFERENCE,
            "knee_slightly_bent_circumference",
            "دور زانو در حالت کمی خم؛ مسیر بسته."
        ),
        endpoints(
            GarmentMeasurementKey.CHILD_HEIGHT, MeasurementGeometryKind.LINEAR,
            "head_top", "floor", "vertical_standing",
            "قد کودک بدون کفش از بالاترین نقطه سر تا سطح زمین."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_STRAP_LEFT, MeasurementGeometryKind.CONTOUR,
            "left_front_neck_shoulder_junction", "left_waist_side", "front_strap_contour_left",
            "مسیر بند جلو در سمت چپ از گوشه اتصال گردن و سرشانه تا پایین نوار کمر در درز پهلو؛ متر روی سطح بدن و بدون کشش."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_STRAP_RIGHT, MeasurementGeometryKind.CONTOUR,
            "right_front_neck_shoulder_junction", "right_waist_side", "front_strap_contour_right",
            "مسیر بند جلو در سمت راست از گوشه اتصال گردن و سرشانه تا پایین نوار کمر در درز پهلو؛ متر روی سطح بدن و بدون کشش."
        ),
        geometryOnly(
            GarmentMeasurementKey.SHOULDER, MeasurementGeometryKind.WIDTH,
            "back_shoulder_tip_to_tip_full_width",
            "عرض کامل دو سرشانه از نوک تا نوک در نمای پشت؛ این مقدار با Across Shoulder یک‌طرفه جلو یا پشت متفاوت است."
        ),
        geometryOnly(
            GarmentMeasurementKey.WAIST_TO_HIP, MeasurementGeometryKind.LINEAR,
            "vertical_natural_waist_to_full_hip_level",
            "فاصله عمودی از خط طبیعی کمر تا تراز برجسته‌ترین قسمت باسن؛ نقطه دقیق شروع و پایان باید هنگام برداشت روی بدن علامت‌گذاری شود."
        ),
        geometryOnly(
            GarmentMeasurementKey.WAIST_TO_FLOOR, MeasurementGeometryKind.LINEAR,
            "natural_waist_level_to_floor",
            "فاصله از خط طبیعی کمر تا سطح زمین، بدون کفش؛ مسیر باید عمودی و بدون انحراف متر باشد."
        ),
        geometryOnly(
            GarmentMeasurementKey.TROUSER_OUTSEAM, MeasurementGeometryKind.CONTOUR,
            "waist_to_trouser_hem_along_side",
            "طول از خط کمر تا لبه پایین شلوار در مسیر پهلو؛ محل دقیق لبه پایین وابسته به قد نهایی مدل است."
        ),
        geometryOnly(
            GarmentMeasurementKey.TROUSER_INSEAM, MeasurementGeometryKind.CONTOUR,
            "crotch_to_trouser_hem_inside_leg",
            "طول از فاق تا لبه پایین شلوار در مسیر داخل پا؛ محل دقیق لبه پایین وابسته به قد نهایی مدل است."
        ),
        geometryOnly(
            GarmentMeasurementKey.CROTCH_DEPTH, MeasurementGeometryKind.DEPTH,
            "waist_to_seat_surface_sitting",
            "فاصله خط کمر تا سطح نشیمن در حالت نشسته؛ وضعیت نشستن و سطح صندلی باید در شرایط جلسه ثابت و ثبت شود."
        )
    ).associateBy { it.key }

    private val notApplicableKeys = setOf(
        GarmentMeasurementKey.HEM,
        GarmentMeasurementKey.SKIRT_LENGTH,
        GarmentMeasurementKey.DRESS_LENGTH,
        GarmentMeasurementKey.TRAIN_LENGTH
    )

    /** برای تمام کلیدها یک وضعیت صریح برمی‌گرداند؛ ابهام به‌صورت نیازمند بازبینی حفظ می‌شود. */
    fun definition(key: GarmentMeasurementKey): MeasurementProtocolDefinition =
        documented[key] ?: if (key in notApplicableKeys ||
            !MeasurementCatalog.isBodyMeasurement(key)
        ) {
            MeasurementProtocolDefinition(
                key = key,
                geometry = MeasurementGeometryKind.NOT_APPLICABLE,
                status = MeasurementProtocolStatus.NOT_APPLICABLE,
                note = "این کلید اندازه بدنِ قابل برداشت در این قرارداد نیست."
            )
        } else {
            MeasurementProtocolDefinition(
                key = key,
                geometry = MeasurementGeometryKind.UNRESOLVED,
                status = MeasurementProtocolStatus.NEEDS_SOURCE_REVIEW,
                note = "نقاط مرجع یا مسیر برداشت در قرارداد فعلی به‌اندازه کافی دقیق نیست؛ تا مستندسازی منبع، نقطه‌ای حدس زده نمی‌شود."
            )
        }

    val allDefinitions: List<MeasurementProtocolDefinition> =
        GarmentMeasurementKey.entries.map(::definition)

    val documentedEndpointDefinitions: List<MeasurementProtocolDefinition> =
        allDefinitions.filter { it.status == MeasurementProtocolStatus.DOCUMENTED_ENDPOINTS }

    val unresolvedBodyKeys: Set<GarmentMeasurementKey> =
        allDefinitions.filter {
            it.status == MeasurementProtocolStatus.NEEDS_SOURCE_REVIEW
        }.map { it.key }.toSet()
}
