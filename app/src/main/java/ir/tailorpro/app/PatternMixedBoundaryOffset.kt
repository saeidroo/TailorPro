package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Offset مرز ترکیبی با یک یا چند منحنی مکعبی و حداقل سه قطعه خطی.
 *
 * منحنی مستقیماً با sampler هندسی Offset می‌شود؛ نقاط آن هرگز دوباره
 * به Offset چندضلعی داده نمی‌شوند. اتصال منحنی به خط فقط در حالت مماس
 * هم‌جهت پذیرفته می‌شود. گوشه‌های خط-خط با تقاطع miter محدود می‌شوند.
 * زاپاس ثبت‌شده هر لبه باید با مقدار یکنواخت درخواستی برابر باشد؛
 * این API عمداً زاپاس متغیر و اتصال گوشه نامماس را حدس نمی‌زند.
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
        val offsetPaths = segments.map { segment ->
            when (segment) {
                is PatternSegment.Line -> {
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
                    sampled.points.also {
                        totalOffsetSamples += it.size
                        require(totalOffsetSamples <= offsetSampleBudget) {
                            "تعداد کل نقاط Offset شده از سقف نمونه‌برداری مرز بیشتر است."
                        }
                        require(it.all(PatternPointCm::isFinite))
                    }
                }
            }
        }

        fun tangent(segment: PatternSegment, atStart: Boolean): V = when (segment) {
            is PatternSegment.Line -> vector(segment.start, segment.end)
            is PatternSegment.CubicBezier -> if (atStart) {
                vector(segment.start, segment.control1)
            } else vector(segment.control2, segment.end)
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
            if (a is PatternSegment.CubicBezier || b is PatternSegment.CubicBezier) {
                val ta = tangent(a, false)
                val tb = tangent(b, true)
                val la = ta.length(); val lb = tb.length()
                require(la > toleranceCm && lb > toleranceCm &&
                    abs(ta.cross(tb)) <= 1e-8 * la * lb && ta.dot(tb) > 0.0) {
                    "اتصال منحنی و خط باید مماس و هم‌جهت باشد."
                }
                require(end.distanceTo(start) <= toleranceCm) {
                    "نقاط Offset در اتصال مماسی منحنی و خط منطبق نیستند."
                }
                joins += listOf(PatternPointCm((end.x + start.x) / 2.0, (end.y + start.y) / 2.0))
            } else {
                val da = vector(aPath.first(), aPath.last())
                val db = vector(bPath.first(), bPath.last())
                val denominator = da.cross(db)
                require(abs(denominator) > 1e-12 * da.length() * db.length()) {
                    "دو خط مجاور موازی یا تقریباً موازی‌اند؛ اتصال ایمن ممکن نیست."
                }
                val t = vector(end, start).cross(db) / denominator
                val intersection = point(end, da * t)
                require(intersection.isFinite()) { "تقاطع گوشه Offset معتبر نیست." }
                val turn = da.cross(db)
                val convex = turn * side > 0.0
                val previousNormal = V(side * da.y / da.length(), -side * da.x / da.length())
                val currentNormal = V(side * db.y / db.length(), -side * db.x / db.length())
                val previousPoint = point(a.end, currentNormal * 0.0 + previousNormal * allowanceCm)
                val currentPoint = point(b.start, currentNormal * allowanceCm)
                val exceedsMiterLimit =
                    intersection.distanceTo(a.end) > allowanceCm * miterLimit + toleranceCm
                val joinPoints = if (!convex) {
                    require(!exceedsMiterLimit) {
                        "گوشه مقعر با miter بیش از حد قابل Offset ایمن نیست."
                    }
                    listOf(intersection)
                } else when (joinStyle) {
                    PatternLineBoundaryOffset.JoinStyle.MITER -> {
                        require(!exceedsMiterLimit) { "اتصال miter از حد مجاز عبور می‌کند." }
                        listOf(intersection)
                    }
                    PatternLineBoundaryOffset.JoinStyle.BEVEL ->
                        listOf(previousPoint, currentPoint)
                    PatternLineBoundaryOffset.JoinStyle.ROUND ->
                        roundJoin(a.end, previousNormal, currentNormal, allowanceCm, side, maxRoundStepDegrees)
                }
                joins += joinPoints
            }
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

    /** اتصال گرد فقط برای گوشه محدب خط-خط؛ گوشه مقعر از تقاطع محدود استفاده می‌کند. */
    private fun roundJoin(
        vertex: PatternPointCm,
        previousNormal: V,
        currentNormal: V,
        radius: Double,
        orientationSign: Double,
        maxStepDegrees: Double
    ): List<PatternPointCm> {
        val start = kotlin.math.atan2(previousNormal.y, previousNormal.x)
        val end = kotlin.math.atan2(currentNormal.y, currentNormal.x)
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
            val angle = start + sweep * step / steps
            PatternPointCm(
                vertex.x + radius * kotlin.math.cos(angle),
                vertex.y + radius * kotlin.math.sin(angle)
            )
        }
    }

    private fun area(points: List<PatternPointCm>): Double {
        var twice = 0.0
        points.indices.forEach { i ->
            val a = points[i]; val b = points[(i + 1) % points.size]
            twice += a.x * b.y - b.x * a.y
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
            val eps = tolerance * maxOf(1.0, a.distanceTo(b), c.distanceTo(d))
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
