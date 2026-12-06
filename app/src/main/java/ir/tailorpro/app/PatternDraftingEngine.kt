package ir.tailorpro.app

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.abs

/**
 * Legacy native drafting prototype for three women's upper-body models.
 * Its bodice geometry is heuristic and is NOT an implementation of the Armstrong
 * Chapter 3 front/back drafting sequence. All coordinates and measurements are
 * centimetres. Do not treat this prototype as a production-approved pattern.
 */
/**
 * Structured fail-closed diagnostic for an armhole target outside the current
 * one-cubic-per-half sleeve-cap family. This does not imply the bodice block
 * or the supported curve family is production-approved.
 */
internal class PatternSleeveCapFitOutOfRangeException(
    val frontHalf: Boolean,
    val targetLengthCm: Double,
    val straightLineLowerBoundCm: Double,
    val minimumSupportedLengthCm: Double,
    val maximumSupportedLengthCm: Double,
    val shortestWithCrownLevelCm: Double
) : IllegalArgumentException(
    "Armhole target ${targetLengthCm} cm cannot be matched by the supported sleeve-cap curve family; " +
        "the straight-line lower bound from underarm to crown is ${straightLineLowerBoundCm} cm, " +
        "so a valid cap cannot be shorter than this distance; supported curve range is " +
        "[${minimumSupportedLengthCm}, ${maximumSupportedLengthCm}] cm " +
        "(shortest with crown level: ${shortestWithCrownLevelCm} cm)"
) {
    fun toPersianUserMessage(): String {
        val side = if (frontHalf) "جلو" else "پشت"
        fun cm(value: Double): String = String.format(java.util.Locale.ROOT, "%.2f", value)
        return "ساخت الگو متوقف شد: طول قوس حلقه آستین $side " +
            "(${cm(targetLengthCm)} سانتی‌متر) با شکل فعلی تاج قابل تطبیق نیست. " +
            "بازه قابل‌ساخت این شکل ${cm(minimumSupportedLengthCm)} تا " +
            "${cm(maximumSupportedLengthCm)} سانتی‌متر است؛ حد مستقیم هندسی " +
            "${cm(straightLineLowerBoundCm)} سانتی‌متر است. " +
            "اندازه‌ها و مبنای ترسیم باید بازبینی شوند؛ این الگو برای برش تأیید نشد."
    }
}

object PatternDraftingEngine {
    val SUPPORTED_GARMENT_IDS = setOf("w_blouse", "w_shirt", "w_tunic")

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

    /** Prevent callers from silently drafting symmetric geometry from side-specific inputs. */
    internal fun requireSupportedMeasurementShape(
        measurementsCm: Map<GarmentMeasurementKey, Double>
    ) {
        val unsupported = measurementsCm.keys
            .filter { it in unsupportedSideSpecificKeys }
            .sortedBy { it.ordinal }
        require(unsupported.isEmpty()) {
            "الگوی فعلی هندسه نامتقارن چپ و راست را پشتیبانی نمی‌کند؛ اندازه‌های سمت‌دار " +
                "نباید نادیده گرفته شوند: " +
                unsupported.joinToString("، ") { it.label }
        }
    }

    /**
     * Legacy compatibility parameter: bustEaseCm is validated but intentionally
     * not distributed across bust, waist, or hip. A source-backed, local ease
     * policy must replace it before any ease is applied to production geometry.
     */
    fun draftBasicBlouse(
        garmentId: String,
        measurementsCm: Map<GarmentMeasurementKey, Double>,
        revision: Int = 1,
        bustEaseCm: Double = 6.0,
        seamAllowanceCm: Double = 1.0,
        geometryObserver: ((PatternPieceGeometry, PatternPieceGeometry) -> Unit)? = null
    ): TailorPatternDocument {
        requireSupportedMeasurementShape(measurementsCm)
        require(garmentId in SUPPORTED_GARMENT_IDS) {
            "Basic blouse block is currently enabled only for the first women's upper-body models"
        }
        require(bustEaseCm.isFinite() && bustEaseCm in 0.0..20.0) { "Bust ease must be 0–20 cm" }
        require(seamAllowanceCm.isFinite() && seamAllowanceCm in 0.0..3.0) { "Seam allowance must be 0–3 cm" }

        fun value(key: GarmentMeasurementKey): Double {
            val result = measurementsCm[key]
                ?: throw IllegalArgumentException("Missing measurement: ${key.label}")
            require(result.isFinite() && result in 1.0..500.0) { "Invalid measurement: ${key.label}" }
            return result
        }

        val bust = value(GarmentMeasurementKey.BUST)
        val waist = value(GarmentMeasurementKey.WAIST)
        val hip = value(GarmentMeasurementKey.HIP)
        val waistToHip = value(GarmentMeasurementKey.WAIST_TO_HIP)
        require(waistToHip in 5.0..35.0) {
            "Waist-to-hip depth must be measured within the supported 5–35 cm range"
        }
        val backNeckWidth = value(GarmentMeasurementKey.BACK_NECK_WIDTH)
        val frontAcrossShoulder = value(GarmentMeasurementKey.FRONT_ACROSS_SHOULDER)
        val backAcrossShoulder = value(GarmentMeasurementKey.BACK_ACROSS_SHOULDER)
        val frontShoulderSlope = value(GarmentMeasurementKey.FRONT_SHOULDER_SLOPE)
        val backShoulderSlope = value(GarmentMeasurementKey.BACK_SHOULDER_SLOPE)
        val shoulderLength = value(GarmentMeasurementKey.SHOULDER_LENGTH)
        val frontBustArc = value(GarmentMeasurementKey.FRONT_BUST_ARC)
        val backArc = value(GarmentMeasurementKey.BACK_ARC)
        val frontBustDepth = value(GarmentMeasurementKey.FRONT_BUST_DEPTH)
        val frontBustSpan = value(GarmentMeasurementKey.FRONT_BUST_SPAN)
        val frontWaistArc = value(GarmentMeasurementKey.FRONT_WAIST_ARC)
        val backWaistArc = value(GarmentMeasurementKey.BACK_WAIST_ARC)
        val frontDartPlacement = value(GarmentMeasurementKey.FRONT_DART_PLACEMENT)
        val backDartPlacement = value(GarmentMeasurementKey.BACK_DART_PLACEMENT)
        val frontStrap = value(GarmentMeasurementKey.FRONT_STRAP)
        val sideLength = value(GarmentMeasurementKey.SIDE_LENGTH)
        val frontCross = value(GarmentMeasurementKey.FRONT_CROSS)
        val backCross = value(GarmentMeasurementKey.BACK_CROSS)
        // Armstrong Chapter 3 uses A–B = Full Length (#6), then B–D = Center
        // Length (#5). D is the center-front/back neckline endpoint; B is the waist.
        // The front A–B includes 1/8 inch, while the back A–B does not.
        // Shoulder endpoints are constructed separately below; curve shaping,
        // armscye, waist shaping and darts remain preliminary heuristics.
        val backCenterLength = value(GarmentMeasurementKey.BACK_BODICE_LENGTH)
        val frontCenterLength = value(GarmentMeasurementKey.FRONT_BODICE_LENGTH)
        val backFullLength = value(GarmentMeasurementKey.BACK_FULL_LENGTH)
        val frontFullLength = value(GarmentMeasurementKey.FRONT_FULL_LENGTH)
        val frontLandmarks = BodiceCenterlineLandmarks.front(frontFullLength, frontCenterLength)
        val backLandmarks = BodiceCenterlineLandmarks.back(backFullLength, backCenterLength)
        val sleeveLength = value(GarmentMeasurementKey.SLEEVE_LENGTH)
        val upperArm = value(GarmentMeasurementKey.UPPER_ARM)
        val wrist = value(GarmentMeasurementKey.WRIST)
        val garmentLength = value(GarmentMeasurementKey.DRESS_LENGTH)
        require(hip >= waist * 0.85) { "Hip measurement is inconsistent with waist" }
        require(backNeckWidth in 4.0..15.0) {
            "عرض گردن پشت (#12) باید بین ۴ تا ۱۵ سانتی‌متر باشد."
        }
        require(frontAcrossShoulder in 15.0..35.0 && backAcrossShoulder in 15.0..35.0) {
            "Front and back across-shoulder measurements must be within 15–35 cm"
        }
        require(frontShoulderSlope in 30.0..55.0 && backShoulderSlope in 30.0..55.0) {
            "Front and back shoulder slopes must be within 30–55 cm"
        }
        require(shoulderLength in 7.0..20.0) {
            "Shoulder length must be within 7–20 cm"
        }
        require(frontBustArc in 15.0..40.0 && backArc in 15.0..40.0) {
            "قوس سینه جلو و قوس پشت باید هرکدام بین ۱۵ تا ۴۰ سانتی‌متر باشند."
        }
        require(frontBustDepth in 15.0..40.0) {
            "عمق سینه جلو (#9) باید بین ۱۵ تا ۴۰ سانتی‌متر باشد."
        }
        require(frontBustSpan in 5.0..20.0) {
            "نیم‌فاصله سینه جلو (#10) باید بین ۵ تا ۲۰ سانتی‌متر باشد."
        }
        require(frontWaistArc in 10.0..35.0 && backWaistArc in 10.0..35.0) {
            "قوس کمر جلو و پشت (#19) باید هرکدام بین ۱۰ تا ۳۵ سانتی‌متر باشند."
        }
        require(frontDartPlacement in 5.0..25.0 && backDartPlacement in 5.0..25.0) {
            "محل پنس جلو و پشت (#20) باید هرکدام بین ۵ تا ۲۵ سانتی‌متر باشند."
        }
        require(frontStrap in 25.0..55.0) {
            "بند جدید جلو (#8) باید بین ۲۵ تا ۵۵ سانتی‌متر باشد."
        }
        require(sideLength in 10.0..35.0) {
            "طول پهلو (#11) باید بین ۱۰ تا ۳۵ سانتی‌متر باشد."
        }
        require(frontCross in 18.0..60.0 && backCross in 18.0..60.0) {
            "Front and back cross measurements must each be within 18–60 cm"
        }
        // Chapter 3 uses separate across-chest (#15) and across-back (#16)
        // construction widths, each with 1/4 inch ease. The input fields store
        // the full bilateral span, so halve only for a centred/symmetric form.
        val frontAcrossChestGuide = frontCross / 2.0 + 0.635
        val backAcrossGuide = backCross / 2.0 + 0.635
        require(frontAcrossChestGuide < frontBustArc + 0.635 &&
            backAcrossGuide < backArc + 1.905) {
            "Across-chest and across-back guide widths must remain inside their corresponding measured bust-arc blocks"
        }
        require(frontLandmarks.pointB.y + waistToHip < garmentLength &&
            backLandmarks.pointB.y + waistToHip < garmentLength) {
            "Garment length must extend below the measured hip line"
        }
        require(sleeveLength > 10.0 && upperArm > wrist * 0.75) { "Sleeve measurements are inconsistent" }

        // Chapter 3 B–E widths are separate measured arcs plus source allowances.
        val frontBustWidth = frontBustArc + 0.635 // #17 + 1/4 inch
        val backBustWidth = backArc + 1.905 // #18 + 3/4 inch
        require(frontBustSpan + 0.635 < frontBustWidth) {
            "نقطه سینه بر پایه نیم‌فاصله (#10) باید داخل عرض قوس سینه جلو (#17) قرار بگیرد."
        }
        // The legacy global bust-ease parameter must never alter hip geometry.
        // Hip ease remains unapplied until a separate, source-backed policy exists.
        val quarterHip = hip / 4.0
        // قوس کمر (#19) یک اندازه مستقل از خط مرکزی تا پهلو است؛
        // آزادی یک‌چهارم اینچ به هر نیم‌الگو افزوده می‌شود.
        val frontWaistWidth = frontWaistArc + 0.635
        // مقدار پنس جلو در این نمونه اولیه هنوز برآوردی است؛ مقدار استاندارد شخصی‌سازی‌شده بعداً تکمیل می‌شود.
        val frontDartIntake = min(3.0, max(1.5, (bust - waist) / 20.0))
        // در دستور پایه آرمسترانگ برای پشت، ۱٫۵ اینچ جای پنس نیز به عرض افزوده می‌شود.
        val backDartIntake = BACK_WAIST_DART_INTAKE_CM
        val backWaistWidth = backWaistArc + 0.635 + backDartIntake
        require(frontDartPlacement + frontDartIntake < frontWaistWidth) {
            "محل پنس جلو (#20) باید پیش از انتهای قوس کمر جلو (#19) باشد."
        }
        require(backDartPlacement + backDartIntake < backWaistWidth) {
            "محل پنس پشت (#20) باید داخل عرض قوس کمر پشت (#19) قرار بگیرد."
        }
        require(bust / 4.0 > 10.0 && waist / 4.0 > 8.0 && quarterHip > 10.0)

        // Source-derived shoulder and neckline landmarks. Back Neck (#12) is
        // supplied as its own one-sided measurement; it is not derived from NECK.
        val frontShoulder = BodiceShoulderLandmarks.front(
            frontLandmarks, frontAcrossShoulder, frontShoulderSlope, shoulderLength
        )
        val backShoulder = BodiceShoulderLandmarks.back(
            backLandmarks, backAcrossShoulder, backShoulderSlope, shoulderLength, backNeckWidth
        )
        // Source-based Figure 3 point N: #8 + 1/8 inch from I to the E line.
        // The side-waist and N/O/P construction below is still a separate
        // provisional approximation; do not use its coordinates as point N.
        val frontStrapLandmark = BodiceFrontStrapLandmark.locateN(
            frontShoulder.neckPoint,
            frontBustWidth,
            frontStrap,
            frontLandmarks.pointB.y
        )
        // H روی خط G–B با عمق سینه (#9) تعیین می‌شود.
        // نقطه K از نیم‌فاصله سینه (#10) ساخته می‌شود؛ نقطه M حلقه،
        // جداگانه از L و عرض سینه (#15) + ۱/۴ اینچ تعیین می‌شود.
        // مختصات کامل L/M هنوز در موتور بازسازی نشده است؛ #10 را M فرض نکن.
        val frontBustDepthLineLength = frontShoulder.slopePoint.distanceTo(frontLandmarks.pointB)
        require(frontBustDepth < frontBustDepthLineLength) {
            "عمق سینه (#9) باید از طول خط شیب G تا خط کمر B کمتر باشد."
        }
        val bustDepthRatio = frontBustDepth / frontBustDepthLineLength
        val frontBustLevel = PatternPointCm(
            frontShoulder.slopePoint.x +
                (frontLandmarks.pointB.x - frontShoulder.slopePoint.x) * bustDepthRatio,
            frontShoulder.slopePoint.y +
                (frontLandmarks.pointB.y - frontShoulder.slopePoint.y) * bustDepthRatio
        )
        // Figure 2: J is on the centre-front line level with H. K is measured
        // from J along J-H by #10 + 1/4 inch. D-L is half D-J; L-M is
        // #15 + 1/4 inch. M's vertical square guide is bounded by A and B.
        val frontBustPointJ = PatternPointCm(0.0, frontBustLevel.y)
        val frontJToH = frontBustLevel.distanceTo(frontBustPointJ)
        require(frontJToH > 0.0) {
            "خط J–H برای ساخت نقطه K باید طول مثبت داشته باشد."
        }
        val frontBustPointK = PatternPointCm(
            frontBustPointJ.x +
                (frontBustLevel.x - frontBustPointJ.x) / frontJToH * (frontBustSpan + 0.635),
            frontBustPointJ.y +
                (frontBustLevel.y - frontBustPointJ.y) / frontJToH * (frontBustSpan + 0.635)
        )
        val frontDToJMidpointL = PatternPointCm(
            (frontLandmarks.pointD.x + frontBustPointJ.x) / 2.0,
            (frontLandmarks.pointD.y + frontBustPointJ.y) / 2.0
        )
        val frontAcrossChestPointM = PatternPointCm(
            frontDToJMidpointL.x + frontAcrossChestGuide,
            frontDToJMidpointL.y
        )
        val frontAcrossChestSquareGuide = listOf(
            PatternPointCm(frontAcrossChestPointM.x, frontLandmarks.pointA.y),
            PatternPointCm(frontAcrossChestPointM.x, frontLandmarks.pointB.y)
        )
        // Figure 9: D-S is one quarter of D-B. S-T is #16 + 1/4 inch;
        // square a vertical construction guide up and down from T.
        val backDToB = backLandmarks.pointD.distanceTo(backLandmarks.pointB)
        val backPointS = PatternPointCm(
            backLandmarks.pointD.x +
                (backLandmarks.pointB.x - backLandmarks.pointD.x) * 0.25,
            backLandmarks.pointD.y +
                (backLandmarks.pointB.y - backLandmarks.pointD.y) * 0.25
        )
        require(backDToB > 0.0) {
            "خط D–B پشت برای ساخت نقطه S باید طول مثبت داشته باشد."
        }
        val backPointT = PatternPointCm(
            backPointS.x + backAcrossGuide,
            backPointS.y
        )
        val backAcrossSquareGuide = listOf(
            PatternPointCm(backPointT.x, backLandmarks.pointA.y),
            PatternPointCm(backPointT.x, backLandmarks.pointB.y)
        )
        val frontWaistX = frontWaistWidth
        val backWaistX = backWaistWidth

        fun bodyPiece(
            id: String,
            title: String,
            waistY: Double,
            centerNeckY: Double,
            waistX: Double,
            shoulderLandmarks: BodiceShoulderLandmarks,
            upperWidthCm: Double,
            front: Boolean
        ): PatternPieceGeometry {
            val centerNeck = PatternPointCm(0.0, centerNeckY)
            val neckOuter = shoulderLandmarks.neckPoint
            val shoulderTip = shoulderLandmarks.shoulderTip
            val waistSide: PatternPointCm
            val underarm: PatternPointCm
            val frontSideConstruction: List<PatternPointCm>?
            val frontOffsetConstruction: List<PatternPointCm>?
            val frontWaistConstruction: List<PatternPointCm>?
            var frontWaistDartConstruction: FrontWaistDartConstruction? = null
            val backSquareConstruction: List<PatternPointCm>?
            if (front) {
                // Armstrong Fig. 3: N is the measured #8 + 1/8 in intersection
                // on E; O is squared up by #11; P is offset 1 1/4 in outward.
                val pointN = frontStrapLandmark.pointN
                val pointO = PatternPointCm(pointN.x, pointN.y - sideLength)
                require(pointO.y > shoulderTip.y) {
                    "طول پهلو (#11) نقطه O را بالاتر از خط شانه قرار می‌دهد."
                }
                val outwardOffset = 3.175
                require(sideLength > outwardOffset) {
                    "طول پهلو (#11) برای ساخت مثلث کمکی N-O-P کافی نیست."
                }
                // Solve the isosceles N-O-P construction: N-O = O-P = #11,
                // while the direct N-P distance is exactly 1 1/4 inches.
                val halfBaseVertical = outwardOffset * outwardOffset / (2.0 * sideLength)
                val outwardHorizontalRun = sqrt(
                    outwardOffset * outwardOffset - halfBaseVertical * halfBaseVertical
                )
                val pointP = PatternPointCm(
                    pointN.x + outwardHorizontalRun,
                    pointN.y - halfBaseVertical
                )
                val waistPointF = PatternPointCm(
                    frontDartPlacement, waistY + 0.47625
                )
                // Figure 4: B–F is #20; P–Q is #19 + 1/4 inch less B–F.
                // Keep the equal K–F / K–R construction explicit. The final
                // dart remains preliminary until its bust-point offset and
                // folded waist curves are source-verified.
                frontWaistDartConstruction = FrontWaistDartConstruction.calculate(
                    pointB = PatternPointCm(0.0, waistY),
                    pointF = waistPointF,
                    pointP = pointP,
                    bustPointK = frontBustPointK,
                    frontWaistArcCm = frontWaistArc
                )
                underarm = pointO
                waistSide = pointP
                frontSideConstruction = listOf(pointN, pointO)
                frontOffsetConstruction = listOf(pointN, pointP)
                frontWaistConstruction = listOf(pointP, waistPointF)
                backSquareConstruction = null
            } else {
                // Armstrong Fig. 8: J-M is squared down 3/16 in; M-N is #11.
                // M is the back waist-arc endpoint; N lies on the vertical E line.
                val pointM = PatternPointCm(waistX, waistY + 0.47625)
                val horizontalRun = upperWidthCm - pointM.x
                require(sideLength > kotlin.math.abs(horizontalRun)) {
                    "طول پهلو (#11) برای فاصله افقی M تا خط کناری پشت کافی نیست."
                }
                val verticalRun = sqrt(sideLength * sideLength - horizontalRun * horizontalRun)
                val pointN = PatternPointCm(upperWidthCm, pointM.y - verticalRun)
                require(pointN.y > shoulderTip.y) {
                    "طول پهلو (#11) نقطه N پشت را بالاتر از خط شانه قرار می‌دهد."
                }
                underarm = pointN
                waistSide = pointM
                frontSideConstruction = null
                frontOffsetConstruction = null
                frontWaistConstruction = null
                backSquareConstruction = listOf(
                    PatternPointCm(waistX, waistY), pointM
                )
            }
            require(waistSide.y + waistToHip < garmentLength) {
                "طول پهلو و فاصله کمر تا باسن باید نقطه پهلو را بالاتر از انتهای الگو نگه دارند."
            }
            // خط کمر از مرکز B تا نقطه واقعی پهلوی همین نیم‌الگو امتداد دارد.
            // در جلو، P با ساخت #8/#11 تعیین می‌شود و الزاماً x برابر عرض قوس کمر نیست؛
            // بنابراین نسبت باید بر مختصات واقعی waistSide تقسیم شود، نه waistX ورودی.
            require(waistSide.x.isFinite() && waistSide.x > 0.0) {
                "نقطه پهلوی کمر باید در سمت مثبت و با مختصات معتبر قرار بگیرد."
            }
            fun waistlineYAt(x: Double): Double = if (front) {
                waistY + (waistSide.y - waistY) * (x / waistSide.x)
            } else {
                // Figure 8: B–J خط افقی کمر است؛ J–M فقط ۳/۱۶ اینچ
                // به پایین مربع می‌شود. محل پنس بین B و J قرار دارد.
                if (x <= waistSide.x) waistY else waistSide.y
            }

            val dartIntake = if (front) frontDartIntake else backDartIntake
            val dartPlacement = if (front) frontDartPlacement else backDartPlacement
            // Figure 8 پشت: ساق‌ها از نقطه O تا ۱/۸ اینچ پس از I و K
            // ادامه می‌یابند؛ پنس جلوی فعلی هنوز هندسه‌ای مقدماتی و مستقل دارد.
            val backDartLegExtension = if (front) 0.0 else BACK_DART_LEG_EXTENSION_CM
            require(
                dartPlacement - backDartLegExtension > 0.0 &&
                    dartPlacement + dartIntake + backDartLegExtension < waistSide.x
            ) {
                "پایه‌های پنس با امتداد روش رسم باید به‌طور کامل روی خط کمر واقعی قرار بگیرند."
            }
            val hipSide = PatternPointCm(quarterHip, waistSide.y + waistToHip)
            val hemSide = PatternPointCm(quarterHip, garmentLength)
            val hemCenter = PatternPointCm(0.0, garmentLength)
            // شکل ۵ جلو: قوس از G به M می‌رسد و روی خط راهنمای عمودی پایان می‌یابد.
            // اتصال M تا O بخشی از پهلو است، نه ادامه حلقه آستین.
            // شکل ۱۰ پشت: منحنی H تا N باید از T روی خط راهنمای پشت عبور کند.
            val armholeEnd = if (front) frontAcrossChestPointM else underarm
            val armControl1: PatternPointCm
            val armControl2: PatternPointCm
            if (front) {
                require(frontAcrossChestPointM.x < shoulderTip.x) {
                    "نقطه M باید در سمت داخلی نقطه G و روی خط راهنمای سینه قرار بگیرد."
                }
                armControl1 = PatternPointCm(
                    shoulderTip.x + (frontAcrossChestPointM.x - shoulderTip.x) * 0.45,
                    shoulderTip.y + (frontAcrossChestPointM.y - shoulderTip.y) * 0.45
                )
                // مماس انتهایی عمودی است؛ منحنی پس از خط مربع‌شده ادامه پیدا نمی‌کند.
                armControl2 = PatternPointCm(
                    frontAcrossChestPointM.x,
                    frontAcrossChestPointM.y -
                        (frontAcrossChestPointM.y - shoulderTip.y) * 0.18
                )
            } else {
                require(
                    (shoulderTip.x - backPointT.x) * (underarm.x - backPointT.x) > 0.0
                ) {
                    "نقاط H و N باید در یک سوی خط راهنمای T قرار بگیرند تا منحنی فقط آن را لمس کند."
                }
                val targetControlSum = PatternPointCm(
                    (8.0 * backPointT.x - shoulderTip.x - underarm.x) / 3.0,
                    (8.0 * backPointT.y - shoulderTip.y - underarm.y) / 3.0
                )
                // شرط B(0.5)=T: مجموع دو کنترل‌پوینت از رابطه بالا به دست می‌آید.
                // شرط مشتق افقی صفر در T: C2.x-C1.x = H.x-N.x؛
                // در نتیجه منحنی در T مماس خط عمودی guide می‌شود، نه اینکه از آن عبور کند.
                val controlDifferenceX = shoulderTip.x - underarm.x
                val control1X = (targetControlSum.x - controlDifferenceX) / 2.0
                val control2X = (targetControlSum.x + controlDifferenceX) / 2.0
                armControl1 = PatternPointCm(
                    control1X,
                    shoulderTip.y + (backPointT.y - shoulderTip.y) * 0.45
                )
                armControl2 = PatternPointCm(
                    control2X,
                    targetControlSum.y - armControl1.y
                )
            }
            val armholeCurve = PatternSegment.CubicBezier(
                shoulderTip, armControl1, armControl2, armholeEnd
            )
            // A fold edge has no seam allowance; a button-front shirt center edge is a cut edge.
            val centerAllowanceCm = if (front && garmentId == "w_shirt") seamAllowanceCm else 0.0
            // The front French-curve construction stops at M, but the
            // source boundary continues from M to underarm point O before the
            // side seam begins. Keep that straight transition in the measured
            // armscye seam (not in the side seam), otherwise sleeve fitting
            // silently omits the M–O segment.
            val armholeSegments = if (front) {
                listOf(armholeCurve, PatternSegment.Line(armholeEnd, underarm))
            } else {
                listOf(armholeCurve)
            }
            val sideUpperSegments = listOf(PatternSegment.Line(underarm, waistSide))
            val edges = listOf(
                PatternEdge("$id-neck", listOf(PatternSegment.CubicBezier(
                    centerNeck,
                    PatternPointCm(centerNeck.x, centerNeck.y * 0.35),
                    PatternPointCm(neckOuter.x * 0.55, neckOuter.y), neckOuter
                )), seamAllowanceCm),
                PatternEdge("$id-shoulder", listOf(PatternSegment.Line(neckOuter, shoulderTip)), seamAllowanceCm),
                PatternEdge("$id-armhole", armholeSegments, seamAllowanceCm),
                PatternEdge("$id-side-upper", sideUpperSegments, seamAllowanceCm),
                PatternEdge("$id-side-waist-to-hip", listOf(PatternSegment.Line(waistSide, hipSide)), seamAllowanceCm),
                PatternEdge("$id-side-hip-to-hem", listOf(PatternSegment.Line(hipSide, hemSide)), seamAllowanceCm),
                PatternEdge("$id-hem", listOf(PatternSegment.Line(hemSide, hemCenter)), seamAllowanceCm),
                PatternEdge("$id-center", listOf(PatternSegment.Line(hemCenter, centerNeck)), centerAllowanceCm)
            )
            // شماره ۲۰ محل پایه آغازین پنس را از خط مرکزی مشخص می‌کند.
            // پایه دوم به اندازه بازشدگی پنس از آن فاصله می‌گیرد.
            val dartCenter = dartPlacement + dartIntake / 2.0
            val dartHalf = dartIntake / 2.0
            val dartApex = if (front) {
                // Figure 4 places the dart point 5/8 inch below bust point K.
                // K lies on the G–B bust-depth line; "below" follows K toward waist
                // point B along that same construction line (not a global vertical).
                val towardWaistX = frontLandmarks.pointB.x - frontBustPointK.x
                val towardWaistY = frontLandmarks.pointB.y - frontBustPointK.y
                val towardWaistLength = frontBustPointK.distanceTo(frontLandmarks.pointB)
                require(towardWaistLength > 1.5875) {
                    "فاصله نقطه سینه K تا کمر B برای تعیین نوک پنس کافی نیست."
                }
                PatternPointCm(
                    frontBustPointK.x + towardWaistX / towardWaistLength * 1.5875,
                    frontBustPointK.y + towardWaistY / towardWaistLength * 1.5875
                )
            } else {
                // Figure 8: از L روی خط کمر، به‌اندازه طول پهلو (#11)
                // منهای ۱ اینچ، عمود به بالا تا نقطه O رسم می‌شود.
                val verticalRise = sideLength - BACK_DART_APEX_SIDE_LENGTH_OFFSET_CM
                require(verticalRise > 0.0) {
                    "ارتفاع ساخت نقطه O پنس پشت باید مثبت باشد."
                }
                PatternPointCm(dartCenter, waistlineYAt(dartCenter) - verticalRise)
            }
            // Figure 4: after moving the apex 5/8 inch below K, redraw
            // both final dart legs from that new apex to the constructed F and R.
            // K–F and K–R remain construction measurements, not final dart legs.
            val frontWaistDart = frontWaistDartConstruction
            val dartLegStart = if (front) {
                PatternPointCm(frontDartPlacement, waistY + 0.47625)
            } else {
                PatternPointCm(
                    dartCenter - dartHalf - backDartLegExtension,
                    waistlineYAt(dartCenter - dartHalf - backDartLegExtension)
                )
            }
            val dartLegEnd = if (front) {
                requireNotNull(frontWaistDart).finalDartLegEnd(
                    bustPointK = frontBustPointK,
                    finalApex = dartApex,
                    pointF = dartLegStart
                )
            } else {
                PatternPointCm(
                    dartCenter + dartHalf + backDartLegExtension,
                    waistlineYAt(dartCenter + dartHalf + backDartLegExtension)
                )
            }
            val dart = PatternDart(
                "$id-waist-dart",
                dartApex,
                dartLegStart,
                dartLegEnd,
                // Front F/R do not yet share a proven attachment line; do not publish a false anchor.
                attachmentLineId = if (front) null else "$id-waistline",
                internalLineAnchors = if (front) null else PatternDartInternalLineAnchorPair(
                    legStart = PatternInternalLineAnchor("$id-waistline", 0, dartLegStart.x / waistX),
                    legEnd = PatternInternalLineAnchor("$id-waistline", 0, dartLegEnd.x / waistX)
                ),
                // آرمسترانگ: اضافه پنس کمر به سمت مرکز جلو/پشت خوابانده می‌شود.
                // شکل نهایی درز با کاپ‌کردن الگو و ردیابی خط درز تعیین می‌شود.
                foldDirection = PatternDartFoldDirection.TOWARD_CENTERLINE,
                excessSide = PatternDartExcessSide.BACK_SIDE_OF_PATTERN,
                foldMethod = PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM
            )
            return PatternPieceGeometry(
                id = id,
                title = title,
                edges = edges,
                darts = listOf(dart),
                internalLines = buildList {
                    // Armstrong B–E: measured arc plus its front/back allowance.
                    // Preserve the 11-inch square-up as a construction guide; the
                    // armhole's vertical placement is still a separate heuristic.
                    add(PatternInternalLine("$id-bust-arc-base", listOf(
                        PatternPointCm(0.0, waistY), PatternPointCm(upperWidthCm, waistY)
                    )))
                    add(PatternInternalLine("$id-bust-arc-square-up", listOf(
                        PatternPointCm(upperWidthCm, waistY),
                        PatternPointCm(upperWidthCm, waistY - 27.94)
                    )))
                    add(PatternInternalLine("$id-waist-arc-19", listOf(
                        PatternPointCm(0.0, waistY),
                        PatternPointCm(
                            if (front) frontWaistArc else backWaistArc,
                            waistlineYAt(if (front) frontWaistArc else backWaistArc)
                        )
                    )))
                    add(PatternInternalLine("$id-dart-placement-20", listOf(
                        PatternPointCm(0.0, waistY),
                        PatternPointCm(dartPlacement, waistlineYAt(dartPlacement))
                    )))
                    if (!front) {
                        // I–K عرض پنس اندازه‌گیری‌شده است؛ ساق‌های نهایی از آن
                        // عبور می‌کنند، بنابراین خط مرجع I–K را جدا نگه می‌داریم.
                        add(PatternInternalLine("$id-dart-intake-i-k", listOf(
                            PatternPointCm(dartPlacement, waistY),
                            PatternPointCm(dartPlacement + dartIntake, waistY)
                        )))
                    }
                    add(PatternInternalLine("$id-waistline", if (front) {
                        listOf(PatternPointCm(0.0, waistY), waistSide)
                    } else {
                        // خط کمر پشت از B تا J افقی است و سپس J–M سه‌شانزدهم اینچ
                        // به پایین می‌رود؛ آن را به‌صورت دو پاره مستقل نگه می‌داریم.
                        listOf(
                            PatternPointCm(0.0, waistY),
                            PatternPointCm(waistX, waistY),
                            waistSide
                        )
                    }))
                    add(PatternInternalLine("$id-side-length-11", listOf(underarm, waistSide)))
                    if (front) {
                        add(PatternInternalLine("front-strap-8", listOf(
                            shoulderLandmarks.neckPoint, frontStrapLandmark.pointN
                        )))
                        add(PatternInternalLine("front-side-length-construction-11", frontSideConstruction!!))
                        add(PatternInternalLine("front-side-offset-1-25", frontOffsetConstruction!!))
                        add(PatternInternalLine("front-waistline-p-f", frontWaistConstruction!!))
                        val waistDart = requireNotNull(frontWaistDartConstruction)
                        add(PatternInternalLine("front-waist-allocation-p-q", listOf(
                            waistSide, waistDart.pointQ
                        )))
                        // Preserve K–Q as a construction guide so the equal-leg
                        // ray used to derive R remains auditable in the pattern IR.
                        add(PatternInternalLine("front-waist-dart-k-q", listOf(
                            frontBustPointK, waistDart.pointQ
                        )))
                        add(PatternInternalLine("front-dart-equal-leg-k-f", listOf(
                            frontBustPointK, PatternPointCm(
                                frontDartPlacement, waistY + 0.47625
                            )
                        )))
                        add(PatternInternalLine("front-dart-equal-leg-k-r", listOf(
                            frontBustPointK, waistDart.pointR
                        )))
                        add(PatternInternalLine("front-dart-apex-offset-5-8", listOf(
                            frontBustPointK, dartApex
                        )))
                    } else {
                        add(PatternInternalLine("back-side-square-down-3-16", backSquareConstruction!!))
                    }
                    add(PatternInternalLine("$id-hipline", listOf(
                        PatternPointCm(0.0, waistY + waistToHip),
                        hipSide
                    )))
                    if (!front) {
                        add(PatternInternalLine("back-center-quarter-d-b", listOf(
                            backLandmarks.pointD, backPointS
                        )))
                        add(PatternInternalLine("back-across-16-s-t", listOf(
                            backPointS, backPointT
                        )))
                        add(PatternInternalLine("back-across-square-guide", backAcrossSquareGuide))
                    }
                    if (front) {
                        add(PatternInternalLine("front-bust-depth-9", listOf(
                            frontShoulder.slopePoint, frontBustLevel
                        )))
                        add(PatternInternalLine("front-bust-span-10-j-k", listOf(
                            frontBustPointJ, frontBustPointK
                        )))
                        add(PatternInternalLine("front-center-half-d-j", listOf(
                            frontLandmarks.pointD, frontDToJMidpointL
                        )))
                        add(PatternInternalLine("front-across-chest-15-l-m", listOf(
                            frontDToJMidpointL, frontAcrossChestPointM
                        )))
                        add(PatternInternalLine(
                            "front-across-chest-square-guide", frontAcrossChestSquareGuide
                        ))
                    }
                    if (front && garmentId == "w_shirt") {
                        add(PatternInternalLine("button-placket-fold", listOf(
                            PatternPointCm(3.0, 0.0), PatternPointCm(3.0, garmentLength)
                        )))
                        add(PatternInternalLine("button-placket-edge", listOf(
                            PatternPointCm(6.0, 0.0), PatternPointCm(6.0, garmentLength)
                        )))
                    }
                    if (garmentId == "w_tunic") {
                        add(PatternInternalLine("$id-side-slit-guide", listOf(
                            PatternPointCm(quarterHip, garmentLength - 15.0),
                            PatternPointCm(quarterHip, garmentLength)
                        )))
                    }
                },
                grainline = PatternGrainline(PatternPointCm(quarterHip * 0.45, waistY + 2.0),
                    PatternPointCm(quarterHip * 0.45, garmentLength - 2.0)),
                label = PatternLabel(title + " — نیم‌الگوی " + if (front) "جلو" else "پشت",
                    cutQuantity = if (front && garmentId == "w_shirt") 2 else 1,
                    cutOnFold = !(front && garmentId == "w_shirt"))
            )
        }

        // Preliminary sleeve prototype. The selected source describes walking each
        // cap half against its matching bodice armscye and balancing the actual ease.
        // This solver instead imposes equal 1.75 cm targets on two heuristic bodice
        // curves. That is a project experiment, not Armstrong-equivalent construction.
        val frontBody = bodyPiece(
            "front", "بالاتنه جلو",
            waistY = frontLandmarks.pointB.y,
            centerNeckY = frontLandmarks.pointD.y,
            waistX = frontWaistX,
            shoulderLandmarks = frontShoulder,
            upperWidthCm = frontBustWidth,
            front = true
        )
        val backBody = bodyPiece(
            "back", "بالاتنه پشت",
            waistY = backLandmarks.pointB.y,
            centerNeckY = backLandmarks.pointD.y,
            waistX = backWaistX,
            shoulderLandmarks = backShoulder,
            upperWidthCm = backBustWidth,
            front = false
        )
        // Capture-only seam: observers receive the exact immutable production objects.
        // The default null path performs no work and preserves normal drafting behavior.
        geometryObserver?.invoke(frontBody, backBody)
        // All lengths used for sleeve fitting and notch offsets share the
        // converged adaptive arc-length measurement, not polyline sampling.
        fun measuredEdgeLengthCm(edge: PatternEdge): Double {
            val measurement = PatternGeometryMetrics.edgeArcLengthMeasurementCm(edge)
            require(measurement.converged && measurement.lengthCm.isFinite()) {
                "Adaptive arc-length measurement did not converge for edge: ${edge.id}"
            }
            return measurement.lengthCm
        }
        val frontArmholeLength = measuredEdgeLengthCm(
            frontBody.edges.single { it.id == "front-armhole" }
        )
        val backArmholeLength = measuredEdgeLengthCm(
            backBody.edges.single { it.id == "back-armhole" }
        )
        val sleeveWidth = upperArm + SLEEVE_BICEP_EASE_CM
        // عمق تاج آستین هنوز مقدار آزمایشی مستقل است؛ دیگر کنترل‌کننده حلقه بالاتنه نیست.
        val sleeveCapDepthCm = max(18.0, bust / 6.0 + 6.0)
        val sleeveTopLeft = PatternPointCm(0.0, sleeveCapDepthCm * 0.35)
        val sleeveTopRight = PatternPointCm(sleeveWidth, sleeveCapDepthCm * 0.35)
        require(sleeveLength > sleeveTopLeft.y && sleeveLength > sleeveTopRight.y) {
            "Sleeve length must extend below both sleeve-cap underarm endpoints"
        }
        val sleeveCrown = PatternPointCm(sleeveWidth / 2.0, 0.0)
        val frontCapCurve = fitSleeveCapHalf(
            start = sleeveTopLeft,
            crown = sleeveCrown,
            widthCm = sleeveWidth,
            targetLengthCm = frontArmholeLength + SLEEVE_CAP_HALF_EASE_CM,
            frontHalf = true
        )
        val backCapCurve = fitSleeveCapHalf(
            start = sleeveTopRight,
            crown = sleeveCrown,
            widthCm = sleeveWidth,
            targetLengthCm = backArmholeLength + SLEEVE_CAP_HALF_EASE_CM,
            frontHalf = false
        )
        val sleeveHemWidth = wrist + 3.0
        val sleeveHemLeft = PatternPointCm((sleeveWidth - sleeveHemWidth) / 2.0, sleeveLength)
        val sleeveHemRight = PatternPointCm((sleeveWidth + sleeveHemWidth) / 2.0, sleeveLength)
        require(sleeveHemLeft.x >= 0.0 && sleeveHemRight.x < sleeveWidth) {
            "Wrist width is too large for the upper-arm measurement"
        }
        val sleeve = PatternPieceGeometry(
            id = "sleeve",
            title = "آستین پایه",
            edges = listOf(
                PatternEdge("sleeve-cap-front", listOf(frontCapCurve), seamAllowanceCm),
                PatternEdge("sleeve-cap-back", listOf(backCapCurve), seamAllowanceCm),
                PatternEdge("sleeve-right", listOf(PatternSegment.Line(sleeveTopRight, sleeveHemRight)), seamAllowanceCm),
                PatternEdge("sleeve-hem", listOf(PatternSegment.Line(sleeveHemRight, sleeveHemLeft)), seamAllowanceCm),
                PatternEdge("sleeve-left", listOf(PatternSegment.Line(sleeveHemLeft, sleeveTopLeft)), seamAllowanceCm)
            ),
            grainline = PatternGrainline(PatternPointCm(sleeveWidth / 2.0, 3.0),
                PatternPointCm(sleeveWidth / 2.0, sleeveLength - 3.0)),
            label = PatternLabel("آستین پایه", cutQuantity = 2)
        )

        val rawPieces = listOf(frontBody, backBody, sleeve)
        // جای چرت‌ها فعلاً با نسبت طولیِ لبه‌ها تعیین می‌شود؛ این روش موقت است و معادل حرکت‌دادن آستین روی حلقه (walking) یا اعتبارسنجی محل واقعی چرت‌ها نیست.
        val piecesWithNotches = rawPieces.map { piece ->
            when (piece.id) {
                "front" -> {
                    val edge = piece.edges.first { it.id == "front-armhole" }
                    val length = measuredEdgeLengthCm(edge)
                    piece.copy(notches = listOf(PatternNotch("front-armhole-single", edge.id, length * 0.5)))
                }
                "back" -> {
                    val edge = piece.edges.first { it.id == "back-armhole" }
                    val length = measuredEdgeLengthCm(edge)
                    piece.copy(notches = listOf(
                        PatternNotch("back-armhole-double-1", edge.id, length / 3.0),
                        PatternNotch("back-armhole-double-2", edge.id, length * 2.0 / 3.0)
                    ))
                }
                "sleeve" -> {
                    val frontEdge = piece.edges.first { it.id == "sleeve-cap-front" }
                    val backEdge = piece.edges.first { it.id == "sleeve-cap-back" }
                    val frontLength = measuredEdgeLengthCm(frontEdge)
                    val backLength = measuredEdgeLengthCm(backEdge)
                    piece.copy(notches = listOf(
                        PatternNotch("sleeve-cap-front-match", frontEdge.id, frontLength * 0.5),
                        PatternNotch("sleeve-cap-center", frontEdge.id, frontLength),
                        PatternNotch("sleeve-cap-back-double-1", backEdge.id, backLength / 3.0),
                        PatternNotch("sleeve-cap-back-double-2", backEdge.id, backLength * 2.0 / 3.0)
                    ))
                }
                else -> piece
            }
        }
        val document = TailorPatternDocument(
            id = "$garmentId-basic-block-r$revision",
            garmentId = garmentId,
            designVersion = "tailorpro-preliminary-heuristic-bodice/0.3",
            revision = revision,
            pieces = piecesWithNotches,
            seamJoins = listOf(
                PatternSeamJoin(
                    id = "front-sleeve-cap-to-armhole",
                    firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "front-armhole", reversed = true))),
                    secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "sleeve-cap-front"))),
                    expectedEaseCm = SLEEVE_CAP_HALF_EASE_CM
                ),
                PatternSeamJoin(
                    id = "back-sleeve-cap-to-armhole",
                    firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("back", "back-armhole"))),
                    secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "sleeve-cap-back"))),
                    expectedEaseCm = SLEEVE_CAP_HALF_EASE_CM
                )
            )
        )
        val errors = document.validate()
        require(errors.isEmpty()) { "Generated blouse block is invalid: ${errors.joinToString("؛ ")}" }
        return document
    }

    /**
     * Numerically fits one cubic half-cap to an imposed target arc length. This is
     * only a computational seam-length constraint, not Armstrong's paper
     * sleeve-walking procedure or proof of a correct cap shape. The bounded
     * handle search changes curvature; impossible targets are rejected.
     */
    internal fun fitSleeveCapHalf(
        start: PatternPointCm,
        crown: PatternPointCm,
        widthCm: Double,
        targetLengthCm: Double,
        frontHalf: Boolean
    ): PatternSegment.CubicBezier {
        require(start.isFinite() && crown.isFinite() &&
            widthCm.isFinite() && widthCm > 0.0 &&
            targetLengthCm.isFinite() && targetLengthCm > 0.0
        ) { "Sleeve-cap solver inputs must be finite and positive" }
        // Armstrong's walking method fixes the target arc from the matching
        // armscye. First adjust the crown handle; only then adjust the underarm
        // handle. This keeps the crown as the highest point of the cap.
        fun curve(
            verticalShapeFactor: Double,
            crownHandleFraction: Double
        ): PatternSegment.CubicBezier =
            if (frontHalf) {
                PatternSegment.CubicBezier(
                    start = start,
                    control1 = PatternPointCm(start.x, start.y * verticalShapeFactor),
                    control2 = PatternPointCm(widthCm * crownHandleFraction, crown.y),
                    end = crown
                )
            } else {
                PatternSegment.CubicBezier(
                    start = crown,
                    control1 = PatternPointCm(
                        widthCm * (1.0 - crownHandleFraction), crown.y
                    ),
                    control2 = PatternPointCm(start.x, start.y * verticalShapeFactor),
                    end = start
                )
            }

        fun length(verticalShapeFactor: Double, crownHandleFraction: Double): Double {
            val measurement = PatternGeometryMetrics.edgeArcLengthMeasurementCm(
                PatternEdge(
                    "sleeve-cap-fit",
                    listOf(curve(verticalShapeFactor, crownHandleFraction))
                )
            )
            require(measurement.converged && measurement.lengthCm.isFinite()) {
                "Adaptive sleeve-cap arc-length measurement did not converge"
            }
            return measurement.lengthCm
        }

        val shortestWithLevelUnderarm = length(
            MAX_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR,
            MAX_SLEEVE_CAP_CROWN_HANDLE_FRACTION
        )
        val shortestWithCrownLevel = length(
            MIN_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR,
            MAX_SLEEVE_CAP_CROWN_HANDLE_FRACTION
        )
        val longestWithCrownLevel = length(
            MIN_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR,
            MIN_SLEEVE_CAP_CROWN_HANDLE_FRACTION
        )
        val straightLineLowerBoundCm = start.distanceTo(crown)
        if (targetLengthCm < straightLineLowerBoundCm ||
            targetLengthCm !in shortestWithLevelUnderarm..longestWithCrownLevel) {
            throw PatternSleeveCapFitOutOfRangeException(
                frontHalf = frontHalf,
                targetLengthCm = targetLengthCm,
                straightLineLowerBoundCm = straightLineLowerBoundCm,
                minimumSupportedLengthCm = shortestWithLevelUnderarm,
                maximumSupportedLengthCm = longestWithCrownLevel,
                shortestWithCrownLevelCm = shortestWithCrownLevel
            )
        }

        if (targetLengthCm >= shortestWithCrownLevel) {
            var low = MIN_SLEEVE_CAP_CROWN_HANDLE_FRACTION
            var high = MAX_SLEEVE_CAP_CROWN_HANDLE_FRACTION
            repeat(SLEEVE_CAP_SOLVER_ITERATIONS) {
                val middle = (low + high) / 2.0
                if (length(MIN_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR, middle) > targetLengthCm) {
                    low = middle
                } else {
                    high = middle
                }
            }
            val fitted = curve(
                MIN_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR,
                (low + high) / 2.0
            )
            return validateSleeveCapFit(fitted, targetLengthCm)
        }

        // For a shorter target, keep the crown handle at its bounded maximum
        // and tune the underarm-side handle without moving the crown upward.
        require(targetLengthCm <= shortestWithCrownLevel) {
            "Armhole length exceeds the supported crown-handle range"
        }
        var low = MIN_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR
        var high = MAX_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR
        repeat(SLEEVE_CAP_SOLVER_ITERATIONS) {
            val middle = (low + high) / 2.0
            if (length(middle, MAX_SLEEVE_CAP_CROWN_HANDLE_FRACTION) > targetLengthCm) {
                low = middle
            } else {
                high = middle
            }
        }
        val fitted = curve(
            (low + high) / 2.0,
            MAX_SLEEVE_CAP_CROWN_HANDLE_FRACTION
        )
        return validateSleeveCapFit(fitted, targetLengthCm)
    }

    private fun validateSleeveCapFit(
        curve: PatternSegment.CubicBezier,
        targetLengthCm: Double
    ): PatternSegment.CubicBezier {
        val measurement = PatternGeometryMetrics.edgeArcLengthMeasurementCm(
            PatternEdge("sleeve-cap-solver-result", listOf(curve)),
            absoluteToleranceCm = SLEEVE_CAP_SOLVER_LENGTH_TOLERANCE_CM / 10.0
        )
        require(measurement.converged && measurement.lengthCm.isFinite() &&
            measurement.estimatedAbsoluteErrorCm.isFinite()
        ) { "Sleeve-cap solver result could not be measured reliably" }
        val residualCm = abs(measurement.lengthCm - targetLengthCm)
        val allowedResidualCm = SLEEVE_CAP_SOLVER_LENGTH_TOLERANCE_CM +
            measurement.estimatedAbsoluteErrorCm
        require(residualCm <= allowedResidualCm) {
            "Sleeve-cap solver did not converge: target=" + targetLengthCm +
                " cm, actual=" + measurement.lengthCm + " cm, residual=" +
                residualCm + " cm, allowed=" + allowedResidualCm + " cm"
        }
        return curve
    }

    // Armstrong Chapter 3, Figure 8: standard back-waist dart intake is 1 1/2 in.
    const val BACK_WAIST_DART_INTAKE_CM = 3.81
    // Figure 8 extends each final waist-dart leg 1/8 in beyond its I/K construction mark.
    const val BACK_DART_LEG_EXTENSION_CM = 0.3175
    // Figure 8 locates the back-waist dart apex one inch less than measured side length above L.
    const val BACK_DART_APEX_SIDE_LENGTH_OFFSET_CM = 2.54

    const val SLEEVE_CAP_EASE_CM = 3.5
    const val SLEEVE_CAP_HALF_EASE_CM = SLEEVE_CAP_EASE_CM / 2.0
    const val SLEEVE_BICEP_EASE_CM = 5.08
    private const val MIN_SLEEVE_CAP_CROWN_HANDLE_FRACTION = -0.1
    private const val MAX_SLEEVE_CAP_CROWN_HANDLE_FRACTION = 0.2
    private const val MIN_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR = 0.0
    private const val MAX_SLEEVE_CAP_VERTICAL_SHAPE_FACTOR = 0.45
    private const val SLEEVE_CAP_SOLVER_ITERATIONS = 48
    internal const val SLEEVE_CAP_SOLVER_LENGTH_TOLERANCE_CM = 0.01
}
