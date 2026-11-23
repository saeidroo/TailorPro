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
            segmentPoints.forEachIndexed { index, point ->
                if (points.isEmpty() || index > 0) points.add(point)
            }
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
        val upperIndex = measured.indexOfFirst { it.distanceCm >= target }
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

    const val DEFAULT_CURVE_STEPS = 256
    private const val LENGTH_EPSILON_CM = 1e-8
}
