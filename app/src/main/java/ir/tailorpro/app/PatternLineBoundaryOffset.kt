package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot

/**
 * تولید زاپاس یکنواخت برای مرزهای چندضلعیِ تماماً خطی.
 *
 * این پیاده‌سازی عمداً منحنی Bézier، زاپاس متغیر لبه‌ای و گوشه‌های
 * دارای miter بیش از حد را رد می‌کند؛ خروجی تقریبی یا ناقص را بی‌صدا نمی‌پذیرد.
 * مختصات خروجی یک مسیر بسته با ترتیب پیمایش مرز ورودی است.
 */
object PatternLineBoundaryOffset {
    data class Result(
        val boundary: List<PatternPointCm>,
        val signedAreaCm2: Double,
        val allowanceCm: Double
    )

    private data class Vector(val x: Double, val y: Double)

    fun offset(
        piece: PatternPieceGeometry,
        allowanceCm: Double,
        miterLimit: Double = 8.0,
        toleranceCm: Double = 1e-8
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
        require(piece.edges.isNotEmpty() && piece.edges.all { it.segments.isNotEmpty() }) {
            "مرز قطعه خالی است."
        }

        val segments = piece.edges.flatMap { it.segments }
        require(segments.all { it is PatternSegment.Line }) {
            "فعلاً زاپاس این مرحله فقط برای مرزهای تماماً خطی پشتیبانی می‌شود."
        }
        val lines = segments.map { it as PatternSegment.Line }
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
        val area = PatternBoundaryMetrics.signedAreaCm2(piece, toleranceCm)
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
                require(intersection.distanceTo(vertex) <= allowanceCm * miterLimit + toleranceCm) {
                    "گوشه به حد miter مجاز نمی‌رسد؛ خروجی bevel لازم دارد."
                }
                result += intersection
            }
        }

        require(result.all { it.isFinite() }) { "مرز Offset شده مختصات نامعتبر دارد." }
        validateSimpleBoundary(result, toleranceCm)
        val closed = result + result.first()
        val outputArea = signedPolygonArea(result)
        require(outputArea.isFinite() && abs(outputArea) > toleranceCm * toleranceCm) {
            "مساحت مرز Offset شده معتبر نیست."
        }
        return Result(closed, outputArea, allowanceCm)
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
