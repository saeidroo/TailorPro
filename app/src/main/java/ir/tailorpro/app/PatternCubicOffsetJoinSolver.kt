package ir.tailorpro.app

import kotlin.math.abs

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

    fun solveCandidates(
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
    ): List<Intersection> {
        // Validate caller configuration before trying seeds. Otherwise a bad
        // allowance/tolerance could be swallowed as an ordinary failed basin.
        require(allowanceCm.isFinite() && allowanceCm >= 0.0) {
            "زاپاس باید محدود و نامنفی باشد."
        }
        require(firstSide.isFinite() && abs(firstSide) == 1.0)
        require(secondSide.isFinite() && abs(secondSide) == 1.0)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(maxIterations in 1..128)
        require(singularityTolerance.isFinite() && singularityTolerance > 0.0)
        require(initialFirstT.isFinite() && initialFirstT in 0.0..1.0)
        require(initialSecondT.isFinite() && initialSecondT in 0.0..1.0)

        // A tangent, already-coincident endpoint is a valid shared join even
        // though its two-parameter Jacobian is singular. In that case Newton
        // is unnecessary: both offset paths meet at their declared endpoints
        // and advance in the same tangent direction.
        val endpointJoin = runCatching {
            val firstPoint = PatternCubicOffsetSampler.offsetPointAt(
                first, allowanceCm, firstSide, initialFirstT, singularityTolerance
            )
            val secondPoint = PatternCubicOffsetSampler.offsetPointAt(
                second, allowanceCm, secondSide, initialSecondT, singularityTolerance
            )
            val residual = firstPoint.distanceTo(secondPoint)
            val firstDerivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                first, allowanceCm, firstSide, initialFirstT, singularityTolerance
            )
            val secondDerivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                second, allowanceCm, secondSide, initialSecondT, singularityTolerance
            )
            val firstSpeed = kotlin.math.hypot(firstDerivative.first, firstDerivative.second)
            val secondSpeed = kotlin.math.hypot(secondDerivative.first, secondDerivative.second)
            require(firstSpeed.isFinite() && secondSpeed.isFinite() &&
                firstSpeed > 0.0 && secondSpeed > 0.0)
            val ux = firstDerivative.first / firstSpeed
            val uy = firstDerivative.second / firstSpeed
            val vx = secondDerivative.first / secondSpeed
            val vy = secondDerivative.second / secondSpeed
            val tangentCross = ux * vy - uy * vx
            val tangentDot = ux * vx + uy * vy
            if (residual <= toleranceCm && tangentCross.isFinite() &&
                tangentDot.isFinite() && abs(tangentCross) <= singularityTolerance &&
                tangentDot > 0.0
            ) {
                Intersection(
                    initialFirstT, initialSecondT,
                    PatternPointCm(
                        firstPoint.x + (secondPoint.x - firstPoint.x) / 2.0,
                        firstPoint.y + (secondPoint.y - firstPoint.y) / 2.0
                    ),
                    residual, 0
                )
            } else null
        }.getOrNull()
        if (endpointJoin != null) return listOf(endpointJoin)

        // Multiple intersections are possible for cubic curves. Explore a small,
        // deterministic seed grid and prefer the root requiring the least trim
        // relative to the caller's expected join parameters.
        val seeds = listOf(0.0, 0.5, 1.0)
        val candidates = ArrayList<Intersection>(10)
        try {
            candidates += solveFromSeed(
                first, second, allowanceCm, firstSide, secondSide,
                initialFirstT, initialSecondT, toleranceCm, maxIterations, singularityTolerance
            )
        } catch (_: IllegalArgumentException) {
            // A failed initial guess does not rule out another valid root.
        }
        for (seedA in seeds) {
            for (seedB in seeds) {
                if (seedA == initialFirstT && seedB == initialSecondT) continue
                try {
                    candidates += solveFromSeed(
                        first, second, allowanceCm, firstSide, secondSide,
                        seedA, seedB, toleranceCm, maxIterations, singularityTolerance
                    )
                } catch (_: IllegalArgumentException) {
                    // Singular seeds and non-convergent basins are expected.
                }
            }
        }
        require(candidates.isNotEmpty()) {
            "هیچ تقاطع معتبری در دامنه دو منحنی پیدا نشد."
        }
        // Keep numerically close roots distinct: a fixed parameter epsilon can
        // merge two genuine intersections of tightly spaced cubic curves.
        // Repeated discoveries are harmless; the candidate set is bounded by
        // the deterministic seed count.
        return candidates.sortedWith(
            compareBy<Intersection> {
                abs(it.firstT - initialFirstT) + abs(it.secondT - initialSecondT)
            }.thenByDescending { it.firstT }
                .thenBy { it.secondT }
                .thenBy { it.residualCm }
        )
    }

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
    ): Intersection = solveCandidates(
        first, second, allowanceCm, firstSide, secondSide,
        initialFirstT, initialSecondT, toleranceCm, maxIterations, singularityTolerance
    ).first()

    private fun solveFromSeed(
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

        fun offsetPoint(curve: PatternSegment.CubicBezier, side: Double, t: Double): PatternPointCm =
            PatternCubicOffsetSampler.offsetPointAt(
                curve, allowanceCm, side, t, singularityTolerance
            )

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
            require(iteration < maxIterations || residual <= toleranceCm) {
                "حل‌گر تقاطع منحنی-منحنی در تعداد تکرار مجاز همگرا نشد."
            }

            // Even a tiny residual is not enough to certify a stable join:
            // nearly parallel offset tangents make the intersection parameter
            // ill-conditioned. Validate the normalized Jacobian before accepting
            // the point, including when the initial seed is already within tolerance.
            val da = PatternCubicOffsetSampler.offsetDerivativeAt(
                first, allowanceCm, firstSide, tA, singularityTolerance
            )
            val db = PatternCubicOffsetSampler.offsetDerivativeAt(
                second, allowanceCm, secondSide, tB, singularityTolerance
            )
            // Normalize each Jacobian column independently. Forming the raw
            // determinant multiplies two derivative magnitudes and therefore
            // overflows/underflows for otherwise valid large/tiny patterns.
            val lengthA = kotlin.math.hypot(da.first, da.second)
            val lengthB = kotlin.math.hypot(db.first, db.second)
            require(lengthA.isFinite() && lengthB.isFinite() &&
                lengthA > 0.0 && lengthB > 0.0) {
                "مماس‌های Offset در محل تقاطع طول معتبر ندارند."
            }
            val unitAx = da.first / lengthA
            val unitAy = da.second / lengthA
            val unitBx = db.first / lengthB
            val unitBy = db.second / lengthB
            // det([uA, -uB]) = uA.y*uB.x - uA.x*uB.y
            val normalizedDeterminant = unitAy * unitBx - unitAx * unitBy
            require(normalizedDeterminant.isFinite() &&
                abs(normalizedDeterminant) > singularityTolerance) {
                "مماس‌های دو Offset در محل تقاطع موازی یا ژاکوبین تکین است."
            }
            if (residual <= toleranceCm) {
                intersection = PatternPointCm((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
                return Intersection(tA, tB, intersection, residual, iteration)
            }

            val rhsX = -fx
            val rhsY = -fy
            val deltaA = ((-unitBy * rhsX + unitBx * rhsY) / lengthA) /
                normalizedDeterminant
            val deltaB = ((unitAx * rhsY - unitAy * rhsX) / lengthB) /
                normalizedDeterminant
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
