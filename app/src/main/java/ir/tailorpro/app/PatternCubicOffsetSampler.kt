package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * نمونه‌برداری تطبیقی Offset یک منحنی Bézier مکعبی با زاپاس ثابت.
 * انحراف گزارش‌شده نمونه‌ای است و کران ریاضیِ تضمین‌شده محسوب نمی‌شود.
 */
internal object PatternCubicOffsetSampler {
    data class Result(
        val points: List<PatternPointCm>,
        val parameters: List<Double>,
        val maxSampledOffsetDeviationCm: Double
    )
    private data class D(val x: Double, val y: Double, val xx: Double, val yy: Double)

    /** Compare tangent speed with the curve's own derivative scale. */
    private fun hasRegularTangent(
        speed: Double,
        curve: PatternSegment.CubicBezier,
        tolerance: Double
    ): Boolean {
        val p0 = curve.start; val p1 = curve.control1
        val p2 = curve.control2; val p3 = curve.end
        val scale = maxOf(
            hypot(3.0 * (p1.x - p0.x), 3.0 * (p1.y - p0.y)),
            hypot(3.0 * (p2.x - p1.x), 3.0 * (p2.y - p1.y)),
            hypot(3.0 * (p3.x - p2.x), 3.0 * (p3.y - p2.y))
        )
        return speed.isFinite() && scale.isFinite() && scale > 0.0 &&
            speed > scale * tolerance
    }

    /**
     * نقطه دقیق Offset در پارامتر مشخص؛ برای درج نقطه برش بدون اتصال
     * مستقیمِ تقریبی از نزدیک‌ترین نمونه تطبیقی.
     */
    internal fun offsetPointAt(
        curve: PatternSegment.CubicBezier,
        allowanceCm: Double,
        side: Double,
        t: Double,
        singularityTolerance: Double = 1e-10
    ): PatternPointCm {
        require(allowanceCm.isFinite() && allowanceCm >= 0.0)
        require(side.isFinite() && abs(side) == 1.0)
        require(t.isFinite() && t in 0.0..1.0)
        require(singularityTolerance.isFinite() && singularityTolerance > 0.0)
        val p0 = curve.start
        val p1 = curve.control1
        val p2 = curve.control2
        val p3 = curve.end
        require(listOf(p0, p1, p2, p3).all { it.isFinite() }) {
            "مختصات منحنی باید محدود باشند."
        }
        val u = 1.0 - t
        val x = u*u*u*p0.x + 3*u*u*t*p1.x + 3*u*t*t*p2.x + t*t*t*p3.x
        val y = u*u*u*p0.y + 3*u*u*t*p1.y + 3*u*t*t*p2.y + t*t*t*p3.y
        val dx = 3*u*u*(p1.x-p0.x) + 6*u*t*(p2.x-p1.x) + 3*t*t*(p3.x-p2.x)
        val dy = 3*u*u*(p1.y-p0.y) + 6*u*t*(p2.y-p1.y) + 3*t*t*(p3.y-p2.y)
        val speed = hypot(dx, dy)
        require(hasRegularTangent(speed, curve, singularityTolerance)) {
            "مماس منحنی صفر یا نامعتبر است."
        }
        // Normalize the tangent before multiplying by the allowance.
        // Multiplying allowance * derivative first underflows for tiny patterns
        // and overflows for large finite patterns, even though the normal is unit-sized.
        val normalX = dy / speed
        val normalY = -dx / speed
        return PatternPointCm(
            x + allowanceCm * side * normalX,
            y + allowanceCm * side * normalY
        ).also { require(it.isFinite()) { "مختصات Offset معتبر نیست." } }
    }

    /**
     * مشتق تحلیلی مسیر Offset در پارامتر t؛ برای اتصال دقیق منحنی به قطعه مجاور.
     * مقدار خروجی بردار مشتق است، نه بردار نرمال‌شده.
     */
    internal fun offsetDerivativeAt(
        curve: PatternSegment.CubicBezier,
        allowanceCm: Double,
        side: Double,
        t: Double,
        singularityTolerance: Double = 1e-10
    ): Pair<Double, Double> {
        require(allowanceCm.isFinite() && allowanceCm >= 0.0)
        require(side.isFinite() && abs(side) == 1.0)
        require(t.isFinite() && t in 0.0..1.0)
        require(singularityTolerance.isFinite() && singularityTolerance > 0.0)
        val p0 = curve.start; val p1 = curve.control1
        val p2 = curve.control2; val p3 = curve.end
        require(listOf(p0, p1, p2, p3).all { it.isFinite() }) {
            "مختصات منحنی باید محدود باشند."
        }
        val u = 1.0 - t
        val dx = 3*u*u*(p1.x-p0.x) + 6*u*t*(p2.x-p1.x) + 3*t*t*(p3.x-p2.x)
        val dy = 3*u*u*(p1.y-p0.y) + 6*u*t*(p2.y-p1.y) + 3*t*t*(p3.y-p2.y)
        val ddx = 6*u*(p2.x-2*p1.x+p0.x) + 6*t*(p3.x-2*p2.x+p1.x)
        val ddy = 6*u*(p2.y-2*p1.y+p0.y) + 6*t*(p3.y-2*p2.y+p1.y)
        val speed = hypot(dx, dy)
        require(hasRegularTangent(speed, curve, singularityTolerance)) {
            "مماس منحنی صفر یا نامعتبر است."
        }
        // محاسبه انحنا با مماس واحد؛ از speed³ و ضرب‌های بزرگِ projection پرهیز می‌شود.
        val tx = dx / speed
        val ty = dy / speed
        val curvatureNumerator = tx * ddy - ty * ddx
        val curvature = (curvatureNumerator / speed) / speed
        require(curvature.isFinite()) {
            "انحنای منحنی از محدوده محاسبات پایدار خارج است."
        }
        // مشتق Offset راست‌نرمال برابر v * (1 + allowance * side * curvature) * T است.
        val offsetScale = 1.0 + allowanceCm * side * curvature
        require(offsetScale.isFinite()) {
            "ضریب انحنای Offset از محدوده عددی خارج است."
        }
        // The scale is dimensionless: compare it to the configured
        // singularity tolerance, not the derivative magnitude (which changes
        // with the units/scale of the pattern).
        require(abs(offsetScale) > singularityTolerance) {
            "Offset منحنی به cusp یا فروپاشی نسبی مماس نزدیک شده است."
        }
        val qx = dx * offsetScale
        val qy = dy * offsetScale
        require(qx.isFinite() && qy.isFinite() && (qx != 0.0 || qy != 0.0)) {
            "مشتق Offset منحنی از محدوده عددی خارج شده است."
        }
        return qx to qy
    }

    fun flatten(
        curve: PatternSegment.CubicBezier,
        allowanceCm: Double,
        side: Double = 1.0,
        toleranceCm: Double = 0.01,
        maxDepth: Int = 20,
        maxSegments: Int = 65536,
        maxTangentTurnDegrees: Double = 5.0,
        singularityTolerance: Double = 1e-10
    ): Result {
        require(allowanceCm.isFinite() && allowanceCm >= 0.0)
        require(side.isFinite() && abs(side) == 1.0)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(maxDepth in 1..30 && maxSegments >= 1)
        require(maxTangentTurnDegrees.isFinite() && maxTangentTurnDegrees > 0.0 &&
            maxTangentTurnDegrees <= 90.0)
        require(singularityTolerance.isFinite() && singularityTolerance > 0.0)
        val p0 = curve.start; val p1 = curve.control1
        val p2 = curve.control2; val p3 = curve.end
        require(listOf(p0, p1, p2, p3).all { it.isFinite() }) {
            "مختصات منحنی باید محدود باشند."
        }

        fun derivatives(t: Double): D {
            val u = 1.0 - t
            return D(
                3*u*u*(p1.x-p0.x) + 6*u*t*(p2.x-p1.x) + 3*t*t*(p3.x-p2.x),
                3*u*u*(p1.y-p0.y) + 6*u*t*(p2.y-p1.y) + 3*t*t*(p3.y-p2.y),
                6*u*(p2.x-2*p1.x+p0.x) + 6*t*(p3.x-2*p2.x+p1.x),
                6*u*(p2.y-2*p1.y+p0.y) + 6*t*(p3.y-2*p2.y+p1.y)
            )
        }

        fun offsetPoint(t: Double): PatternPointCm =
            offsetPointAt(curve, allowanceCm, side, t, singularityTolerance)

        // مشتق تحلیلی Offset؛ همان پیاده‌سازی در نقاط داخلی و endpointها استفاده می‌شود.
        fun offsetTangent(t: Double): Pair<Double, Double> =
            offsetDerivativeAt(curve, allowanceCm, side, t, singularityTolerance)

        fun distanceToChord(p: PatternPointCm, a: PatternPointCm, b: PatternPointCm): Double {
            // Scale all projection terms before multiplying. Squared lengths
            // overflow for large (but finite) patterns and underflow for tiny
            // ones, corrupting the adaptive flatness decision.
            val dx = b.x - a.x
            val dy = b.y - a.y
            val segmentScale = maxOf(abs(dx), abs(dy))
            if (segmentScale == 0.0) return p.distanceTo(a)
            require(segmentScale.isFinite()) { "طول وتر نمونه‌برداری از محدوده عددی خارج است." }
            val sx = dx / segmentScale
            val sy = dy / segmentScale
            val normalizedLength = hypot(sx, sy)
            val unitX = sx / normalizedLength
            val unitY = sy / normalizedLength
            val px = p.x - a.x
            val py = p.y - a.y
            val relativeScale = maxOf(segmentScale, abs(px), abs(py))
            val relativeX = px / relativeScale
            val relativeY = py / relativeScale
            val scaledLength = (segmentScale / relativeScale) * normalizedLength
            val t = ((relativeX * unitX + relativeY * unitY) / scaledLength)
                .coerceIn(0.0, 1.0)
            val projection = PatternPointCm(
                a.x * (1.0 - t) + b.x * t,
                a.y * (1.0 - t) + b.y * t
            )
            return p.distanceTo(projection)
        }
        fun turn(a: Pair<Double,Double>, b: Pair<Double,Double>): Double {
            // atan2 on raw cross/dot products is not scale-safe: both can
            // overflow to infinity or underflow to zero although the angle is
            // perfectly representable. Normalize each tangent first.
            val lengthA = hypot(a.first, a.second)
            val lengthB = hypot(b.first, b.second)
            require(lengthA.isFinite() && lengthB.isFinite() && lengthA > 0.0 && lengthB > 0.0) {
                "مماس Offset برای محاسبه زاویه معتبر نیست."
            }
            val ax = a.first / lengthA
            val ay = a.second / lengthA
            val bx = b.first / lengthB
            val by = b.second / lengthB
            return Math.toDegrees(atan2(abs(ax * by - ay * bx), ax * bx + ay * by))
        }

        val output=ArrayList<PatternPointCm>()
        val outputParameters=ArrayList<Double>()
        var maximumDeviation=0.0
        val first=offsetPoint(0.0)
        offsetTangent(0.0)
        output += first
        outputParameters += 0.0

        fun split(t0: Double, t1: Double, q0: PatternPointCm, q1: PatternPointCm, depth: Int) {
            val span=t1-t0
            val ts=listOf(t0+span*0.25,t0+span*0.5,t0+span*0.75)
            val samples=ts.map(::offsetPoint)
            val tangentTs=listOf(t0)+ts+listOf(t1)
            val tangents=tangentTs.map(::offsetTangent)
            val deviation=samples.maxOf { distanceToChord(it,q0,q1) }
            val maxTurn=tangents.zipWithNext().maxOf { turn(it.first,it.second) }
            require(deviation.isFinite() && maxTurn.isFinite()) { "خطای Offset نامعتبر است." }
            if (deviation <= toleranceCm && maxTurn <= maxTangentTurnDegrees) {
                require(output.size < maxSegments) { "سقف قطعات Offset تمام شد." }
                output += q1
                outputParameters += t1
                maximumDeviation=maxOf(maximumDeviation,deviation)
                return
            }
            require(depth < maxDepth) { "تقریب Offset در عمق مجاز به دقت نمونه‌ای نرسید." }
            val middle=ts[1]
            split(t0,middle,q0,samples[1],depth+1)
            split(middle,t1,samples[1],q1,depth+1)
        }

        val last=offsetPoint(1.0)
        offsetTangent(1.0)
        split(0.0,1.0,first,last,0)
        check(output.size == outputParameters.size && outputParameters.first() == 0.0 &&
            outputParameters.last() == 1.0 && outputParameters.zipWithNext().all { it.first < it.second })
        return Result(output,outputParameters,maximumDeviation)
    }
}
