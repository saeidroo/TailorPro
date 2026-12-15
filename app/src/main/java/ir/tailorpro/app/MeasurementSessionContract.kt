package ir.tailorpro.app

/**
 * مدل دامنه‌ای جلسه و مشاهده اندازه‌گیری.
 *
 * این مدل مستقل از دیتابیس است تا قرارداد داده پیش از مهاجرت نسخه ۶
 * قابل آزمون باشد. سوابق قدیمی نباید بدون منشأ به این مدل تبدیل شوند.
 */
enum class MeasurementSessionStatus {
    IN_PROGRESS,
    COMPLETE,
    REVIEW_REQUIRED,
    ARCHIVED
}

enum class MeasurementCaptureMethod {
    BODY_TAPE,
    BODY_SCAN,
    IMPORTED,
    UNKNOWN
}

enum class MeasurementPosture {
    STANDING,
    SEATED,
    OTHER,
    UNKNOWN
}

enum class MeasurementSide {
    LEFT,
    RIGHT
}

enum class MeasurementObservationOrigin {
    DIRECT,
    CORRECTED,
    IMPORTED,
    LEGACY_UNCLASSIFIED
}

data class MeasurementSession(
    val sessionId: String,
    val customerId: Long,
    val capturedAt: Long,
    val schemaVersion: Int,
    val method: MeasurementCaptureMethod,
    val conditions: String = "",
    val operatorId: String? = null,
    val posture: MeasurementPosture = MeasurementPosture.UNKNOWN,
    val status: MeasurementSessionStatus = MeasurementSessionStatus.IN_PROGRESS
)

data class MeasurementObservation(
    val observationId: String,
    val sessionId: String,
    val measurementKey: GarmentMeasurementKey,
    val valueCm: Double,
    val side: MeasurementSide? = null,
    val startLandmarkId: String? = null,
    val endLandmarkId: String? = null,
    val techniqueId: String? = null,
    val origin: MeasurementObservationOrigin = MeasurementObservationOrigin.DIRECT,
    val correctionNote: String? = null
)

/** جلسه بازیابی‌شده همراه با تمام مشاهده‌های مستقل آن. */
data class StoredMeasurementSession(
    val session: MeasurementSession,
    val observations: List<MeasurementObservation>
)

data class MeasurementSessionValidation(
    val errors: List<String>,
    val warnings: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * اعتبارسنجی ساختاری جلسه؛ کامل‌بودن خیاطی فقط با پروفایل نسخه‌دار لباس
 * قابل سنجش است و این کلاس عمداً آن را حدس نمی‌زند.
 */
object MeasurementSessionValidator {
    /** جلسه تازه باید از وضعیت در حال انجام آغاز شود؛ وضعیت‌های دیگر فقط با ویرایش مجازند. */
    fun validateForCreation(session: MeasurementSession): List<String> =
        if (session.status == MeasurementSessionStatus.IN_PROGRESS) emptyList()
        else listOf("جلسه جدید باید با وضعیت در حال انجام ساخته شود.")

    /** گذار وضعیت جلسه؛ آرشیو برگشت‌ناپذیر است و جلسه کامل برای اصلاح باید بازبینی شود. */
    fun isAllowedStatusTransition(
        current: MeasurementSessionStatus,
        next: MeasurementSessionStatus
    ): Boolean = when (current) {
        MeasurementSessionStatus.IN_PROGRESS ->
            next in setOf(
                MeasurementSessionStatus.IN_PROGRESS,
                MeasurementSessionStatus.REVIEW_REQUIRED,
                MeasurementSessionStatus.COMPLETE,
                MeasurementSessionStatus.ARCHIVED
            )
        MeasurementSessionStatus.REVIEW_REQUIRED ->
            next in setOf(
                MeasurementSessionStatus.REVIEW_REQUIRED,
                MeasurementSessionStatus.IN_PROGRESS,
                MeasurementSessionStatus.COMPLETE,
                MeasurementSessionStatus.ARCHIVED
            )
        MeasurementSessionStatus.COMPLETE ->
            next in setOf(
                MeasurementSessionStatus.COMPLETE,
                MeasurementSessionStatus.REVIEW_REQUIRED,
                MeasurementSessionStatus.ARCHIVED
            )
        MeasurementSessionStatus.ARCHIVED -> false
    }

    private val pairedKeys = mapOf(
        GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_LEFT to GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_RIGHT,
        GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_RIGHT to GarmentMeasurementKey.FRONT_SHOULDER_SLOPE_LEFT,
        GarmentMeasurementKey.BACK_SHOULDER_SLOPE_LEFT to GarmentMeasurementKey.BACK_SHOULDER_SLOPE_RIGHT,
        GarmentMeasurementKey.BACK_SHOULDER_SLOPE_RIGHT to GarmentMeasurementKey.BACK_SHOULDER_SLOPE_LEFT,
        GarmentMeasurementKey.FRONT_STRAP_LEFT to GarmentMeasurementKey.FRONT_STRAP_RIGHT,
        GarmentMeasurementKey.FRONT_STRAP_RIGHT to GarmentMeasurementKey.FRONT_STRAP_LEFT,
        GarmentMeasurementKey.SIDE_LENGTH_LEFT to GarmentMeasurementKey.SIDE_LENGTH_RIGHT,
        GarmentMeasurementKey.SIDE_LENGTH_RIGHT to GarmentMeasurementKey.SIDE_LENGTH_LEFT,
        GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_LEFT to GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_RIGHT,
        GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_RIGHT to GarmentMeasurementKey.FRONT_ACROSS_SHOULDER_LEFT,
        GarmentMeasurementKey.BACK_ACROSS_SHOULDER_LEFT to GarmentMeasurementKey.BACK_ACROSS_SHOULDER_RIGHT,
        GarmentMeasurementKey.BACK_ACROSS_SHOULDER_RIGHT to GarmentMeasurementKey.BACK_ACROSS_SHOULDER_LEFT,
        GarmentMeasurementKey.SHOULDER_LENGTH_LEFT to GarmentMeasurementKey.SHOULDER_LENGTH_RIGHT,
        GarmentMeasurementKey.SHOULDER_LENGTH_RIGHT to GarmentMeasurementKey.SHOULDER_LENGTH_LEFT
    )

    private val leftKeys = pairedKeys.keys.filter { it.name.endsWith("_LEFT") }.toSet()
    private val rightKeys = pairedKeys.keys.filter { it.name.endsWith("_RIGHT") }.toSet()

    fun validate(
        session: MeasurementSession,
        observations: List<MeasurementObservation>,
        requiredKeys: Set<GarmentMeasurementKey> = emptySet()
    ): MeasurementSessionValidation {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (session.sessionId.isBlank()) errors += "شناسه جلسه نباید خالی باشد."
        if (session.customerId <= 0L) errors += "شناسه مشتری معتبر نیست."
        if (session.capturedAt <= 0L) errors += "زمان ثبت جلسه معتبر نیست."
        if (session.schemaVersion <= 0) errors += "نسخه قرارداد اندازه‌گیری معتبر نیست."

        observations.forEach { observation ->
            if (observation.sessionId != session.sessionId) {
                errors += "تمام مشاهده‌ها باید متعلق به همین جلسه باشند."
            }
            if (observation.observationId.isBlank()) {
                errors += "شناسه مشاهده نباید خالی باشد."
            }
            if (!observation.valueCm.isFinite() || observation.valueCm <= 0.0 || observation.valueCm > 500.0) {
                errors += "مقدار هر اندازه باید عدد مثبت و معتبر بر حسب سانتی‌متر باشد."
            }
            if (!MeasurementCatalog.isBodyMeasurement(observation.measurementKey)) {
                errors += "ابعاد لباس و کلیدهای قدیمی نمی‌توانند مشاهده اندازه بدن باشند."
            }
            val startLandmark = observation.startLandmarkId
            val endLandmark = observation.endLandmarkId
            if ((startLandmark == null) != (endLandmark == null)) {
                errors += "نقاط ابتدا و انتها باید با هم ثبت شوند."
            } else if (startLandmark != null &&
                (startLandmark.isBlank() || endLandmark.isNullOrBlank())) {
                errors += "شناسه نقاط ابتدا و انتها نباید خالی باشد."
            } else if (startLandmark != null && startLandmark == endLandmark) {
                errors += "نقطه ابتدا و انتها نمی‌توانند یکسان باشند."
            } else if (startLandmark != null &&
                (!MeasurementLandmarkCatalog.isKnown(startLandmark) ||
                    !MeasurementLandmarkCatalog.isKnown(endLandmark!!))) {
                errors += "شناسه نقطه ابتدا یا انتها در فرهنگ نقاط استاندارد تعریف نشده است."
            }
            if (observation.techniqueId != null && observation.techniqueId.isBlank()) {
                errors += "شناسه روش اندازه‌گیری در صورت ثبت نباید خالی باشد."
            }
            val protocol = MeasurementProtocolCatalog.definition(observation.measurementKey)
            val hasLandmarks = startLandmark != null && endLandmark != null
            when (protocol.status) {
                MeasurementProtocolStatus.DOCUMENTED_ENDPOINTS -> {
                    if (!hasLandmarks) {
                        errors += "برای این اندازه، ثبت هر دو نقطه مرجع مستند الزامی است."
                    } else if (
                        startLandmark != protocol.startLandmarkId ||
                        endLandmark != protocol.endLandmarkId
                    ) {
                        errors += "نقاط ثبت‌شده با نقاط مرجع مستند این اندازه مطابقت ندارند."
                    }
                    if (observation.techniqueId.isNullOrBlank()) {
                        errors += "شناسه روش مستند برای این اندازه الزامی است."
                    } else if (observation.techniqueId != protocol.techniqueId) {
                        errors += "روش ثبت‌شده با روش مستند این اندازه مطابقت ندارد."
                    }
                }
                MeasurementProtocolStatus.DOCUMENTED_GEOMETRY_ONLY -> {
                    if (hasLandmarks) {
                        errors += "برای این اندازه مسیر هندسی تعریف شده، اما دو نقطه انتهایی مستند نشده است."
                    }
                    if (observation.techniqueId.isNullOrBlank()) {
                        errors += "شناسه روش برداشت برای این مسیر هندسی الزامی است."
                    } else if (observation.techniqueId != protocol.techniqueId) {
                        errors += "روش ثبت‌شده با روش مستند این اندازه مطابقت ندارد."
                    }
                }
                MeasurementProtocolStatus.NEEDS_SOURCE_REVIEW -> {
                    if (hasLandmarks || observation.techniqueId != null) {
                        errors += "ثبت نقطه یا روش برای این اندازه تا تکمیل مستندات منبع مجاز نیست."
                    }
                }
                MeasurementProtocolStatus.NOT_APPLICABLE -> Unit
            }
            if (observation.origin == MeasurementObservationOrigin.CORRECTED &&
                observation.correctionNote.isNullOrBlank()) {
                errors += "برای مقدار اصلاح‌شده، علت اصلاح الزامی است."
            }
            if (observation.origin != MeasurementObservationOrigin.CORRECTED &&
                !observation.correctionNote.isNullOrBlank()) {
                warnings += "علت اصلاح برای مشاهده‌ای ثبت شده که منشأ آن اصلاح‌شده نیست."
            }
            val expectedSide = when (observation.measurementKey) {
                in leftKeys -> MeasurementSide.LEFT
                in rightKeys -> MeasurementSide.RIGHT
                else -> null
            }
            if (observation.side != expectedSide) {
                errors += "سمت مشاهده با کلید اندازه‌گیری سازگار نیست."
            }
        }

        val duplicateGroups = observations.groupBy { it.measurementKey }
        duplicateGroups.filterValues { it.size > 1 }.keys.forEach { key ->
            errors += "اندازه «${key.label}» در یک جلسه بیش از یک بار ثبت شده است."
        }

        if (observations.map { it.observationId }.toSet().size != observations.size) {
            errors += "شناسه مشاهده‌ها باید یکتا باشند."
        }

        val presentKeys = observations.map { it.measurementKey }.toSet()
        pairedKeys.forEach { (key, counterpart) ->
            if (key in presentKeys && counterpart !in presentKeys) {
                warnings += "اندازه سمت مقابل «${counterpart.label}» در این جلسه ثبت نشده است."
            }
        }

        if (session.status == MeasurementSessionStatus.COMPLETE &&
            observations.any { it.origin == MeasurementObservationOrigin.LEGACY_UNCLASSIFIED }) {
            errors += "سابقه فاقد منشأ مشخص نمی‌تواند جلسه کامل تأییدشده باشد."
        }
        if (session.status == MeasurementSessionStatus.COMPLETE && observations.isEmpty()) {
            errors += "جلسه بدون مشاهده اندازه نمی‌تواند کامل باشد."
        }
        if (session.status == MeasurementSessionStatus.COMPLETE && requiredKeys.isEmpty()) {
            errors += "برای تأیید جلسه کامل، پروفایل نسخه‌دار و کلیدهای ضروری آن باید مشخص باشند."
        }
        if (requiredKeys.any {
                !MeasurementCatalog.isBodyMeasurement(it)
            }) {
            errors += "پروفایل اندازه‌گیری فقط می‌تواند کلیدهای مربوط به بدن را الزامی کند."
        }
        if (session.status == MeasurementSessionStatus.COMPLETE && requiredKeys.isNotEmpty()) {
            val missingKeys = missingRequiredKeys(requiredKeys, observations)
            if (missingKeys.isNotEmpty()) {
                errors += "اندازه‌های ضروری پروفایل ثبت نشده‌اند: " +
                    missingKeys.map { it.label }.sorted().joinToString("، ")
            }
        }
        if (session.status == MeasurementSessionStatus.COMPLETE &&
            session.method == MeasurementCaptureMethod.UNKNOWN) {
            errors += "روش برداشت نامشخص است و جلسه را نمی‌توان کامل تأیید کرد."
        }
        if (session.status == MeasurementSessionStatus.COMPLETE &&
            observations.any { it.measurementKey in pairedKeys } &&
            pairedKeys.any { (key, counterpart) ->
                key in presentKeys && counterpart !in presentKeys
            }) {
            errors += "برای تأیید جلسه کامل، هر اندازه سمت‌دار باید جفت متناظر خود را داشته باشد."
        }

        return MeasurementSessionValidation(errors.distinct(), warnings.distinct())
    }

    /** کلیدهای لازم را فقط از پروفایل معتبر فراخواننده می‌گیرد؛ هیچ پروفایلی حدس زده نمی‌شود. */
    fun missingRequiredKeys(
        requiredKeys: Set<GarmentMeasurementKey>,
        observations: List<MeasurementObservation>
    ): Set<GarmentMeasurementKey> =
        requiredKeys - observations.map { it.measurementKey }.toSet()

    /**
     * Snapshot قدیمی و مشاهده‌های ساختاریافته دو نمایش از یک برداشت‌اند؛
     * کلیدها و مقدارهایشان باید دقیقاً یکسان بماند تا دو سابقه متناقض ساخته نشود.
     */
    fun validateSnapshotConsistency(
        values: Map<GarmentMeasurementKey, Double>,
        observations: List<MeasurementObservation>
    ): List<String> {
        val observationValues = observations.associate { it.measurementKey to it.valueCm }
        return if (values == observationValues) emptyList()
        else listOf("مقادیر Snapshot قدیمی باید دقیقاً با مشاهده‌های ساختاریافته یکسان باشند.")
    }

    /** Snapshot سازگار با نسخه‌های قبلی فقط باید شامل اندازه‌های بدن معتبر باشد. */
    fun validateSnapshotValues(values: Map<GarmentMeasurementKey, Double>): List<String> =
        buildList {
            values.forEach { (key, value) ->
                if (!MeasurementCatalog.isBodyMeasurement(key)) {
                    add("Snapshot اندازه‌گیری فقط می‌تواند شامل اندازه‌های بدن باشد.")
                }
                if (!value.isFinite() || value <= 0.0 || value > 500.0) {
                    add("مقدارهای Snapshot باید عدد معتبر بر حسب سانتی‌متر باشند.")
                }
            }
        }.distinct()
}
