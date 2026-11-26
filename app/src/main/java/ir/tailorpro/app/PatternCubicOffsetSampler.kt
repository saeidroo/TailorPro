package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * نمونه‌برداری تطبیقی Offset یک منحنی Bézier مکعبی با زاپاس ثابت.
 * انحراف گزارش‌شده نمونه‌ای است و کران ریاضیِ تضمین‌شده محسوب نمی‌شود.
 */
internal object PatternCubicOffsetSampler {
    data class Result(val points: List<PatternPointCm>, val maxSampledOffsetDeviationCm: Double)
    private data class D(val x: Double, val y: Double, val xx: Double, val yy: Double)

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

        fun offsetPoint(t: Double): PatternPointCm {
            val u = 1.0 - t
            val x = u*u*u*p0.x + 3*u*u*t*p1.x + 3*u*t*t*p2.x + t*t*t*p3.x
            val y = u*u*u*p0.y + 3*u*u*t*p1.y + 3*u*t*t*p2.y + t*t*t*p3.y
            val d = derivatives(t)
            val speed = hypot(d.x, d.y)
            require(speed.isFinite() && speed > singularityTolerance) {
                "مماس منحنی صفر یا نامعتبر است."
            }
            return PatternPointCm(
                x + allowanceCm * side * d.y / speed,
                y - allowanceCm * side * d.x / speed
            ).also { require(it.isFinite()) { "مختصات Offset معتبر نیست." } }
        }

        // مشتق تحلیلی منحنی Offset؛ صفرشدن آن نشانه cusp یا فروپاشی است.
        fun offsetTangent(t: Double): Pair<Double, Double> {
            val d = derivatives(t)
            val speed = hypot(d.x, d.y)
            require(speed.isFinite() && speed > singularityTolerance) {
                "مماس منحنی صفر یا نامعتبر است."
            }
            val projection = d.x*d.xx + d.y*d.yy
            val speed3 = speed*speed*speed
            val nxPrime = side * (d.yy/speed - d.y*projection/speed3)
            val nyPrime = -side * (d.xx/speed - d.x*projection/speed3)
            val qx = d.x + allowanceCm*nxPrime
            val qy = d.y + allowanceCm*nyPrime
            val length = hypot(qx, qy)
            require(length.isFinite() && length > singularityTolerance) {
                "Offset منحنی دچار cusp یا فروپاشی مماس شده است."
            }
            return qx to qy
        }

        fun distanceToChord(p: PatternPointCm, a: PatternPointCm, b: PatternPointCm): Double {
            val dx=b.x-a.x; val dy=b.y-a.y
            val length2=dx*dx+dy*dy
            if (length2 == 0.0) return p.distanceTo(a)
            val t=(((p.x-a.x)*dx+(p.y-a.y)*dy)/length2).coerceIn(0.0,1.0)
            return p.distanceTo(PatternPointCm(a.x+t*dx,a.y+t*dy))
        }
        fun turn(a: Pair<Double,Double>, b: Pair<Double,Double>): Double {
            return Math.toDegrees(atan2(abs(a.first*b.second-a.second*b.first),
                a.first*b.first+a.second*b.second))
        }

        val output=ArrayList<PatternPointCm>()
        var maximumDeviation=0.0
        val first=offsetPoint(0.0)
        offsetTangent(0.0)
        output += first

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
        return Result(output,maximumDeviation)
    }
}
