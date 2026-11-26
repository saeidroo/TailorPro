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
            "left_neck_shoulder_junction", "left_shoulder_tip", "front_across_shoulder_left",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه جلو تا نوک سرشانه چپ."
        ),
        endpoints(
            GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_RIGHT, MeasurementGeometryKind.LINEAR,
            "right_neck_shoulder_junction", "right_shoulder_tip", "front_across_shoulder_right",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه جلو تا نوک سرشانه راست."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER_LEFT, MeasurementGeometryKind.LINEAR,
            "left_neck_shoulder_junction", "left_shoulder_tip", "back_across_shoulder_left",
            "اندازه یک‌طرفه از اتصال گردن و سرشانه پشت تا نوک سرشانه چپ."
        ),
        endpoints(
            GarmentMeasurementKey.BACK_ACROSS_SHOULDER_RIGHT, MeasurementGeometryKind.LINEAR,
            "right_neck_shoulder_junction", "right_shoulder_tip", "back_across_shoulder_right",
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
