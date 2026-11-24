package ir.tailorpro.app

import kotlin.math.hypot

/**
 * Arc-length based sampling for pattern edges.
 *
 * This is a geometry utility for digital seam walking and notch correspondence.
 * It deliberately does not decide tailoring ease or alter a drafted curve.
 */
object PatternCurveSampler {
    data class Sample(
        val point: PatternPointCm,
        /** Unit tangent in the direction in which the edge is traversed. */
        val tangentX: Double,
        val tangentY: Double,
        val offsetCm: Double,
        val totalLengthCm: Double
    )

    private data class MeasuredPoint(val point: PatternPointCm, val distanceCm: Double)

    fun sampleAtOffset(
        edge: PatternEdge,
        offsetCm: Double,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): Sample {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        require(offsetCm.isFinite() && offsetCm >= 0.0) {
            "offsetCm must be finite and non-negative"
        }

        require(edge.segments.isNotEmpty()) {
            "edge must contain at least one measurable segment"
        }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }
        edge.segments.zipWithNext().forEach { (previous, next) ->
            val previousEnd = when (previous) {
                is PatternSegment.Line -> previous.end
                is PatternSegment.CubicBezier -> previous.end
            }
            val nextStart = when (next) {
                is PatternSegment.Line -> next.start
                is PatternSegment.CubicBezier -> next.start
            }
            require(previousEnd.distanceTo(nextStart) <= JOIN_EPSILON_CM) {
                "consecutive edge segments must share a common endpoint"
            }
        }

        val points = mutableListOf<PatternPointCm>()
        edge.segments.forEach { segment ->
            val segmentPoints = when (segment) {
                is PatternSegment.Line -> listOf(segment.start, segment.end)
                is PatternSegment.CubicBezier -> (0..curveSteps).map { index ->
                    val t = index.toDouble() / curveSteps
                    val u = 1.0 - t
                    val a = u * u * u
                    val b = 3.0 * u * u * t
                    val c = 3.0 * u * t * t
                    val d = t * t * t
                    PatternPointCm(
                        a * segment.start.x + b * segment.control1.x +
                            c * segment.control2.x + d * segment.end.x,
                        a * segment.start.y + b * segment.control1.y +
                            c * segment.control2.y + d * segment.end.y
                    )
                }
            }
            if (points.isEmpty()) points.addAll(segmentPoints)
            else points.addAll(segmentPoints.drop(1))
        }
        require(points.size >= 2) { "edge must contain at least one measurable segment" }

        val measured = ArrayList<MeasuredPoint>(points.size)
        var total = 0.0
        measured.add(MeasuredPoint(points.first(), 0.0))
        points.zipWithNext().forEach { (a, b) ->
            val length = a.distanceTo(b)
            if (length > 0.0) {
                total += length
                measured.add(MeasuredPoint(b, total))
            }
        }
        require(total > 0.0) { "edge length must be greater than zero" }
        require(offsetCm <= total + LENGTH_EPSILON_CM) {
            "offsetCm must not exceed the measured edge length"
        }

        val target = offsetCm.coerceIn(0.0, total)
        val upperIndex = measured.indexOfFirst { it.distanceCm > target }
            .let { if (it < 0) measured.lastIndex else it }
        val lowerIndex = (upperIndex - 1).coerceAtLeast(0)
        val lower = measured[lowerIndex]
        val upper = measured[upperIndex]
        val span = upper.distanceCm - lower.distanceCm
        val fraction = if (span <= 0.0) 0.0 else (target - lower.distanceCm) / span
        val dx = upper.point.x - lower.point.x
        val dy = upper.point.y - lower.point.y
        val tangentLength = hypot(dx, dy)
        require(tangentLength > 0.0) { "could not determine edge tangent" }

        return Sample(
            point = PatternPointCm(
                lower.point.x + dx * fraction,
                lower.point.y + dy * fraction
            ),
            tangentX = dx / tangentLength,
            tangentY = dy / tangentLength,
            offsetCm = target,
            totalLengthCm = total
        )
    }


    /**
     * محل برخورد تقریبی لبه با خط راهنمای عمودی x = guideX را در ترتیب پیمایش برمی‌گرداند.
     *
     * قطعات Bezier با curveSteps نمونه‌برداری می‌شوند؛ بنابراین عبورهای عرضی
     * تخمین زده می‌شوند و تماس مماسی ممکن است بین دو نمونه از دست برود.
     * اگر یک پاره‌خط دقیقاً روی خط راهنما قرار بگیرد، دو سر آن گزارش می‌شوند.
     */
    fun approximateIntersectionsWithVerticalGuideCm(
        edge: PatternEdge,
        guideX: Double,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): List<PatternPointCm> {
        require(guideX.isFinite()) { "guideX must be finite" }
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        require(edge.segments.isNotEmpty()) { "edge must contain at least one segment" }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }

        val intersections = mutableListOf<PatternPointCm>()
        edge.segments.forEach { segment ->
            val points = when (segment) {
                is PatternSegment.Line -> listOf(segment.start, segment.end)
                is PatternSegment.CubicBezier -> (0..curveSteps).map { index ->
                    cubicPoint(segment, index.toDouble() / curveSteps)
                }
            }
            points.zipWithNext().forEach { (start, end) ->
                val startDelta = start.x - guideX
                val endDelta = end.x - guideX
                val startOnGuide = kotlin.math.abs(startDelta) <= GUIDE_EPSILON_CM
                val endOnGuide = kotlin.math.abs(endDelta) <= GUIDE_EPSILON_CM
                when {
                    startOnGuide && endOnGuide -> {
                        intersections.add(start)
                        intersections.add(end)
                    }
                    startOnGuide -> intersections.add(start)
                    endOnGuide -> intersections.add(end)
                    (startDelta < 0.0 && endDelta > 0.0) ||
                        (startDelta > 0.0 && endDelta < 0.0) -> {
                        val fraction = -startDelta / (endDelta - startDelta)
                        intersections.add(
                            PatternPointCm(guideX, start.y + (end.y - start.y) * fraction)
                        )
                    }
                }
            }
        }

        val unique = mutableListOf<PatternPointCm>()
        intersections.forEach { point ->
            if (unique.none { it.distanceTo(point) <= GUIDE_EPSILON_CM }) unique.add(point)
        }
        return unique
    }

    /**
     * کمترین فاصله تقریبی یک نقطه تا خط یا منحنی لبه، بر حسب سانتی‌متر.
     *
     * منحنی‌های Bezier با تعداد گام مشخص به چندپاره‌خط تبدیل می‌شوند؛
     * این تابع ابزار تشخیصی است و هیچ تغییری در هندسه الگو ایجاد نمی‌کند.
     */
    fun approximateDistanceToPointCm(
        edge: PatternEdge,
        target: PatternPointCm,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): Double {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        require(target.isFinite()) { "target must contain finite coordinates" }
        require(edge.segments.isNotEmpty()) { "edge must contain at least one segment" }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }

        return edge.segments.minOf { segment ->
            when (segment) {
                is PatternSegment.Line -> distanceToSegmentCm(target, segment.start, segment.end)
                is PatternSegment.CubicBezier -> {
                    val points = (0..curveSteps).map { index ->
                        cubicPoint(segment, index.toDouble() / curveSteps)
                    }
                    points.zipWithNext().minOf { (start, end) ->
                        distanceToSegmentCm(target, start, end)
                    }
                }
            }
        }
    }

    private fun cubicPoint(
        curve: PatternSegment.CubicBezier,
        t: Double
    ): PatternPointCm {
        val u = 1.0 - t
        val a = u * u * u
        val b = 3.0 * u * u * t
        val c = 3.0 * u * t * t
        val d = t * t * t
        return PatternPointCm(
            a * curve.start.x + b * curve.control1.x +
                c * curve.control2.x + d * curve.end.x,
            a * curve.start.y + b * curve.control1.y +
                c * curve.control2.y + d * curve.end.y
        )
    }

    private fun distanceToSegmentCm(
        point: PatternPointCm,
        start: PatternPointCm,
        end: PatternPointCm
    ): Double {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= 0.0) return point.distanceTo(start)
        val projection = (
            ((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared
            ).coerceIn(0.0, 1.0)
        val closest = PatternPointCm(
            start.x + projection * dx,
            start.y + projection * dy
        )
        return point.distanceTo(closest)
    }

    const val DEFAULT_CURVE_STEPS = 256
    private const val LENGTH_EPSILON_CM = 1e-8
    private const val JOIN_EPSILON_CM = 1e-8
    private const val GUIDE_EPSILON_CM = 1e-8
}
