package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Keeps adaptive samples paired with their original curve parameters while
 * trimming opposite ends at successive cubic-cubic joins.
 */
internal object PatternOffsetPathTrimming {
    fun before(
        points: List<PatternPointCm>,
        parameters: List<Double>,
        joinT: Double,
        joinPoint: PatternPointCm
    ): Pair<List<PatternPointCm>, List<Double>> {
        require(points.size == parameters.size && parameters.zipWithNext().all {
            it.first < it.second
        }) { "نقاط نمونه‌برداری و پارامترهای منحنی هم‌تراز نیستند." }
        require(joinT.isFinite() && joinT in 0.0..1.0 && joinPoint.isFinite())
        val retained = points.zip(parameters).filter { it.second < joinT }
        require(retained.isNotEmpty()) { "برش انتهایی هیچ نمونه‌ای باقی نگذاشت." }
        return (retained.map { it.first } + joinPoint) to
            (retained.map { it.second } + joinT)
    }

    fun after(
        points: List<PatternPointCm>,
        parameters: List<Double>,
        joinT: Double,
        joinPoint: PatternPointCm
    ): Pair<List<PatternPointCm>, List<Double>> {
        require(points.size == parameters.size && parameters.zipWithNext().all {
            it.first < it.second
        }) { "نقاط نمونه‌برداری و پارامترهای منحنی هم‌تراز نیستند." }
        require(joinT.isFinite() && joinT in 0.0..1.0 && joinPoint.isFinite())
        val retained = points.zip(parameters).filter { it.second > joinT }
        require(retained.isNotEmpty()) { "برش ابتدایی هیچ نمونه‌ای باقی نگذاشت." }
        return (listOf(joinPoint) + retained.map { it.first }) to
            (listOf(joinT) + retained.map { it.second })
    }
}

/**
 * Offset مرز ترکیبی با یک یا چند منحنی مکعبی و حداقل سه قطعه خطی.
 *
 * منحنی مستقیماً با sampler هندسی Offset می‌شود؛ نقاط آن هرگز دوباره
 * به Offset چندضلعی داده نمی‌شوند. اتصال منحنی به خط با مماس‌های مسیر Offset
 * حل می‌شود؛ اتصال منحنی-منحنی با حل‌گر Offset و trim پارامتری مسیرها
 * مدیریت می‌شود. زاپاس ثبت‌شده هر لبه باید با مقدار یکنواخت درخواستی برابر باشد؛
 * زاپاس متغیر در این API پشتیبانی نمی‌شود.
 */
object PatternMixedBoundaryOffset {
    data class Result(
        val boundary: List<PatternPointCm>,
        val signedAreaCm2: Double,
        val maxSampledOffsetDeviationCm: Double
    )

    private data class V(val x: Double, val y: Double) {
        operator fun plus(other: V) = V(x + other.x, y + other.y)
        operator fun minus(other: V) = V(x - other.x, y - other.y)
        operator fun times(scale: Double) = V(x * scale, y * scale)
        fun length() = hypot(x, y)
        fun dot(other: V) = x * other.x + y * other.y
        fun cross(other: V) = x * other.y - y * other.x
    }

    private fun vector(a: PatternPointCm, b: PatternPointCm) = V(b.x - a.x, b.y - a.y)
    private fun point(origin: PatternPointCm, v: V) = PatternPointCm(origin.x + v.x, origin.y + v.y)

    fun offset(
        piece: PatternPieceGeometry,
        allowanceCm: Double,
        toleranceCm: Double = 0.01,
        miterLimit: Double = 8.0,
        curveToleranceCm: Double = 0.005,
        maxSubdivisionDepth: Int = 20,
        maxSegments: Int = 65536,
        joinStyle: PatternLineBoundaryOffset.JoinStyle = PatternLineBoundaryOffset.JoinStyle.MITER,
        maxRoundStepDegrees: Double = 15.0
    ): Result {
        require(allowanceCm.isFinite() && allowanceCm > 0.0)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(miterLimit.isFinite() && miterLimit >= 1.0)
        require(curveToleranceCm.isFinite() && curveToleranceCm > 0.0) {
            "تلرانس تقریب منحنی باید محدود و مثبت باشد."
        }
        require(maxSubdivisionDepth in 1..30) {
            "عمق تقسیم منحنی باید بین ۱ و ۳۰ باشد."
        }
        require(maxSegments >= 2) {
            "سقف قطعات نمونه‌برداری باید حداقل دو باشد."
        }
        require(maxRoundStepDegrees.isFinite() &&
            maxRoundStepDegrees > 0.0 && maxRoundStepDegrees <= 90.0
        ) {
            "گام زاویه‌ای اتصال گرد باید بیشتر از صفر و حداکثر ۹۰ درجه باشد."
        }
        require(piece.edges.isNotEmpty() && piece.edges.all {
            it.segments.isNotEmpty() && it.seamAllowanceCm.isFinite() &&
                abs(it.seamAllowanceCm - allowanceCm) <= toleranceCm
        }) {
            "زاپاس ثبت‌شده تمام لبه‌ها باید با زاپاس یکنواخت درخواستی برابر باشد."
        }
        val segments = piece.edges.flatMap { it.segments }
        require(segments.count { it is PatternSegment.CubicBezier } >= 1 &&
            segments.count { it is PatternSegment.Line } >= 3) {
            "مرز باید حداقل یک منحنی مکعبی و سه قطعه خطی داشته باشد."
        }
        require(segments.all { segment ->
            segment.start.isFinite() && segment.end.isFinite() &&
                (segment !is PatternSegment.CubicBezier ||
                    (segment.control1.isFinite() && segment.control2.isFinite()))
        }) {
            "مختصات نقاط انتهایی و کنترلی مرز باید محدود باشند."
        }
        segments.zipWithNext().forEach { (a, b) ->
            require(a.end.distanceTo(b.start) <= toleranceCm) { "مرز پیوسته نیست." }
        }
        require(segments.last().end.distanceTo(segments.first().start) <= toleranceCm) {
            "مرز بسته نیست."
        }

        // جهت مرز از نمونه‌های خود منحنی و خطوط محاسبه می‌شود.
        val raw = mutableListOf<PatternPointCm>()
        segments.forEach { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    require(raw.size < maxSegments) {
                        "تعداد کل نقاط نمونه‌برداری مرز از سقف مجاز بیشتر است."
                    }
                    raw += segment.start
                }
                is PatternSegment.CubicBezier -> {
                    // سقف باقی‌مانده پیش از تخصیص حافظه به sampler داده می‌شود؛
                    // کنترل پس از تولید به‌تنهایی جلوی نمونه‌برداری بیش‌ازحد را نمی‌گیرد.
                    val remainingRawPoints = maxSegments - raw.size
                    require(remainingRawPoints >= 1) {
                        "بودجه نمونه‌برداری مرز پیش از پردازش منحنی تمام شده است."
                    }
                    val samples = PatternCubicOffsetSampler.flatten(
                        segment, 0.0, side = 1.0, toleranceCm = curveToleranceCm,
                        maxDepth = maxSubdivisionDepth, maxSegments = remainingRawPoints + 1
                    )
                    raw += samples.points.dropLast(1)
                }
            }
        }
        require(raw.size >= 4 && raw.size <= maxSegments) {
            "تعداد کل نقاط نمونه‌برداری مرز خارج از محدوده مجاز است."
        }
        validateSimple(raw, toleranceCm)
        val area = area(raw)
        require(area.isFinite() && abs(area) > toleranceCm * toleranceCm) {
            "مساحت علامت‌دار مرز برای تعیین بیرون معتبر نیست."
        }
        val side = if (area > 0.0) 1.0 else -1.0

        var maxDeviation = 0.0
        var totalOffsetSamples = 0
        val offsetSampleBudget = maxSegments + segments.count {
            it is PatternSegment.CubicBezier
        }
        val offsetParameters = ArrayList<List<Double>>(segments.size)
        val offsetPaths = segments.map { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    offsetParameters += listOf(0.0, 1.0)
                    val d = vector(segment.start, segment.end)
                    val length = d.length()
                    require(length.isFinite() && length > toleranceCm) { "قطعه خطی طول معتبر ندارد." }
                    val n = V(side * d.y / length, -side * d.x / length) * allowanceCm
                    listOf(point(segment.start, n), point(segment.end, n))
                }
                is PatternSegment.CubicBezier -> {
                    val remainingOffsetSamples = offsetSampleBudget - totalOffsetSamples
                    require(remainingOffsetSamples >= 2) {
                        "بودجه نمونه‌برداری Offset پیش از پردازش منحنی تمام شده است."
                    }
                    val sampled = PatternLineBoundaryOffset.offsetCubicBoundaryEdge(
                        segment, allowanceCm, area, curveToleranceCm,
                        maxSubdivisionDepth, remainingOffsetSamples
                    )
                    require(sampled.points.size in 2..remainingOffsetSamples)
                    maxDeviation = maxOf(maxDeviation, sampled.maxSampledOffsetDeviationCm)
                    offsetParameters += sampled.parameters
                    sampled.points.also {
                        totalOffsetSamples += it.size
                        require(totalOffsetSamples <= offsetSampleBudget) {
                            "تعداد کل نقاط Offset شده از سقف نمونه‌برداری مرز بیشتر است."
                        }
                        require(it.all(PatternPointCm::isFinite))
                    }
                }
            }
        }.toMutableList()

        // مشتق تحلیلی Offset منحنی در ابتدا و انتها؛ جهت اتصال دیگر از وتر
        // نمونه‌برداری‌شده تخمین زده نمی‌شود. Offset یک منحنی r(t) برابر
        // r(t) + allowance * side * (dy, -dx) / |r'(t)| است.
        fun endpointDirection(segment: PatternSegment, atEnd: Boolean): V {
            if (segment is PatternSegment.Line) {
                val direction = vector(segment.start, segment.end)
                require(direction.length().isFinite() && direction.length() > toleranceCm) {
                    "جهت قطعه خطی در گوشه معتبر نیست."
                }
                return direction
            }
            require(segment is PatternSegment.CubicBezier)
            val offsetDerivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                segment, allowanceCm, side, if (atEnd) 1.0 else 0.0
            )
            val direction = V(offsetDerivative.first, offsetDerivative.second)
            require(direction.length().isFinite() && direction.length() > toleranceCm) {
                "مشتق مسیر Offset منحنی در نقطه اتصال صفر یا نامعتبر است."
            }
            return direction
        }

        val joins = ArrayList<List<PatternPointCm>>(segments.size)
        for (i in segments.indices) {
            val next = (i + 1) % segments.size
            val a = segments[i]
            val b = segments[next]
            val aPath = offsetPaths[i]
            val bPath = offsetPaths[next]
            val end = aPath.last()
            val start = bPath.first()
            val originalVertex = a.end
            if (a is PatternSegment.CubicBezier && b is PatternSegment.CubicBezier) {
                val intersection = PatternCubicOffsetJoinSolver.solveCandidates(
                    a, b,
                    allowanceCm = allowanceCm,
                    firstSide = side,
                    secondSide = side,
                    initialFirstT = 1.0,
                    initialSecondT = 0.0,
                    toleranceCm = minOf(toleranceCm, 1e-7)
                ).firstOrNull { candidate ->
                    val retainedFirst = offsetParameters[i].count { it < candidate.firstT }
                    val retainedSecond = offsetParameters[next].count { it > candidate.secondT }
                    // At least one original adaptive sample must remain on
                    // each side; the exact shared join supplies the other endpoint.
                    retainedFirst >= 1 && retainedSecond >= 1
                } ?: throw IllegalArgumentException(
                    "هیچ تقاطع Offset برای برش امنِ هر دو منحنی نمونه کافی باقی نمی‌گذارد."
                )
                // انتهای trim باید روی منحنی Offset تحلیلی قرار بگیرد؛
                // افزودن صرفِ نقطه میانی solver می‌تواند یک chord کوتاه بسازد.
                val firstExact = PatternCubicOffsetSampler.offsetPointAt(
                    a, allowanceCm, side, intersection.firstT
                )
                val secondExact = PatternCubicOffsetSampler.offsetPointAt(
                    b, allowanceCm, side, intersection.secondT
                )
                require(firstExact.isFinite() && secondExact.isFinite()) {
                    "نقطه دقیق برش منحنی Offset معتبر نیست."
                }
                require(firstExact.distanceTo(secondExact) <= toleranceCm) {
                    "دو انتهای دقیق Offset در محدوده تلرانس اتصال به هم نمی‌رسند؛ برش ایمن ممکن نیست."
                }
                // یک نقطه مشترک برای حذف شکاف/وتر اتصال انتخاب می‌شود؛
                // اختلاف آن با انتهای منحنی دوم قبلاً با تلرانس کنترل شده است.
                val sharedJoin = firstExact
                // Keep each adaptive point paired with its original curve parameter.
                // A previous join may already have trimmed either end of these paths;
                // filtering against the original, untrimmed parameter list silently
                // misaligns points and parameters at a second cubic-cubic join.
                require(aPath.size == offsetParameters[i].size &&
                    bPath.size == offsetParameters[next].size
                ) {
                    "هم‌ترازی نقاط نمونه‌برداری‌شده و پارامترهای منحنی از بین رفته است."
                }
                val firstTrimmed = PatternOffsetPathTrimming.before(
                    aPath, offsetParameters[i], intersection.firstT, sharedJoin
                )
                val secondTrimmed = PatternOffsetPathTrimming.after(
                    bPath, offsetParameters[next], intersection.secondT, sharedJoin
                )
                require(firstTrimmed.first.size >= 2 && secondTrimmed.first.size >= 2) {
                    "تقاطع دو Offset به‌اندازه کافی از ابتدا و انتهای منحنی فاصله ندارد؛ برش ایمن نیست."
                }
                offsetPaths[i] = firstTrimmed.first
                offsetParameters[i] = firstTrimmed.second
                offsetPaths[next] = secondTrimmed.first
                offsetParameters[next] = secondTrimmed.second
                require(offsetPaths[i].size == offsetParameters[i].size &&
                    offsetPaths[next].size == offsetParameters[next].size
                ) {
                    "برش Offset، هم‌ترازی نقاط و پارامترها را حفظ نکرد."
                }
                joins += listOf(sharedJoin)
                continue
            }
            val da = endpointDirection(a, atEnd = true)
            val db = endpointDirection(b, atEnd = false)
            val denominator = da.cross(db)
            val parallelTolerance = 1e-12 * da.length() * db.length()
            val joinPoints = if (abs(denominator) <= parallelTolerance) {
                // در اتصال مماسی هم‌جهت، دو Offset باید به یک نقطه برسند؛
                // تقاطع دو خط موازی وجود ندارد و ساختن miter در اینجا اشتباه است.
                require(da.dot(db) > 0.0 && end.distanceTo(start) <= toleranceCm) {
                    "مماس‌های موازی در اتصال به هم نمی‌رسند؛ اتصال ایمن ممکن نیست."
                }
                listOf(PatternPointCm((end.x + start.x) / 2.0, (end.y + start.y) / 2.0))
            } else {
                val t = vector(end, start).cross(db) / denominator
                val intersection = point(end, da * t)
                require(intersection.isFinite()) { "تقاطع گوشه Offset معتبر نیست." }
                val turn = da.cross(db)
                val convex = turn * side > 0.0
                val exceedsMiterLimit =
                    intersection.distanceTo(originalVertex) > allowanceCm * miterLimit + toleranceCm
                if (!convex) {
                    require(!exceedsMiterLimit) {
                        "گوشه مقعر با miter بیش از حد قابل Offset ایمن نیست."
                    }
                    listOf(intersection)
                } else when (joinStyle) {
                    PatternLineBoundaryOffset.JoinStyle.MITER -> {
                        require(!exceedsMiterLimit) { "اتصال miter از حد مجاز عبور می‌کند." }
                        listOf(intersection)
                    }
                    PatternLineBoundaryOffset.JoinStyle.BEVEL -> listOf(end, start)
                    PatternLineBoundaryOffset.JoinStyle.ROUND ->
                        roundJoin(originalVertex, allowanceCm, side,
                            maxRoundStepDegrees, end, start)
                }
            }
            joins += joinPoints
        }

        val output = ArrayList<PatternPointCm>()
        output.addAll(joins.last())
        offsetPaths.forEachIndexed { index, path ->
            output.addAll(path.drop(1))
            output.addAll(joins[index])
        }
        // حذف نقاط متوالی تکراری بدون تغییر ترتیب مرز
        val compact = output.fold(mutableListOf<PatternPointCm>()) { acc, p ->
            if (acc.isEmpty() || acc.last().distanceTo(p) > toleranceCm * 0.1) acc += p
            acc
        }
        require(compact.size >= 3 && compact.all(PatternPointCm::isFinite))
        validateSimple(compact, toleranceCm)
        val resultArea = area(compact)
        require(resultArea.isFinite() && abs(resultArea) > toleranceCm * toleranceCm &&
            resultArea * area > 0.0) {
            "مرز Offset شده مساحت معتبر یا جهت اولیه را حفظ نکرده است."
        }
        return Result(compact + compact.first(), resultArea, maxDeviation)
    }

    /** قوس گرد با شعاع واقعی زاپاس و شعاع‌های استخراج‌شده از نقاط انتهایی Offset. */
    private fun roundJoin(
        vertex: PatternPointCm,
        radius: Double,
        orientationSign: Double,
        maxStepDegrees: Double,
        exactStart: PatternPointCm,
        exactEnd: PatternPointCm
    ): List<PatternPointCm> {
        val startVector = vector(vertex, exactStart)
        val endVector = vector(vertex, exactEnd)
        val startRadius = startVector.length()
        val endRadius = endVector.length()
        val radialTolerance = maxOf(1e-8, radius * 1e-6)
        require(abs(startRadius - radius) <= radialTolerance &&
            abs(endRadius - radius) <= radialTolerance) {
            "نقاط اتصال برای قوس گرد روی شعاع زاپاس قرار ندارند."
        }
        val start = kotlin.math.atan2(startVector.y, startVector.x)
        val end = kotlin.math.atan2(endVector.y, endVector.x)
        var sweep = end - start
        if (orientationSign > 0.0) {
            while (sweep <= 0.0) sweep += 2.0 * Math.PI
        } else {
            while (sweep >= 0.0) sweep -= 2.0 * Math.PI
        }
        val steps = maxOf(1, kotlin.math.ceil(
            abs(sweep) / Math.toRadians(maxStepDegrees)
        ).toInt())
        return (0..steps).map { step ->
            when (step) {
                0 -> exactStart
                steps -> exactEnd
                else -> {
                    val angle = start + sweep * step / steps
                    PatternPointCm(
                        vertex.x + radius * kotlin.math.cos(angle),
                        vertex.y + radius * kotlin.math.sin(angle)
                    )
                }
            }
        }
    }

    private fun area(points: List<PatternPointCm>): Double {
        // Translate to a local origin before the shoelace sum. Using absolute
        // coordinates causes catastrophic cancellation for small pieces placed
        // far from (0, 0), even though their geometry is otherwise well-scaled.
        val origin = points.first()
        var twice = 0.0
        var compensation = 0.0
        points.indices.forEach { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val ax = a.x - origin.x
            val ay = a.y - origin.y
            val bx = b.x - origin.x
            val by = b.y - origin.y
            val term = ax * by - bx * ay
            // Kahan compensated summation limits loss of small edge
            // contributions when a flattened curve contains many samples.
            val corrected = term - compensation
            val next = twice + corrected
            compensation = (next - twice) - corrected
            twice = next
        }
        return twice / 2.0
    }

    private fun validateSimple(points: List<PatternPointCm>, tolerance: Double) {
        fun orient(a: PatternPointCm, b: PatternPointCm, c: PatternPointCm) =
            (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        fun on(a: PatternPointCm, b: PatternPointCm, p: PatternPointCm) =
            p.x >= minOf(a.x, b.x) - tolerance && p.x <= maxOf(a.x, b.x) + tolerance &&
                p.y >= minOf(a.y, b.y) - tolerance && p.y <= maxOf(a.y, b.y) + tolerance
        for (i in points.indices) for (j in i + 1 until points.size) {
            if (j == i + 1 || (i == 0 && j == points.lastIndex)) continue
            val a = points[i]; val b = points[(i + 1) % points.size]
            val c = points[j]; val d = points[(j + 1) % points.size]
            // `orient` has squared-length units, so its tolerance must scale
            // with an edge length. A unit-sized floor breaks tiny garment pieces.
            val eps = tolerance * maxOf(tolerance, a.distanceTo(b), c.distanceTo(d))
            val o1 = orient(a, b, c); val o2 = orient(a, b, d)
            val o3 = orient(c, d, a); val o4 = orient(c, d, b)
            val crosses = ((o1 > eps && o2 < -eps) || (o1 < -eps && o2 > eps)) &&
                ((o3 > eps && o4 < -eps) || (o3 < -eps && o4 > eps))
            val touches = (abs(o1) <= eps && on(a, b, c)) ||
                (abs(o2) <= eps && on(a, b, d)) ||
                (abs(o3) <= eps && on(c, d, a)) ||
                (abs(o4) <= eps && on(c, d, b))
            require(!crosses && !touches) { "مرز Offset شده خودتقاطع دارد." }
        }
    }
}
