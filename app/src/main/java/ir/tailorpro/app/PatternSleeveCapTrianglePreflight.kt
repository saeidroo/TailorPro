package ir.tailorpro.app

import kotlin.math.sqrt

/**
 * Source-oriented preflight for the basic sleeve triangle.
 *
 * Armstrong, Patternmaking for Fashion Design, 5th ed., Ch. 3, Fig. 2:
 * the armhole reference is (front armhole + back armhole) / 2 plus 1/4 in;
 * C-E is one-half of the biceps measurement. The instructions then compare
 * the two marks and place the biceps line between them.
 *
 * This resolver reports those two reference marks. It deliberately does not
 * choose the final in-between position, invent French-curve geometry, or
 * claim that the resulting sleeve is fit-approved. The Pythagorean rise is
 * only the unadjusted right-triangle candidate when the two reference lengths
 * permit one.
 */
object PatternSleeveCapTrianglePreflight {
    enum class Status {
        READY,
        MARKS_COINCIDE,
        BICEPS_MARK_BEYOND_ARMHOLE_MARK,
        INVALID_INPUT
    }

    data class Result(
        val status: Status,
        val armholeReferenceLengthCm: Double? = null,
        val halfBicepsReferenceLengthCm: Double? = null,
        /** Positive means the half-biceps reference exceeds the armhole reference. */
        val referenceGapCm: Double? = null,
        /** Unadjusted geometric candidate only; not a selected production cap height. */
        val unadjustedCapRiseCm: Double? = null,
        val message: String? = null
    )

    fun resolve(
        frontArmholeLengthCm: Double,
        backArmholeLengthCm: Double,
        bicepsWidthCm: Double,
        armholeAllowanceCm: Double = ARMHOLE_REFERENCE_ALLOWANCE_CM
    ): Result {
        if (!frontArmholeLengthCm.isFinite() || frontArmholeLengthCm <= 0.0 ||
            !backArmholeLengthCm.isFinite() || backArmholeLengthCm <= 0.0 ||
            !bicepsWidthCm.isFinite() || bicepsWidthCm <= 0.0 ||
            !armholeAllowanceCm.isFinite() || armholeAllowanceCm < 0.0
        ) return Result(
            status = Status.INVALID_INPUT,
            message = "Sleeve-triangle reference measurements must be finite and positive."
        )

        val armholeReference = (frontArmholeLengthCm + backArmholeLengthCm) / 2.0 +
            armholeAllowanceCm
        val halfBicepsReference = bicepsWidthCm / 2.0
        if (!armholeReference.isFinite() || !halfBicepsReference.isFinite()) {
            return Result(
                status = Status.INVALID_INPUT,
                message = "Sleeve-triangle reference calculation exceeded the numeric range."
            )
        }

        val gap = halfBicepsReference - armholeReference
        if (kotlin.math.abs(gap) <= REFERENCE_COINCIDENCE_TOLERANCE_CM) {
            return Result(
                status = Status.MARKS_COINCIDE,
                armholeReferenceLengthCm = armholeReference,
                halfBicepsReferenceLengthCm = halfBicepsReference,
                referenceGapCm = gap,
                unadjustedCapRiseCm = 0.0,
                message = "The two source reference marks coincide; no positive unadjusted cap rise is defined."
            )
        }
        if (gap > 0.0) {
            return Result(
                status = Status.BICEPS_MARK_BEYOND_ARMHOLE_MARK,
                armholeReferenceLengthCm = armholeReference,
                halfBicepsReferenceLengthCm = halfBicepsReference,
                referenceGapCm = gap,
                message = "The half-biceps reference exceeds the armhole reference; the source method calls for balancing the two marks."
            )
        }

        val riseSquared = (armholeReference - halfBicepsReference) *
            (armholeReference + halfBicepsReference)
        if (!riseSquared.isFinite() || riseSquared <= 0.0) {
            return Result(
                status = Status.INVALID_INPUT,
                armholeReferenceLengthCm = armholeReference,
                halfBicepsReferenceLengthCm = halfBicepsReference,
                referenceGapCm = gap,
                message = "The unadjusted sleeve-triangle rise is not numerically valid."
            )
        }
        return Result(
            status = Status.READY,
            armholeReferenceLengthCm = armholeReference,
            halfBicepsReferenceLengthCm = halfBicepsReference,
            referenceGapCm = gap,
            unadjustedCapRiseCm = sqrt(riseSquared)
        )
    }

    const val ARMHOLE_REFERENCE_ALLOWANCE_CM = 0.635 // 1/4 inch
    private const val REFERENCE_COINCIDENCE_TOLERANCE_CM = 1e-9
}
