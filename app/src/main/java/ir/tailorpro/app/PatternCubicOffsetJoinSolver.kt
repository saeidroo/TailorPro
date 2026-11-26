package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.max

/**
 * حل‌گر عددی تقاطع دو منحنی Offset مکعبی در بازه پارامتری محدود.
 *
 * حل‌گر فقط تقاطع واقعی دو مسیر Offset را می‌پذیرد؛ اگر ریشه در [0,1]²
 * پیدا نشود، ژاکوبین تکین شود یا باقیمانده به تلرانس نرسد، صریحاً شکست می‌خورد.
 * مصرف‌کننده پارامترهای تقاطع را روی نمونه‌های تطبیقی اعمال می‌کند و
 * قطعات اضافه را پیش از ساخت مرز نهایی trim می‌کند.
 */
internal object PatternCubicOffsetJoinSolver {
    data class Intersection(
        val firstT: Double,
        val secondT: Double,
        val point: PatternPointCm,
        val residualCm: Double,
        val iterations: Int
    )

    fun solve(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        allowanceCm: Double,
        firstSide: Double,
        secondSide: Double,
        initialFirstT: Double = 1.0,
        initialSecondT: Double = 0.0,
        toleranceCm: Double = 1e-7,
        maxIterations: Int = 32,
        singularityTolerance: Double = 1e-10
    ): Intersection {
        require(allowanceCm.isFinite() && allowanceCm >= 0.0)
        require(firstSide.isFinite() && abs(firstSide) == 1.0)
        require(secondSide.isFinite() && abs(secondSide) == 1.0)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(maxIterations in 1..128)
        require(initialFirstT.isFinite() && initialFirstT in 0.0..1.0)
        require(initialSecondT.isFinite() && initialSecondT in 0.0..1.0)

        fun offsetPoint(curve: PatternSegment.CubicBezier, side: Double, t: Double): PatternPointCm {
            val u = 1.0 - t
            val x = u*u*u*curve.start.x + 3*u*u*t*curve.control1.x +
                3*u*t*t*curve.control2.x + t*t*t*curve.end.x
            val y = u*u*u*curve.start.y + 3*u*u*t*curve.control1.y +
                3*u*t*t*curve.control2.y + t*t*t*curve.end.y
            val dx = 3*u*u*(curve.control1.x-curve.start.x) +
                6*u*t*(curve.control2.x-curve.control1.x) +
                3*t*t*(curve.end.x-curve.control2.x)
            val dy = 3*u*u*(curve.control1.y-curve.start.y) +
                6*u*t*(curve.control2.y-curve.control1.y) +
                3*t*t*(curve.end.y-curve.control2.y)
            val speed = kotlin.math.hypot(dx, dy)
            require(speed.isFinite() && speed > singularityTolerance) {
                "مماس منحنی در حل‌گر اتصال صفر یا نامعتبر است."
            }
            return PatternPointCm(
                x + allowanceCm * side * dy / speed,
                y - allowanceCm * side * dx / speed
            ).also { require(it.isFinite()) { "نقطه Offset در حل‌گر اتصال معتبر نیست." } }
        }

        var tA = initialFirstT
        var tB = initialSecondT
        var residual = Double.POSITIVE_INFINITY
        var intersection = PatternPointCm(Double.NaN, Double.NaN)

        for (iteration in 0..maxIterations) {
            val a = offsetPoint(first, firstSide, tA)
            val b = offsetPoint(second, secondSide, tB)
            val fx = a.x - b.x
            val fy = a.y - b.y
            residual = kotlin.math.hypot(fx, fy)
            require(residual.isFinite()) { "باقیمانده تقاطع غیرمعتبر است." }
            if (residual <= toleranceCm) {
                intersection = PatternPointCm((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
                return Intersection(tA, tB, intersection, residual, iteration)
            }
            require(iteration < maxIterations) {
                "حل‌گر تقاطع منحنی-منحنی در تعداد تکرار مجاز همگرا نشد."
            }

            val da = PatternCubicOffsetSampler.offsetDerivativeAt(
                first, allowanceCm, firstSide, tA, singularityTolerance
            )
            val db = PatternCubicOffsetSampler.offsetDerivativeAt(
                second, allowanceCm, secondSide, tB, singularityTolerance
            )
            // J = [ da.x  -db.x ; da.y  -db.y ]
            val determinant = da.second * db.first - da.first * db.second
            val determinantScale = kotlin.math.hypot(da.first, da.second) *
                kotlin.math.hypot(db.first, db.second)
            require(determinant.isFinite() &&
                abs(determinant) > singularityTolerance * max(1.0, determinantScale)) {
                "مماس‌های دو Offset در محل تقاطع موازی یا ژاکوبین تکین است."
            }

            val rhsX = -fx
            val rhsY = -fy
            val deltaA = (rhsX * (-db.second) - (-db.first) * rhsY) / determinant
            val deltaB = (da.first * rhsY - rhsX * da.second) / determinant
            require(deltaA.isFinite() && deltaB.isFinite()) {
                "گام نیوتن تقاطع غیرمعتبر است."
            }

            // جست‌وجوی خطی محدود؛ پارامترها از دامنه منحنی خارج نمی‌شوند.
            var damping = 1.0
            var accepted = false
            repeat(20) {
                if (!accepted) {
                    val candidateA = tA + damping * deltaA
                    val candidateB = tB + damping * deltaB
                    // Reject out-of-domain steps instead of clamping them to an
                    // endpoint: clamping can make a boundary residual look like
                    // progress even when the actual root is outside the segment.
                    if (candidateA in 0.0..1.0 && candidateB in 0.0..1.0 &&
                        (candidateA != tA || candidateB != tB)) {
                        // A trial step can land on a cusp/zero-speed point even
                        // when the current iterate is regular. Treat that trial
                        // as invalid and continue backtracking.
                        val candidateResidual = try {
                            val candidatePointA = offsetPoint(first, firstSide, candidateA)
                            val candidatePointB = offsetPoint(second, secondSide, candidateB)
                            candidatePointA.distanceTo(candidatePointB)
                        } catch (_: IllegalArgumentException) {
                            Double.POSITIVE_INFINITY
                        }
                        if (candidateResidual.isFinite() && candidateResidual < residual) {
                            tA = candidateA
                            tB = candidateB
                            accepted = true
                        }
                    }
                    damping *= 0.5
                }
            }
            require(accepted) {
                "تقاطع Offset در دامنه دو منحنی با کاهش باقیمانده پیدا نشد."
            }
        }
        error("وضعیت غیرقابل‌دسترسی حل‌گر تقاطع.")
    }
}
