package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic geometry measurements for TailorPro Pattern IR.
 * Returned lengths are millimetres and areas are square millimetres.
 */
object PatternGeometryMetrics {
    data class BoundsMm(
        val minX: Double,
        val minY: Double,
        val maxX: Double,
        val maxY: Double
    ) {
        val widthMm: Double get() = maxX - minX
        val heightMm: Double get() = maxY - minY
    }

    data class SeamLengthCheck(
        val seamPairId: String,
        val firstLengthMm: Double,
        val secondLengthMm: Double,
        val differenceMm: Double,
        val withinTolerance: Boolean
    )

    fun edgeLengthMm(edge: PatternEdge, curveSteps: Int = DEFAULT_CURVE_STEPS): Double {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        return edge.segments.sumOf { segment ->
            when (segment) {
                is PatternSegment.Line -> segment.start.distanceTo(segment.end)
                is PatternSegment.CubicBezier -> {
                    val points = flatten(segment, curveSteps)
                    points.zipWithNext().sumOf { (a, b) -> a.distanceTo(b) }
                }
            }
        }
    }

    fun piecePerimeterMm(piece: PatternPieceGeometry, curveSteps: Int = DEFAULT_CURVE_STEPS): Double =
        piece.edges.sumOf { edgeLengthMm(it, curveSteps) }

    /**
     * Signed shoelace area of the closed boundary. Positive means counter-clockwise
     * in the ordinary Cartesian coordinate system. Curves are sampled deterministically.
     */
    fun pieceSignedAreaMm2(piece: PatternPieceGeometry, curveSteps: Int = DEFAULT_CURVE_STEPS): Double {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        val boundary = piece.edges.flatMap { edge ->
            edge.segments.flatMapIndexed { index, segment ->
                val points = when (segment) {
                    is PatternSegment.Line -> listOf(segment.start, segment.end)
                    is PatternSegment.CubicBezier -> flatten(segment, curveSteps)
                }
                if (index == 0) points.dropLast(1) else points.dropLast(1)
            }
        }
        if (boundary.size < 3) return 0.0
        return boundary.indices.sumOf { index ->
            val current = boundary[index]
            val next = boundary[(index + 1) % boundary.size]
            current.x * next.y - next.x * current.y
        } / 2.0
    }

    fun pieceBoundsMm(piece: PatternPieceGeometry, curveSteps: Int = DEFAULT_CURVE_STEPS): BoundsMm? {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        val points = piece.edges.flatMap { edge ->
            edge.segments.flatMap { segment ->
                when (segment) {
                    is PatternSegment.Line -> listOf(segment.start, segment.end)
                    is PatternSegment.CubicBezier -> flatten(segment, curveSteps)
                }
            }
        }.filter { it.isFinite() }
        if (points.isEmpty()) return null
        return BoundsMm(
            minX = points.minOf { it.x },
            minY = points.minOf { it.y },
            maxX = points.maxOf { it.x },
            maxY = points.maxOf { it.y }
        )
    }

    /**
     * Reports paired seam-length differences. It does not silently alter geometry:
     * intentional ease must be reviewed and encoded by the design author.
     */
    fun checkPairedSeamLengths(
        document: TailorPatternDocument,
        toleranceMm: Double = DEFAULT_SEAM_LENGTH_TOLERANCE_MM,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): List<SeamLengthCheck> {
        require(toleranceMm.isFinite() && toleranceMm >= 0.0) {
            "toleranceMm must be finite and non-negative"
        }
        require(curveSteps >= 2) { "curveSteps must be at least 2" }

        val pieces = document.pieces.associateBy { it.id }
        return document.seamPairs.mapNotNull { pair ->
            val first = pieces[pair.firstPieceId]
                ?.edges?.firstOrNull { it.id == pair.firstEdgeId } ?: return@mapNotNull null
            val second = pieces[pair.secondPieceId]
                ?.edges?.firstOrNull { it.id == pair.secondEdgeId } ?: return@mapNotNull null
            val firstLength = edgeLengthMm(first, curveSteps)
            val secondLength = edgeLengthMm(second, curveSteps)
            val difference = abs(firstLength - secondLength)
            SeamLengthCheck(
                seamPairId = pair.id,
                firstLengthMm = firstLength,
                secondLengthMm = secondLength,
                differenceMm = difference,
                withinTolerance = difference <= toleranceMm
            )
        }
    }

    private fun flatten(curve: PatternSegment.CubicBezier, steps: Int): List<PatternPointMm> =
        (0..steps).map { step ->
            val t = step.toDouble() / steps
            val u = 1.0 - t
            val a = u * u * u
            val b = 3.0 * u * u * t
            val c = 3.0 * u * t * t
            val d = t * t * t
            PatternPointMm(
                x = a * curve.start.x + b * curve.control1.x + c * curve.control2.x + d * curve.end.x,
                y = a * curve.start.y + b * curve.control1.y + c * curve.control2.y + d * curve.end.y
            )
        }

    const val DEFAULT_CURVE_STEPS = 64
    const val DEFAULT_SEAM_LENGTH_TOLERANCE_MM = 3.0
}
