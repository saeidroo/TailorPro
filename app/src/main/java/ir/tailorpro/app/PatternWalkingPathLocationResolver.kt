package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds parameter locations of a point on an ordered path.
 *
 * A geometric point may occur more than once on a self-intersecting path.
 * All parameter locations are retained so walking can suppress only the
 * already-consumed branch, not every contact at the same XY coordinate.
 */
object PatternWalkingPathLocationResolver {
    data class Location(val segmentIndex: Int, val parameter: Double)

    fun findLocations(
        path: List<PatternSegment>,
        point: PatternPointCm,
        toleranceCm: Double
    ): List<Location> {
        if (path.isEmpty() || !point.isFinite() ||
            !toleranceCm.isFinite() || toleranceCm <= 0.0
        ) return emptyList()

        val found = mutableListOf<Location>()
        path.forEachIndexed { index, segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    val dx = segment.end.x - segment.start.x
                    val dy = segment.end.y - segment.start.y
                    val lengthSquared = dx * dx + dy * dy
                    if (lengthSquared > 0.0) {
                        val t = (((point.x - segment.start.x) * dx +
                            (point.y - segment.start.y) * dy) / lengthSquared)
                            .coerceIn(0.0, 1.0)
                        if (evaluate(segment, t).distanceTo(point) <= toleranceCm) {
                            found += Location(index, t)
                        }
                    }
                }
                is PatternSegment.CubicBezier -> {
                    // Multiple seeds are necessary: a looping cubic can visit
                    // the same coordinate at distinct parameters.
                    for (seed in 0..32) {
                        var t = seed / 32.0
                        repeat(40) {
                            val p = evaluate(segment, t)
                            val d1 = derivative(segment, t)
                            val d2 = secondDerivative(segment, t)
                            val rx = p.x - point.x
                            val ry = p.y - point.y
                            val numerator = rx * d1.x + ry * d1.y
                            val denominator = d1.x * d1.x + d1.y * d1.y +
                                rx * d2.x + ry * d2.y
                            if (!denominator.isFinite() || abs(denominator) <= 1e-18) {
                                return@repeat
                            }
                            val next = (t - numerator / denominator).coerceIn(0.0, 1.0)
                            if (abs(next - t) <= 1e-13) {
                                t = next
                                return@repeat
                            }
                            t = next
                        }
                        if (evaluate(segment, t).distanceTo(point) <= toleranceCm &&
                            found.none {
                                it.segmentIndex == index && abs(it.parameter - t) <= 1e-7
                            }
                        ) found += Location(index, t)
                    }
                }
            }
        }
        return found.sortedWith(compareBy<Location> { it.segmentIndex }.thenBy { it.parameter })
    }

    fun samePathLocation(first: Location, second: Location): Boolean {
        val eps = 1e-7
        if (first.segmentIndex == second.segmentIndex) {
            return abs(first.parameter - second.parameter) <= eps
        }
        return when {
            second.segmentIndex == first.segmentIndex + 1 ->
                first.parameter >= 1.0 - eps && second.parameter <= eps
            first.segmentIndex == second.segmentIndex + 1 ->
                second.parameter >= 1.0 - eps && first.parameter <= eps
            else -> false
        }
    }

    private fun evaluate(curve: PatternSegment.CubicBezier, t: Double): PatternPointCm {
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

    private fun derivative(curve: PatternSegment.CubicBezier, t: Double): PatternPointCm {
        val u = 1.0 - t
        return PatternPointCm(
            3.0 * u * u * (curve.control1.x - curve.start.x) +
                6.0 * u * t * (curve.control2.x - curve.control1.x) +
                3.0 * t * t * (curve.end.x - curve.control2.x),
            3.0 * u * u * (curve.control1.y - curve.start.y) +
                6.0 * u * t * (curve.control2.y - curve.control1.y) +
                3.0 * t * t * (curve.end.y - curve.control2.y)
        )
    }

    private fun secondDerivative(curve: PatternSegment.CubicBezier, t: Double): PatternPointCm {
        val u = 1.0 - t
        return PatternPointCm(
            6.0 * u * (curve.control2.x - 2.0 * curve.control1.x + curve.start.x) +
                6.0 * t * (curve.end.x - 2.0 * curve.control2.x + curve.control1.x),
            6.0 * u * (curve.control2.y - 2.0 * curve.control1.y + curve.start.y) +
                6.0 * t * (curve.end.y - 2.0 * curve.control2.y + curve.control1.y)
        )
    }

    private fun evaluate(line: PatternSegment.Line, t: Double): PatternPointCm =
        PatternPointCm(
            line.start.x + (line.end.x - line.start.x) * t,
            line.start.y + (line.end.y - line.start.y) * t
        )
}
