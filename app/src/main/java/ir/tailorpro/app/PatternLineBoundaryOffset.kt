package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * تولید زاپاس یکنواخت برای مرزهای خطی و Bézier مکعبی.
 *
 * منحنی‌ها با تقسیم تطبیقی de Casteljau به چندخطی تقریب زده می‌شوند؛
 * کران تختی هر قطعه باید از curveToleranceCm کمتر باشد. زاپاس متغیر
 * زاپاس متغیر لبه‌ای پشتیبانی نمی‌شود؛ گوشه محدب در صورت عبور از حد miter به bevel تبدیل می‌شود.
 */
object PatternLineBoundaryOffset {
    /** روش اتصال گوشه‌های محدب در مرز Offset شده. */
    enum class JoinStyle { MITER, BEVEL, ROUND }

    data class Result(
        val boundary: List<PatternPointCm>,
        val signedAreaCm2: Double,
        val allowanceCm: Double,
        val maxCurveApproximationErrorCm: Double = 0.0
    )

    private data class Vector(val x: Double, val y: Double)

    fun offset(
        piece: PatternPieceGeometry,
        allowanceCm: Double,
        miterLimit: Double = 8.0,
        toleranceCm: Double = 1e-8,
        curveToleranceCm: Double = 0.02,
        maxSubdivisionDepth: Int = 18,
        maxApproximationSegments: Int = 65536,
        maxTangentTurnDegrees: Double = 7.5,
        joinStyle: JoinStyle = JoinStyle.MITER,
        maxRoundStepDegrees: Double = 15.0
    ): Result {
        require(allowanceCm.isFinite() && allowanceCm > 0.0) {
            "مقدار زاپاس باید محدود و مثبت باشد."
        }
        require(miterLimit.isFinite() && miterLimit >= 1.0) {
            "حد مجاز گوشه باید حداقل یک باشد."
        }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس هندسی باید محدود و مثبت باشد."
        }
        require(curveToleranceCm.isFinite() && curveToleranceCm > 0.0) {
            "تلرانس تقریب منحنی باید محدود و مثبت باشد."
        }
        require(maxSubdivisionDepth in 1..30) { "عمق تقسیم منحنی باید بین ۱ و ۳۰ باشد." }
        require(maxApproximationSegments >= 3) {
            "سقف قطعات تقریب باید حداقل سه قطعه باشد."
        }
        require(maxTangentTurnDegrees.isFinite() &&
            maxTangentTurnDegrees > 0.0 && maxTangentTurnDegrees <= 90.0
        ) {
            "حداکثر تغییر جهت مماس باید بیشتر از صفر و حداکثر ۹۰ درجه باشد."
        }
        require(maxRoundStepDegrees.isFinite() &&
            maxRoundStepDegrees > 0.0 && maxRoundStepDegrees <= 90.0
        ) {
            "گام زاویه‌ای اتصال گرد باید بیشتر از صفر و حداکثر ۹۰ درجه باشد."
        }
        require(piece.edges.isNotEmpty() && piece.edges.all { it.segments.isNotEmpty() }) {
            "مرز قطعه خالی است."
        }

        val flattened = flattenBoundary(
            piece, curveToleranceCm, maxSubdivisionDepth, maxApproximationSegments,
            maxTangentTurnDegrees, toleranceCm
        )
        val lines = flattened.first
        lines.zipWithNext().forEach { (a, b) ->
            require(a.end.distanceTo(b.start) <= toleranceCm) {
                "مرز قطعه پیوسته نیست."
            }
        }
        require(lines.last().end.distanceTo(lines.first().start) <= toleranceCm) {
            "مرز قطعه بسته نیست."
        }

        val vertices = lines.map { it.start }
        require(vertices.size >= 3 && vertices.all { it.isFinite() }) {
            "مرز باید حداقل سه رأس محدود و معتبر داشته باشد."
        }
        // ورودی نیز باید ساده باشد؛ مساحت غیرصفر به‌تنهایی خودتقاطع را رد نمی‌کند.
        validateSimpleBoundary(vertices, toleranceCm)
        val area = signedPolygonArea(vertices)
        require(abs(area) > toleranceCm * toleranceCm) {
            "مساحت مرز برای تعیین سمت بیرونی کافی نیست."
        }

        val directions = ArrayList<Vector>(vertices.size)
        val outwardNormals = ArrayList<Vector>(vertices.size)
        for (index in vertices.indices) {
            val start = vertices[index]
            val end = vertices[(index + 1) % vertices.size]
            val dx = end.x - start.x
            val dy = end.y - start.y
            val length = hypot(dx, dy)
            require(length.isFinite() && length > toleranceCm) {
                "لبه مرز طول صفر یا کمتر از تلرانس دارد."
            }
            directions += Vector(dx / length, dy / length)
            // For CCW boundaries the exterior is to the right; reverse for CW.
            val sign = if (area > 0.0) 1.0 else -1.0
            outwardNormals += Vector(sign * dy / length, -sign * dx / length)
        }

        val result = ArrayList<PatternPointCm>(vertices.size)
        for (index in vertices.indices) {
            val previous = (index - 1 + vertices.size) % vertices.size
            val vertex = vertices[index]
            val previousDirection = directions[previous]
            val currentDirection = directions[index]
            val previousNormal = outwardNormals[previous]
            val currentNormal = outwardNormals[index]
            val cross = cross(previousDirection, currentDirection)
            // cross حاصل‌ضرب دو بردار واحد است؛ آستانه آن بی‌بُعد است.
            val parallelTolerance = 1e-12

            if (abs(cross) <= parallelTolerance) {
                val alignment = dot(previousDirection, currentDirection)
                require(alignment > 0.0) {
                    "گوشه برگشتی یا نوک تیز قابل Offset ایمن نیست."
                }
                result += PatternPointCm(
                    vertex.x + allowanceCm * (previousNormal.x + currentNormal.x) / 2.0,
                    vertex.y + allowanceCm * (previousNormal.y + currentNormal.y) / 2.0
                )
            } else {
                val previousPoint = PatternPointCm(
                    vertex.x + allowanceCm * previousNormal.x,
                    vertex.y + allowanceCm * previousNormal.y
                )
                val currentPoint = PatternPointCm(
                    vertex.x + allowanceCm * currentNormal.x,
                    vertex.y + allowanceCm * currentNormal.y
                )
                val delta = Vector(
                    currentPoint.x - previousPoint.x,
                    currentPoint.y - previousPoint.y
                )
                val parameter = cross(delta, currentDirection) / cross(previousDirection, currentDirection)
                val intersection = PatternPointCm(
                    previousPoint.x + parameter * previousDirection.x,
                    previousPoint.y + parameter * previousDirection.y
                )
                require(intersection.isFinite()) { "گوشه Offset خارج از محدوده عددی است." }
                val exceedsMiterLimit =
                    intersection.distanceTo(vertex) > allowanceCm * miterLimit + toleranceCm
                val orientationSign = if (area > 0.0) 1.0 else -1.0
                val convex = cross * orientationSign > 0.0
                if (convex) {
                    when (joinStyle) {
                        JoinStyle.MITER -> {
                            if (exceedsMiterLimit) {
                                result += previousPoint
                                result += currentPoint
                            } else result += intersection
                        }
                        JoinStyle.BEVEL -> {
                            result += previousPoint
                            result += currentPoint
                        }
                        JoinStyle.ROUND -> appendRoundJoin(
                            result, vertex, previousNormal, currentNormal,
                            allowanceCm, orientationSign, maxRoundStepDegrees
                        )
                    }
                } else {
                    require(!exceedsMiterLimit) {
                        "گوشه مقعر با miter بیش از حد قابل Offset ایمن نیست."
                    }
                    result += intersection
                }
            }
        }

        require(result.all { it.isFinite() }) { "مرز Offset شده مختصات نامعتبر دارد." }
        validateSimpleBoundary(result, toleranceCm)
        val closed = result + result.first()
        val outputArea = signedPolygonArea(result)
        require(outputArea.isFinite() && abs(outputArea) > toleranceCm * toleranceCm) {
            "مساحت مرز Offset شده معتبر نیست."
        }
        // Offset بیرونی نباید جهت دور زدن مرز را وارونه کند؛ وارونگی نشانه
        // فروپاشی یا عبور هندسه از خودش است، حتی اگر تقاطع ساده‌ای پیدا نشود.
        require(outputArea * area > 0.0) {
            "مرز Offset شده جهت خود را از دست داده یا وارونه شده است."
        }
        return Result(
            boundary = closed,
            signedAreaCm2 = outputArea,
            allowanceCm = allowanceCm,
            maxCurveApproximationErrorCm = flattened.second
        )
    }

    /**
     * مسیر مستقل Offset واقعی یک منحنی مکعبی.
     *
     * این API خروجی چندنقطه‌ای Offset شده را می‌دهد و نباید نقاط آن دوباره
     * به offset چندضلعی سپرده شوند. اتصال به مرز بسته و گوشه‌ها در API جداگانه
     * انجام می‌شود؛ این تابع عمداً آن اتصال را حدس نمی‌زند.
     */
    internal fun offsetCubicCurve(
        curve: PatternSegment.CubicBezier,
        allowanceCm: Double,
        side: Double = 1.0,
        toleranceCm: Double = 0.01,
        maxSubdivisionDepth: Int = 20,
        maxSegments: Int = 65536,
        maxTangentTurnDegrees: Double = 5.0
    ): PatternCubicOffsetSampler.Result {
        require(allowanceCm.isFinite() && allowanceCm >= 0.0) {
            "زاپاس منحنی باید محدود و نامنفی باشد."
        }
        return PatternCubicOffsetSampler.flatten(
            curve = curve,
            allowanceCm = allowanceCm,
            side = side,
            toleranceCm = toleranceCm,
            maxDepth = maxSubdivisionDepth,
            maxSegments = maxSegments,
            maxTangentTurnDegrees = maxTangentTurnDegrees
        )
    }

    /**
     * Offset یک لبه مکعبی در سمت بیرونی مرز بسته، با اتکا به جهت مساحت مرز.
     *
     * این تابع فقط قطعه منحنی را نمونه‌برداری می‌کند؛ اتصال ابتدا و انتهای آن
     * به لبه‌های مجاور و ساخت مرز بسته عمداً در این API انجام نمی‌شود.
     * برای مرز پادساعت‌گرد نرمال راست و برای مرز ساعت‌گرد نرمال چپ بیرونی است.
     */
    internal fun offsetCubicBoundaryEdge(
        curve: PatternSegment.CubicBezier,
        allowanceCm: Double,
        boundarySignedAreaCm2: Double,
        toleranceCm: Double = 0.01,
        maxSubdivisionDepth: Int = 20,
        maxSegments: Int = 65536,
        maxTangentTurnDegrees: Double = 5.0
    ): PatternCubicOffsetSampler.Result {
        require(boundarySignedAreaCm2.isFinite() && boundarySignedAreaCm2 != 0.0) {
            "مساحت علامت‌دار مرز باید محدود و غیرصفر باشد تا سمت بیرونی تعیین شود."
        }
        return offsetCubicCurve(
            curve = curve,
            allowanceCm = allowanceCm,
            side = if (boundarySignedAreaCm2 > 0.0) 1.0 else -1.0,
            toleranceCm = toleranceCm,
            maxSubdivisionDepth = maxSubdivisionDepth,
            maxSegments = maxSegments,
            maxTangentTurnDegrees = maxTangentTurnDegrees
        )
    }

    /**
     * مشتق منحنی مکعبی یک چندجمله‌ای درجه‌دو است. ریشه‌های هر دو مؤلفه
     * بررسی می‌شوند تا نقطه‌ای با بردار مماس صفر یا نزدیک صفر رد شود.
     */
    /** اتصال گرد گوشه محدب با قوس دایره‌ای حول رأس اصلی. */
    private fun appendRoundJoin(
        output: MutableList<PatternPointCm>,
        vertex: PatternPointCm,
        previousNormal: Vector,
        currentNormal: Vector,
        radius: Double,
        orientationSign: Double,
        maxStepDegrees: Double
    ) {
        val start = atan2(previousNormal.y, previousNormal.x)
        val end = atan2(currentNormal.y, currentNormal.x)
        var sweep = end - start
        if (orientationSign > 0.0) {
            while (sweep <= 0.0) sweep += 2.0 * PI
        } else {
            while (sweep >= 0.0) sweep -= 2.0 * PI
        }
        val steps = maxOf(1, ceil(abs(sweep) / Math.toRadians(maxStepDegrees)).toInt())
        for (step in 0..steps) {
            val angle = start + sweep * step / steps
            output += PatternPointCm(
                vertex.x + radius * cos(angle),
                vertex.y + radius * sin(angle)
            )
        }
    }

    internal fun hasRegularTangent(
        curve: PatternSegment.CubicBezier,
        toleranceCm: Double
    ): Boolean {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val p0 = curve.start
        val p1 = curve.control1
        val p2 = curve.control2
        val p3 = curve.end
        require(listOf(p0, p1, p2, p3).all(PatternPointCm::isFinite))
        val ax = -p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x
        val bx = 3.0 * p0.x - 6.0 * p1.x + 3.0 * p2.x
        val cx = -3.0 * p0.x + 3.0 * p1.x
        val ay = -p0.y + 3.0 * p1.y - 3.0 * p2.y + p3.y
        val by = 3.0 * p0.y - 6.0 * p1.y + 3.0 * p2.y
        val cy = -3.0 * p0.y + 3.0 * p1.y
        require(listOf(ax, bx, cx, ay, by, cy).all { it.isFinite() }) {
            "ضرایب مشتق منحنی از محدوده عددی خارج شده‌اند."
        }
        val scale = maxOf(p0.distanceTo(p1), p1.distanceTo(p2), p2.distanceTo(p3), toleranceCm)
        val threshold = maxOf(toleranceCm, scale * 1e-12)
        fun roots(a: Double, b: Double, c: Double): List<Double> {
            // Normalize first: an absolute epsilon based on max(1, coefficients)
            // incorrectly erased every derivative polynomial on tiny patterns.
            val coefficientScale = maxOf(abs(a), abs(b), abs(c))
            if (coefficientScale == 0.0) return emptyList()
            val aa = a / coefficientScale
            val bb = b / coefficientScale
            val cc = c / coefficientScale
            val epsilon = 1e-14
            if (abs(aa) <= epsilon) {
                if (abs(bb) <= epsilon) return emptyList()
                return listOf(-cc / bb)
            }
            val discriminant = bb * bb - 4.0 * aa * cc
            if (discriminant < 0.0) return emptyList()
            val squareRoot = kotlin.math.sqrt(discriminant)
            // Stable quadratic formula avoids cancellation for roots of
            // very different magnitudes.
            val q = -0.5 * (bb + if (bb >= 0.0) squareRoot else -squareRoot)
            if (q == 0.0) return listOf(-bb / (2.0 * aa))
            return listOf(q / aa, cc / q)
        }
        val candidates = (listOf(0.0, 1.0) + roots(3.0 * ax, 2.0 * bx, cx) +
            roots(3.0 * ay, 2.0 * by, cy)).filter { it in 0.0..1.0 }.distinct()
        return candidates.none { t ->
            val dx = 3.0 * ax * t * t + 2.0 * bx * t + cx
            val dy = 3.0 * ay * t * t + 2.0 * by * t + cy
            hypot(dx, dy) <= threshold
        }
    }

    /**
     * تقریب تطبیقی منحنی با تقسیم de Casteljau.
     * علاوه بر تختی، چرخش اضلاع چندضلعی کنترل نیز محدود می‌شود تا منحنی‌های
     * کم‌انحنا اما دارای تغییر جهت مماس محسوس، بیش از حد درشت نمونه‌برداری نشوند.
     * این معیار کیفیت نمونه‌برداری Offset را بهتر می‌کند، اما به‌تنهایی کران خطای
     * نهایی منحنی Offset شده محسوب نمی‌شود.
     */
    private fun flattenBoundary(
        piece: PatternPieceGeometry,
        curveToleranceCm: Double,
        maxDepth: Int,
        maxSegments: Int,
        maxTangentTurnDegrees: Double,
        tangentToleranceCm: Double
    ): Pair<List<PatternSegment.Line>, Double> {
        val output = ArrayList<PatternSegment.Line>()
        var maximumError = 0.0

        fun appendLine(line: PatternSegment.Line) {
            require(output.size < maxSegments) {
                "تعداد قطعات تقریب از سقف ایمنی تعیین‌شده عبور کرد."
            }
            require(line.start.isFinite() && line.end.isFinite()) { "مختصات خط مرزی معتبر نیست." }
            output += line
        }

        fun split(curve: PatternSegment.CubicBezier, depth: Int) {
            val flatness = maxOf(
                distanceToSegment(curve.control1, curve.start, curve.end),
                distanceToSegment(curve.control2, curve.start, curve.end)
            )
            require(flatness.isFinite()) { "خطای تقریب منحنی معتبر نیست." }
            val tangentTurn = controlPolygonMaxTurnDegrees(curve)
            if (flatness <= curveToleranceCm && tangentTurn <= maxTangentTurnDegrees) {
                appendLine(PatternSegment.Line(curve.start, curve.end))
                maximumError = maxOf(maximumError, flatness)
                return
            }
            require(depth < maxDepth) {
                "تقریب منحنی در عمق مجاز به تلرانس نرسید."
            }

            val p01 = midpoint(curve.start, curve.control1)
            val p12 = midpoint(curve.control1, curve.control2)
            val p23 = midpoint(curve.control2, curve.end)
            val p012 = midpoint(p01, p12)
            val p123 = midpoint(p12, p23)
            val center = midpoint(p012, p123)
            split(PatternSegment.CubicBezier(curve.start, p01, p012, center), depth + 1)
            split(PatternSegment.CubicBezier(center, p123, p23, curve.end), depth + 1)
        }

        piece.edges.flatMap { it.segments }.forEach { segment ->
            when (segment) {
                is PatternSegment.Line -> appendLine(segment)
                is PatternSegment.CubicBezier -> {
                    require(segment.control1.isFinite() && segment.control2.isFinite()) {
                        "نقاط کنترل منحنی معتبر نیستند."
                    }
                    require(hasRegularTangent(segment, tangentToleranceCm)) {
                        "منحنی در نقطه‌ای مشتق صفر دارد؛ Offset در نزدیکی cusp ایمن نیست."
                    }
                    split(segment, 0)
                }
            }
        }
        return output to maximumError
    }

    /**
     * بیشترین چرخش بین اضلاع متوالی چندضلعی کنترل منحنی، بر حسب درجه.
     * ضلع کنترل تقریباً صفر باعث تقسیم بیشتر می‌شود، نه پذیرش نمونه درشت.
     */
    private fun controlPolygonMaxTurnDegrees(curve: PatternSegment.CubicBezier): Double {
        val points = listOf(curve.start, curve.control1, curve.control2, curve.end)
        var maximum = 0.0
        for (index in 0..1) {
            val first = Vector(
                points[index + 1].x - points[index].x,
                points[index + 1].y - points[index].y
            )
            val second = Vector(
                points[index + 2].x - points[index + 1].x,
                points[index + 2].y - points[index + 1].y
            )
            val firstLength = hypot(first.x, first.y)
            val secondLength = hypot(second.x, second.y)
            if (firstLength <= 1e-14 || secondLength <= 1e-14) return Double.POSITIVE_INFINITY
            val sine = abs(cross(first, second)) / (firstLength * secondLength)
            val cosine = (dot(first, second) / (firstLength * secondLength)).coerceIn(-1.0, 1.0)
            val angle = Math.toDegrees(kotlin.math.atan2(sine, cosine))
            maximum = maxOf(maximum, angle)
        }
        return maximum
    }

    private fun midpoint(a: PatternPointCm, b: PatternPointCm) =
        PatternPointCm((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)

    private fun distanceToSegment(
        point: PatternPointCm,
        start: PatternPointCm,
        end: PatternPointCm
    ): Double {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0.0) return point.distanceTo(start)
        val t = (((point.x - start.x) * dx + (point.y - start.y) * dy) /
            lengthSquared).coerceIn(0.0, 1.0)
        val projection = PatternPointCm(start.x + t * dx, start.y + t * dy)
        return point.distanceTo(projection)
    }

    private fun validateSimpleBoundary(points: List<PatternPointCm>, tolerance: Double) {
        val count = points.size
        for (i in 0 until count) {
            val a = points[i]
            val b = points[(i + 1) % count]
            for (j in i + 1 until count) {
                if (j == i || j == (i + 1) % count || (j + 1) % count == i) continue
                val c = points[j]
                val d = points[(j + 1) % count]
                require(!segmentsIntersect(a, b, c, d, tolerance)) {
                    "مرز Offset شده دارای تقاطع خودکار است."
                }
            }
        }
    }

    private fun segmentsIntersect(
        a: PatternPointCm, b: PatternPointCm,
        c: PatternPointCm, d: PatternPointCm,
        epsilon: Double
    ): Boolean {
        // orient واحد cm² دارد؛ تلرانس زاویه‌ای را با طول قطعه مقیاس می‌کنیم.
        val orientationTolerance = epsilon * maxOf(
            1.0, a.distanceTo(b), c.distanceTo(d)
        )
        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)
        if (((o1 > orientationTolerance && o2 < -orientationTolerance) ||
                (o1 < -orientationTolerance && o2 > orientationTolerance)) &&
            ((o3 > orientationTolerance && o4 < -orientationTolerance) ||
                (o3 < -orientationTolerance && o4 > orientationTolerance))) return true
        return (abs(o1) <= orientationTolerance && onSegment(a, b, c, epsilon)) ||
            (abs(o2) <= orientationTolerance && onSegment(a, b, d, epsilon)) ||
            (abs(o3) <= orientationTolerance && onSegment(c, d, a, epsilon)) ||
            (abs(o4) <= orientationTolerance && onSegment(c, d, b, epsilon))
    }

    private fun orient(a: PatternPointCm, b: PatternPointCm, c: PatternPointCm): Double =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun onSegment(a: PatternPointCm, b: PatternPointCm, p: PatternPointCm, epsilon: Double): Boolean =
        p.x >= minOf(a.x, b.x) - epsilon && p.x <= maxOf(a.x, b.x) + epsilon &&
            p.y >= minOf(a.y, b.y) - epsilon && p.y <= maxOf(a.y, b.y) + epsilon

    private fun cross(a: Vector, b: Vector): Double = a.x * b.y - a.y * b.x
    private fun dot(a: Vector, b: Vector): Double = a.x * b.x + a.y * b.y

    private fun signedPolygonArea(points: List<PatternPointCm>): Double {
        var twice = 0.0
        points.indices.forEach { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            twice += a.x * b.y - b.x * a.y
        }
        return twice / 2.0
    }
}
