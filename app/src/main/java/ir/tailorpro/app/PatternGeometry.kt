package ir.tailorpro.app

import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * TailorPro-owned pattern intermediate representation.
 *
 * Geometry is stored in centimetres. Customer/body measurements remain centimetres
 * and must be converted by an explicit adapter before a pattern module creates geometry.
 * This model deliberately contains no garment drafting formulas or customer data.
 */
data class PatternPointCm(val x: Double, val y: Double) {
    fun isFinite(): Boolean = x.isFinite() && y.isFinite()
    fun distanceTo(other: PatternPointCm): Double = hypot(x - other.x, y - other.y)
}

/**
 * تبدیل صلب دوبعدی از دستگاه محلی قطعه به دستگاه مونتاژ.
 * فقط چرخش و انتقال مجاز است؛ بازتاب و تغییر مقیاس عمداً پشتیبانی نمی‌شوند.
 * زاویه بر حسب رادیان و مختصات بر حسب سانتی‌متر است.
 */
data class PatternRigidTransform2D(
    val rotationRadians: Double = 0.0,
    val translateXcm: Double = 0.0,
    val translateYcm: Double = 0.0
) {
    init {
        require(rotationRadians.isFinite()) { "زاویه تبدیل باید محدود باشد." }
        require(translateXcm.isFinite() && translateYcm.isFinite()) {
            "انتقال تبدیل باید محدود باشد."
        }
    }

    private val cosine: Double get() = kotlin.math.cos(rotationRadians)
    private val sine: Double get() = kotlin.math.sin(rotationRadians)

    fun transformPoint(point: PatternPointCm): PatternPointCm {
        require(point.isFinite()) { "نقطه ورودی تبدیل معتبر نیست." }
        val result = PatternPointCm(
            cosine * point.x - sine * point.y + translateXcm,
            sine * point.x + cosine * point.y + translateYcm
        )
        require(result.isFinite()) { "نقطه تبدیل‌شده خارج از محدوده عددی است." }
        return result
    }

    /** بردار جهت/مماس تبدیل می‌شود، اما انتقال روی آن اثر ندارد. */
    fun transformVector(x: Double, y: Double): Pair<Double, Double> {
        require(x.isFinite() && y.isFinite()) { "بردار ورودی تبدیل معتبر نیست." }
        val transformedX = cosine * x - sine * y
        val transformedY = sine * x + cosine * y
        require(transformedX.isFinite() && transformedY.isFinite()) {
            "بردار تبدیل‌شده خارج از محدوده عددی است."
        }
        return transformedX to transformedY
    }

    /**
     * کل قطعه مونتاژشده را حول یک نقطه در دستگاه مونتاژ می‌چرخاند.
     * برای حرکت گام‌به‌گام قطعه حول محور/پین ثابت کاربرد دارد.
     */
    fun rotatedAround(
        pivotInAssembly: PatternPointCm,
        deltaRadians: Double
    ): PatternRigidTransform2D {
        require(pivotInAssembly.isFinite()) { "نقطه محور چرخش معتبر نیست." }
        require(deltaRadians.isFinite()) { "زاویه چرخش باید محدود باشد." }
        val nextRotation = rotationRadians + deltaRadians
        require(nextRotation.isFinite()) { "زاویه نهایی چرخش خارج از محدوده عددی است." }
        val cosine = kotlin.math.cos(deltaRadians)
        val sine = kotlin.math.sin(deltaRadians)
        val offsetX = translateXcm - pivotInAssembly.x
        val offsetY = translateYcm - pivotInAssembly.y
        val nextX = pivotInAssembly.x + cosine * offsetX - sine * offsetY
        val nextY = pivotInAssembly.y + sine * offsetX + cosine * offsetY
        return PatternRigidTransform2D(nextRotation, nextX, nextY)
    }

    /**
     * قطعه را حول یک نقطه محلیِ متصل به پین ثابت می‌چرخاند.
     * نقطه محلی باید پیش از حرکت روی محل پین در دستگاه مونتاژ قرار داشته باشد؛
     * در غیر این صورت حرکت رد می‌شود تا قطعه به‌صورت ناخواسته جابه‌جا نشود.
     */
    fun rotatedAroundLocalPin(
        localPin: PatternPointCm,
        fixedPinInAssembly: PatternPointCm,
        deltaRadians: Double,
        pinToleranceCm: Double = 1e-6
    ): PatternRigidTransform2D {
        require(localPin.isFinite() && fixedPinInAssembly.isFinite()) {
            "مختصات پین معتبر نیست."
        }
        require(deltaRadians.isFinite()) { "زاویه چرخش باید محدود باشد." }
        require(pinToleranceCm.isFinite() && pinToleranceCm >= 0.0) {
            "تلرانس پین معتبر نیست."
        }
        val currentPin = transformPoint(localPin)
        require(currentPin.distanceTo(fixedPinInAssembly) <= pinToleranceCm) {
            "نقطه محلی قطعه روی پین ثابت قرار ندارد."
        }
        val nextRotation = rotationRadians + deltaRadians
        require(nextRotation.isFinite()) { "زاویه نهایی چرخش خارج از محدوده عددی است." }
        val cosine = kotlin.math.cos(nextRotation)
        val sine = kotlin.math.sin(nextRotation)
        val nextX = fixedPinInAssembly.x - (cosine * localPin.x - sine * localPin.y)
        val nextY = fixedPinInAssembly.y - (sine * localPin.x + cosine * localPin.y)
        return PatternRigidTransform2D(nextRotation, nextX, nextY)
    }

    fun inverse(): PatternRigidTransform2D {
        val inverseRotation = -rotationRadians
        val inverseCosine = kotlin.math.cos(inverseRotation)
        val inverseSine = kotlin.math.sin(inverseRotation)
        return PatternRigidTransform2D(
            rotationRadians = inverseRotation,
            translateXcm = -inverseCosine * translateXcm + inverseSine * translateYcm,
            translateYcm = -inverseSine * translateXcm - inverseCosine * translateYcm
        )
    }
}

/**
 * Source-measured centerline construction landmarks for the Armstrong basic bodice.
 *
 * Coordinates use a local drafting frame: A is the origin, positive Y runs from
 * A toward B, and positive X is the construction square-out direction.
 * Piece orientation is assigned by the consuming draft. The native preliminary
 * engine uses A/B to place the waist and D as the
 * center-front/back neckline endpoint. The helper does not define the remaining
 * shoulder, neckline-start, armhole, dart, or waist-shaping geometry.
 */
data class BodiceCenterlineLandmarks(
    val pointA: PatternPointCm,
    val pointB: PatternPointCm,
    val pointD: PatternPointCm,
    val squareOutEnd: PatternPointCm
) {
    companion object {
        const val FRONT_FULL_LENGTH_ALLOWANCE_CM = 0.3175 // 1/8 inch
        const val CENTERLINE_SQUARE_OUT_CM = 10.16 // 4 inches

        fun front(fullLengthCm: Double, centerLengthCm: Double): BodiceCenterlineLandmarks =
            create(fullLengthCm, centerLengthCm, FRONT_FULL_LENGTH_ALLOWANCE_CM)

        fun back(fullLengthCm: Double, centerLengthCm: Double): BodiceCenterlineLandmarks =
            create(fullLengthCm, centerLengthCm, 0.0)

        private fun create(
            fullLengthCm: Double,
            centerLengthCm: Double,
            fullLengthAllowanceCm: Double
        ): BodiceCenterlineLandmarks {
            require(fullLengthCm.isFinite() && fullLengthCm > 0.0) {
                "Full Length (#6) must be finite and positive"
            }
            require(centerLengthCm.isFinite() && centerLengthCm > 0.0) {
                "Center Length (#5) must be finite and positive"
            }
            val aToB = fullLengthCm + fullLengthAllowanceCm
            require(centerLengthCm < aToB) {
                "Center Length (#5) must place point D between A and B"
            }
            val a = PatternPointCm(0.0, 0.0)
            val b = PatternPointCm(0.0, aToB)
            val d = PatternPointCm(0.0, aToB - centerLengthCm)
            val squareOut = PatternPointCm(CENTERLINE_SQUARE_OUT_CM, d.y)
            return BodiceCenterlineLandmarks(a, b, d, squareOut)
        }
    }
}

/**
 * Front strap construction point N from the Armstrong fifth-edition Figure 3.
 *
 * I–N is the measured new strap (#8) plus 1/8 inch and terminates on the
 * vertical E construction line, which is squared 11 inches up from point E.
 * Coordinates use the engine's centimetre frame (positive Y downward).
 */
data class BodiceFrontStrapLandmark(
    val pointN: PatternPointCm,
    val strapLengthWithEaseCm: Double
) {
    companion object {
        const val STRAP_EASE_CM = 0.3175 // 1/8 inch
        const val E_LINE_HEIGHT_CM = 27.94 // 11 inches

        fun locateN(
            pointI: PatternPointCm,
            eLineX: Double,
            newStrapCm: Double,
            waistlineY: Double
        ): BodiceFrontStrapLandmark {
            require(pointI.isFinite()) { "Front shoulder point I must be finite" }
            require(eLineX.isFinite() && eLineX > pointI.x) {
                "Front E construction line must lie outward from point I"
            }
            require(newStrapCm.isFinite() && newStrapCm > 0.0) {
                "New strap (#8) must be finite and positive"
            }
            require(waistlineY.isFinite() && waistlineY > pointI.y) {
                "Front waistline must lie below point I"
            }
            val strapLength = newStrapCm + STRAP_EASE_CM
            val horizontalRun = eLineX - pointI.x
            require(strapLength > horizontalRun) {
                "New strap (#8) is too short to reach the E construction line"
            }
            val verticalRun = kotlin.math.sqrt(
                strapLength * strapLength - horizontalRun * horizontalRun
            )
            val pointN = PatternPointCm(eLineX, pointI.y + verticalRun)
            require(pointN.y in (waistlineY - E_LINE_HEIGHT_CM)..waistlineY) {
                "New strap (#8) intersects outside the 11-inch E construction line"
            }
            return BodiceFrontStrapLandmark(pointN, strapLength)
        }
    }
}

/**
 * Source-measured shoulder construction landmarks for the Armstrong basic bodice.
 *
 * Front: A-C is Across Shoulder (#14) less 1/8 in; B-G is Shoulder Slope (#7)
 * plus 1/8 in; G-I is Shoulder Length (#13). I is the outer neckline endpoint.
 * Back: A-C is Across Shoulder (#14); B-G is Shoulder Slope (#7) plus 1/8 in;
 * A-F is Back Neck (#12) plus 1/8 in; F-H is Shoulder Length (#13) plus 1/2 in
 * and its line passes through G. H is the shoulder tip.
 *
 * This helper only constructs the measured shoulder/neck landmarks. It does not
 * draft the armscye, bust/waist arcs, darts, or a complete neckline curve.
 */
data class BodiceShoulderLandmarks(
    val acrossShoulderGuide: PatternPointCm,
    val slopePoint: PatternPointCm,
    val neckPoint: PatternPointCm,
    val shoulderTip: PatternPointCm
) {
    companion object {
        const val FRONT_ACROSS_SHOULDER_ALLOWANCE_CM = 0.3175
        const val SHOULDER_SLOPE_ALLOWANCE_CM = 0.3175
        const val BACK_NECK_ALLOWANCE_CM = 0.3175
        const val BACK_SHOULDER_LENGTH_EASE_CM = 1.27
        const val SHOULDER_GUIDE_DEPTH_CM = 7.62

        fun front(
            centerline: BodiceCenterlineLandmarks,
            acrossShoulderCm: Double,
            shoulderSlopeCm: Double,
            shoulderLengthCm: Double
        ): BodiceShoulderLandmarks {
            requirePositive(acrossShoulderCm, "Front Across Shoulder (#14)")
            requirePositive(shoulderSlopeCm, "Front Shoulder Slope (#7)")
            requirePositive(shoulderLengthCm, "Shoulder Length (#13)")
            val guide = PatternPointCm(
                acrossShoulderCm - FRONT_ACROSS_SHOULDER_ALLOWANCE_CM, 0.0
            )
            require(guide.x > 0.0) { "Front Across Shoulder (#14) is too small" }
            val slopePoint = slopeIntersection(
                centerline.pointB, guide.x,
                shoulderSlopeCm + SHOULDER_SLOPE_ALLOWANCE_CM,
                "Front Shoulder Slope (#7)"
            )
            require(slopePoint.y in 0.0..SHOULDER_GUIDE_DEPTH_CM) {
                "Front shoulder slope does not meet the 3-inch construction guide"
            }
            val horizontal = sqrt(
                shoulderLengthCm * shoulderLengthCm - slopePoint.y * slopePoint.y
            )
            val neckX = slopePoint.x - horizontal
            require(neckX > 0.0 && neckX < slopePoint.x) {
                "Shoulder Length (#13) cannot locate the front shoulder-neck point"
            }
            return BodiceShoulderLandmarks(
                guide, slopePoint, PatternPointCm(neckX, 0.0), slopePoint
            )
        }

        fun back(
            centerline: BodiceCenterlineLandmarks,
            acrossShoulderCm: Double,
            shoulderSlopeCm: Double,
            shoulderLengthCm: Double,
            backNeckWidthCm: Double
        ): BodiceShoulderLandmarks {
            requirePositive(acrossShoulderCm, "Back Across Shoulder (#14)")
            requirePositive(shoulderSlopeCm, "Back Shoulder Slope (#7)")
            requirePositive(shoulderLengthCm, "Shoulder Length (#13)")
            requirePositive(backNeckWidthCm, "Back Neck (#12)")
            val guide = PatternPointCm(acrossShoulderCm, 0.0)
            val slopePoint = slopeIntersection(
                centerline.pointB, guide.x,
                shoulderSlopeCm + SHOULDER_SLOPE_ALLOWANCE_CM,
                "Back Shoulder Slope (#7)"
            )
            require(slopePoint.y in 0.0..SHOULDER_GUIDE_DEPTH_CM) {
                "Back shoulder slope does not meet the 3-inch construction guide"
            }
            val neckPoint = PatternPointCm(
                backNeckWidthCm + BACK_NECK_ALLOWANCE_CM, 0.0
            )
            require(neckPoint.x < slopePoint.x) {
                "Back Neck (#12) must end inward of the shoulder tip"
            }
            val shoulderLengthWithEase = shoulderLengthCm + BACK_SHOULDER_LENGTH_EASE_CM
            val neckToSlope = neckPoint.distanceTo(slopePoint)
            require(neckToSlope <= shoulderLengthWithEase) {
                "Back Shoulder Length (#13) is too short to pass through the measured slope point"
            }
            val scale = shoulderLengthWithEase / neckToSlope
            val shoulderTip = PatternPointCm(
                neckPoint.x + (slopePoint.x - neckPoint.x) * scale,
                neckPoint.y + (slopePoint.y - neckPoint.y) * scale
            )
            return BodiceShoulderLandmarks(guide, slopePoint, neckPoint, shoulderTip)
        }

        private fun slopeIntersection(
            waistPoint: PatternPointCm,
            guideX: Double,
            slopeLengthCm: Double,
            label: String
        ): PatternPointCm {
            requirePositive(slopeLengthCm, label)
            require(slopeLengthCm > guideX) {
                "$label must be longer than its horizontal across-shoulder offset"
            }
            val vertical = sqrt(slopeLengthCm * slopeLengthCm - guideX * guideX)
            val point = PatternPointCm(guideX, waistPoint.y - vertical)
            require(point.isFinite() && point.y >= 0.0) {
                "$label does not intersect the shoulder guide above the waist"
            }
            return point
        }

        private fun requirePositive(value: Double, label: String) {
            require(value.isFinite() && value > 0.0) { "$label must be finite and positive" }
        }
    }
}

sealed interface PatternSegment {
    val start: PatternPointCm
    val end: PatternPointCm

    data class Line(
        override val start: PatternPointCm,
        override val end: PatternPointCm
    ) : PatternSegment

    data class CubicBezier(
        override val start: PatternPointCm,
        val control1: PatternPointCm,
        val control2: PatternPointCm,
        override val end: PatternPointCm
    ) : PatternSegment
}

/** نتیجه تقسیم یک قطعه در پارامتر داخلی منحنی؛ نقطه اتصال در هر دو نیمه مشترک است. */
data class PatternSegmentSplit(
    val first: PatternSegment,
    val second: PatternSegment,
    val splitPoint: PatternPointCm
)

/**
 * تقسیم دقیق خط یا منحنی مکعبی در پارامتر t.
 * برای بزیه از الگوریتم دِ کاستلژو استفاده می‌شود؛ این عملیات شکل منحنی
 * را تغییر نمی‌دهد و برای جداکردن ساق پنس از مسیر مرزی کاربرد هندسی دارد.
 */
object PatternSegmentOperations {
    fun splitAt(segment: PatternSegment, t: Double): PatternSegmentSplit {
        require(t.isFinite() && t > 0.0 && t < 1.0) {
            "پارامتر تقسیم باید محدود و بین صفر و یک باشد."
        }
        require(segment.start.isFinite() && segment.end.isFinite()) {
            "نقاط ابتدا و انتهای قطعه باید معتبر باشند."
        }
        return when (segment) {
            is PatternSegment.Line -> {
                val point = interpolate(segment.start, segment.end, t)
                PatternSegmentSplit(
                    PatternSegment.Line(segment.start, point),
                    PatternSegment.Line(point, segment.end),
                    point
                )
            }
            is PatternSegment.CubicBezier -> {
                require(segment.control1.isFinite() && segment.control2.isFinite()) {
                    "نقاط کنترل منحنی باید معتبر باشند."
                }
                val p01 = interpolate(segment.start, segment.control1, t)
                val p12 = interpolate(segment.control1, segment.control2, t)
                val p23 = interpolate(segment.control2, segment.end, t)
                val p012 = interpolate(p01, p12, t)
                val p123 = interpolate(p12, p23, t)
                val point = interpolate(p012, p123, t)
                PatternSegmentSplit(
                    PatternSegment.CubicBezier(segment.start, p01, p012, point),
                    PatternSegment.CubicBezier(point, p123, p23, segment.end),
                    point
                )
            }
        }
    }

    /** وارونه‌کردن جهت یک قطعه بدون تغییر شکل هندسی آن. */
    fun reversed(segment: PatternSegment): PatternSegment = when (segment) {
        is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
        is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
            start = segment.end,
            control1 = segment.control2,
            control2 = segment.control1,
            end = segment.start
        )
    }

    /**
     * وارونه‌کردن کل مسیر جهت‌دار؛ هم ترتیب قطعات و هم جهت هر قطعه معکوس می‌شود.
     * این عملیات فقط جهت پیمایش را عوض می‌کند و هیچ تبدیل مختصات یا seam allowance انجام نمی‌دهد.
     */
    fun reversed(segments: List<PatternSegment>): List<PatternSegment> =
        segments.asReversed().map(::reversed)

    private fun interpolate(
        first: PatternPointCm,
        second: PatternPointCm,
        t: Double
    ) = PatternPointCm(
        first.x + (second.x - first.x) * t,
        first.y + (second.y - first.y) * t
    )
}

/** نتیجه جداکردن یک لبه در یک نقطه داخلی؛ ترتیب قطعات مسیر حفظ می‌شود. */
data class PatternEdgeSplit(
    val first: PatternEdge,
    val second: PatternEdge
)

/**
 * جداکردن یک لبه مرزی درون یکی از قطعات آن، بدون تغییر شکل هندسی.
 * شناسه‌ها و ترتیب دو لبه خروجی را فراخواننده تعیین می‌کند؛ زاپاس دوخت
 * و تمام قطعات دست‌نخورده مسیر حفظ می‌شوند.
 */
object PatternEdgeOperations {
    fun splitAt(
        edge: PatternEdge,
        segmentIndex: Int,
        t: Double,
        firstEdgeId: String,
        secondEdgeId: String
    ): PatternEdgeSplit {
        require(firstEdgeId.isNotBlank() && secondEdgeId.isNotBlank()) {
            "شناسه هر دو لبه خروجی الزامی است."
        }
        require(firstEdgeId != secondEdgeId) {
            "شناسه دو لبه خروجی باید متفاوت باشد."
        }
        require(segmentIndex in edge.segments.indices) {
            "شماره قطعه برای تقسیم لبه معتبر نیست."
        }
        val split = PatternSegmentOperations.splitAt(edge.segments[segmentIndex], t)
        val firstSegments = edge.segments.take(segmentIndex) + split.first
        val secondSegments = listOf(split.second) + edge.segments.drop(segmentIndex + 1)
        return PatternEdgeSplit(
            PatternEdge(firstEdgeId, firstSegments, edge.seamAllowanceCm),
            PatternEdge(secondEdgeId, secondSegments, edge.seamAllowanceCm)
        )
    }
}

/**
 * اندازه‌گیری طول قوس Line و CubicBezier و معکوس‌سازی طول به پارامتر.
 * برای Bézier از انتگرال سرعت با Simpson تطبیقی استفاده می‌شود؛
 * خروجی عددی است و تلرانس آن صریحاً توسط فراخواننده تعیین می‌شود.
 */
object PatternSegmentArcLengthOperations {
    private val nodes = doubleArrayOf(
        -0.9061798459386640, -0.5384693101056831, 0.0,
         0.5384693101056831,  0.9061798459386640
    )
    private val weights = doubleArrayOf(
        0.2369268850561891, 0.4786286704993665, 0.5688888888888889,
        0.4786286704993665, 0.2369268850561891
    )

    fun length(
        segment: PatternSegment,
        fromT: Double = 0.0,
        toT: Double = 1.0,
        toleranceCm: Double = 1e-8
    ): Double {
        require(fromT.isFinite() && toT.isFinite() && fromT >= 0.0 &&
            toT <= 1.0 && fromT <= toT)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        validate(segment)
        if (fromT == toT) return 0.0
        if (segment is PatternSegment.Line) {
            return distance(segment.start, segment.end) * (toT - fromT)
        }
        val curve = segment as PatternSegment.CubicBezier
        fun speed(t: Double): Double {
            val u = 1.0 - t
            val dx = 3.0 * u * u * (curve.control1.x - curve.start.x) +
                6.0 * u * t * (curve.control2.x - curve.control1.x) +
                3.0 * t * t * (curve.end.x - curve.control2.x)
            val dy = 3.0 * u * u * (curve.control1.y - curve.start.y) +
                6.0 * u * t * (curve.control2.y - curve.control1.y) +
                3.0 * t * t * (curve.end.y - curve.control2.y)
            return kotlin.math.hypot(dx, dy)
        }
        fun gauss5(a: Double, b: Double): Double {
            val midpoint = (a + b) / 2.0
            val half = (b - a) / 2.0
            var sum = 0.0
            for (i in nodes.indices) {
                sum += weights[i] * speed(midpoint + half * nodes[i])
            }
            return half * sum
        }
        fun integrateAdaptive(
            a: Double,
            b: Double,
            whole: Double,
            epsilon: Double,
            depth: Int
        ): Double {
            val midpoint = (a + b) / 2.0
            val left = gauss5(a, midpoint)
            val right = gauss5(midpoint, b)
            val refined = left + right
            if (depth <= 0 || kotlin.math.abs(refined - whole) <= epsilon) {
                return refined
            }
            return integrateAdaptive(a, midpoint, left, epsilon / 2.0, depth - 1) +
                integrateAdaptive(midpoint, b, right, epsilon / 2.0, depth - 1)
        }
        val initial = gauss5(fromT, toT)
        val result = integrateAdaptive(fromT, toT, initial, toleranceCm, 24)
        require(result.isFinite() && result >= 0.0) {
            "طول قوس محاسبه‌شده معتبر نیست."
        }
        return result
    }

    fun parameterAtLength(
        segment: PatternSegment,
        distanceCm: Double,
        toleranceCm: Double = 1e-8
    ): Double {
        require(distanceCm.isFinite() && distanceCm >= 0.0)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val total = length(segment, toleranceCm = toleranceCm / 4.0)
        require(distanceCm <= total + toleranceCm) {
            "فاصله از طول segment بیشتر است."
        }
        if (distanceCm <= toleranceCm) return 0.0
        if (total - distanceCm <= toleranceCm) return 1.0
        if (segment is PatternSegment.Line) return distanceCm / total
        var low = 0.0
        var high = 1.0
        repeat(64) {
            val mid = (low + high) / 2.0
            val measured = length(segment, 0.0, mid, toleranceCm / 4.0)
            if (measured < distanceCm) low = mid else high = mid
        }
        return (low + high) / 2.0
    }

    private fun validate(segment: PatternSegment) {
        require(segment.start.isFinite() && segment.end.isFinite())
        if (segment is PatternSegment.CubicBezier) {
            require(segment.control1.isFinite() && segment.control2.isFinite())
        }
    }

    private fun distance(a: PatternPointCm, b: PatternPointCm) =
        kotlin.math.hypot(b.x - a.x, b.y - a.y)
}

/** موقعیت یک Notch روی segment اصلی؛ offset ورودی از ابتدای لبه محاسبه می‌شود. */
data class PatternNotchSourceLocation(
    val edgeId: String,
    val segmentIndex: Int,
    val t: Double,
    val offsetWithinSegmentCm: Double
)

/**
 * تبدیل offsetCm فعلی به مختصات منبع با طول قوس واقعی.
 * در مرز دو segment، قرارداد مالکیت به segment بعدی تعلق می‌گیرد،
 * مگر آنکه نقطه دقیقاً انتهای کل لبه باشد.
 */
object PatternNotchSourceLocator {
    fun locate(
        notch: PatternNotch,
        edge: PatternEdge,
        toleranceCm: Double = 1e-6
    ): PatternNotchSourceLocation {
        require(notch.edgeId == edge.id && notch.offsetCm.isFinite() &&
            notch.offsetCm >= 0.0 && toleranceCm.isFinite() && toleranceCm > 0.0)
        require(edge.segments.isNotEmpty())
        val lengths = edge.segments.map {
            PatternSegmentArcLengthOperations.length(it, toleranceCm = toleranceCm / edge.segments.size)
        }
        val total = lengths.sum()
        require(notch.offsetCm <= total + toleranceCm) {
            "موقعیت Notch خارج از طول لبه است."
        }
        var remaining = notch.offsetCm.coerceAtMost(total)
        for (index in edge.segments.indices) {
            val segmentLength = lengths[index]
            val isLast = index == edge.segments.lastIndex
            if (remaining < segmentLength - toleranceCm || isLast) {
                val local = remaining.coerceIn(0.0, segmentLength)
                val t = PatternSegmentArcLengthOperations.parameterAtLength(
                    edge.segments[index], local, toleranceCm
                )
                return PatternNotchSourceLocation(edge.id, index, t, local)
            }
            remaining -= segmentLength
        }
        error("موقعیت Notch قابل تعیین نیست.")
    }
}

/** مالکیت توپولوژیک Notch پس از تقسیم یک edge. */
sealed interface PatternNotchOwnership {
    /** Notch روی یک segment از یکی از edgeهای خروجی قرار دارد. */
    data class OnEdge(
        val edgeId: String,
        val segmentIndex: Int,
        val t: Double
    ) : PatternNotchOwnership {
        init {
            require(edgeId.isNotBlank())
            require(segmentIndex >= 0)
            require(t.isFinite() && t in 0.0..1.0)
        }
    }

    /** Notch دقیقاً روی رأس ایجادشده از split قرار دارد. */
    data class OnSplitVertex(
        val sourceEdgeId: String,
        val sourceSegmentIndex: Int,
        val sourceT: Double,
        val previousEdgeId: String,
        val nextEdgeId: String
    ) : PatternNotchOwnership {
        init {
            require(sourceEdgeId.isNotBlank() && previousEdgeId.isNotBlank() && nextEdgeId.isNotBlank())
            require(sourceSegmentIndex >= 0)
            require(sourceT.isFinite() && sourceT > 0.0 && sourceT < 1.0)
            require(previousEdgeId != nextEdgeId)
        }
    }
}

/**
 * انتقال مالکیت پارامتریک Notch از edge منبع به یکی از سه edge حاصل از splitBetween.
 * نگاشت پارامترها از روابط دقیق De Casteljau به دست می‌آید؛ هیچ projection یا snapping انجام نمی‌شود.
 *
 * موقعیت دقیقاً برابر anchor برش به OnSplitVertex تبدیل می‌شود. اگر موقعیت در فاصله
 * عددی بسیار کوچک از anchor باشد اما برابر نباشد، عملیات رد می‌شود تا مالکیت حدس زده نشود.
 */
object PatternNotchSplitOwnershipResolver {
    fun resolve(
        sourceEdge: PatternEdge,
        location: PatternNotchSourceLocation,
        first: PatternEdgeAnchor,
        second: PatternEdgeAnchor,
        split: PatternEdgeIntervalSplit,
        ambiguityToleranceT: Double = 1e-12,
        ambiguityToleranceCm: Double = 1e-8,
        arcLengthToleranceCm: Double = 1e-8
    ): PatternNotchOwnership {
        require(sourceEdge.id == location.edgeId &&
            location.edgeId == first.edgeId && first.edgeId == second.edgeId) {
            "موقعیت Notch و هر دو anchor باید به edge منبع یکسان تعلق داشته باشند."
        }
        require(first.segmentIndex >= 0 && second.segmentIndex >= 0)
        require(first.t.isFinite() && second.t.isFinite() &&
            first.t > 0.0 && first.t < 1.0 && second.t > 0.0 && second.t < 1.0)
        require(first.segmentIndex < second.segmentIndex ||
            (first.segmentIndex == second.segmentIndex && first.t < second.t)) {
            "دو anchor برش باید در ترتیب صعودی edge باشند."
        }
        require(location.segmentIndex >= 0 && location.t.isFinite() && location.t in 0.0..1.0)
        require(location.offsetWithinSegmentCm.isFinite() && location.offsetWithinSegmentCm >= 0.0)
        require(ambiguityToleranceT.isFinite() && ambiguityToleranceT >= 0.0)
        require(ambiguityToleranceCm.isFinite() && ambiguityToleranceCm >= 0.0)
        require(arcLengthToleranceCm.isFinite() && arcLengthToleranceCm > 0.0)
        require(split.before.id != split.interval.id &&
            split.before.id != split.after.id && split.interval.id != split.after.id)
        require(first.segmentIndex in sourceEdge.segments.indices &&
            second.segmentIndex in sourceEdge.segments.indices)
        require(location.segmentIndex in sourceEdge.segments.indices) {
            "شماره segment منبع برای Notch معتبر نیست."
        }
        val expectedSplit = PatternEdgeIntervalOperations.splitBetween(
            sourceEdge, first, second,
            split.before.id, split.interval.id, split.after.id
        )
        require(split == expectedSplit) {
            "هندسه و ترتیب segmentهای خروجی دقیقاً با split edge منبع مطابقت ندارد."
        }

        val index = location.segmentIndex
        val t = location.t

        fun offsetDeltaFrom(anchor: PatternEdgeAnchor): Double {
            val anchorOffset = PatternSegmentArcLengthOperations.length(
                sourceEdge.segments[anchor.segmentIndex],
                0.0,
                anchor.t,
                arcLengthToleranceCm
            )
            return location.offsetWithinSegmentCm - anchorOffset
        }
        fun validateAnchorSide(anchor: PatternEdgeAnchor): Double {
            val delta = offsetDeltaFrom(anchor)
            if (delta == 0.0) return delta
            require(kotlin.math.abs(delta) > ambiguityToleranceCm) {
                "موقعیت Notch از نظر طول قوس به محل برش بسیار نزدیک است؛ مالکیت بدون ابهام قابل تعیین نیست."
            }
            require((delta < 0.0 && t < anchor.t) || (delta > 0.0 && t > anchor.t)) {
                "پارامتر Notch با ترتیب طول قوس نسبت به محل برش سازگار نیست."
            }
            require(kotlin.math.abs(t - anchor.t) > ambiguityToleranceT) {
                "پارامتر Notch از نظر عددی به محل برش بسیار نزدیک است."
            }
            return delta
        }
        val firstDelta = if (index == first.segmentIndex) validateAnchorSide(first) else null
        val secondDelta = if (index == second.segmentIndex) validateAnchorSide(second) else null
        if (firstDelta == 0.0) {
            return PatternNotchOwnership.OnSplitVertex(
                location.edgeId, index, first.t, split.before.id, split.interval.id
            )
        }
        if (secondDelta == 0.0) {
            return PatternNotchOwnership.OnSplitVertex(
                location.edgeId, index, second.t, split.interval.id, split.after.id
            )
        }

        return when {
            index < first.segmentIndex -> PatternNotchOwnership.OnEdge(
                split.before.id, index, t
            )
            index == first.segmentIndex && t < first.t -> PatternNotchOwnership.OnEdge(
                split.before.id, index, t / first.t
            )
            index > first.segmentIndex && index < second.segmentIndex ->
                PatternNotchOwnership.OnEdge(
                    split.interval.id, index - first.segmentIndex, t
                )
            index == first.segmentIndex && index == second.segmentIndex &&
                t > first.t && t < second.t ->
                PatternNotchOwnership.OnEdge(
                    split.interval.id, 0, (t - first.t) / (second.t - first.t)
                )
            index == first.segmentIndex && index == second.segmentIndex &&
                t > second.t ->
                PatternNotchOwnership.OnEdge(
                    split.after.id, 0, (t - second.t) / (1.0 - second.t)
                )
            index == first.segmentIndex && t > first.t ->
                PatternNotchOwnership.OnEdge(
                    split.interval.id, 0, (t - first.t) / (1.0 - first.t)
                )
            index == second.segmentIndex && t < second.t ->
                PatternNotchOwnership.OnEdge(
                    split.interval.id, second.segmentIndex - first.segmentIndex,
                    t / second.t
                )
            index == second.segmentIndex && t > second.t ->
                PatternNotchOwnership.OnEdge(
                    split.after.id, 0, (t - second.t) / (1.0 - second.t)
                )
            index > second.segmentIndex ->
                PatternNotchOwnership.OnEdge(
                    split.after.id, index - second.segmentIndex, t
                )
            else -> throw IllegalArgumentException(
                "موقعیت Notch خارج از بازه‌های قابل نگاشت این split است."
            )
        }.also { ownership ->
            val expectedEdge = when (ownership) {
                is PatternNotchOwnership.OnEdge -> when (ownership.edgeId) {
                    split.before.id -> split.before
                    split.interval.id -> split.interval
                    split.after.id -> split.after
                    else -> error("شناسه edge خروجی ناشناخته است.")
                }
                is PatternNotchOwnership.OnSplitVertex -> null
            }
            if (ownership is PatternNotchOwnership.OnEdge) {
                require(ownership.segmentIndex in expectedEdge!!.segments.indices) {
                    "نگاشت مالکیت به segment خروجی معتبر نیست."
                }
            }
        }
    }
}

data class PatternEdge(
    val id: String,
    val segments: List<PatternSegment>,
    val seamAllowanceCm: Double = 0.0
)

/** نتیجه جداکردن یک بازه داخلی از لبه؛ سه مسیر به ترتیب قبل، دهانه و بعد از بازه هستند. */
data class PatternEdgeIntervalSplit(
    val before: PatternEdge,
    val interval: PatternEdge,
    val after: PatternEdge
)

/**
 * دو نقطه پارامتری مرتب‌شده روی یک لبه را جدا می‌کند.
 * تمام منحنی‌ها با De Casteljau تقسیم می‌شوند؛ هیچ flatten یا نمونه‌برداری انجام نمی‌شود.
 * زاپاس دوخت هر سه خروجی دقیقاً از لبه منبع حفظ می‌شود.
 *
 * این تابع فقط یک بازه از مرز را استخراج می‌کند و به‌تنهایی عملیات بستن پنس نیست.
 */
object PatternEdgeIntervalOperations {
    fun splitBetween(
        edge: PatternEdge,
        first: PatternEdgeAnchor,
        second: PatternEdgeAnchor,
        beforeEdgeId: String,
        intervalEdgeId: String,
        afterEdgeId: String
    ): PatternEdgeIntervalSplit {
        require(edge.id.isNotBlank() && edge.segments.isNotEmpty()) {
            "لبه منبع باید شناسه و حداقل یک segment داشته باشد."
        }
        require(edge.seamAllowanceCm.isFinite() && edge.seamAllowanceCm >= 0.0) {
            "زاپاس دوخت لبه منبع باید عددی و نامنفی باشد."
        }
        edge.segments.forEach { segment ->
            require(segment.start.isFinite() && segment.end.isFinite()) {
                "مختصات segmentهای لبه منبع باید محدود باشند."
            }
            if (segment is PatternSegment.CubicBezier) {
                require(segment.control1.isFinite() && segment.control2.isFinite()) {
                    "نقاط کنترل منحنی‌های لبه منبع باید محدود باشند."
                }
            }
        }
        edge.segments.zipWithNext().forEach { (left, right) ->
            require(left.end.distanceTo(right.start) <= PatternDartFoldTransform.DEFAULT_TOLERANCE_CM) {
                "segmentهای لبه منبع باید پیوسته باشند."
            }
        }
        val ids = listOf(beforeEdgeId, intervalEdgeId, afterEdgeId)
        require(ids.all { it.isNotBlank() } && ids.toSet().size == ids.size) {
            "شناسه سه لبه خروجی باید غیرخالی و یکتا باشند."
        }
        require(first.edgeId == edge.id && second.edgeId == edge.id) {
            "هر دو anchor باید به همان لبه منبع اشاره کنند."
        }
        fun validate(anchor: PatternEdgeAnchor) {
            require(anchor.segmentIndex in edge.segments.indices) {
                "شماره segment محل برش معتبر نیست."
            }
            require(anchor.t.isFinite() && anchor.t > 0.0 && anchor.t < 1.0) {
                "پارامتر محل برش باید محدود و بین صفر و یک باشد."
            }
        }
        validate(first)
        validate(second)
        require(
            first.segmentIndex < second.segmentIndex ||
                (first.segmentIndex == second.segmentIndex && first.t < second.t)
        ) { "دو محل برش باید در جهت لبه و به ترتیب صعودی باشند." }

        val beforeSegments: List<PatternSegment>
        val intervalSegments: List<PatternSegment>
        val afterSegments: List<PatternSegment>
        if (first.segmentIndex == second.segmentIndex) {
            val firstSplit = PatternSegmentOperations.splitAt(
                edge.segments[first.segmentIndex], first.t
            )
            val relativeT = (second.t - first.t) / (1.0 - first.t)
            val secondSplit = PatternSegmentOperations.splitAt(firstSplit.second, relativeT)
            beforeSegments = edge.segments.take(first.segmentIndex) + firstSplit.first
            intervalSegments = listOf(secondSplit.first)
            afterSegments = listOf(secondSplit.second) + edge.segments.drop(first.segmentIndex + 1)
        } else {
            val firstSplit = PatternSegmentOperations.splitAt(
                edge.segments[first.segmentIndex], first.t
            )
            val remaining = listOf(firstSplit.second) + edge.segments.drop(first.segmentIndex + 1)
            val secondIndex = second.segmentIndex - first.segmentIndex
            val secondSplit = PatternSegmentOperations.splitAt(
                remaining[secondIndex], second.t
            )
            beforeSegments = edge.segments.take(first.segmentIndex) + firstSplit.first
            intervalSegments = remaining.take(secondIndex) + secondSplit.first
            afterSegments = listOf(secondSplit.second) + remaining.drop(secondIndex + 1)
        }
        require(beforeSegments.isNotEmpty() && intervalSegments.isNotEmpty() && afterSegments.isNotEmpty()) {
            "تقسیم لبه نباید مسیر خالی تولید کند."
        }
        return PatternEdgeIntervalSplit(
            PatternEdge(beforeEdgeId, beforeSegments, edge.seamAllowanceCm),
            PatternEdge(intervalEdgeId, intervalSegments, edge.seamAllowanceCm),
            PatternEdge(afterEdgeId, afterSegments, edge.seamAllowanceCm)
        )
    }
}


/** نتیجه جداسازی دهانه پنس از لبه مرزی پس از تطبیق صریح دو ساق. */
data class PatternDartBoundaryInterval(
    val dartId: String,
    val movingAnchor: PatternEdgeAnchor,
    val fixedAnchor: PatternEdgeAnchor,
    val movingPoint: PatternPointCm,
    val fixedPoint: PatternPointCm,
    /** اگر true باشد مسیر بازه در جهت لبه از ساق ثابت به متحرک می‌رود. */
    val intervalRunsFixedToMoving: Boolean,
    val split: PatternEdgeIntervalSplit
) {
    /**
     * دهانه استخراج‌شده را بدون توجه به ترتیب پارامتری ساق‌ها، در جهت ثابت به متحرک برمی‌گرداند.
     * نقاط کنترل Bézier و ترتیب قطعات هنگام معکوس‌سازی دقیقاً حفظ می‌شوند.
     */
    fun openingSegmentsFixedToMoving(): List<PatternSegment> =
        if (intervalRunsFixedToMoving) split.interval.segments
        else PatternSegmentOperations.reversed(split.interval.segments)

    /** همان دهانه در جهت معکوس، از ساق متحرک به ثابت. */
    fun openingSegmentsMovingToFixed(): List<PatternSegment> =
        if (intervalRunsFixedToMoving) PatternSegmentOperations.reversed(split.interval.segments)
        else split.interval.segments
}

/**
 * جداسازی بازه مرزی متناظر با دهانه یک پنس.
 *
 * برخلاف splitBetween عمومی، این عملیات پیش از تقسیم کنترل می‌کند که
 * anchor اول روی ساق متحرک و anchor دوم روی ساق ثابت همان پنس باشد.
 * هیچ projection یا نزدیک‌ترین‌نقطه‌ای محاسبه نمی‌شود؛ anchorها باید صریح باشند.
 * این تابع هنوز پنس را نمی‌بندد و سند/قطعه را تغییر نمی‌دهد.
 */
object PatternDartBoundaryIntervalResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        edgeId: String,
        dartId: String,
        movingAnchor: PatternEdgeAnchor,
        fixedAnchor: PatternEdgeAnchor,
        beforeEdgeId: String,
        openingEdgeId: String,
        afterEdgeId: String,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternDartBoundaryInterval {
        require(movingAnchor.edgeId == edgeId && fixedAnchor.edgeId == edgeId) {
            "هر دو ساق پنس باید روی لبه مرزی انتخاب‌شده قرار داشته باشند."
        }
        val anchors = PatternDartBoundaryAnchorResolver.resolve(
            piece = piece,
            dartId = dartId,
            moving = movingAnchor,
            fixed = fixedAnchor,
            toleranceCm = toleranceCm
        )
        val edge = piece.edges.singleOrNull { it.id == edgeId }
            ?: throw IllegalArgumentException("لبه مرزی انتخاب‌شده در قطعه وجود ندارد.")
        fun comesBefore(first: PatternEdgeAnchor, second: PatternEdgeAnchor): Boolean =
            first.segmentIndex < second.segmentIndex ||
                (first.segmentIndex == second.segmentIndex && first.t < second.t)

        val fixedFirst = comesBefore(fixedAnchor, movingAnchor)
        val split = PatternEdgeIntervalOperations.splitBetween(
            edge = edge,
            first = if (fixedFirst) fixedAnchor else movingAnchor,
            second = if (fixedFirst) movingAnchor else fixedAnchor,
            beforeEdgeId = beforeEdgeId,
            intervalEdgeId = openingEdgeId,
            afterEdgeId = afterEdgeId
        )
        return PatternDartBoundaryInterval(
            dartId = dartId,
            movingAnchor = movingAnchor,
            fixedAnchor = fixedAnchor,
            movingPoint = anchors.movingPoint,
            fixedPoint = anchors.fixedPoint,
            intervalRunsFixedToMoving = fixedFirst,
            split = split
        )
    }
}


/**
 * اتصال صریح یک ساق پنس به یک قطعه از لبه مرزی.
 * پارامتر t در بازه باز (۰،۱) است؛ هیچ نزدیک‌ترین‌نقطه یا projection خودکاری انجام نمی‌شود.
 */
data class PatternEdgeAnchor(
    val edgeId: String,
    val segmentIndex: Int,
    val t: Double
)

/** نقاط مرزی تأییدشده برای ساق متحرک و ثابت یک پنس. */
data class PatternDartBoundaryAnchors(
    val dartId: String,
    val moving: PatternEdgeAnchor,
    val fixed: PatternEdgeAnchor,
    val movingPoint: PatternPointCm,
    val fixedPoint: PatternPointCm
)

/**
 * بررسی می‌کند محل‌های پارامتری صریح واقعاً روی ساق‌های پنس قرار دارند.
 * این resolver فقط قرارداد اتصال را تأیید می‌کند؛ outline را تغییر نمی‌دهد.
 */
object PatternDartBoundaryAnchorResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        dartId: String,
        moving: PatternEdgeAnchor,
        fixed: PatternEdgeAnchor,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternDartBoundaryAnchors {
        require(dartId.isNotBlank()) { "شناسه پنس الزامی است." }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس اتصال ساق پنس باید مثبت و معتبر باشد."
        }
        val dart = piece.darts.singleOrNull { it.id == dartId }
            ?: throw IllegalArgumentException("پنس یکتا با شناسه $dartId در قطعه پیدا نشد.")

        fun locate(anchor: PatternEdgeAnchor, label: String): PatternPointCm {
            require(anchor.edgeId.isNotBlank()) { "شناسه لبه $label الزامی است." }
            require(anchor.t.isFinite() && anchor.t > 0.0 && anchor.t < 1.0) {
                "پارامتر t لبه $label باید بین صفر و یک باشد."
            }
            val edge = piece.edges.singleOrNull { it.id == anchor.edgeId }
                ?: throw IllegalArgumentException("لبه $label در قطعه پیدا نشد.")
            require(anchor.segmentIndex in edge.segments.indices) {
                "شماره قطعه منحنی $label معتبر نیست."
            }
            return PatternSegmentOperations.splitAt(
                edge.segments[anchor.segmentIndex], anchor.t
            ).splitPoint
        }

        val movingPoint = locate(moving, "متحرک")
        val fixedPoint = locate(fixed, "ثابت")
        require(movingPoint.distanceTo(dart.legEnd) <= toleranceCm) {
            "اتصال متحرک با ساق متحرک پنس منطبق نیست."
        }
        require(fixedPoint.distanceTo(dart.legStart) <= toleranceCm) {
            "اتصال ثابت با ساق ثابت پنس منطبق نیست."
        }
        require(movingPoint.distanceTo(fixedPoint) > toleranceCm) {
            "دو ساق پنس نمی‌توانند به یک نقطه مرزی متصل باشند."
        }
        return PatternDartBoundaryAnchors(
            dartId, moving, fixed, movingPoint, fixedPoint
        )
    }
}

data class PatternInternalLine(val id: String, val points: List<PatternPointCm>)

/** مسیر داخلی جهت‌دار که می‌تواند از خط و منحنی‌های مکعبی پیوسته تشکیل شود. */
data class PatternInternalPath(
    val id: String,
    val segments: List<PatternSegment>
)

/** مرجع پارامتری یک ساق روی یک segment از مسیر داخلی منحنی. */
data class PatternInternalPathAnchor(
    val pathId: String,
    val segmentIndex: Int,
    val t: Double
)

/** دو اتصال مستقل ساق‌های پنس به مسیرهای داخلی؛ هر ساق می‌تواند مسیر جدا داشته باشد. */
data class PatternDartInternalPathAnchors(
    val dartId: String,
    val legStart: PatternInternalPathAnchor,
    val legEnd: PatternInternalPathAnchor,
    val legStartPoint: PatternPointCm,
    val legEndPoint: PatternPointCm
)

/** جفت مرجع‌های پایدار ساق‌های پنس؛ مستقل از نتیجه محاسبه‌شده resolver. */
data class PatternDartInternalPathAnchorPair(
    val legStart: PatternInternalPathAnchor,
    val legEnd: PatternInternalPathAnchor
)

/**
 * اتصال دو ساق پنس به مسیرهای داخلی مستقل را با پارامتر صریح کنترل می‌کند.
 * هیچ projection یا نزدیک‌ترین‌نقطه‌ای محاسبه نمی‌شود و مسیرها تغییر نمی‌کنند.
 */
object PatternDartInternalPathAnchorResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        dartId: String,
        legStart: PatternInternalPathAnchor,
        legEnd: PatternInternalPathAnchor,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternDartInternalPathAnchors {
        require(dartId.isNotBlank()) { "شناسه پنس الزامی است." }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس اتصال مسیر داخلی باید مثبت و معتبر باشد."
        }
        val dart = piece.darts.singleOrNull { it.id == dartId }
            ?: throw IllegalArgumentException("پنس یکتا با شناسه $dartId در قطعه پیدا نشد.")

        fun locate(anchor: PatternInternalPathAnchor, label: String): PatternPointCm {
            require(anchor.pathId.isNotBlank()) { "شناسه مسیر داخلی $label الزامی است." }
            require(anchor.t.isFinite() && anchor.t > 0.0 && anchor.t < 1.0) {
                "پارامتر t مسیر داخلی $label باید بین صفر و یک باشد."
            }
            val path = piece.internalPaths.singleOrNull { it.id == anchor.pathId }
                ?: throw IllegalArgumentException("مسیر داخلی $label در قطعه پیدا نشد.")
            require(anchor.segmentIndex in path.segments.indices) {
                "شماره segment مسیر داخلی $label معتبر نیست."
            }
            return PatternSegmentOperations.splitAt(
                path.segments[anchor.segmentIndex], anchor.t
            ).splitPoint
        }

        val startPoint = locate(legStart, "ساق اول")
        val endPoint = locate(legEnd, "ساق دوم")
        require(startPoint.distanceTo(dart.legStart) <= toleranceCm) {
            "اتصال مسیر داخلی ساق اول با نقطه ساق پنس منطبق نیست."
        }
        require(endPoint.distanceTo(dart.legEnd) <= toleranceCm) {
            "اتصال مسیر داخلی ساق دوم با نقطه ساق پنس منطبق نیست."
        }
        require(startPoint.distanceTo(endPoint) > toleranceCm) {
            "دو ساق پنس نمی‌توانند به یک نقطه مسیر داخلی متصل باشند."
        }
        return PatternDartInternalPathAnchors(
            dartId, legStart, legEnd, startPoint, endPoint
        )
    }
}

/** اتصال دقیق یک ساق پنس به یک segment از خط سازنده داخلی. */
data class PatternInternalLineAnchor(
    val lineId: String,
    val segmentIndex: Int,
    val t: Double
)

/** جفت اتصال پایدار ساق‌های یک پنس به خط سازنده داخلی مشترک. */
data class PatternDartInternalLineAnchorPair(
    val legStart: PatternInternalLineAnchor,
    val legEnd: PatternInternalLineAnchor
)

/** نقاط اتصال ساق‌های پنس روی خط سازنده داخلی. */
data class PatternDartInternalLineAnchors(
    val dartId: String,
    val lineId: String,
    val legStart: PatternInternalLineAnchor,
    val legEnd: PatternInternalLineAnchor
)

/**
 * اعتبارسنجی محل دهانه پنس روی خط سازنده داخلی، بدون projection حدسی.
 * پارامتر t باید صریح باشد و نقطه محاسبه‌شده با ساق پنس منطبق شود.
 */
object PatternDartInternalLineAnchorResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        dartId: String,
        legStart: PatternInternalLineAnchor,
        legEnd: PatternInternalLineAnchor,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternDartInternalLineAnchors {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس اتصال پنس باید مثبت و معتبر باشد."
        }
        val dart = piece.darts.singleOrNull { it.id == dartId }
            ?: throw IllegalArgumentException("پنس یکتا با شناسه $dartId در قطعه پیدا نشد.")
        val attachmentId = dart.attachmentLineId
            ?: throw IllegalArgumentException("خط اتصال پنس در داده مشخص نشده است.")
        require(legStart.lineId == attachmentId && legEnd.lineId == attachmentId) {
            "هر دو ساق پنس باید به خط اتصال ثبت‌شده همان پنس متصل باشند."
        }
        val line = piece.internalLines.singleOrNull { it.id == attachmentId }
            ?: throw IllegalArgumentException("خط اتصال پنس در قطعه پیدا نشد.")

        fun pointAt(anchor: PatternInternalLineAnchor): PatternPointCm {
            require(anchor.t.isFinite() && anchor.t > 0.0 && anchor.t < 1.0) {
                "پارامتر t اتصال ساق باید بین صفر و یک باشد."
            }
            require(anchor.segmentIndex in 0 until line.points.lastIndex) {
                "شماره segment خط اتصال پنس معتبر نیست."
            }
            val start = line.points[anchor.segmentIndex]
            val end = line.points[anchor.segmentIndex + 1]
            require(start.isFinite() && end.isFinite()) {
                "مختصات خط اتصال پنس معتبر نیست."
            }
            return PatternPointCm(
                start.x + (end.x - start.x) * anchor.t,
                start.y + (end.y - start.y) * anchor.t
            )
        }

        val startPoint = pointAt(legStart)
        val endPoint = pointAt(legEnd)
        require(startPoint.distanceTo(dart.legStart) <= toleranceCm) {
            "محل اتصال ساق اول با نقطه ساق پنس منطبق نیست."
        }
        require(endPoint.distanceTo(dart.legEnd) <= toleranceCm) {
            "محل اتصال ساق دوم با نقطه ساق پنس منطبق نیست."
        }
        require(startPoint.distanceTo(endPoint) > toleranceCm) {
            "دو ساق پنس نمی‌توانند در یک نقطه از خط اتصال باشند."
        }
        return PatternDartInternalLineAnchors(dartId, attachmentId, legStart, legEnd)
    }
}


/**
 * جهت خواب اضافه پارچه در پنس؛ در الگوی نیمه‌بدن، مرکز جلو/پشت روی x=0 است.
 */
enum class PatternDartFoldDirection {
    UNSPECIFIED,
    TOWARD_CENTERLINE,
    DOWNWARD
}

/** سمت قرارگیری اضافه پنس پس از تا شدن. */
enum class PatternDartExcessSide {
    UNSPECIFIED,
    BACK_SIDE_OF_PATTERN
}

/** روش شکل‌دهی اضافه پنس در محل درز. */
enum class PatternDartFoldMethod {
    UNSPECIFIED,
    CUP_PATTERN_AND_TRACE_SEAM
}

data class PatternDart(
    val id: String,
    val apex: PatternPointCm,
    val legStart: PatternPointCm,
    val legEnd: PatternPointCm,
    /** شناسه خط سازنده‌ای که دهانه پنس به آن متصل است؛ برای اسناد قدیمی اختیاری است. */
    val attachmentLineId: String? = null,
    /** جهت و روش تا شدن؛ مقدار پیش‌فرض برای سازگاری با الگوهای قدیمی نامشخص است. */
    val foldDirection: PatternDartFoldDirection = PatternDartFoldDirection.UNSPECIFIED,
    val excessSide: PatternDartExcessSide = PatternDartExcessSide.UNSPECIFIED,
    val foldMethod: PatternDartFoldMethod = PatternDartFoldMethod.UNSPECIFIED,
    /** اتصال دو ساق به مسیرهای داخلی مستقل؛ برای پنس‌های قدیمی اختیاری است. */
    val internalPathAnchors: PatternDartInternalPathAnchorPair? = null,
    /** اتصال پارامتری دو ساق به خط سازنده مشترک؛ برای اسناد قدیمی اختیاری است. */
    val internalLineAnchors: PatternDartInternalLineAnchorPair? = null
)


/**
 * تبدیل صلبِ بستن یک ساق پنس روی ساق دیگر، حول رأس پنس.
 *
 * این ابزار فقط یک تبدیل دورانی دوبعدی و برگشت‌پذیر فراهم می‌کند؛
 * خودش قطعه را برش نمی‌دهد، سمت اضافه پنس را انتخاب نمی‌کند و خط درز را
 * ردیابی یا راست نمی‌کند. برای trueing باید مسیر واقعی درز به آن داده شود.
 * قرارداد این تابع: legEnd روی legStart تا می‌شود.
 */
data class PatternDartFoldTransform private constructor(
    val apex: PatternPointCm,
    val angleRadians: Double
) {
    fun fold(point: PatternPointCm): PatternPointCm = rotate(point, angleRadians)

    fun unfold(point: PatternPointCm): PatternPointCm = rotate(point, -angleRadians)

    /**
     * تا/بازکردن یک قطعه منحنی به‌صورت صلب. انتخاب اینکه کدام بخش مرز
     * باید جابه‌جا شود بر عهده فراخواننده است؛ این متد کل لبه را خودکار
     * انتخاب یا برش نمی‌دهد.
     */
    fun fold(segment: PatternSegment): PatternSegment = transform(segment, angleRadians)

    fun unfold(segment: PatternSegment): PatternSegment = transform(segment, -angleRadians)

    fun fold(segments: List<PatternSegment>): List<PatternSegment> =
        segments.map(::fold)

    fun unfold(segments: List<PatternSegment>): List<PatternSegment> =
        segments.map(::unfold)

    /** تبدیل معادل برای اعمال همان چرخش حول رأس روی هندسه انتخاب‌شده. */
    fun asRigidTransform(): PatternRigidTransform2D {
        val rotation = PatternRigidTransform2D(rotationRadians = angleRadians)
        val rotatedApex = rotation.transformPoint(apex)
        return rotation.copy(
            translateXcm = apex.x - rotatedApex.x,
            translateYcm = apex.y - rotatedApex.y
        )
    }

    private fun transform(segment: PatternSegment, angle: Double): PatternSegment =
        when (segment) {
            is PatternSegment.Line -> PatternSegment.Line(
                rotate(segment.start, angle), rotate(segment.end, angle)
            )
            is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                rotate(segment.start, angle),
                rotate(segment.control1, angle),
                rotate(segment.control2, angle),
                rotate(segment.end, angle)
            )
        }

    private fun rotate(point: PatternPointCm, angle: Double): PatternPointCm {
        require(point.isFinite()) { "نقطه ورودی تا باید مختصات معتبر داشته باشد." }
        val dx = point.x - apex.x
        val dy = point.y - apex.y
        val cosine = kotlin.math.cos(angle)
        val sine = kotlin.math.sin(angle)
        return PatternPointCm(
            apex.x + dx * cosine - dy * sine,
            apex.y + dx * sine + dy * cosine
        )
    }

    companion object {
        const val DEFAULT_TOLERANCE_CM = 0.000001

        fun from(
            dart: PatternDart,
            toleranceCm: Double = DEFAULT_TOLERANCE_CM
        ): PatternDartFoldTransform {
            require(dart.apex.isFinite() && dart.legStart.isFinite() && dart.legEnd.isFinite()) {
                "مختصات پنس برای تا کردن باید محدود و عددی باشند."
            }
            require(toleranceCm.isFinite() && toleranceCm > 0.0) {
                "تلرانس تا کردن باید مثبت و معتبر باشد."
            }
            val endX = dart.legEnd.x - dart.apex.x
            val endY = dart.legEnd.y - dart.apex.y
            val startX = dart.legStart.x - dart.apex.x
            val startY = dart.legStart.y - dart.apex.y
            val endLength = kotlin.math.hypot(endX, endY)
            val startLength = kotlin.math.hypot(startX, startY)
            require(endLength > toleranceCm && startLength > toleranceCm) {
                "هر دو ساق پنس باید از رأس فاصله داشته باشند."
            }
            require(kotlin.math.abs(endLength - startLength) <= toleranceCm) {
                "برای بستن صلب پنس، فاصله دو انتهای ساق از رأس باید برابر باشد."
            }
            val cross = endX * startY - endY * startX
            val dot = endX * startX + endY * startY
            return PatternDartFoldTransform(dart.apex, kotlin.math.atan2(cross, dot))
        }
    }
}


/**
 * نتیجه ردیابی مسیر درز پس از بستن پنس.
 * ترتیب مسیر: بخش متحرکِ تاخورده از بیرون تا محل اتصال، سپس بخش ثابت از محل اتصال به بیرون.
 * این عملیات مسیر را می‌سازد؛ صاف‌سازی/هموارسازی مماس در محل اتصال را ادعا نمی‌کند.
 */
data class PatternDartFoldedSeam(
    val segments: List<PatternSegment>,
    val foldJoin: PatternPointCm,
    /** تعداد قطعات مسیر متحرک پیش از اتصال به مسیر ثابت. */
    val movingSegmentCount: Int = 1
)

/** سنجه زاویه‌ای اتصال دو سوی درز پس از تا؛ برای تشخیص نیاز به trueing، نه اصلاح خودکار. */
data class PatternDartSeamJoinAnalysis(
    val signedTurnRadians: Double,
    val absoluteTurnRadians: Double,
    val angularToleranceRadians: Double = DEFAULT_ANGULAR_TOLERANCE_RADIANS
) {
    val isTangentContinuous: Boolean
        get() = absoluteTurnRadians <= angularToleranceRadians

    companion object {
        const val DEFAULT_ANGULAR_TOLERANCE_RADIANS = 1e-4
    }
}

/**
 * زاویه تغییر جهت مماس در محل اتصال مسیر متحرکِ تاخورده و مسیر ثابت را اندازه می‌گیرد.
 * مقدار نزدیک صفر یعنی دو مماس هم‌جهت‌اند؛ زاویه غیرصفر فقط هشدار هندسی است
 * و این ابزار منحنی را true یا دست‌کاری نمی‌کند.
 */
object PatternDartSeamJoinAnalyzer {
    fun analyze(
        seam: PatternDartFoldedSeam,
        angularToleranceRadians: Double = PatternDartSeamJoinAnalysis.DEFAULT_ANGULAR_TOLERANCE_RADIANS
    ): PatternDartSeamJoinAnalysis {
        require(angularToleranceRadians.isFinite() && angularToleranceRadians >= 0.0) {
            "تلرانس زاویه‌ای باید محدود و نامنفی باشد."
        }
        require(seam.movingSegmentCount in 1 until seam.segments.size) {
            "مرز قطعات متحرک و ثابت در مسیر درز معتبر نیست."
        }
        val incoming = seam.segments[seam.movingSegmentCount - 1]
        val outgoing = seam.segments[seam.movingSegmentCount]
        require(incoming.end.distanceTo(seam.foldJoin) <= PatternDartFoldTransform.DEFAULT_TOLERANCE_CM &&
            outgoing.start.distanceTo(seam.foldJoin) <= PatternDartFoldTransform.DEFAULT_TOLERANCE_CM) {
            "دو مسیر در نقطه اتصال ثبت‌شده به هم نمی‌رسند."
        }

        fun endTangent(segment: PatternSegment): Pair<Double, Double> = when (segment) {
            is PatternSegment.Line -> segment.end.x - segment.start.x to segment.end.y - segment.start.y
            is PatternSegment.CubicBezier -> segment.end.x - segment.control2.x to
                segment.end.y - segment.control2.y
        }
        fun startTangent(segment: PatternSegment): Pair<Double, Double> = when (segment) {
            is PatternSegment.Line -> segment.end.x - segment.start.x to segment.end.y - segment.start.y
            is PatternSegment.CubicBezier -> segment.control1.x - segment.start.x to
                segment.control1.y - segment.start.y
        }
        val a = endTangent(incoming)
        val b = startTangent(outgoing)
        val aLength = kotlin.math.hypot(a.first, a.second)
        val bLength = kotlin.math.hypot(b.first, b.second)
        require(aLength > PatternDartFoldTransform.DEFAULT_TOLERANCE_CM &&
            bLength > PatternDartFoldTransform.DEFAULT_TOLERANCE_CM) {
            "مماس در محل اتصال طول صفر دارد و زاویه قابل محاسبه نیست."
        }
        val cross = a.first * b.second - a.second * b.first
        val dot = a.first * b.first + a.second * b.second
        val signed = kotlin.math.atan2(cross, dot)
        return PatternDartSeamJoinAnalysis(signed, kotlin.math.abs(signed), angularToleranceRadians)
    }
}

/**
 * ردیابی صریح خط درز با قرارداد جهت‌دار؛ انتخاب قطعات متحرک و ثابت با فراخواننده است.
 * movingSegments باید در انتها به legEnd برسد و fixedSegments باید از legStart آغاز شود.
 */
object PatternDartSeamTracer {
    fun trace(
        dart: PatternDart,
        movingSegments: List<PatternSegment>,
        fixedSegments: List<PatternSegment>,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternDartFoldedSeam {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس ردیابی درز باید مثبت و معتبر باشد."
        }
        require(movingSegments.isNotEmpty() && fixedSegments.isNotEmpty()) {
            "هر دو بخش متحرک و ثابت درز باید قطعه داشته باشند."
        }

        fun close(first: PatternPointCm, second: PatternPointCm): Boolean =
            first.isFinite() && second.isFinite() && first.distanceTo(second) <= toleranceCm

        fun validatePath(segments: List<PatternSegment>, label: String) {
            segments.forEach { segment ->
                require(segment.start.isFinite() && segment.end.isFinite()) {
                    "مختصات مسیر $label باید محدود و عددی باشند."
                }
                if (segment is PatternSegment.CubicBezier) {
                    require(segment.control1.isFinite() && segment.control2.isFinite()) {
                        "نقاط کنترل مسیر $label باید محدود و عددی باشند."
                    }
                }
            }
            segments.zipWithNext().forEach { (first, second) ->
                require(close(first.end, second.start)) {
                    "قطعات مسیر $label به ترتیب پیوسته نیستند."
                }
            }
        }

        validatePath(movingSegments, "متحرک")
        validatePath(fixedSegments, "ثابت")
        require(close(movingSegments.last().end, dart.legEnd)) {
            "انتهای بخش متحرک باید دقیقاً روی ساق متحرک پنس قرار بگیرد."
        }
        require(close(fixedSegments.first().start, dart.legStart)) {
            "ابتدای بخش ثابت باید دقیقاً روی ساق ثابت پنس قرار بگیرد."
        }

        val transform = PatternDartFoldTransform.from(dart, toleranceCm)
        val foldedMoving = transform.fold(movingSegments)
        val join = foldedMoving.last().end
        require(close(join, fixedSegments.first().start)) {
            "پس از تا، دو بخش مسیر درز به یک نقطه مشترک نمی‌رسند."
        }

        return PatternDartFoldedSeam(
            segments = foldedMoving + fixedSegments,
            foldJoin = join,
            movingSegmentCount = foldedMoving.size
        )
    }
}

data class PatternNotch(
    val id: String,
    val edgeId: String,
    /** Distance from the beginning of the edge, in centimetres. */
    val offsetCm: Double
)

/** یک نتیجه اتمیک برای انتقال مالکیت یک علامت تطبیق مشخص. */
data class PatternNotchBatchOwnershipEntry(
    val notchId: String,
    val sourceOffsetCm: Double,
    val sourceLocation: PatternNotchSourceLocation,
    val ownership: PatternNotchOwnership
) {
    init {
        require(notchId.isNotBlank())
        require(sourceOffsetCm.isFinite() && sourceOffsetCm >= 0.0)
    }
}

/**
 * طرح انتقال تمام Notchهای یک edge؛ این مدل فقط گزارش مالکیت است و PatternPieceGeometry
 * یا مدل ذخیره‌سازی PatternNotch را تغییر نمی‌دهد.
 */
data class PatternNotchBatchOwnership(
    val pieceId: String,
    val sourceEdgeId: String,
    val entries: List<PatternNotchBatchOwnershipEntry>,
    /** Snapshotهای هندسی برای جلوگیری از اعمال plan روی split دیگری با شناسه‌های مشابه. */
    val sourceEdgeSnapshot: PatternEdge? = null,
    val outputEdgeSnapshots: List<PatternEdge> = emptyList()
) {
    init {
        require(pieceId.isNotBlank() && sourceEdgeId.isNotBlank())
        require(entries.map { it.notchId }.distinct().size == entries.size) {
            "شناسه Notchها در نتیجه گروهی باید یکتا باشد."
        }
        require(entries.all { it.sourceLocation.edgeId == sourceEdgeId }) {
            "موقعیت منبع یکی از Notchها به edge دیگری تعلق دارد."
        }
    }
}

/**
 * انتقال اتمیک مالکیت همه Notchهای متصل به یک edge.
 * اگر هر Notch نامعتبر یا مبهم باشد، هیچ نتیجه ناقصی برگردانده نمی‌شود.
 */
object PatternNotchBatchOwnershipResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        sourceEdgeId: String,
        first: PatternEdgeAnchor,
        second: PatternEdgeAnchor,
        split: PatternEdgeIntervalSplit,
        toleranceCm: Double = 1e-6,
        ambiguityToleranceT: Double = 1e-12
    ): PatternNotchBatchOwnership {
        require(piece.id.isNotBlank() && sourceEdgeId.isNotBlank())
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(ambiguityToleranceT.isFinite() && ambiguityToleranceT >= 0.0)

        val sourceMatches = piece.edges.filter { it.id == sourceEdgeId }
        require(sourceMatches.size == 1) {
            "لبه منبع باید دقیقاً یک‌بار در قطعه وجود داشته باشد."
        }
        val sourceEdge = sourceMatches.single()
        val outputIds = setOf(split.before.id, split.interval.id, split.after.id)
        require(outputIds.size == 3 && outputIds.none { it.isBlank() } &&
            sourceEdgeId !in outputIds) {
            "شناسه لبه‌های خروجی باید غیرخالی، یکتا و متفاوت از شناسه لبه منبع باشد."
        }
        require(piece.edges.none { it.id != sourceEdgeId && it.id in outputIds }) {
            "شناسه یکی از لبه‌های خروجی با لبه دیگری از قطعه تداخل دارد."
        }
        val expectedSplit = PatternEdgeIntervalOperations.splitBetween(
            sourceEdge, first, second,
            split.before.id, split.interval.id, split.after.id
        )
        require(split == expectedSplit) {
            "هندسه تقسیم با edge منبع و anchorهای اعلام‌شده مطابقت ندارد."
        }

        val duplicateNotchIds = piece.notches.groupBy { it.id }
            .filterValues { it.size > 1 }.keys
        require(duplicateNotchIds.isEmpty()) {
            "شناسه Notch در قطعه تکراری است؛ انتقال گروهی امن نیست."
        }

        val sourceNotches = piece.notches.filter { it.edgeId == sourceEdgeId }
        val entries = sourceNotches.map { notch ->
            val location = PatternNotchSourceLocator.locate(
                notch, sourceEdge, toleranceCm
            )
            val ownership = PatternNotchSplitOwnershipResolver.resolve(
                sourceEdge, location, first, second, split,
                ambiguityToleranceT = ambiguityToleranceT,
                ambiguityToleranceCm = toleranceCm,
                arcLengthToleranceCm = toleranceCm / sourceEdge.segments.size
            )
            PatternNotchBatchOwnershipEntry(
                notchId = notch.id,
                sourceOffsetCm = notch.offsetCm,
                sourceLocation = location,
                ownership = ownership
            )
        }

        require(entries.size == sourceNotches.size &&
            entries.map { it.notchId }.toSet() == sourceNotches.map { it.id }.toSet()) {
            "تمام Notchهای edge منبع به‌صورت کامل منتقل نشدند."
        }
        return PatternNotchBatchOwnership(
            pieceId = piece.id,
            sourceEdgeId = sourceEdgeId,
            entries = entries,
            sourceEdgeSnapshot = sourceEdge,
            outputEdgeSnapshots = listOf(split.before, split.interval, split.after)
        )
    }
}


/**
 * اعمال واقعی طرح مالکیت Notch روی قطعه immutable.
 * اگر هر Notch جاافتاده، تکراری یا ناسازگار باشد، قطعهٔ ناقص برگردانده نمی‌شود.
 */
object PatternNotchBatchRemappingOperations {
    fun apply(
        piece: PatternPieceGeometry,
        split: PatternEdgeIntervalSplit,
        ownership: PatternNotchBatchOwnership,
        toleranceCm: Double = 1e-6
    ): PatternPieceGeometry {
        require(piece.id == ownership.pieceId) {
            "طرح مالکیت Notch به قطعهٔ دیگری تعلق دارد."
        }
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val sourceMatches = piece.edges.filter { it.id == ownership.sourceEdgeId }
        require(sourceMatches.size == 1) {
            "لبهٔ منبع Notch باید دقیقاً یک‌بار در قطعه وجود داشته باشد."
        }
        val source = sourceMatches.single()
        require(ownership.sourceEdgeSnapshot == source) {
            "هندسهٔ لبهٔ منبع پس از تهیهٔ طرح مالکیت تغییر کرده است."
        }
        val outputEdges = listOf(split.before, split.interval, split.after)
        require(ownership.outputEdgeSnapshots == outputEdges) {
            "هندسهٔ لبه‌های خروجی با snapshot طرح مالکیت مطابقت ندارد."
        }
        val outputIds = outputEdges.map { it.id }
        require(outputIds.all { it.isNotBlank() } && outputIds.distinct().size == 3 &&
            ownership.sourceEdgeId !in outputIds) {
            "شناسه‌های لبه‌های خروجی معتبر و یکتا نیستند."
        }
        require(piece.edges.none { it.id != ownership.sourceEdgeId && it.id in outputIds }) {
            "شناسهٔ لبهٔ خروجی با لبهٔ دیگری در قطعه تداخل دارد."
        }
        val sourceNotches = piece.notches.filter { it.edgeId == ownership.sourceEdgeId }
        require(piece.notches.map { it.id }.distinct().size == piece.notches.size) {
            "شناسهٔ Notch در قطعه تکراری است."
        }
        require(ownership.entries.map { it.notchId }.distinct().size == ownership.entries.size &&
            ownership.entries.map { it.notchId }.toSet() == sourceNotches.map { it.id }.toSet()) {
            "طرح مالکیت باید دقیقاً تمام Notchهای لبهٔ منبع را پوشش دهد."
        }

        fun edgeById(id: String): PatternEdge = outputEdges.singleOrNull { it.id == id }
            ?: throw IllegalArgumentException("مالکیت Notch به لبهٔ خروجی ناشناخته اشاره می‌کند.")

        fun offsetOnEdge(edge: PatternEdge, segmentIndex: Int, t: Double): Double {
            require(segmentIndex in edge.segments.indices && t.isFinite() && t in 0.0..1.0) {
                "موقعیت پارامتری Notch روی لبهٔ خروجی معتبر نیست."
            }
            val prefix = edge.segments.take(segmentIndex).sumOf {
                PatternSegmentArcLengthOperations.length(it, toleranceCm = toleranceCm)
            }
            val partial = PatternSegmentArcLengthOperations.length(
                edge.segments[segmentIndex], 0.0, t, toleranceCm
            )
            val result = prefix + partial
            require(result.isFinite() && result >= 0.0) {
                "طول قوس Notch خروجی محدود و معتبر نیست."
            }
            return result
        }

        val entriesById = ownership.entries.associateBy { it.notchId }
        val remapped = piece.notches.map { notch ->
            if (notch.edgeId != ownership.sourceEdgeId) return@map notch
            val entry = entriesById[notch.id]
                ?: throw IllegalArgumentException("برای Notch ${notch.id} مالکیت ثبت نشده است.")
            require(kotlin.math.abs(entry.sourceOffsetCm - notch.offsetCm) <= toleranceCm) {
                "موقعیت منبع Notch ${notch.id} پس از تولید طرح تغییر کرده است."
            }
            when (val owner = entry.ownership) {
                is PatternNotchOwnership.OnEdge -> {
                    val target = edgeById(owner.edgeId)
                    notch.copy(
                        edgeId = target.id,
                        offsetCm = offsetOnEdge(target, owner.segmentIndex, owner.t)
                    )
                }
                is PatternNotchOwnership.OnSplitVertex -> {
                    require(owner.sourceEdgeId == ownership.sourceEdgeId &&
                        ((owner.previousEdgeId == split.before.id &&
                            owner.nextEdgeId == split.interval.id) ||
                         (owner.previousEdgeId == split.interval.id &&
                            owner.nextEdgeId == split.after.id))) {
                        "مالکیت رأس Notch با مرزهای سه لبهٔ خروجی سازگار نیست."
                    }
                    val previous = edgeById(owner.previousEdgeId)
                    notch.copy(
                        edgeId = previous.id,
                        offsetCm = previous.segments.sumOf {
                            PatternSegmentArcLengthOperations.length(
                                it, toleranceCm = toleranceCm
                            )
                        }
                    )
                }
            }
        }
        val rebuiltEdges = buildList {
            piece.edges.forEach { edge ->
                if (edge.id == ownership.sourceEdgeId) addAll(outputEdges) else add(edge)
            }
        }
        require(rebuiltEdges.map { it.id }.distinct().size == rebuiltEdges.size) {
            "بازسازی قطعه شناسهٔ لبهٔ تکراری تولید کرد."
        }
        return piece.copy(edges = rebuiltEdges, notches = remapped)
    }
}

data class PatternGrainline(
    val start: PatternPointCm,
    val end: PatternPointCm
)

data class PatternLabel(
    val text: String,
    val cutQuantity: Int = 1,
    val cutOnFold: Boolean = false
)

data class PatternPieceGeometry(
    val id: String,
    val title: String,
    val edges: List<PatternEdge>,
    val darts: List<PatternDart> = emptyList(),
    val internalLines: List<PatternInternalLine> = emptyList(),
    val notches: List<PatternNotch> = emptyList(),
    val grainline: PatternGrainline? = null,
    val label: PatternLabel,
    /** مسیرهای داخلی منحنی؛ پارامتر انتهایی برای سازگاری سازنده‌های قدیمی افزوده شده است. */
    val internalPaths: List<PatternInternalPath> = emptyList()
)

/**
 * تبدیل صلب تمام اجزای یک قطعه، بدون تغییر شناسه‌ها و ارجاع‌های پارامتری.
 * برای مرحله‌های بعدی الگوسازی که یک ناحیه از قطعه قبلاً به‌صورت توپولوژیک
 * جدا شده باشد کاربرد دارد؛ این تابع به‌تنهایی قطعه را نصف یا پنس را نمی‌بندد.
 */
object PatternPieceRigidTransformOperations {
    fun transform(
        piece: PatternPieceGeometry,
        transform: PatternRigidTransform2D
    ): PatternPieceGeometry {
        fun point(value: PatternPointCm): PatternPointCm = transform.transformPoint(value)
        fun segment(value: PatternSegment): PatternSegment = when (value) {
            is PatternSegment.Line -> PatternSegment.Line(
                start = point(value.start),
                end = point(value.end)
            )
            is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                start = point(value.start),
                control1 = point(value.control1),
                control2 = point(value.control2),
                end = point(value.end)
            )
        }

        return piece.copy(
            edges = piece.edges.map { edge ->
                edge.copy(segments = edge.segments.map(::segment))
            },
            darts = piece.darts.map { dart ->
                dart.copy(
                    apex = point(dart.apex),
                    legStart = point(dart.legStart),
                    legEnd = point(dart.legEnd)
                )
            },
            internalLines = piece.internalLines.map { line ->
                line.copy(points = line.points.map(::point))
            },
            grainline = piece.grainline?.let { grainline ->
                grainline.copy(start = point(grainline.start), end = point(grainline.end))
            },
            internalPaths = piece.internalPaths.map { path ->
                path.copy(segments = path.segments.map(::segment))
            }
        )
    }
}

data class PatternSeamPair(
    val id: String,
    val firstPieceId: String,
    /** Legacy alias for the first traversed edge in firstPath. */
    val firstEdgeId: String,
    val secondPieceId: String,
    /** Legacy alias for the first traversed edge in secondPath. */
    val secondEdgeId: String,
    val firstPath: PatternSeamPath? = null,
    val secondPath: PatternSeamPath? = null
) {
    fun resolvedFirstPath(): PatternSeamPath =
        firstPath ?: PatternSeamPath(listOf(PatternSeamEdgeRef(firstPieceId, firstEdgeId)))
    fun resolvedSecondPath(): PatternSeamPath =
        secondPath ?: PatternSeamPath(listOf(PatternSeamEdgeRef(secondPieceId, secondEdgeId)))
}

/**
 * ارجاع به یک لبه در مسیر درز. در صورت reversed=true لبه از انتها به ابتدا پیمایش می‌شود.
 * مختصات هر قطعه مستقل است؛ اتصال بین دو قطعه متفاوت بدون تبدیل مختصات قابل اثبات نیست.
 */
data class PatternSeamEdgeRef(
    val pieceId: String,
    val edgeId: String,
    val reversed: Boolean = false
)

/** A seam path may span multiple pieces, e.g. front + back armholes. */
data class PatternSeamPath(val edges: List<PatternSeamEdgeRef>)

/** Compares two joined seam paths while preserving intentional ease as explicit design data. */
data class PatternSeamJoin(
    val id: String,
    val firstPath: PatternSeamPath,
    val secondPath: PatternSeamPath,
    val expectedEaseCm: Double = 0.0
)

data class TailorPatternDocument(
    val id: String,
    val garmentId: String,
    val designVersion: String,
    val revision: Int,
    val pieces: List<PatternPieceGeometry>,
    val seamPairs: List<PatternSeamPair> = emptyList(),
    val seamJoins: List<PatternSeamJoin> = emptyList()
) {
    fun validate(toleranceCm: Double = DEFAULT_GEOMETRY_TOLERANCE_CM): List<String> = buildList {
        if (id.isBlank()) add("شناسه سند الگو الزامی است.")
        if (garmentId.isBlank()) add("شناسه مدل لباس در سند الگو الزامی است.")
        if (designVersion.isBlank()) add("نسخه طراحی الگو مشخص نشده است.")
        if (revision <= 0) add("شماره بازبینی الگو باید بزرگ‌تر از صفر باشد.")
        if (!toleranceCm.isFinite() || toleranceCm < 0.0) {
            add("تلرانس هندسی معتبر نیست.")
            return@buildList
        }
        if (pieces.isEmpty()) add("سند الگو هیچ قطعه‌ای ندارد.")
        if (pieces.map { it.id }.distinct().size != pieces.size) {
            add("شناسه قطعات الگو باید یکتا باشد.")
        }

        val edgeIdsByPiece = mutableMapOf<String, Set<String>>()
        pieces.forEach { piece ->
            if (piece.id.isBlank() || piece.title.isBlank()) add("شناسه و نام هر قطعه الزامی است.")
            if (piece.label.text.isBlank() || piece.label.cutQuantity <= 0) {
                add("برچسب و تعداد برش قطعه معتبر نیست.")
            }
            if (piece.edges.isEmpty()) {
                add("قطعه ${piece.id} هیچ لبه‌ای ندارد.")
            }
            if (piece.edges.map { it.id }.distinct().size != piece.edges.size) {
                add("شناسه لبه‌ها در قطعه ${piece.id} باید یکتا باشد.")
            }
            edgeIdsByPiece[piece.id] = piece.edges.map { it.id }.toSet()

            piece.edges.forEach { edge ->
                if (edge.id.isBlank()) add("شناسه لبه در قطعه ${piece.id} خالی است.")
                if (!edge.seamAllowanceCm.isFinite() || edge.seamAllowanceCm < 0.0) {
                    add("زاپاس دوخت لبه ${edge.id} معتبر نیست.")
                }
                if (edge.segments.isEmpty()) {
                    add("لبه ${edge.id} در قطعه ${piece.id} مسیر هندسی ندارد.")
                }
                edge.segments.forEachIndexed { index, segment ->
                    if (!segment.start.isFinite() || !segment.end.isFinite()) {
                        add("مختصات لبه ${edge.id} باید محدود و عددی باشد.")
                    }
                    if (segment is PatternSegment.Line &&
                        segment.start.isFinite() && segment.end.isFinite() &&
                        segment.start.distanceTo(segment.end) <= toleranceCm) {
                        add("قطعه خطی لبه ${edge.id} طول صفر یا کمتر از تلرانس هندسی دارد.")
                    }
                    if (segment is PatternSegment.CubicBezier &&
                        (!segment.control1.isFinite() || !segment.control2.isFinite())) {
                        add("نقاط کنترل منحنی لبه ${edge.id} معتبر نیستند.")
                    }
                    if (index > 0 && edge.segments[index - 1].end.distanceTo(segment.start) > toleranceCm) {
                        add("قطعات مسیر لبه ${edge.id} به یکدیگر متصل نیستند.")
                    }
                }
            }

            if (piece.edges.isNotEmpty() && piece.edges.all { it.segments.isNotEmpty() }) {
                piece.edges.zipWithNext().forEach { (first, second) ->
                    if (first.segments.last().end.distanceTo(second.segments.first().start) > toleranceCm) {
                        add("لبه‌های مرزی قطعه ${piece.id} به هم متصل نیستند.")
                    }
                }
                val firstPoint = piece.edges.first().segments.first().start
                val lastPoint = piece.edges.last().segments.last().end
                if (firstPoint.distanceTo(lastPoint) > toleranceCm) {
                    add("مسیر مرزی قطعه ${piece.id} بسته نیست.")
                }
            }

            if (piece.internalLines.map { it.id }.distinct().size != piece.internalLines.size) {
                add("شناسه خطوط سازنده در قطعه ${piece.id} باید یکتا باشد.")
            }
            piece.internalLines.forEach { line ->
                if (line.id.isBlank() || line.points.size < 2 || line.points.any { !it.isFinite() }) {
                    add("خط داخلی قطعه ${piece.id} معتبر نیست.")
                }
            }
            if (piece.internalPaths.map { it.id }.distinct().size != piece.internalPaths.size) {
                add("شناسه مسیرهای داخلی در قطعه ${piece.id} باید یکتا باشد.")
            }
            piece.internalPaths.forEach { path ->
                if (path.id.isBlank() || path.segments.isEmpty()) {
                    add("مسیر داخلی منحنی در قطعه ${piece.id} معتبر نیست.")
                }
                path.segments.forEachIndexed { index, segment ->
                    if (!segment.start.isFinite() || !segment.end.isFinite()) {
                        add("مختصات مسیر داخلی ${path.id} باید محدود و عددی باشد.")
                    }
                    if (segment is PatternSegment.CubicBezier &&
                        (!segment.control1.isFinite() || !segment.control2.isFinite())) {
                        add("نقاط کنترل مسیر داخلی ${path.id} معتبر نیستند.")
                    }
                    if (segment is PatternSegment.Line &&
                        segment.start.isFinite() && segment.end.isFinite() &&
                        segment.start.distanceTo(segment.end) <= toleranceCm) {
                        add("قطعه خطی مسیر داخلی ${path.id} طول صفر یا کمتر از تلرانس دارد.")
                    }
                    if (index > 0 &&
                        path.segments[index - 1].end.distanceTo(segment.start) > toleranceCm) {
                        add("قطعات مسیر داخلی ${path.id} به یکدیگر متصل نیستند.")
                    }
                }
            }
            piece.darts.forEach { dart ->
                if (dart.id.isBlank() || !dart.apex.isFinite() ||
                    !dart.legStart.isFinite() || !dart.legEnd.isFinite()) {
                    add("تعریف پنس در قطعه ${piece.id} معتبر نیست.")
                } else {
                    // A dart is a geometric wedge, not merely three finite labels.
                    // Reject zero-length legs and zero intake before fold/truing operations.
                    if (dart.apex.distanceTo(dart.legStart) <= toleranceCm ||
                        dart.apex.distanceTo(dart.legEnd) <= toleranceCm) {
                        add("ساق‌های پنس ${dart.id} در قطعه ${piece.id} باید طول مثبت داشته باشند.")
                    }
                    if (dart.legStart.distanceTo(dart.legEnd) <= toleranceCm) {
                        add("دهانه پنس ${dart.id} در قطعه ${piece.id} باید بزرگ‌تر از تلرانس هندسی باشد.")
                    }
                    if (dart.foldMethod == PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM) {
                        val firstLegLength = dart.apex.distanceTo(dart.legStart)
                        val secondLegLength = dart.apex.distanceTo(dart.legEnd)
                        if (kotlin.math.abs(firstLegLength - secondLegLength) > toleranceCm) {
                            add("طول ساق‌های پنس ${dart.id} در قطعه ${piece.id} برای تا صلب برابر نیست.")
                        }
                    }
                }
                dart.attachmentLineId?.let { lineId ->
                    if (lineId.isBlank() || piece.internalLines.none { it.id == lineId }) {
                        add("خط اتصال پنس ${dart.id} در قطعه ${piece.id} وجود ندارد.")
                    }
                }
                dart.internalPathAnchors?.let { anchors ->
                    runCatching {
                        PatternDartInternalPathAnchorResolver.resolve(
                            piece = piece,
                            dartId = dart.id,
                            legStart = anchors.legStart,
                            legEnd = anchors.legEnd,
                            toleranceCm = toleranceCm.coerceAtLeast(1e-9)
                        )
                    }.onFailure { failure ->
                        add("اتصال مسیر داخلی ساق‌های پنس ${dart.id} در قطعه ${piece.id} معتبر نیست: ${failure.message}")
                    }
                }
                dart.internalLineAnchors?.let { anchors ->
                    runCatching {
                        PatternDartInternalLineAnchorResolver.resolve(
                            piece = piece,
                            dartId = dart.id,
                            legStart = anchors.legStart,
                            legEnd = anchors.legEnd,
                            toleranceCm = toleranceCm.coerceAtLeast(1e-9)
                        )
                    }.onFailure { failure ->
                        add("اتصال خط داخلی ساق‌های پنس ${dart.id} در قطعه ${piece.id} معتبر نیست: ${failure.message}")
                    }
                }
            }
            if (piece.notches.map { it.id }.distinct().size != piece.notches.size) {
                add("شناسه علامت‌های تطبیق در قطعه ${piece.id} باید یکتا باشد.")
            }
            piece.notches.groupBy { it.edgeId }.forEach { (edgeId, edgeNotches) ->
                val orderedOffsets = edgeNotches.map { it.offsetCm }.filter { it.isFinite() }.sorted()
                if (orderedOffsets.zipWithNext().any { (first, second) -> first == second }) {
                    add("دو علامت تطبیق در قطعه ${piece.id} روی موقعیت یکسان لبه ${edgeId} قرار گرفته‌اند.")
                }
            }
            piece.notches.forEach { notch ->
                if (notch.id.isBlank() || !notch.offsetCm.isFinite() || notch.offsetCm < 0.0) {
                    add("علامت تطبیق در قطعه ${piece.id} معتبر نیست.")
                }
                val notchEdge = piece.edges.firstOrNull { it.id == notch.edgeId }
                if (notchEdge == null) {
                    add("علامت تطبیق ${notch.id} به لبه‌ای ناموجود اشاره می‌کند.")
                } else if (notch.offsetCm > PatternGeometryMetrics.edgeLengthCm(notchEdge) + toleranceCm) {
                    add("موقعیت علامت تطبیق ${notch.id} از طول لبه بیشتر است.")
                }
            }
            piece.grainline?.let { grain ->
                if (!grain.start.isFinite() || !grain.end.isFinite() ||
                    grain.start.distanceTo(grain.end) <= toleranceCm) {
                    add("خط راه پارچه در قطعه ${piece.id} معتبر نیست.")
                }
            }
        }

        if (seamPairs.map { it.id }.distinct().size != seamPairs.size) {
            add("شناسه اتصال درزها باید یکتا باشد.")
        }
        val piecesById = pieces.associateBy { it.id }
        seamPairs.forEach { pair ->
            if (pair.id.isBlank()) add("شناسه اتصال درز الزامی است.")
            if (pair.firstPieceId == pair.secondPieceId) add("دو طرف اتصال درز باید متعلق به دو قطعه متفاوت باشند.")
            listOf(
                Triple(pair.firstPieceId, pair.resolvedFirstPath(), pair.firstEdgeId),
                Triple(pair.secondPieceId, pair.resolvedSecondPath(), pair.secondEdgeId)
            ).forEach { (pieceId, path, legacyId) ->
                if (path.edges.isEmpty()) add("مسیر اتصال درز ${pair.id} خالی است.")
                if (path.edges.any { it.pieceId != pieceId }) add("مسیر اتصال درز ${pair.id} به قطعهٔ نادرست اشاره می‌کند.")
                if (path.edges.map { it.edgeId }.distinct().size != path.edges.size) add("مسیر اتصال درز ${pair.id} edge تکراری دارد.")
                val edgeMap = piecesById[pieceId]?.edges?.associateBy { it.id }.orEmpty()
                if (path.edges.any { it.edgeId !in edgeMap }) add("مسیر اتصال درز ${pair.id} به edge ناموجود اشاره می‌کند.")
                val ends = path.edges.mapNotNull { ref ->
                    edgeMap[ref.edgeId]?.let { edge ->
                        val start = if (ref.reversed) edge.segments.lastOrNull()?.end else edge.segments.firstOrNull()?.start
                        val end = if (ref.reversed) edge.segments.firstOrNull()?.start else edge.segments.lastOrNull()?.end
                        if (start != null && end != null) start to end else null
                    }
                }
                if (ends.size == path.edges.size && ends.zipWithNext().any { (a, b) -> a.second.distanceTo(b.first) > toleranceCm }) {
                    add("مسیر اتصال درز ${pair.id} از نظر هندسی پیوسته نیست.")
                }
                if (path.edges.firstOrNull()?.edgeId != legacyId) add("شناسهٔ legacy اتصال درز ${pair.id} با ابتدای مسیر هماهنگ نیست.")
            }
        }
        if (seamJoins.map { it.id }.distinct().size != seamJoins.size) {
            add("شناسه اتصال چندبخشی درزها باید یکتا باشد.")
        }
        seamJoins.forEach { join ->
            if (join.id.isBlank()) add("شناسه اتصال چندبخشی درز الزامی است.")
            if (!join.expectedEaseCm.isFinite() || join.expectedEaseCm < 0.0) {
                add("آزادی درز ${join.id} باید عددی و نامنفی باشد.")
            }
            listOf(join.firstPath, join.secondPath).forEach { path ->
                if (path.edges.isEmpty() ||
                    path.edges.map { it.pieceId to it.edgeId }.distinct().size != path.edges.size ||
                    path.edges.any { it.edgeId !in edgeIdsByPiece[it.pieceId].orEmpty() }) {
                    add("مسیر اتصال ${join.id} به قطعه یا لبه ناموجود اشاره می‌کند.")
                }
            }
        }
    }

    companion object {
        const val DEFAULT_GEOMETRY_TOLERANCE_CM = 0.01
    }
}


/**
 * اعمال تقسیم edge در سطح سند، همراه با انتقال واقعی Notch و بازنویسی ارجاع‌های
 * چندبخشی SeamJoin و مسیرهای چندلبه‌ای SeamPair؛ شناسه‌های قدیمی edge
 * به‌عنوان alias اولین edge مسیر حفظ می‌شوند.
 */
object PatternDocumentEdgeSplitOperations {
    fun apply(
        document: TailorPatternDocument,
        pieceId: String,
        split: PatternEdgeIntervalSplit,
        ownership: PatternNotchBatchOwnership,
        toleranceCm: Double = 1e-6
    ): TailorPatternDocument {
        require(document.revision < Int.MAX_VALUE) { "شماره بازبینی سند قابل افزایش نیست." }
        require(document.validate(toleranceCm).isEmpty()) {
            "سند ورودی پیش از تقسیم معتبر نیست؛ ابتدا خطاهای سند باید رفع شوند."
        }
        require(pieceId == ownership.pieceId) {
            "طرح انتقال Notch به قطعهٔ اعلام‌شده تعلق ندارد."
        }
        val sourceId = ownership.sourceEdgeId
        val targetPiece = document.pieces.singleOrNull { it.id == pieceId }
            ?: throw IllegalArgumentException("قطعهٔ هدف در سند یکتا نیست.")
        val updatedPiece = PatternNotchBatchRemappingOperations.apply(
            targetPiece, split, ownership, toleranceCm
        )
        val updatedPieces = document.pieces.map { piece ->
            if (piece.id == pieceId) updatedPiece else piece
        }

        fun remapPath(path: PatternSeamPath): PatternSeamPath {
            val refs = path.edges.flatMap { ref ->
                if (ref.pieceId != pieceId || ref.edgeId != sourceId) {
                    listOf(ref)
                } else if (!ref.reversed) {
                    listOf(
                        PatternSeamEdgeRef(pieceId, split.before.id),
                        PatternSeamEdgeRef(pieceId, split.interval.id),
                        PatternSeamEdgeRef(pieceId, split.after.id)
                    )
                } else {
                    listOf(
                        PatternSeamEdgeRef(pieceId, split.after.id, reversed = true),
                        PatternSeamEdgeRef(pieceId, split.interval.id, reversed = true),
                        PatternSeamEdgeRef(pieceId, split.before.id, reversed = true)
                    )
                }
            }
            return PatternSeamPath(refs)
        }

        val updatedJoins = document.seamJoins.map { join ->
            join.copy(firstPath = remapPath(join.firstPath), secondPath = remapPath(join.secondPath))
        }
        val updatedPairs = document.seamPairs.map { pair ->
            val first = remapPath(pair.resolvedFirstPath())
            val second = remapPath(pair.resolvedSecondPath())
            pair.copy(firstEdgeId = first.edges.first().edgeId, secondEdgeId = second.edges.first().edgeId,
                firstPath = first, secondPath = second)
        }
        val result = document.copy(
            revision = document.revision + 1, pieces = updatedPieces,
            seamPairs = updatedPairs, seamJoins = updatedJoins
        )
        val errors = result.validate(toleranceCm)
        require(errors.isEmpty()) {
            "سند پس از تقسیم و انتقال ارجاع‌های درز معتبر نماند: ${errors.joinToString(" | ")}"
        }
        return result
    }
}

/**
 * مسیر درز حل‌شده در یک دستگاه مختصات مونتاژ مشترک.
 * هیچ نقطه‌ای snap یا جابه‌جا نمی‌شود؛ پیوستگی باید در تلرانس ورودی برقرار باشد.
 */
data class PatternResolvedSeamPath(val segments: List<PatternSegment>)

/**
 * استخراج segmentهای واقعی یک PatternSeamPath با رعایت جهت هر edge reference.
 * برای هر قطعه تبدیل صلب صریح لازم است؛ تبدیل بین قطعات از روی مختصات حدس زده نمی‌شود.
 */
object PatternSeamPathResolver {
    fun resolve(
        document: TailorPatternDocument,
        path: PatternSeamPath,
        pieceTransforms: Map<String, PatternRigidTransform2D>,
        joinToleranceCm: Double = 1e-6
    ): PatternResolvedSeamPath {
        require(path.edges.isNotEmpty()) { "مسیر درز خالی است." }
        require(joinToleranceCm.isFinite() && joinToleranceCm >= 0.0) {
            "تلرانس اتصال مسیر معتبر نیست."
        }
        val pieces = document.pieces.groupBy { it.id }
        val resolved = mutableListOf<PatternSegment>()

        fun transform(segment: PatternSegment, rigid: PatternRigidTransform2D): PatternSegment =
            when (segment) {
                is PatternSegment.Line -> PatternSegment.Line(
                    rigid.transformPoint(segment.start),
                    rigid.transformPoint(segment.end)
                )
                is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                    rigid.transformPoint(segment.start),
                    rigid.transformPoint(segment.control1),
                    rigid.transformPoint(segment.control2),
                    rigid.transformPoint(segment.end)
                )
            }

        path.edges.forEach { ref ->
            val piece = pieces[ref.pieceId]?.singleOrNull()
                ?: throw IllegalArgumentException("قطعه مسیر پیدا نشد یا یکتا نیست: ${ref.pieceId}")
            val edge = piece.edges.singleOrNull { it.id == ref.edgeId }
                ?: throw IllegalArgumentException("لبه مسیر پیدا نشد یا یکتا نیست: ${ref.pieceId}/${ref.edgeId}")
            val rigid = pieceTransforms[ref.pieceId]
                ?: throw IllegalArgumentException("تبدیل صلب قطعه مسیر مشخص نشده است: ${ref.pieceId}")
            require(edge.segments.isNotEmpty()) { "لبه مسیر خالی است: ${ref.pieceId}/${ref.edgeId}" }

            val directed = if (ref.reversed) {
                PatternSegmentOperations.reversed(edge.segments)
            } else {
                edge.segments
            }
            directed.zipWithNext().forEach { (first, second) ->
                require(first.end.distanceTo(second.start) <= joinToleranceCm) {
                    "قطعات داخلی لبه مسیر پیوسته نیستند: ${ref.pieceId}/${ref.edgeId}"
                }
            }
            val assembled = directed.map { transform(it, rigid) }
            assembled.forEach { segment ->
                require(segment.start.isFinite() && segment.end.isFinite()) {
                    "مختصات قطعه مسیر پس از تبدیل معتبر نیست."
                }
                if (segment is PatternSegment.CubicBezier) {
                    require(segment.control1.isFinite() && segment.control2.isFinite()) {
                        "نقاط کنترل مسیر پس از تبدیل معتبر نیستند."
                    }
                }
            }
            if (resolved.isNotEmpty()) {
                require(resolved.last().end.distanceTo(assembled.first().start) <= joinToleranceCm) {
                    "لبه‌های متوالی مسیر در دستگاه مونتاژ به هم متصل نیستند."
                }
            }
            resolved += assembled
        }
        return PatternResolvedSeamPath(resolved)
    }
}

/**
 * نتیجه اتصال مسیرهای واقعی قطعه به ردیابی هندسی پنس.
 * این نتیجه یک محاسبه خالص است و سند ورودی یا توپولوژی مرز را تغییر نمی‌دهد.
 */
data class PatternResolvedDartSeamTrace(
    val pieceId: String,
    val dartId: String,
    val movingPath: PatternSeamPath,
    val fixedPath: PatternSeamPath,
    val foldedSeam: PatternDartFoldedSeam
)

/**
 * مسیرهای درز متحرک و ثابت را صریحاً از سند الگو استخراج می‌کند، آن‌ها را
 * به دستگاه مونتاژ قطعه می‌برد و به tracer موجود می‌سپارد.
 *
 * انتخاب مسیرها بر عهده فراخواننده است؛ جهت تا از دو ساق واقعی پنس به دست
 * می‌آید و هیچ edge، جهت یا سمت متحرکی به‌صورت حدسی انتخاب نمی‌شود.
 * این سرویس هنوز outline را بازنویسی یا seam را true نمی‌کند.
 */
object PatternDartSeamTraceResolver {
    fun resolve(
        document: TailorPatternDocument,
        pieceId: String,
        dartId: String,
        movingPath: PatternSeamPath,
        fixedPath: PatternSeamPath,
        pieceTransforms: Map<String, PatternRigidTransform2D>,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternResolvedDartSeamTrace {
        require(pieceId.isNotBlank() && dartId.isNotBlank()) {
            "شناسه قطعه و پنس برای ردیابی الزامی است."
        }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس ردیابی پنس باید مثبت و معتبر باشد."
        }
        val piece = document.pieces.singleOrNull { it.id == pieceId }
            ?: throw IllegalArgumentException("قطعه پنس پیدا نشد یا شناسه آن یکتا نیست: $pieceId")
        val dart = piece.darts.singleOrNull { it.id == dartId }
            ?: throw IllegalArgumentException("پنس در قطعه پیدا نشد یا شناسه آن یکتا نیست: $dartId")
        require(dart.foldDirection != PatternDartFoldDirection.UNSPECIFIED &&
            dart.excessSide != PatternDartExcessSide.UNSPECIFIED &&
            dart.foldMethod == PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM
        ) {
            "قرارداد تا و سمت اضافه پنس باید در داده الگو صریح باشد."
        }

        fun validatePath(path: PatternSeamPath, label: String) {
            require(path.edges.isNotEmpty()) { "مسیر $label پنس خالی است." }
            require(path.edges.all { it.pieceId == pieceId }) {
                "مسیر $label پنس باید فقط به قطعه میزبان پنس تعلق داشته باشد."
            }
            require(path.edges.map { it.pieceId to it.edgeId }.distinct().size == path.edges.size) {
                "یک لبه در مسیر $label پنس بیش از یک بار استفاده شده است."
            }
        }
        validatePath(movingPath, "متحرک")
        validatePath(fixedPath, "ثابت")
        val movingRefs = movingPath.edges.map { it.pieceId to it.edgeId }.toSet()
        require(fixedPath.edges.none { (it.pieceId to it.edgeId) in movingRefs }) {
            "مسیر متحرک و ثابت پنس نباید از یک لبه مشترک استفاده کنند."
        }

        val transform = pieceTransforms[pieceId]
            ?: throw IllegalArgumentException("تبدیل صلب قطعه پنس مشخص نشده است: $pieceId")
        val resolvedMoving = PatternSeamPathResolver.resolve(
            document, movingPath, pieceTransforms, toleranceCm
        ).segments
        val resolvedFixed = PatternSeamPathResolver.resolve(
            document, fixedPath, pieceTransforms, toleranceCm
        ).segments
        val assemblyDart = dart.copy(
            apex = transform.transformPoint(dart.apex),
            legStart = transform.transformPoint(dart.legStart),
            legEnd = transform.transformPoint(dart.legEnd)
        )
        val folded = PatternDartSeamTracer.trace(
            dart = assemblyDart,
            movingSegments = resolvedMoving,
            fixedSegments = resolvedFixed,
            toleranceCm = toleranceCm
        )
        return PatternResolvedDartSeamTrace(
            pieceId = pieceId,
            dartId = dartId,
            movingPath = movingPath,
            fixedPath = fixedPath,
            foldedSeam = folded
        )
    }
}

/**
 * نقاط ساخت خط کمر و پنس جلوی آرمسترانگ، شکل ۴ فصل سوم.
 *
 * این تابع فقط روابط طولی صریح منبع را حل می‌کند؛ منحنی نهایی کمر،
 * جهت جابه‌جایی نوک پنس و تا/راست‌کردن درز را حدس نمی‌زند.
 * تمام مختصات و اندازه‌ها سانتی‌متر هستند.
 */
data class FrontWaistDartConstruction(
    val pointQ: PatternPointCm,
    val pointR: PatternPointCm,
    val pToQDistanceCm: Double,
    val dartLegLengthCm: Double
) {
    /**
     * Rebuild the second final dart leg after the apex is shifted from K.
     *
     * K-F = K-R is a construction constraint at K. It does not imply that
     * the final legs remain equal after the apex moves. Keep the source R
     * landmark unchanged, then intersect the forward K-to-Q ray with the
     * circle centred at the final apex and passing through F.
     */
    fun finalDartLegEnd(
        bustPointK: PatternPointCm,
        finalApex: PatternPointCm,
        pointF: PatternPointCm,
        toleranceCm: Double = DEFAULT_TOLERANCE_CM
    ): PatternPointCm {
        require(
            bustPointK.isFinite() && finalApex.isFinite() && pointF.isFinite() &&
                toleranceCm.isFinite() && toleranceCm > 0.0
        ) { "Final dart construction inputs must be finite and valid" }

        val rayX = pointQ.x - bustPointK.x
        val rayY = pointQ.y - bustPointK.y
        val rayLength = kotlin.math.hypot(rayX, rayY)
        require(rayLength > toleranceCm) { "K-to-Q dart construction ray is degenerate" }
        val unitX = rayX / rayLength
        val unitY = rayY / rayLength

        val apexFromKX = finalApex.x - bustPointK.x
        val apexFromKY = finalApex.y - bustPointK.y
        val projection = apexFromKX * unitX + apexFromKY * unitY
        val radius = finalApex.distanceTo(pointF)
        val discriminant = projection * projection -
            (apexFromKX * apexFromKX + apexFromKY * apexFromKY - radius * radius)
        require(discriminant >= -toleranceCm * toleranceCm) {
            "No real intersection can produce equal final waist-dart legs on the K-to-Q ray"
        }

        val rayDistance = projection + kotlin.math.sqrt(discriminant.coerceAtLeast(0.0))
        require(rayDistance > toleranceCm) {
            "Equal final waist-dart leg intersection is not on the forward K-to-Q ray"
        }
        val result = PatternPointCm(
            bustPointK.x + unitX * rayDistance,
            bustPointK.y + unitY * rayDistance
        )
        require(
            result.isFinite() &&
                kotlin.math.abs(finalApex.distanceTo(result) - radius) <= toleranceCm * 10.0
        ) { "Unable to satisfy equal final waist-dart leg lengths" }
        return result
    }

    companion object {
        const val WAIST_EASE_CM = 0.635 // 1/4 inch
        const val DEFAULT_TOLERANCE_CM = 0.000001

        fun calculate(
            pointB: PatternPointCm,
            pointF: PatternPointCm,
            pointP: PatternPointCm,
            bustPointK: PatternPointCm,
            frontWaistArcCm: Double,
            toleranceCm: Double = DEFAULT_TOLERANCE_CM
        ): FrontWaistDartConstruction {
            require(listOf(pointB, pointF, pointP, bustPointK).all { it.isFinite() }) {
                "Front waist construction points must be finite"
            }
            require(frontWaistArcCm.isFinite() && frontWaistArcCm > 0.0) {
                "Front waist arc (#19) must be finite and positive"
            }
            require(toleranceCm.isFinite() && toleranceCm > 0.0) {
                "Geometry tolerance must be finite and positive"
            }

            val bfLength = pointB.distanceTo(pointF)
            val pToQ = frontWaistArcCm + WAIST_EASE_CM - bfLength
            require(pToQ > toleranceCm) {
                "Front waist arc (#19) plus ease must exceed B–F"
            }
            val pToF = pointP.distanceTo(pointF)
            require(pToF + toleranceCm >= pToQ) {
                "Figure 3 line P–F is too short to place Q at the Figure 4 P–Q distance"
            }
            val pToFScale = pToQ / pToF
            val q = PatternPointCm(
                pointP.x + (pointF.x - pointP.x) * pToFScale,
                pointP.y + (pointF.y - pointP.y) * pToFScale
            )

            val kToF = bustPointK.distanceTo(pointF)
            val kToQ = bustPointK.distanceTo(q)
            require(kToF > toleranceCm && kToQ > toleranceCm) {
                "Bust point K must be distinct from F and Q"
            }
            val dartScale = kToF / kToQ
            val r = PatternPointCm(
                bustPointK.x + (q.x - bustPointK.x) * dartScale,
                bustPointK.y + (q.y - bustPointK.y) * dartScale
            )
            require(r.isFinite() &&
                kotlin.math.abs(bustPointK.distanceTo(r) - kToF) <= toleranceCm
            ) {
                "Unable to satisfy the equal K–F and K–R dart-leg construction"
            }
            return FrontWaistDartConstruction(q, r, pToQ, kToF)
        }
    }
}


/**
 * گزارش توپولوژی مسیر مرزی قطعه؛ این بررسی صرفاً پیوستگی و بسته‌بودن
 * ترتیب صریح edgeها را می‌سنجد و درباره خودتقاطع یا آماده‌بودن برش ادعایی ندارد.
 */
data class PatternBoundaryTopologyAnalysis(
    val errors: List<String>,
    val edgeCount: Int,
    val segmentCount: Int
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * پیش‌نیاز ایمن برای عملیات تغییر توپولوژی مانند بستن پنس.
 * ترتیب edges همان ترتیب پیمایش مرز است؛ هیچ مرتب‌سازی یا snap خودکاری انجام نمی‌شود.
 */
object PatternBoundaryTopologyAnalyzer {
    fun analyze(
        edges: List<PatternEdge>,
        toleranceCm: Double = TailorPatternDocument.DEFAULT_GEOMETRY_TOLERANCE_CM
    ): PatternBoundaryTopologyAnalysis {
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "تلرانس توپولوژی مرز معتبر نیست."
        }
        val errors = mutableListOf<String>()
        if (edges.isEmpty()) {
            return PatternBoundaryTopologyAnalysis(
                listOf("مسیر مرزی قطعه خالی است."), 0, 0
            )
        }
        if (edges.any { it.id.isBlank() }) errors += "شناسه لبه مرزی نباید خالی باشد."
        if (edges.map { it.id }.distinct().size != edges.size) {
            errors += "شناسه لبه‌های مرزی باید یکتا باشند."
        }

        var segmentCount = 0
        edges.forEachIndexed { edgeIndex, edge ->
            if (!edge.seamAllowanceCm.isFinite() || edge.seamAllowanceCm < 0.0) {
                errors += "زاپاس دوخت لبه ${edge.id} معتبر نیست."
            }
            if (edge.segments.isEmpty()) {
                errors += "لبه ${edge.id} هیچ segment مرزی ندارد."
                return@forEachIndexed
            }
            segmentCount += edge.segments.size
            edge.segments.forEachIndexed { segmentIndex, segment ->
                val points = when (segment) {
                    is PatternSegment.Line -> listOf(segment.start, segment.end)
                    is PatternSegment.CubicBezier -> listOf(
                        segment.start, segment.control1, segment.control2, segment.end
                    )
                }
                if (points.any { !it.isFinite() }) {
                    errors += "مختصات segment شماره ${segmentIndex + 1} از لبه ${edge.id} معتبر نیست."
                }
                val degenerate = when (segment) {
                    is PatternSegment.Line ->
                        segment.start.isFinite() && segment.end.isFinite() &&
                            segment.start.distanceTo(segment.end) <= toleranceCm
                    is PatternSegment.CubicBezier ->
                        points.all { it.isFinite() } &&
                            points.all { it.distanceTo(points.first()) <= toleranceCm }
                }
                if (degenerate) {
                    errors += "segment شماره ${segmentIndex + 1} از لبه ${edge.id} طول هندسی ندارد."
                }
                if (segmentIndex > 0) {
                    val previousEnd = edge.segments[segmentIndex - 1].end
                    if (previousEnd.isFinite() && segment.start.isFinite() &&
                        previousEnd.distanceTo(segment.start) > toleranceCm) {
                        errors += "segmentهای لبه ${edge.id} در ترتیب ثبت‌شده پیوسته نیستند."
                    }
                }
            }
            if (edgeIndex > 0) {
                val previousEdge = edges[edgeIndex - 1]
                val previousEnd = previousEdge.segments.lastOrNull()?.end
                val currentStart = edge.segments.firstOrNull()?.start
                if (previousEnd != null && currentStart != null &&
                    previousEnd.isFinite() && currentStart.isFinite() &&
                    previousEnd.distanceTo(currentStart) > toleranceCm) {
                    errors += "لبه‌های ${previousEdge.id} و ${edge.id} در ترتیب مرز به هم متصل نیستند."
                }
            }
        }

        val firstPoint = edges.first().segments.firstOrNull()?.start
        val lastPoint = edges.last().segments.lastOrNull()?.end
        if (firstPoint == null || lastPoint == null) {
            errors += "ابتدا یا انتهای مسیر مرزی قابل تعیین نیست."
        } else if (firstPoint.isFinite() && lastPoint.isFinite() &&
            firstPoint.distanceTo(lastPoint) > toleranceCm) {
            errors += "مسیر مرزی قطعه بسته نیست."
        }
        return PatternBoundaryTopologyAnalysis(errors.distinct(), edges.size, segmentCount)
    }
}


/** نتیجه پیش‌بررسی هندسی پنس؛ این مرحله هیچ مختصات یا داده قطعه‌ای را تغییر نمی‌دهد. */
data class PatternDartClosurePreflightResult(
    val topology: PatternBoundaryTopologyAnalysis,
    val boundaryInterval: PatternDartBoundaryInterval?,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty() && topology.isValid && boundaryInterval != null
}

/**
 * پیش‌بررسی ورودی‌های لازم پیش از طراحی عملیات بستن پنس.
 *
 * برخلاف resolver بازه که عمداً روی یک لبه مستقل نیز کار می‌کند، این درگاه
 * فقط قطعه‌ای با مرز کامل، مرتب و بسته را می‌پذیرد. سپس anchorهای ساق را
 * روی همان قطعه تطبیق می‌دهد و بازه دهانه را استخراج می‌کند.
 *
 * این تابع هنوز ناحیه متحرک را انتخاب یا transform نمی‌کند و هیچ metadata
 * را remap نمی‌کند؛ بنابراین نتیجه معتبر آن به‌معنی بسته‌شدن پنس نیست.
 */
object PatternDartClosurePreflight {
    fun analyze(
        piece: PatternPieceGeometry,
        edgeId: String,
        dartId: String,
        movingAnchor: PatternEdgeAnchor,
        fixedAnchor: PatternEdgeAnchor,
        beforeEdgeId: String,
        openingEdgeId: String,
        afterEdgeId: String,
        toleranceCm: Double = TailorPatternDocument.DEFAULT_GEOMETRY_TOLERANCE_CM
    ): PatternDartClosurePreflightResult {
        val topology = PatternBoundaryTopologyAnalyzer.analyze(piece.edges, toleranceCm)
        if (!topology.isValid) {
            return PatternDartClosurePreflightResult(topology, null, topology.errors)
        }
        val interval = runCatching {
            PatternDartBoundaryIntervalResolver.resolve(
                piece = piece,
                edgeId = edgeId,
                dartId = dartId,
                movingAnchor = movingAnchor,
                fixedAnchor = fixedAnchor,
                beforeEdgeId = beforeEdgeId,
                openingEdgeId = openingEdgeId,
                afterEdgeId = afterEdgeId,
                toleranceCm = toleranceCm
            )
        }.getOrElse { failure ->
            val message = failure.message ?: "پیش‌بررسی اتصال ساق‌های پنس ناموفق بود."
            return PatternDartClosurePreflightResult(topology, null, listOf(message))
        }
        return PatternDartClosurePreflightResult(topology, interval, emptyList())
    }
}


/** جهت پیمایش یک لبه در contour؛ مستقل از جهت تا یا مقدار اضافه پنس است. */
enum class PatternBoundaryTraversalDirection { FORWARD, REVERSE }

data class PatternBoundaryTraversal(
    val edgeId: String,
    val direction: PatternBoundaryTraversalDirection
)

/** انتخاب صریح مسیر متحرک از anchor ساق متحرک تا anchor ساق ثابت. */
data class PatternDartMovingBoundaryChain(
    val movingAnchor: PatternEdgeAnchor,
    val fixedAnchor: PatternEdgeAnchor,
    val traversals: List<PatternBoundaryTraversal>
)

enum class PatternBoundaryChainFailure {
    INVALID_BOUNDARY, INVALID_ANCHOR, ANCHOR_EDGE_MISMATCH, EMPTY_CHAIN,
    MIXED_TRAVERSAL_DIRECTION, DISCONNECTED_CHAIN, DUPLICATE_EDGE,
    INVALID_SAME_EDGE_ROUTE, DART_LEG_MISMATCH
}

data class PatternBoundaryChainResolution(
    val chain: PatternDartMovingBoundaryChain?,
    val failure: PatternBoundaryChainFailure?,
    val message: String?
) {
    val isValid: Boolean get() = chain != null && failure == null
}

/**
 * مسیر مرزی را بدون حدس‌زدن جهت یا سمت متحرک اعتبارسنجی می‌کند.
 * ترتیب piece.edges مرجع contour است؛ هیچ هندسه یا metadata تغییر نمی‌کند.
 */
object PatternDartMovingBoundaryChainResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        dartId: String,
        chain: PatternDartMovingBoundaryChain,
        toleranceCm: Double = TailorPatternDocument.DEFAULT_GEOMETRY_TOLERANCE_CM
    ): PatternBoundaryChainResolution {
        fun fail(reason: PatternBoundaryChainFailure, message: String) =
            PatternBoundaryChainResolution(null, reason, message)

        val topology = runCatching {
            PatternBoundaryTopologyAnalyzer.analyze(piece.edges, toleranceCm)
        }.getOrElse {
            return fail(PatternBoundaryChainFailure.INVALID_BOUNDARY,
                it.message ?: "تحلیل مرز قطعه ناموفق بود.")
        }
        if (!topology.isValid) return fail(
            PatternBoundaryChainFailure.INVALID_BOUNDARY, topology.errors.joinToString("؛ ")
        )
        if (chain.traversals.isEmpty()) return fail(
            PatternBoundaryChainFailure.EMPTY_CHAIN, "زنجیره مرزی متحرک نباید خالی باشد."
        )
        if (chain.movingAnchor.edgeId != chain.traversals.first().edgeId ||
            chain.fixedAnchor.edgeId != chain.traversals.last().edgeId) return fail(
            PatternBoundaryChainFailure.ANCHOR_EDGE_MISMATCH,
            "لبه anchorهای ابتدا و انتها باید با اولین و آخرین لبه زنجیره یکسان باشند."
        )

        fun validAnchor(anchor: PatternEdgeAnchor): Boolean {
            val edge = piece.edges.singleOrNull { it.id == anchor.edgeId } ?: return false
            return anchor.segmentIndex in edge.segments.indices &&
                anchor.t.isFinite() && anchor.t > 0.0 && anchor.t < 1.0
        }
        if (!validAnchor(chain.movingAnchor) || !validAnchor(chain.fixedAnchor)) return fail(
            PatternBoundaryChainFailure.INVALID_ANCHOR,
            "یکی از anchorها خارج از محدوده معتبر لبه یا پارامتر است."
        )

        val directions = chain.traversals.map { it.direction }.distinct()
        if (directions.size != 1) return fail(
            PatternBoundaryChainFailure.MIXED_TRAVERSAL_DIRECTION,
            "جهت پیمایش در تمام اعضای یک زنجیره باید یکسان باشد."
        )
        val edgeIndices = piece.edges.mapIndexed { index, edge -> edge.id to index }.toMap()
        val indices = chain.traversals.map { traversal ->
            edgeIndices[traversal.edgeId] ?: return fail(
                PatternBoundaryChainFailure.DISCONNECTED_CHAIN,
                "یکی از لبه‌های زنجیره در مرز قطعه وجود ندارد."
            )
        }
        val direction = directions.single()
        val sameEdge = chain.traversals.first().edgeId == chain.traversals.last().edgeId
        if (sameEdge && chain.traversals.size == 1) {
            val a = chain.movingAnchor
            val b = chain.fixedAnchor
            val cmp = if (a.segmentIndex != b.segmentIndex)
                a.segmentIndex.compareTo(b.segmentIndex) else a.t.compareTo(b.t)
            val ordered = when (direction) {
                PatternBoundaryTraversalDirection.FORWARD -> cmp < 0
                PatternBoundaryTraversalDirection.REVERSE -> cmp > 0
            }
            if (!ordered) return fail(
                PatternBoundaryChainFailure.INVALID_SAME_EDGE_ROUTE,
                "ترتیب anchorها با مسیر مستقیم و جهت انتخاب‌شده سازگار نیست."
            )
        } else if (sameEdge) {
            val fullWrap = chain.traversals.size == piece.edges.size + 1 &&
                indices.first() == indices.last() &&
                indices.dropLast(1).distinct().size == piece.edges.size
            if (!fullWrap) return fail(
                PatternBoundaryChainFailure.INVALID_SAME_EDGE_ROUTE,
                "مسیر دور contour باید تمام لبه‌ها را دقیقاً یک‌بار طی کند و به لبه آغازین بازگردد."
            )
        } else if (indices.distinct().size != indices.size) return fail(
            PatternBoundaryChainFailure.DUPLICATE_EDGE,
            "تکرار لبه در میانه زنجیره مرزی مجاز نیست."
        )

        for (i in 0 until indices.lastIndex) {
            val expected = when (direction) {
                PatternBoundaryTraversalDirection.FORWARD -> (indices[i] + 1) % piece.edges.size
                PatternBoundaryTraversalDirection.REVERSE -> (indices[i] - 1 + piece.edges.size) % piece.edges.size
            }
            if (indices[i + 1] != expected) return fail(
                PatternBoundaryChainFailure.DISCONNECTED_CHAIN,
                "لبه‌های زنجیره در ترتیب و جهت انتخاب‌شده مجاور نیستند."
            )
        }

        val legCheck = runCatching {
            PatternDartBoundaryAnchorResolver.resolve(
                piece, dartId, chain.movingAnchor, chain.fixedAnchor, toleranceCm
            )
        }
        if (legCheck.isFailure) return fail(
            PatternBoundaryChainFailure.DART_LEG_MISMATCH,
            legCheck.exceptionOrNull()?.message ?: "anchorها با ساق‌های پنس تطبیق ندارند."
        )
        return PatternBoundaryChainResolution(chain, null, null)
    }
}


/**
 * مالکیت دقیق یک segment خروجی نسبت به segment اصلی.
 * پارامترها همیشه در جهت اصلی segment منبع و به‌صورت صعودی ذخیره می‌شوند؛
 * جهت پیمایش خروجی جداگانه نگهداری می‌شود.
 */
data class PatternBoundarySegmentOwnership(
    val sourceEdgeId: String,
    val sourceSegmentIndex: Int,
    val sourceTStart: Double,
    val sourceTEnd: Double,
    val traversalDirection: PatternBoundaryTraversalDirection
) {
    init {
        require(sourceEdgeId.isNotBlank())
        require(sourceSegmentIndex >= 0)
        require(sourceTStart.isFinite() && sourceTEnd.isFinite())
        require(sourceTStart >= 0.0 && sourceTEnd <= 1.0 && sourceTStart < sourceTEnd)
    }
}

/** هندسه دقیق زنجیره مرزی به‌همراه مالکیت یک‌به‌یک segmentهای خروجی. */
data class PatternBoundaryChainGeometry(
    val segments: List<PatternSegment>,
    val start: PatternPointCm,
    val end: PatternPointCm,
    val ownership: List<PatternBoundarySegmentOwnership> = emptyList()
) {
    init {
        require(ownership.size == segments.size) {
            "برای هر segment هندسی باید دقیقاً یک رکورد مالکیت منبع وجود داشته باشد."
        }
    }
}

/**
 * استخراج هندسی زنجیرهٔ متحرک با حفظ دقیق Line و CubicBezier.
 * هیچ تبدیلی اعمال نمی‌شود و هیچ metadata یا قطعه‌ای تغییر نمی‌کند.
 */
/** دو مسیر مکمل و دقیق حاصل از تقسیم مرز در دو anchor پنس. */
data class PatternBoundaryChainPartition(
    val moving: PatternBoundaryChainGeometry,
    val fixed: PatternBoundaryChainGeometry,
    val movingSourceEdgeIds: List<String>,
    val fixedSourceEdgeIds: List<String>
)

/**
 * استخراج مسیرهای مکمل مرز قطعه. خروجی فقط هندسهٔ مسیرهاست؛
 * قطعه، پنس، metadata و شناسه‌های سند را تغییر نمی‌دهد.
 */
/**
 * موانع صریح انتقال metadata هنگام آماده‌سازی بستن پنس.
 * این تحلیل هیچ metadataای را تغییر یا حذف نمی‌کند.
 */
enum class PatternDartClosureMetadataBlocker {
    NOTCH_REQUIRES_EDGE_REMAP,
    INTERNAL_LINE_REQUIRES_GEOMETRY_REMAP,
    INTERNAL_PATH_REQUIRES_ANCHOR_REMAP,
    GRAINLINE_REQUIRES_TRANSFORM_POLICY,
    OTHER_DART_REQUIRES_TOPOLOGY_REMAP,
    SEAM_PAIR_REQUIRES_DOCUMENT_REMAP,
    SEAM_JOIN_REQUIRES_DOCUMENT_REMAP
}

data class PatternDartClosureMetadataPreflightResult(
    val isSafeToProceed: Boolean,
    val blockers: Set<PatternDartClosureMetadataBlocker>,
    /** برچسب فاقد مختصات مکانی است؛ در این مرحله فقط بدون تغییر حفظ می‌شود. */
    val preservedLabel: PatternLabel
)

/**
 * دروازهٔ محافظ metadata برای عملیات closure آتی.
 * تا زمان پیاده‌سازی remapper دقیق، هر metadata مکانی یا ارجاعیِ مرتبط باعث رد می‌شود.
 */
object PatternDartClosureMetadataPreflight {
    fun analyze(
        document: TailorPatternDocument,
        pieceId: String,
        dartId: String,
        chain: PatternDartMovingBoundaryChain
    ): PatternDartClosureMetadataPreflightResult {
        val piece = document.pieces.singleOrNull { it.id == pieceId }
            ?: throw IllegalArgumentException("قطعه یکتا با شناسه $pieceId در سند پیدا نشد.")
        require(piece.darts.count { it.id == dartId } == 1) {
            "پنس هدف باید دقیقاً یک بار در قطعه وجود داشته باشد."
        }
        val topology = PatternDartMovingBoundaryChainResolver.resolve(piece, dartId, chain)
        require(topology.isValid) {
            topology.message ?: "زنجیره مرزی برای بررسی metadata معتبر نیست."
        }

        val blockers = linkedSetOf<PatternDartClosureMetadataBlocker>()
        if (piece.notches.any { it.edgeId in piece.edges.map(PatternEdge::id).toSet() }) {
            blockers += PatternDartClosureMetadataBlocker.NOTCH_REQUIRES_EDGE_REMAP
        }
        if (piece.internalLines.isNotEmpty()) {
            blockers += PatternDartClosureMetadataBlocker.INTERNAL_LINE_REQUIRES_GEOMETRY_REMAP
        }
        if (piece.internalPaths.isNotEmpty()) {
            blockers += PatternDartClosureMetadataBlocker.INTERNAL_PATH_REQUIRES_ANCHOR_REMAP
        }
        if (piece.grainline != null) {
            blockers += PatternDartClosureMetadataBlocker.GRAINLINE_REQUIRES_TRANSFORM_POLICY
        }
        if (piece.darts.any { it.id != dartId }) {
            blockers += PatternDartClosureMetadataBlocker.OTHER_DART_REQUIRES_TOPOLOGY_REMAP
        }

        val edgeIds = piece.edges.map { it.id }.toSet()
        fun PatternSeamPath.referencesPieceContour(): Boolean =
            edges.any { it.pieceId == pieceId && it.edgeId in edgeIds }
        if (document.seamPairs.any { pair ->
            pair.resolvedFirstPath().referencesPieceContour() ||
                pair.resolvedSecondPath().referencesPieceContour()
        }) {
            blockers += PatternDartClosureMetadataBlocker.SEAM_PAIR_REQUIRES_DOCUMENT_REMAP
        }
        if (document.seamJoins.any { join ->
            join.firstPath.referencesPieceContour() || join.secondPath.referencesPieceContour()
        }) {
            blockers += PatternDartClosureMetadataBlocker.SEAM_JOIN_REQUIRES_DOCUMENT_REMAP
        }

        return PatternDartClosureMetadataPreflightResult(
            isSafeToProceed = blockers.isEmpty(),
            blockers = blockers,
            preservedLabel = piece.label
        )
    }
}

object PatternBoundaryChainGeometryExtractor {
    fun extract(
        piece: PatternPieceGeometry,
        dartId: String,
        chain: PatternDartMovingBoundaryChain,
        toleranceCm: Double = TailorPatternDocument.DEFAULT_GEOMETRY_TOLERANCE_CM
    ): PatternBoundaryChainGeometry {
        val resolution = PatternDartMovingBoundaryChainResolver.resolve(
            piece, dartId, chain, toleranceCm
        )
        require(resolution.isValid) {
            resolution.message ?: "زنجیره مرزی برای استخراج هندسه معتبر نیست."
        }
        return extractPath(
            piece, chain.movingAnchor, chain.fixedAnchor, chain.traversals,
            chain.traversals.first().direction, toleranceCm
        )
    }

    /**
     * مرز مکمل از anchor ثابت به anchor متحرک در همان جهت contour ساخته می‌شود.
     * این مسیر مستقل از معنای ساق ثابت/متحرک است و فقط پس از اعتبارسنجی chain ساخته می‌شود.
     */
    fun partition(
        piece: PatternPieceGeometry,
        dartId: String,
        chain: PatternDartMovingBoundaryChain,
        toleranceCm: Double = TailorPatternDocument.DEFAULT_GEOMETRY_TOLERANCE_CM
    ): PatternBoundaryChainPartition {
        val resolution = PatternDartMovingBoundaryChainResolver.resolve(
            piece, dartId, chain, toleranceCm
        )
        require(resolution.isValid) {
            resolution.message ?: "زنجیره مرزی برای تقسیم هندسه معتبر نیست."
        }
        val direction = chain.traversals.first().direction
        val edgeIndices = piece.edges.mapIndexed { index, edge -> edge.id to index }.toMap()
        val firstIndex = edgeIndices[chain.traversals.first().edgeId]
            ?: error("لبه آغازین زنجیره پیدا نشد.")
        val lastIndex = edgeIndices[chain.traversals.last().edgeId]
            ?: error("لبه پایانی زنجیره پیدا نشد.")

        val complement = mutableListOf<PatternBoundaryTraversal>()
        val sameEdge = firstIndex == lastIndex
        val movingIsFullWrap = sameEdge &&
            chain.traversals.size == piece.edges.size + 1 &&
            chain.traversals.dropLast(1).map { it.edgeId }.distinct().size == piece.edges.size
        if (movingIsFullWrap) {
            complement += PatternBoundaryTraversal(chain.fixedAnchor.edgeId, direction)
        } else {
            var index = lastIndex
            complement += PatternBoundaryTraversal(piece.edges[index].id, direction)
            var guard = 0
            do {
                index = when (direction) {
                    PatternBoundaryTraversalDirection.FORWARD -> (index + 1) % piece.edges.size
                    PatternBoundaryTraversalDirection.REVERSE -> (index - 1 + piece.edges.size) % piece.edges.size
                }
                complement += PatternBoundaryTraversal(piece.edges[index].id, direction)
                guard++
                require(guard <= piece.edges.size) {
                    "ساخت مسیر مکمل مرز به دور نامعتبر یا تکراری رسید."
                }
            } while (index != firstIndex)
            if (!sameEdge) require(complement.first().edgeId == chain.traversals.last().edgeId &&
                complement.last().edgeId == chain.traversals.first().edgeId) {
                "ترتیب مسیر مکمل با مرز منبع سازگار نیست."
            }
        }

        val moving = extractPath(
            piece, chain.movingAnchor, chain.fixedAnchor, chain.traversals,
            direction, toleranceCm
        )
        val fixed = extractPath(
            piece, chain.fixedAnchor, chain.movingAnchor, complement,
            direction, toleranceCm
        )
        require(moving.start.distanceTo(fixed.end) <= toleranceCm &&
            moving.end.distanceTo(fixed.start) <= toleranceCm) {
            "دو مسیر مکمل در anchorهای مرزی به یکدیگر متصل نیستند."
        }
        return PatternBoundaryChainPartition(
            moving = moving,
            fixed = fixed,
            movingSourceEdgeIds = chain.traversals.map { it.edgeId },
            fixedSourceEdgeIds = complement.map { it.edgeId }
        )
    }

    private fun extractPath(
        piece: PatternPieceGeometry,
        start: PatternEdgeAnchor,
        end: PatternEdgeAnchor,
        traversals: List<PatternBoundaryTraversal>,
        direction: PatternBoundaryTraversalDirection,
        toleranceCm: Double
    ): PatternBoundaryChainGeometry {
        require(traversals.isNotEmpty()) { "مسیر مرزی برای استخراج خالی است." }
        val edges = piece.edges.associateBy { it.id }
        fun edge(id: String) = edges[id]
            ?: throw IllegalArgumentException("لبه $id در قطعه پیدا نشد.")

        fun slice(segment: PatternSegment, from: Double, to: Double): PatternSegment {
            require(from.isFinite() && to.isFinite() && from >= 0.0 &&
                to <= 1.0 && from < to) { "بازه پارامتری استخراج segment معتبر نیست." }
            val clippedAtEnd = if (to == 1.0) segment
                else PatternSegmentOperations.splitAt(segment, to).first
            return if (from == 0.0) clippedAtEnd
                else PatternSegmentOperations.splitAt(clippedAtEnd, from / to).second
        }

        fun direct(source: PatternEdge, from: PatternEdgeAnchor, to: PatternEdgeAnchor): List<PatternSegment> {
            val forward = direction == PatternBoundaryTraversalDirection.FORWARD
            val firstIndex = from.segmentIndex
            val lastIndex = to.segmentIndex
            if (firstIndex == lastIndex) {
                val part = if (forward) slice(source.segments[firstIndex], from.t, to.t)
                    else PatternSegmentOperations.reversed(slice(source.segments[firstIndex], to.t, from.t))
                return listOf(part)
            }
            val result = mutableListOf<PatternSegment>()
            if (forward) {
                result += slice(source.segments[firstIndex], from.t, 1.0)
                for (i in firstIndex + 1 until lastIndex) result += source.segments[i]
                result += slice(source.segments[lastIndex], 0.0, to.t)
            } else {
                result += PatternSegmentOperations.reversed(slice(source.segments[firstIndex], 0.0, from.t))
                for (i in firstIndex - 1 downTo lastIndex + 1) {
                    result += PatternSegmentOperations.reversed(source.segments[i])
                }
                result += PatternSegmentOperations.reversed(slice(source.segments[lastIndex], to.t, 1.0))
            }
            return result
        }

        fun fromAnchorToBoundary(source: PatternEdge, anchor: PatternEdgeAnchor): List<PatternSegment> {
            val result = mutableListOf<PatternSegment>()
            if (direction == PatternBoundaryTraversalDirection.FORWARD) {
                result += slice(source.segments[anchor.segmentIndex], anchor.t, 1.0)
                result += source.segments.drop(anchor.segmentIndex + 1)
            } else {
                result += PatternSegmentOperations.reversed(slice(source.segments[anchor.segmentIndex], 0.0, anchor.t))
                for (i in anchor.segmentIndex - 1 downTo 0) {
                    result += PatternSegmentOperations.reversed(source.segments[i])
                }
            }
            return result
        }

        fun fromBoundaryToAnchor(source: PatternEdge, anchor: PatternEdgeAnchor): List<PatternSegment> {
            val result = mutableListOf<PatternSegment>()
            if (direction == PatternBoundaryTraversalDirection.FORWARD) {
                result += source.segments.take(anchor.segmentIndex)
                result += slice(source.segments[anchor.segmentIndex], 0.0, anchor.t)
            } else {
                for (i in source.segments.lastIndex downTo anchor.segmentIndex + 1) {
                    result += PatternSegmentOperations.reversed(source.segments[i])
                }
                result += PatternSegmentOperations.reversed(slice(source.segments[anchor.segmentIndex], anchor.t, 1.0))
            }
            return result
        }

        val segments = if (traversals.size == 1) {
            direct(edge(traversals.single().edgeId), start, end)
        } else {
            val result = mutableListOf<PatternSegment>()
            result += fromAnchorToBoundary(edge(traversals.first().edgeId), start)
            traversals.subList(1, traversals.lastIndex).forEach { traversal ->
                val full = edge(traversal.edgeId).segments
                result += if (direction == PatternBoundaryTraversalDirection.FORWARD) full
                    else PatternSegmentOperations.reversed(full)
            }
            result += fromBoundaryToAnchor(edge(traversals.last().edgeId), end)
            result
        }
        require(segments.isNotEmpty()) { "استخراج زنجیره مرزی هیچ segmentی تولید نکرد." }
        val startPoint = PatternSegmentOperations.splitAt(
            edge(start.edgeId).segments[start.segmentIndex], start.t
        ).splitPoint
        val endPoint = PatternSegmentOperations.splitAt(
            edge(end.edgeId).segments[end.segmentIndex], end.t
        ).splitPoint
        require(segments.first().start.distanceTo(startPoint) <= toleranceCm &&
            segments.last().end.distanceTo(endPoint) <= toleranceCm) {
            "ابتدا یا انتهای هندسه استخراج‌شده با anchorهای تأییدشده منطبق نیست."
        }
        segments.zipWithNext().forEach { (a, b) ->
            require(a.end.distanceTo(b.start) <= toleranceCm) {
                "قطعات هندسه استخراج‌شده پیوسته نیستند."
            }
        }
        val ownership = sourceOwnership(
            piece, start, end, traversals, direction
        )
        require(ownership.size == segments.size) {
            "تعداد مالکیت‌های منبع با segmentهای استخراج‌شده برابر نیست."
        }
        return PatternBoundaryChainGeometry(segments, startPoint, endPoint, ownership)
    }

    /**
     * تولید provenance دقیق، هم‌ردیف با ترتیب segmentهای extractPath.
     * هیچ پارامتری با نمونه‌برداری یا تخمین هندسی به‌دست نمی‌آید.
     */
    private fun sourceOwnership(
        piece: PatternPieceGeometry,
        start: PatternEdgeAnchor,
        end: PatternEdgeAnchor,
        traversals: List<PatternBoundaryTraversal>,
        direction: PatternBoundaryTraversalDirection
    ): List<PatternBoundarySegmentOwnership> {
        val edges = piece.edges.associateBy { it.id }
        fun edge(id: String) = edges[id]
            ?: throw IllegalArgumentException("لبه $id برای نگاشت مالکیت پیدا نشد.")

        val result = mutableListOf<PatternBoundarySegmentOwnership>()
        fun add(edgeId: String, segmentIndex: Int, from: Double, to: Double) {
            require(from.isFinite() && to.isFinite() && from >= 0.0 &&
                to <= 1.0 && from < to) {
                "بازه پارامتری مالکیت منبع نامعتبر است."
            }
            result += PatternBoundarySegmentOwnership(
                edgeId, segmentIndex, from, to, direction
            )
        }
        fun addFull(edgeId: String, segmentIndex: Int) =
            add(edgeId, segmentIndex, 0.0, 1.0)

        fun direct(edgeId: String, from: PatternEdgeAnchor, to: PatternEdgeAnchor) {
            val source = edge(edgeId)
            if (from.segmentIndex == to.segmentIndex) {
                add(edgeId, from.segmentIndex, minOf(from.t, to.t), maxOf(from.t, to.t))
                return
            }
            if (direction == PatternBoundaryTraversalDirection.FORWARD) {
                add(edgeId, from.segmentIndex, from.t, 1.0)
                for (i in from.segmentIndex + 1 until to.segmentIndex) addFull(edgeId, i)
                add(edgeId, to.segmentIndex, 0.0, to.t)
            } else {
                add(edgeId, from.segmentIndex, 0.0, from.t)
                for (i in from.segmentIndex - 1 downTo to.segmentIndex + 1) addFull(edgeId, i)
                add(edgeId, to.segmentIndex, to.t, 1.0)
            }
            require(result.isNotEmpty() && source.segments.isNotEmpty())
        }

        fun fromAnchorToBoundary(edgeId: String, anchor: PatternEdgeAnchor) {
            val source = edge(edgeId)
            if (direction == PatternBoundaryTraversalDirection.FORWARD) {
                add(edgeId, anchor.segmentIndex, anchor.t, 1.0)
                for (i in anchor.segmentIndex + 1..source.segments.lastIndex) addFull(edgeId, i)
            } else {
                add(edgeId, anchor.segmentIndex, 0.0, anchor.t)
                for (i in anchor.segmentIndex - 1 downTo 0) addFull(edgeId, i)
            }
        }

        fun fromBoundaryToAnchor(edgeId: String, anchor: PatternEdgeAnchor) {
            val source = edge(edgeId)
            if (direction == PatternBoundaryTraversalDirection.FORWARD) {
                for (i in 0 until anchor.segmentIndex) addFull(edgeId, i)
                add(edgeId, anchor.segmentIndex, 0.0, anchor.t)
            } else {
                for (i in source.segments.lastIndex downTo anchor.segmentIndex + 1) addFull(edgeId, i)
                add(edgeId, anchor.segmentIndex, anchor.t, 1.0)
            }
        }

        if (traversals.size == 1) {
            direct(traversals.single().edgeId, start, end)
        } else {
            fromAnchorToBoundary(traversals.first().edgeId, start)
            traversals.subList(1, traversals.lastIndex).forEach { traversal ->
                val indices = edge(traversal.edgeId).segments.indices
                val orderedIndices: List<Int> =
                    if (direction == PatternBoundaryTraversalDirection.FORWARD) {
                        indices.toList()
                    } else {
                        indices.reversed().toList()
                    }
                orderedIndices.forEach { index -> addFull(traversal.edgeId, index) }
            }
            fromBoundaryToAnchor(traversals.last().edgeId, end)
        }
        return result
    }
}
