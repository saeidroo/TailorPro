package ir.tailorpro.app

import kotlin.math.abs

/**
 * Fail-closed endpoint checks for sleeve walking.
 *
 * Progress and measured lengths are cumulative arc distances from the same
 * oriented traversal start. Measurement uncertainty is added to the drafting
 * tolerance; invalid values never count as completion.
 */
object PatternSleeveWalkingPathCompletionValidator {
    fun reachedEnd(
        progressCm: Double,
        measuredLengthCm: Double,
        estimatedAbsoluteErrorCm: Double,
        toleranceCm: Double
    ): Boolean {
        if (!progressCm.isFinite() || progressCm < 0.0 ||
            !measuredLengthCm.isFinite() || measuredLengthCm <= 0.0 ||
            !estimatedAbsoluteErrorCm.isFinite() || estimatedAbsoluteErrorCm < 0.0 ||
            !toleranceCm.isFinite() || toleranceCm <= 0.0
        ) return false

        val allowed = toleranceCm + estimatedAbsoluteErrorCm
        return abs(progressCm - measuredLengthCm) <= allowed &&
            progressCm <= measuredLengthCm + allowed
    }

    fun allReachedEnd(
        frontSleeveProgressCm: Double,
        frontSleeveLengthCm: Double,
        frontSleeveErrorCm: Double,
        frontArmholeProgressCm: Double,
        frontArmholeLengthCm: Double,
        frontArmholeErrorCm: Double,
        backSleeveProgressCm: Double,
        backSleeveLengthCm: Double,
        backSleeveErrorCm: Double,
        backArmholeProgressCm: Double,
        backArmholeLengthCm: Double,
        backArmholeErrorCm: Double,
        toleranceCm: Double
    ): Boolean =
        reachedEnd(frontSleeveProgressCm, frontSleeveLengthCm, frontSleeveErrorCm, toleranceCm) &&
            reachedEnd(frontArmholeProgressCm, frontArmholeLengthCm, frontArmholeErrorCm, toleranceCm) &&
            reachedEnd(backSleeveProgressCm, backSleeveLengthCm, backSleeveErrorCm, toleranceCm) &&
            reachedEnd(backArmholeProgressCm, backArmholeLengthCm, backArmholeErrorCm, toleranceCm)
}
