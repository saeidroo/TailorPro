package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot

/**
 * زاپاس متغیر خطی؛ مقدار seamAllowanceCm هر PatternEdge مستقیماً اعمال می‌شود.
 *
 * اتصال دو لبه با تقاطع خطوط Offset شده انجام می‌شود. تغییر مقدار روی دو لبه
 * هم‌راستا به‌صورت یک پله هندسی صریح حفظ می‌شود. منحنی Bézier عمداً رد می‌شود؛
 * تا زمانی که نگاشت پارامتر منحنی به فاصله زاپاس و join منحنی پیاده نشده است.
 */
object PatternVariableEdgeOffset {
    data class Result(
        val boundary: List<PatternPointCm>,
        val signedAreaCm2: Double,
        val edgeAllowancesCm: Map<String, Double>
    )

    private data class Vec(val x: Double, val y: Double)

    fun offset(
        piece: PatternPieceGeometry,
        miterLimit: Double = 8.0,
        toleranceCm: Double = 1e-8
    ): Result {
        require(miterLimit.isFinite() && miterLimit >= 1.0) { "حد مجاز گوشه باید حداقل یک باشد." }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) { "تلرانس هندسی معتبر نیست." }
        require(piece.edges.size >= 3 && piece.edges.all { it.segments.isNotEmpty() }) {
            "مرز قطعه باید حداقل سه لبه غیرخالی داشته باشد."
        }

        val lines = mutableListOf<PatternSegment.Line>()
        val allowances = mutableListOf<Double>()
        piece.edges.forEach { edge ->
            require(edge.seamAllowanceCm.isFinite() && edge.seamAllowanceCm >= 0.0) {
                "زاپاس لبه ${edge.id} باید محدود و نامنفی باشد."
            }
            edge.segments.forEach { segment ->
                require(segment is PatternSegment.Line) {
                    "زاپاس متغیر فعلاً فقط برای لبه‌های خطی پشتیبانی می‌شود؛ لبه ${edge.id} منحنی دارد."
                }
                require(segment.start.isFinite() && segment.end.isFinite()) { "مختصات لبه معتبر نیست." }
                require(segment.start.distanceTo(segment.end) > toleranceCm) { "لبه طول صفر یا کمتر از تلرانس دارد." }
                if (lines.isNotEmpty()) {
                    require(lines.last().end.distanceTo(segment.start) <= toleranceCm) { "مرز قطعه پیوسته نیست." }
                }
                lines += segment
                allowances += edge.seamAllowanceCm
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
            val orientationSign = if (inputArea > 0.0) 1.0 else -1.0
            val convex = cross * orientationSign > 0.0
            if (tooLong && convex) {
                output += prevPoint
                output += nextPoint
            } else {
                require(!tooLong) { "گوشه مقعر با miter بیش از حد قابل Offset ایمن نیست." }
                output += intersection
            }
        }

        require(output.size >= 3 && output.all { it.isFinite() }) { "مرز زاپاس‌دار معتبر نیست." }
        validateSimple(output, toleranceCm)
        val outputArea = area(output)
        require(outputArea.isFinite() && abs(outputArea) > toleranceCm * toleranceCm) {
            "مساحت مرز زاپاس‌دار معتبر نیست."
        }
        require(outputArea * inputArea > 0.0) { "مرز زاپاس‌دار جهت خود را از دست داده است." }
        return Result(
            boundary = output + output.first(),
            signedAreaCm2 = outputArea,
            edgeAllowancesCm = piece.edges.associate { it.id to it.seamAllowanceCm }
        )
    }

    private fun point(origin: PatternPointCm, normal: Vec, distance: Double) =
        PatternPointCm(origin.x + normal.x * distance, origin.y + normal.y * distance)

    private fun cross(a: Vec, b: Vec) = a.x * b.y - a.y * b.x
    private fun dot(a: Vec, b: Vec) = a.x * b.x + a.y * b.y

    private fun area(points: List<PatternPointCm>): Double {
        var twice = 0.0
        points.indices.forEach { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            twice += a.x * b.y - b.x * a.y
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
