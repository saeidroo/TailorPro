package ir.tailorpro.app

import kotlin.math.abs

/**
 * Implements the alternative cap-height method described in Armstrong,
 * Patternmaking for Fashion Design, 5th ed., p. 35:
 *
 * cap height = vertical distance from the side-seam armhole-depth mark
 * to the shoulder tip + 3/8 inch.
 *
 * The front and back values are kept independent. The helper does not average
 * mismatched sides or infer missing armhole-depth marks from bust/arm
 * circumference. A single cap height is returned only when both sides agree
 * within a caller-supplied numerical coordinate tolerance.
 */
object PatternSleeveCapHeightFromArmholeDepth {
    enum class Status {
        READY,
        FRONT_BACK_DEPTH_MISMATCH,
        INVALID_INPUT
    }

    data class Result(
        val status: Status,
        val frontVerticalDepthCm: Double? = null,
        val backVerticalDepthCm: Double? = null,
        val frontCapHeightCm: Double? = null,
        val backCapHeightCm: Double? = null,
        /** Non-null only when front and back source constructions agree. */
        val capHeightCm: Double? = null,
        val differenceCm: Double? = null,
        val message: String? = null
    )

    fun resolve(
        frontShoulderTip: PatternPointCm,
        frontArmholeDepthPoint: PatternPointCm,
        backShoulderTip: PatternPointCm,
        backArmholeDepthPoint: PatternPointCm,
        numericalToleranceCm: Double = DEFAULT_NUMERICAL_TOLERANCE_CM
    ): Result {
        val points = listOf(
            frontShoulderTip,
            frontArmholeDepthPoint,
            backShoulderTip,
            backArmholeDepthPoint
        )
        if (points.any { !it.isFinite() } ||
            !numericalToleranceCm.isFinite() || numericalToleranceCm < 0.0
        ) return Result(
            status = Status.INVALID_INPUT,
            message = "Armhole-depth landmarks and numerical tolerance must be finite."
        )

        // The source instruction is vertical, not diagonal: x displacement
        // does not contribute to the cap-height measurement.
        val frontDepth = frontArmholeDepthPoint.y - frontShoulderTip.y
        val backDepth = backArmholeDepthPoint.y - backShoulderTip.y
        if (!frontDepth.isFinite() || !backDepth.isFinite() ||
            frontDepth <= 0.0 || backDepth <= 0.0
        ) return Result(
            status = Status.INVALID_INPUT,
            frontVerticalDepthCm = frontDepth.takeIf { it.isFinite() },
            backVerticalDepthCm = backDepth.takeIf { it.isFinite() },
            message = "Each armhole-depth mark must lie below its matching shoulder tip."
        )

        val frontCapHeight = frontDepth + SHOULDER_TIP_ALLOWANCE_CM
        val backCapHeight = backDepth + SHOULDER_TIP_ALLOWANCE_CM
        val difference = abs(frontCapHeight - backCapHeight)
        if (!frontCapHeight.isFinite() || !backCapHeight.isFinite() || !difference.isFinite()) {
            return Result(
                status = Status.INVALID_INPUT,
                message = "Computed cap height exceeded the numeric range."
            )
        }
        if (difference > numericalToleranceCm) {
            return Result(
                status = Status.FRONT_BACK_DEPTH_MISMATCH,
                frontVerticalDepthCm = frontDepth,
                backVerticalDepthCm = backDepth,
                frontCapHeightCm = frontCapHeight,
                backCapHeightCm = backCapHeight,
                differenceCm = difference,
                message = "Front and back armhole-depth constructions disagree; do not average them or select one side silently."
            )
        }

        return Result(
            status = Status.READY,
            frontVerticalDepthCm = frontDepth,
            backVerticalDepthCm = backDepth,
            frontCapHeightCm = frontCapHeight,
            backCapHeightCm = backCapHeight,
            capHeightCm = (frontCapHeight + backCapHeight) / 2.0,
            differenceCm = difference
        )
    }

    const val SHOULDER_TIP_ALLOWANCE_CM = 0.9525 // 3/8 inch
    const val DEFAULT_NUMERICAL_TOLERANCE_CM = 1e-6
}
