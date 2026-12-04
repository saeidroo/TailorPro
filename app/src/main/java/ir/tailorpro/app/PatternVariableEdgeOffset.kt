package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * زاپاس متغیر لبه‌ای برای مرزهای خطی و Bézier مکعبی.
 *
 * منحنی‌ها ابتدا با تقریب تطبیقی de Casteljau چندخطی می‌شوند؛ سپس مقدار
 * زاپاس همان لبه به تمام قطعات آن اعمال می‌شود. این خروجی، Offset تحلیلی
 * منحنی نیست و خطای گزارش‌شده فقط مربوط به تقریب منحنی ورودی است.
 * اتصال تغییر زاپاس در لبه‌های هم‌راستا به‌صورت پله‌ای صریح باقی می‌ماند.
 */
object PatternVariableEdgeOffset {
    /** روش اتصال گوشه‌های محدب برای زاپاس متغیر. */
    enum class JoinStyle { MITER, BEVEL, ROUND }

    data class Result(
        val boundary: List<PatternPointCm>,
        val signedAreaCm2: Double,
        val edgeAllowancesCm: Map<String, Double>,
        val maxCurveApproximationErrorCm: Double
    )

    private data class Vec(val x: Double, val y: Double)

    fun offset(
        piece: PatternPieceGeometry,
        miterLimit: Double = 8.0,
        toleranceCm: Double = 1e-8,
        curveToleranceCm: Double = 0.02,
        maxSubdivisionDepth: Int = 18,
        maxApproximationSegments: Int = 65536,
        maxTangentTurnDegrees: Double = 7.5,
        joinStyle: JoinStyle = JoinStyle.MITER,
        maxRoundStepDegrees: Double = 15.0
    ): Result {
        require(miterLimit.isFinite() && miterLimit >= 1.0) { "حد مجاز گوشه باید حداقل یک باشد." }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) { "تلرانس هندسی معتبر نیست." }
        require(curveToleranceCm.isFinite() && curveToleranceCm > 0.0) { "تلرانس تقریب منحنی معتبر نیست." }
        require(maxSubdivisionDepth in 1..30) { "عمق تقسیم منحنی باید بین ۱ و ۳۰ باشد." }
        require(maxApproximationSegments >= 3) { "سقف قطعات تقریب باید حداقل سه قطعه باشد." }
        require(maxTangentTurnDegrees.isFinite() && maxTangentTurnDegrees > 0.0 && maxTangentTurnDegrees <= 90.0) {
            "حداکثر تغییر جهت مماس باید بیشتر از صفر و حداکثر ۹۰ درجه باشد."
        }
        require(maxRoundStepDegrees.isFinite() && maxRoundStepDegrees > 0.0 && maxRoundStepDegrees <= 90.0) {
            "گام زاویه‌ای اتصال گرد باید بیشتر از صفر و حداکثر ۹۰ درجه باشد."
        }
        require(piece.edges.size >= 3 && piece.edges.all { it.segments.isNotEmpty() }) {
            "مرز قطعه باید حداقل سه لبه غیرخالی داشته باشد."
        }

        require(piece.edges.map { it.id }.all { it.isNotBlank() } && piece.edges.map { it.id }.distinct().size == piece.edges.size) {
            "شناسه لبه‌ها باید غیرخالی و یکتا باشد."
        }
        val lines = mutableListOf<PatternSegment.Line>()
        val allowances = mutableListOf<Double>()
        var maximumCurveError = 0.0
        piece.edges.forEach { edge ->
            require(edge.seamAllowanceCm.isFinite() && edge.seamAllowanceCm >= 0.0) {
                "زاپاس لبه ${edge.id} باید محدود و نامنفی باشد."
            }
            edge.segments.forEach { segment ->
                require(segment.start.isFinite() && segment.end.isFinite()) { "مختصات لبه معتبر نیست." }
                val flattened = when (segment) {
                    is PatternSegment.Line -> listOf(segment) to 0.0
                    is PatternSegment.CubicBezier -> {
                        require(hasRegularTangent(segment, toleranceCm)) {
                            "منحنی در نقطه‌ای مشتق صفر دارد؛ Offset در نزدیکی cusp ایمن نیست."
                        }
                        flattenCurve(
                            segment, curveToleranceCm, maxSubdivisionDepth,
                            maxApproximationSegments - lines.size,
                            maxTangentTurnDegrees
                        )
                    }
                }
                maximumCurveError = max(maximumCurveError, flattened.second)
                flattened.first.forEach { line ->
                    require(line.start.distanceTo(line.end) > toleranceCm) { "لبه طول صفر یا کمتر از تلرانس دارد." }
                    if (lines.isNotEmpty()) {
                        require(lines.last().end.distanceTo(line.start) <= toleranceCm) { "مرز قطعه پیوسته نیست." }
                    }
                    require(lines.size < maxApproximationSegments) { "تعداد قطعات تقریب از سقف ایمنی عبور کرد." }
                    lines += line
                    allowances += edge.seamAllowanceCm
                }
            }
        }
        require(lines.last().end.distanceTo(lines.first().start) <= toleranceCm) { "مرز قطعه بسته نیست." }

        val vertices = lines.map { it.start }
        require(vertices.size >= 3) { "مرز باید حداقل سه قطعه خطی داشته باشد." }
        val inputArea = area(vertices)
        require(inputArea.isFinite() && abs(inputArea) > toleranceCm * toleranceCm) {
            "مساحت مرز برای تعیین سمت بیرونی کافی نیست."
        }
        validateSimple(vertices, toleranceCm)

        val directions = lines.map { line ->
            val dx = line.end.x - line.start.x
            val dy = line.end.y - line.start.y
            val length = hypot(dx, dy)
            Vec(dx / length, dy / length)
        }
        val normals = directions.map { direction ->
            val sign = if (inputArea > 0.0) 1.0 else -1.0
            Vec(sign * direction.y, -sign * direction.x)
        }

        val output = mutableListOf<PatternPointCm>()
        val concaveJoinOutputIndices = mutableListOf<Int>()
        val inputWindingSign = if (inputArea > 0.0) 1.0 else -1.0
        for (i in vertices.indices) {
            val previous = (i - 1 + vertices.size) % vertices.size
            val vertex = vertices[i]
            val prevDirection = directions[previous]
            val nextDirection = directions[i]
            val prevNormal = normals[previous]
            val nextNormal = normals[i]
            val prevAllowance = allowances[previous]
            val nextAllowance = allowances[i]
            val prevPoint = point(vertex, prevNormal, prevAllowance)
            val nextPoint = point(vertex, nextNormal, nextAllowance)
            val cross = cross(prevDirection, nextDirection)

            if ((prevAllowance <= toleranceCm || nextAllowance <= toleranceCm) &&
                abs(prevAllowance - nextAllowance) > toleranceCm
            ) {
                // A change in seam allowance at a corner is a real discontinuity:
                // bridge the two independently offset edge endpoints instead of
                // intersecting their support lines. A miter would move the endpoint
                // of a zero-allowance edge off the original sewing boundary.
                output += prevPoint
                output += nextPoint
                continue
            }

            if (abs(cross) <= 1e-12) {
                require(dot(prevDirection, nextDirection) > 0.0) {
                    "گوشه برگشتی یا نوک‌تیز قابل Offset ایمن نیست."
                }
                if (prevPoint.distanceTo(nextPoint) > toleranceCm) {
                    // تغییر زاپاس روی دو لبه هم‌راستا: اتصال پله‌ای بدون جعل گوشه.
                    output += prevPoint
                    output += nextPoint
                } else {
                    output += nextPoint
                }
                continue
            }

            val delta = Vec(nextPoint.x - prevPoint.x, nextPoint.y - prevPoint.y)
            val parameter = cross(delta, nextDirection) / cross(prevDirection, nextDirection)
            val intersection = PatternPointCm(
                prevPoint.x + parameter * prevDirection.x,
                prevPoint.y + parameter * prevDirection.y
            )
            require(intersection.isFinite()) { "تقاطع خطوط زاپاس از محدوده عددی خارج شد." }
            val limitDistance = maxOf(prevAllowance, nextAllowance) * miterLimit + toleranceCm
            val tooLong = intersection.distanceTo(vertex) > limitDistance
            val orientationSign = inputWindingSign
            val convex = cross * orientationSign > 0.0
            if (convex) {
                when (joinStyle) {
                    JoinStyle.MITER -> {
                        if (tooLong) {
                            output += prevPoint
                            output += nextPoint
                        } else output += intersection
                    }
                    JoinStyle.BEVEL -> {
                        output += prevPoint
                        output += nextPoint
                    }
                    JoinStyle.ROUND -> appendVariableRoundJoin(
                        output, vertex, prevNormal, nextNormal,
                        prevAllowance, nextAllowance, orientationSign, maxRoundStepDegrees
                    )
                }
            } else {
                require(!tooLong) { "گوشه مقعر با miter بیش از حد قابل Offset ایمن نیست." }
                output += intersection
                concaveJoinOutputIndices += output.lastIndex
            }
        }

        require(output.size >= 3 && output.all { it.isFinite() }) { "مرز زاپاس‌دار معتبر نیست." }
        // A large local allowance can erase a concave notch while leaving a
        // superficially simple polygon. Every original concave corner must
        // remain concave after offsetting; otherwise the offset has crossed
        // the local feature and cannot be sewn as the intended boundary.
        concaveJoinOutputIndices.forEach { index ->
            val previousPoint = output[(index - 1 + output.size) % output.size]
            val currentPoint = output[index]
            val nextPoint = output[(index + 1) % output.size]
            val incomingLength = previousPoint.distanceTo(currentPoint)
            val outgoingLength = currentPoint.distanceTo(nextPoint)
            val turn = cross(
                Vec(currentPoint.x - previousPoint.x, currentPoint.y - previousPoint.y),
                Vec(nextPoint.x - currentPoint.x, nextPoint.y - currentPoint.y)
            )
            val turnTolerance = toleranceCm * maxOf(1.0, incomingLength, outgoingLength)
            require(turn * inputWindingSign < -turnTolerance) {
                "زاپاس باعث بسته‌شدن یا وارونگی گوشه مقعر شده است؛ مرز Offset ایمن نیست."
            }
        }
        validateSimple(output, toleranceCm)
        val outputArea = area(output)
        require(outputArea.isFinite() && abs(outputArea) > toleranceCm * toleranceCm) {
            "مساحت مرز زاپاس‌دار معتبر نیست."
        }
        require(outputArea * inputArea > 0.0) { "مرز زاپاس‌دار جهت خود را از دست داده است." }
        return Result(
            boundary = output + output.first(),
            signedAreaCm2 = outputArea,
            edgeAllowancesCm = piece.edges.associate { it.id to it.seamAllowanceCm },
            maxCurveApproximationErrorCm = maximumCurveError
        )
    }


    /**
     * اتصال گرد برای زاپاس متغیر؛ شعاع در طول قوس بین زاپاس دو لبه
     * به‌صورت خطی تغییر می‌کند. در نتیجه برای شعاع‌های نابرابر، قوس
     * دایره‌ای خالص نیست و به‌صورت منحنی شعاعی نمونه‌برداری می‌شود.
     */
    private fun appendVariableRoundJoin(
        output: MutableList<PatternPointCm>,
        vertex: PatternPointCm,
        previousNormal: Vec,
        currentNormal: Vec,
        previousAllowance: Double,
        currentAllowance: Double,
        orientationSign: Double,
        maxStepDegrees: Double
    ) {
        val start = kotlin.math.atan2(previousNormal.y, previousNormal.x)
        val end = kotlin.math.atan2(currentNormal.y, currentNormal.x)
        var sweep = end - start
        if (orientationSign > 0.0) {
            while (sweep <= 0.0) sweep += 2.0 * PI
        } else {
            while (sweep >= 0.0) sweep -= 2.0 * PI
        }
        val steps = maxOf(1, ceil(abs(sweep) / Math.toRadians(maxStepDegrees)).toInt())
        for (step in 0..steps) {
            val fraction = step.toDouble() / steps
            val angle = start + sweep * fraction
            val radius = previousAllowance + (currentAllowance - previousAllowance) * fraction
            output += PatternPointCm(
                vertex.x + radius * kotlin.math.cos(angle),
                vertex.y + radius * kotlin.math.sin(angle)
            )
        }
    }

    /**
     * منحنی را با de Casteljau به چندخطی تطبیقی تبدیل می‌کند.
     * خطای گزارش‌شده کران تختی کنترل‌پوینت‌ها نسبت به وتر در قطعات پذیرفته‌شده است.
     */
    private fun flattenCurve(
        curve: PatternSegment.CubicBezier,
        tolerance: Double,
        maxDepth: Int,
        remainingSegments: Int,
        maxTangentTurnDegrees: Double
    ): Pair<List<PatternSegment.Line>, Double> {
        require(curve.control1.isFinite() && curve.control2.isFinite()) { "نقاط کنترل منحنی معتبر نیستند." }
        require(remainingSegments >= 1) { "سقف قطعات تقریب برای منحنی کافی نیست." }
        val output = mutableListOf<PatternSegment.Line>()
        var maxError = 0.0
        fun midpoint(a: PatternPointCm, b: PatternPointCm) =
            PatternPointCm(a.x / 2.0 + b.x / 2.0, a.y / 2.0 + b.y / 2.0)
        fun distanceToChord(p: PatternPointCm, a: PatternPointCm, b: PatternPointCm): Double {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val length2 = dx * dx + dy * dy
            if (length2 == 0.0) return p.distanceTo(a)
            val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / length2).coerceIn(0.0, 1.0)
            return p.distanceTo(PatternPointCm(a.x + t * dx, a.y + t * dy))
        }
        fun recurse(c: PatternSegment.CubicBezier, depth: Int) {
            val flatness = maxOf(
                distanceToChord(c.control1, c.start, c.end),
                distanceToChord(c.control2, c.start, c.end)
            )
            require(flatness.isFinite()) { "خطای تقریب منحنی معتبر نیست." }
            val tangentTurn = controlPolygonMaxTurnDegrees(c)
            if (flatness <= tolerance && tangentTurn <= maxTangentTurnDegrees) {
                require(output.size < remainingSegments) { "تعداد قطعات تقریب از سقف ایمنی عبور کرد." }
                output += PatternSegment.Line(c.start, c.end)
                maxError = max(maxError, flatness)
                return
            }
            require(depth < maxDepth) { "تقریب منحنی در عمق مجاز به تلرانس نرسید." }
            val p01 = midpoint(c.start, c.control1)
            val p12 = midpoint(c.control1, c.control2)
            val p23 = midpoint(c.control2, c.end)
            val p012 = midpoint(p01, p12)
            val p123 = midpoint(p12, p23)
            val center = midpoint(p012, p123)
            recurse(PatternSegment.CubicBezier(c.start, p01, p012, center), depth + 1)
            recurse(PatternSegment.CubicBezier(center, p123, p23, c.end), depth + 1)
        }
        recurse(curve, 0)
        return output to maxError
    }

    /**
     * Offset منحنی در نقطه‌ای با مشتق صفر تعریف نرمال یکتایی ندارد.
     * ریشه‌های مشتق درجه‌دو را از هر دو مؤلفه جمع می‌کنیم و در بازه [0,1]
     * مقدار بردار مشتق را با مقیاس طول منحنی می‌سنجیم.
     */
    private fun hasRegularTangent(curve: PatternSegment.CubicBezier, toleranceCm: Double): Boolean {
        val p0 = curve.start
        val p1 = curve.control1
        val p2 = curve.control2
        val p3 = curve.end
        val ax = -p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x
        val bx = 3.0 * p0.x - 6.0 * p1.x + 3.0 * p2.x
        val cx = -3.0 * p0.x + 3.0 * p1.x
        val ay = -p0.y + 3.0 * p1.y - 3.0 * p2.y + p3.y
        val by = 3.0 * p0.y - 6.0 * p1.y + 3.0 * p2.y
        val cy = -3.0 * p0.y + 3.0 * p1.y
        val scale = maxOf(
            p0.distanceTo(p1), p1.distanceTo(p2), p2.distanceTo(p3), toleranceCm
        )
        val threshold = maxOf(toleranceCm, scale * 1e-12)
        fun roots(a: Double, b: Double, c: Double): List<Double> {
            val epsilon = 1e-14 * maxOf(1.0, abs(a), abs(b), abs(c))
            if (abs(a) <= epsilon) {
                if (abs(b) <= epsilon) return emptyList()
                return listOf(-c / b)
            }
            val discriminant = b * b - 4.0 * a * c
            if (discriminant < 0.0) return emptyList()
            val root = kotlin.math.sqrt(discriminant)
            return listOf((-b - root) / (2.0 * a), (-b + root) / (2.0 * a))
        }
        val candidates = (listOf(0.0, 1.0) + roots(3.0 * ax, 2.0 * bx, cx) +
            roots(3.0 * ay, 2.0 * by, cy)).filter { it in 0.0..1.0 }.distinct()
        return candidates.none { t ->
            val dx = 3.0 * ax * t * t + 2.0 * bx * t + cx
            val dy = 3.0 * ay * t * t + 2.0 * by * t + cy
            hypot(dx, dy) <= threshold
        }
    }

    /** محدودسازی چرخش اضلاع متوالی چندضلعی کنترل برای نمونه‌برداری منحنی. */
    private fun controlPolygonMaxTurnDegrees(curve: PatternSegment.CubicBezier): Double {
        val points = listOf(curve.start, curve.control1, curve.control2, curve.end)
        var maximum = 0.0
        for (index in 0..1) {
            val first = Vec(
                points[index + 1].x - points[index].x,
                points[index + 1].y - points[index].y
            )
            val second = Vec(
                points[index + 2].x - points[index + 1].x,
                points[index + 2].y - points[index + 1].y
            )
            val firstLength = hypot(first.x, first.y)
            val secondLength = hypot(second.x, second.y)
            if (firstLength <= 1e-14 || secondLength <= 1e-14) return Double.POSITIVE_INFINITY
            val sine = abs(cross(first, second)) / (firstLength * secondLength)
            val cosine = (dot(first, second) / (firstLength * secondLength)).coerceIn(-1.0, 1.0)
            maximum = max(maximum, Math.toDegrees(kotlin.math.atan2(sine, cosine)))
        }
        return maximum
    }

    private fun point(origin: PatternPointCm, normal: Vec, distance: Double) =
        PatternPointCm(origin.x + normal.x * distance, origin.y + normal.y * distance)

    private fun cross(a: Vec, b: Vec) = a.x * b.y - a.y * b.x
    private fun dot(a: Vec, b: Vec) = a.x * b.x + a.y * b.y

    private fun area(points: List<PatternPointCm>): Double {
        // انتقال مبدأ مختصات به رأس اول، برای کاهش حذف عددی در مختصات بزرگ CAD.
        val origin = points.first()
        var twice = 0.0
        points.indices.forEach { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val ax = a.x - origin.x
            val ay = a.y - origin.y
            val bx = b.x - origin.x
            val by = b.y - origin.y
            twice += ax * by - bx * ay
        }
        return twice / 2.0
    }

    private fun validateSimple(points: List<PatternPointCm>, epsilon: Double) {
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            for (j in i + 1 until points.size) {
                if (j == i || j == (i + 1) % points.size || (j + 1) % points.size == i) continue
                val c = points[j]
                val d = points[(j + 1) % points.size]
                require(!intersects(a, b, c, d, epsilon)) { "مرز دارای خودتقاطع است." }
            }
        }
    }

    private fun orient(a: PatternPointCm, b: PatternPointCm, c: PatternPointCm) =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun intersects(
        a: PatternPointCm, b: PatternPointCm,
        c: PatternPointCm, d: PatternPointCm, epsilon: Double
    ): Boolean {
        val tol = epsilon * maxOf(1.0, a.distanceTo(b), c.distanceTo(d))
        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)
        if (((o1 > tol && o2 < -tol) || (o1 < -tol && o2 > tol)) &&
            ((o3 > tol && o4 < -tol) || (o3 < -tol && o4 > tol))) return true
        fun onSegment(p: PatternPointCm, q: PatternPointCm, r: PatternPointCm) =
            r.x >= minOf(p.x, q.x) - epsilon && r.x <= maxOf(p.x, q.x) + epsilon &&
                r.y >= minOf(p.y, q.y) - epsilon && r.y <= maxOf(p.y, q.y) + epsilon
        return (abs(o1) <= tol && onSegment(a, b, c)) ||
            (abs(o2) <= tol && onSegment(a, b, d)) ||
            (abs(o3) <= tol && onSegment(c, d, a)) ||
            (abs(o4) <= tol && onSegment(c, d, b))
    }
}
