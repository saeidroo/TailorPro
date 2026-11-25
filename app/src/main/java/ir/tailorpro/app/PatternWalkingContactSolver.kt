package ir.tailorpro.app

/**
 * وضعیت حل تماس هندسی دو مسیر در دستگاه مونتاژ.
 * این نسخه فقط تقاطع خط‌-خط را دقیق حل می‌کند؛ منحنی مکعبی صریحاً مبهم گزارش می‌شود.
 */
enum class PatternWalkingContactStatus {
    NO_CONTACT,
    CROSSING,
    TOUCHING,
    OVERLAPPING,
    MULTIPLE_CONTACTS,
    AMBIGUOUS
}

data class PatternWalkingContact(
    val point: PatternPointCm,
    val firstSegmentIndex: Int,
    val secondSegmentIndex: Int,
    val firstParameter: Double,
    val secondParameter: Double,
    val status: PatternWalkingContactStatus
)

data class PatternWalkingContactResult(
    val status: PatternWalkingContactStatus,
    val contacts: List<PatternWalkingContact>,
    val unsupportedSegmentPairs: Int
)

/**
 * حل‌گر محافظه‌کار تماس مسیر تاج آستین و حلقه بالاتنه.
 *
 * ابتدا هر دو مسیر به دستگاه مونتاژ تبدیل می‌شوند. برخورد خطی با
 * پارامترهای محدود [0,1] محاسبه می‌شود. هم‌پوشانی هم‌خط جداگانه گزارش
 * می‌شود و هیچ‌گاه به یک نقطه تماس ساختگی تقلیل پیدا نمی‌کند.
 * هر جفت شامل منحنی بزیه در این نسخه AMBIGUOUS است؛ نتیجه NO_CONTACT
 * فقط وقتی صادر می‌شود که تمام جفت‌ها قابل حل و بدون برخورد باشند.
 */
object PatternWalkingContactSolver {
    fun solve(
        movingPath: List<PatternSegment>,
        movingTransform: PatternRigidTransform2D,
        fixedPath: List<PatternSegment>,
        fixedTransform: PatternRigidTransform2D,
        toleranceCm: Double = 1e-7
    ): PatternWalkingContactResult {
        require(movingPath.isNotEmpty() && fixedPath.isNotEmpty()) {
            "هر دو مسیر تماس باید حداقل یک قطعه داشته باشند."
        }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس تماس باید محدود و مثبت باشد."
        }
        val contacts = mutableListOf<PatternWalkingContact>()
        var unsupported = 0

        movingPath.forEachIndexed { movingIndex, moving ->
            fixedPath.forEachIndexed { fixedIndex, fixed ->
                if (moving !is PatternSegment.Line || fixed !is PatternSegment.Line) {
                    unsupported++
                } else {
                    val first = PatternSegment.Line(
                        movingTransform.transformPoint(moving.start),
                        movingTransform.transformPoint(moving.end)
                    )
                    val second = PatternSegment.Line(
                        fixedTransform.transformPoint(fixed.start),
                        fixedTransform.transformPoint(fixed.end)
                    )
                    contacts += intersectLines(
                        first, second, movingIndex, fixedIndex, toleranceCm
                    )
                }
            }
        }

        val distinct = contacts.distinctBy {
            Triple(
                (it.point.x / toleranceCm).toLong(),
                (it.point.y / toleranceCm).toLong(),
                it.status
            )
        }
        val status = when {
            unsupported > 0 -> PatternWalkingContactStatus.AMBIGUOUS
            distinct.any { it.status == PatternWalkingContactStatus.OVERLAPPING } ->
                PatternWalkingContactStatus.OVERLAPPING
            distinct.size > 1 -> PatternWalkingContactStatus.MULTIPLE_CONTACTS
            distinct.singleOrNull()?.status == PatternWalkingContactStatus.CROSSING ->
                PatternWalkingContactStatus.CROSSING
            distinct.isNotEmpty() -> PatternWalkingContactStatus.TOUCHING
            else -> PatternWalkingContactStatus.NO_CONTACT
        }
        return PatternWalkingContactResult(status, distinct, unsupported)
    }

    private fun intersectLines(
        first: PatternSegment.Line,
        second: PatternSegment.Line,
        firstIndex: Int,
        secondIndex: Int,
        tolerance: Double
    ): List<PatternWalkingContact> {
        val px = first.start.x
        val py = first.start.y
        val rx = first.end.x - px
        val ry = first.end.y - py
        val qx = second.start.x
        val qy = second.start.y
        val sx = second.end.x - qx
        val sy = second.end.y - qy
        val rLength = kotlin.math.hypot(rx, ry)
        val sLength = kotlin.math.hypot(sx, sy)
        require(rLength > tolerance && sLength > tolerance) {
            "قطعه خطی با طول صفر برای حل تماس معتبر نیست."
        }
        val qpx = qx - px
        val qpy = qy - py
        val crossRS = cross(rx, ry, sx, sy)
        val crossQPR = cross(qpx, qpy, rx, ry)
        val parallelLimit = tolerance * (rLength + sLength)

        if (kotlin.math.abs(crossRS) <= parallelLimit) {
            if (kotlin.math.abs(crossQPR) > tolerance * rLength) return emptyList()
            val rr = rx * rx + ry * ry
            val t0 = (qpx * rx + qpy * ry) / rr
            val t1 = t0 + (sx * rx + sy * ry) / rr
            val low = maxOf(0.0, minOf(t0, t1))
            val high = minOf(1.0, maxOf(t0, t1))
            val parameterTolerance = tolerance / rLength
            if (high < low - parameterTolerance) return emptyList()
            if (high - low <= parameterTolerance) {
                val t = ((low + high) / 2.0).coerceIn(0.0, 1.0)
                val point = PatternPointCm(px + t * rx, py + t * ry)
                val u = parameterOnLine(point, second)
                return listOf(PatternWalkingContact(
                    point, firstIndex, secondIndex, t, u,
                    PatternWalkingContactStatus.TOUCHING
                ))
            }
            val midpoint = (low + high) / 2.0
            val point = PatternPointCm(px + midpoint * rx, py + midpoint * ry)
            return listOf(PatternWalkingContact(
                point, firstIndex, secondIndex, midpoint, parameterOnLine(point, second),
                PatternWalkingContactStatus.OVERLAPPING
            ))
        }

        val t = cross(qpx, qpy, sx, sy) / crossRS
        val u = cross(qpx, qpy, rx, ry) / crossRS
        val tTolerance = tolerance / rLength
        val uTolerance = tolerance / sLength
        if (t < -tTolerance || t > 1.0 + tTolerance ||
            u < -uTolerance || u > 1.0 + uTolerance
        ) return emptyList()

        val boundedT = t.coerceIn(0.0, 1.0)
        val boundedU = u.coerceIn(0.0, 1.0)
        val point = PatternPointCm(px + boundedT * rx, py + boundedT * ry)
        val endpoint = boundedT <= tTolerance || boundedT >= 1.0 - tTolerance ||
            boundedU <= uTolerance || boundedU >= 1.0 - uTolerance
        return listOf(PatternWalkingContact(
            point, firstIndex, secondIndex, boundedT, boundedU,
            if (endpoint) PatternWalkingContactStatus.TOUCHING
            else PatternWalkingContactStatus.CROSSING
        ))
    }

    private fun parameterOnLine(point: PatternPointCm, line: PatternSegment.Line): Double {
        val dx = line.end.x - line.start.x
        val dy = line.end.y - line.start.y
        val denominator = dx * dx + dy * dy
        return ((point.x - line.start.x) * dx + (point.y - line.start.y) * dy) /
            denominator
    }

    private fun cross(ax: Double, ay: Double, bx: Double, by: Double): Double =
        ax * by - ay * bx
}
