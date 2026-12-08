package ir.tailorpro.app

import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Aligns the beginning of two seam paths and creates the first rigid sleeve pose.
 *
 * Paths are explicitly oriented before use. The first sleeve and armhole points
 * become one fixed walking pin; their start tangents are aligned without scaling
 * or reflecting either pattern piece.
 */
object PatternSleeveWalkingInitialStateFactory {
    enum class Status {
        READY,
        EMPTY_PATH,
        DISCONNECTED_PATH,
        INVALID_GEOMETRY,
        ZERO_START_TANGENT
    }

    data class Result(
        val status: Status,
        val state: PatternSleeveWalkingState? = null,
        val sleeveCapPath: List<PatternSegment> = emptyList(),
        val armholePath: List<PatternSegment> = emptyList(),
        val message: String? = null
    )

    fun create(
        side: PatternSleeveWalkingSide,
        sleeveCapPath: List<PatternSegment>,
        armholePath: List<PatternSegment>,
        sleeveDirection: PatternWalkingArcPositionResolver.Direction =
            PatternWalkingArcPositionResolver.Direction.FORWARD,
        armholeDirection: PatternWalkingArcPositionResolver.Direction =
            PatternWalkingArcPositionResolver.Direction.FORWARD,
        continuityToleranceCm: Double = 1e-6,
        pinToleranceCm: Double = 1e-6
    ): Result {
        if (sleeveCapPath.isEmpty() || armholePath.isEmpty()) {
            return Result(Status.EMPTY_PATH, message = "مسیر درز آستین یا حلقه خالی است.")
        }
        if (!continuityToleranceCm.isFinite() || continuityToleranceCm < 0.0 ||
            !pinToleranceCm.isFinite() || pinToleranceCm < 0.0
        ) return Result(Status.INVALID_GEOMETRY, message = "تلرانس اتصال معتبر نیست.")

        val sleeve = orient(sleeveCapPath, sleeveDirection)
            ?: return Result(Status.INVALID_GEOMETRY, message = "هندسه تاج آستین معتبر نیست.")
        val armhole = orient(armholePath, armholeDirection)
            ?: return Result(Status.INVALID_GEOMETRY, message = "هندسه حلقه معتبر نیست.")
        if (!isContinuous(sleeve, continuityToleranceCm) ||
            !isContinuous(armhole, continuityToleranceCm)
        ) return Result(Status.DISCONNECTED_PATH, message = "قطعات مسیر درز به هم متصل نیستند.")

        val sleeveStart = sleeve.first().start
        val armholeStart = armhole.first().start
        val sleeveTangent = startTangent(sleeve.first())
            ?: return Result(Status.ZERO_START_TANGENT, message = "مماس ابتدای تاج آستین صفر است.")
        val armholeTangent = startTangent(armhole.first())
            ?: return Result(Status.ZERO_START_TANGENT, message = "مماس ابتدای حلقه صفر است.")

        val rotation = atan2(armholeTangent.second, armholeTangent.first) -
            atan2(sleeveTangent.second, sleeveTangent.first)
        val cosine = kotlin.math.cos(rotation)
        val sine = kotlin.math.sin(rotation)
        val translatedX = armholeStart.x - (cosine * sleeveStart.x - sine * sleeveStart.y)
        val translatedY = armholeStart.y - (sine * sleeveStart.x + cosine * sleeveStart.y)
        val transform = try {
            PatternRigidTransform2D(rotation, translatedX, translatedY)
        } catch (_: IllegalArgumentException) {
            return Result(Status.INVALID_GEOMETRY, message = "تبدیل اولیه آستین معتبر نیست.")
        }
        val state = try {
            PatternSleeveWalkingState(
                side = side,
                transform = transform,
                activePivot = PatternWalkingPivot(sleeveStart, armholeStart),
                pinToleranceCm = pinToleranceCm
            )
        } catch (_: IllegalArgumentException) {
            return Result(Status.INVALID_GEOMETRY, message = "پین آغازین دوخت قابل تثبیت نیست.")
        }
        return Result(Status.READY, state, sleeve, armhole)
    }

    private fun orient(
        path: List<PatternSegment>,
        direction: PatternWalkingArcPositionResolver.Direction
    ): List<PatternSegment>? {
        val result = if (direction == PatternWalkingArcPositionResolver.Direction.FORWARD) {
            path.toList()
        } else {
            path.asReversed().map(::reverse)
        }
        return if (result.all(::isFinite)) result else null
    }

    private fun reverse(segment: PatternSegment): PatternSegment = when (segment) {
        is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
        is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
            segment.end, segment.control2, segment.control1, segment.start
        )
    }

    private fun isFinite(segment: PatternSegment): Boolean = when (segment) {
        is PatternSegment.Line -> segment.start.isFinite() && segment.end.isFinite()
        is PatternSegment.CubicBezier -> segment.start.isFinite() &&
            segment.control1.isFinite() && segment.control2.isFinite() && segment.end.isFinite()
    }

    private fun isContinuous(path: List<PatternSegment>, tolerance: Double): Boolean =
        path.zipWithNext().all { (first, second) ->
            first.end.distanceTo(second.start) <= tolerance
        }

    private fun startTangent(segment: PatternSegment): Pair<Double, Double>? {
        val candidates = when (segment) {
            is PatternSegment.Line -> listOf(
                segment.end.x - segment.start.x to segment.end.y - segment.start.y
            )
            is PatternSegment.CubicBezier -> listOf(
                segment.control1.x - segment.start.x to segment.control1.y - segment.start.y,
                segment.control2.x - segment.start.x to segment.control2.y - segment.start.y,
                segment.end.x - segment.start.x to segment.end.y - segment.start.y
            )
        }
        return candidates.firstOrNull { (x, y) ->
            x.isFinite() && y.isFinite() && hypot(x, y) > 1e-12
        }
    }
}
