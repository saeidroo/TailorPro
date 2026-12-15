package ir.tailorpro.app

/**
 * سمت مستقل پیمایش تاج آستین؛ جلو و پشت نباید در یک مسیر فرض شوند.
 */
enum class PatternSleeveWalkingSide {
    FRONT,
    BACK
}

/**
 * یک پینِ فعال در دستگاه محلی آستین و محل ثابت متناظر آن در دستگاه مونتاژ.
 */
data class PatternWalkingPivot(
    val localPoint: PatternPointCm,
    val assemblyPoint: PatternPointCm
)

/**
 * وضعیت قابل‌ردیابی پیمایش دوپین آستین.
 *
 * این مدل فقط وضعیت حرکت صلب و جابه‌جایی محور را مدیریت می‌کند؛
 * خودش نقطه تماس یا برخورد منحنی‌ها را تشخیص نمی‌دهد. نقطه پین بعدی
 * باید از حل‌گر تماس معتبر یا ورودی اندازه‌گیری‌شده تأمین شود.
 */
data class PatternSleeveWalkingState(
    val side: PatternSleeveWalkingSide,
    val transform: PatternRigidTransform2D,
    val activePivot: PatternWalkingPivot,
    val stepIndex: Int = 0,
    val accumulatedRotationRadians: Double = 0.0,
    val pinToleranceCm: Double = 1e-6,
    /** Cumulative seam progress, measured from the configured traversal start. */
    val sleeveProgressCm: Double = 0.0,
    val armholeProgressCm: Double = 0.0
) {
    init {
        require(stepIndex >= 0) { "شماره گام پیمایش نمی‌تواند منفی باشد." }
        require(accumulatedRotationRadians.isFinite()) {
            "چرخش تجمعی باید محدود باشد."
        }
        require(sleeveProgressCm.isFinite() && sleeveProgressCm >= 0.0) {
            "پیشروی تجمعی تاج آستین معتبر نیست."
        }
        require(armholeProgressCm.isFinite() && armholeProgressCm >= 0.0) {
            "پیشروی تجمعی حلقه معتبر نیست."
        }
        require(pinToleranceCm.isFinite() && pinToleranceCm >= 0.0) {
            "تلرانس پین معتبر نیست."
        }
        require(activePivot.localPoint.isFinite() && activePivot.assemblyPoint.isFinite()) {
            "مختصات پین فعال معتبر نیست."
        }
        require(
            transform.transformPoint(activePivot.localPoint)
                .distanceTo(activePivot.assemblyPoint) <= pinToleranceCm
        ) { "پین فعال با محل ثابت خود در دستگاه مونتاژ منطبق نیست." }
    }

    /** چرخش یک گام حول پین فعال؛ محل پین در دستگاه مونتاژ ثابت می‌ماند. */
    fun rotateAroundActivePivot(deltaRadians: Double): PatternSleeveWalkingState {
        require(deltaRadians.isFinite()) { "زاویه گام باید محدود باشد." }
        val nextAccumulated = accumulatedRotationRadians + deltaRadians
        require(nextAccumulated.isFinite()) { "چرخش تجمعی خارج از محدوده عددی است." }
        val nextTransform = transform.rotatedAroundLocalPin(
            localPin = activePivot.localPoint,
            fixedPinInAssembly = activePivot.assemblyPoint,
            deltaRadians = deltaRadians,
            pinToleranceCm = pinToleranceCm
        )
        return copy(
            transform = nextTransform,
            stepIndex = stepIndex + 1,
            accumulatedRotationRadians = nextAccumulated
        )
    }

    /**
     * انتقال محور به پین بعدی که باید روی هندسه فعلی آستین قرار داشته باشد.
     * این کار هندسه را جابه‌جا نمی‌کند؛ فقط نقطه تماسِ تثبیت‌شده بعدی را فعال می‌کند.
     */
    fun switchToNextPivot(nextLocalPoint: PatternPointCm): PatternSleeveWalkingState {
        require(nextLocalPoint.isFinite()) { "مختصات پین بعدی معتبر نیست." }
        val nextAssemblyPoint = transform.transformPoint(nextLocalPoint)
        return copy(
            activePivot = PatternWalkingPivot(nextLocalPoint, nextAssemblyPoint),
            stepIndex = stepIndex + 1
        )
    }
}
