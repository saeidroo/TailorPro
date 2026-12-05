package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Source-oriented geometric preflight for the basic sleeve biceps-line marks.
 *
 * Armstrong, Patternmaking for Fashion Design, 5th ed., Ch. 14, pp. 62-63:
 * (front armhole + back armhole) / 2 + 1/4 in is the A-to-biceps-line ruler
 * length. With an explicitly supplied cap height A-C, its horizontal reach
 * from C is sqrt(AE^2 - AC^2). The other reference mark C-E is half the
 * finished pattern biceps width. The source says to compare the two marks and
 * position the biceps line between them; it does not prescribe an arithmetic
 * 50/50 split or a unique final position.
 *
 * This class reports the two marks and the interval only. It never chooses
 * the final biceps line, generates a sleeve curve, or approves garment fit.
 */
object PatternSleeveCapTrianglePreflight {
    enum class Status {
        MARKS_NEED_BALANCING,
        MARKS_COINCIDE,
        CAP_HEIGHT_EXCEEDS_ARMHOLE_MEASUREMENT,
        INVALID_INPUT
    }

    data class Result(
        val status: Status,
        val armholeMeasurementCm: Double? = null,
        val capHeightCm: Double? = null,
        val halfBicepsMarkCm: Double? = null,
        val armholeMarkFromCenterCm: Double? = null,
        /** The interval bounded by the two source construction marks. */
        val bicepsLineMinimumOffsetCm: Double? = null,
        val bicepsLineMaximumOffsetCm: Double? = null,
        /** halfBicepsMarkCm - armholeMarkFromCenterCm */
        val signedMarkDifferenceCm: Double? = null,
        /** Set only when the explicit source chart grade overload was used. */
        val sourceGrade: Int? = null,
        val message: String? = null
    )

    /**
     * @param bicepsPatternWidthCm finished pattern width across the biceps line,
     * not the body's upper-arm circumference.
     * @param capHeightCm explicit A-C height from an approved size chart or
     * verified pattern specification; it is deliberately not guessed here.
     */
    fun resolve(
        frontArmholeLengthCm: Double,
        backArmholeLengthCm: Double,
        bicepsPatternWidthCm: Double,
        capHeightCm: Double,
        armholeAllowanceCm: Double = ARMHOLE_REFERENCE_ALLOWANCE_CM
    ): Result {
        if (!frontArmholeLengthCm.isFinite() || frontArmholeLengthCm <= 0.0 ||
            !backArmholeLengthCm.isFinite() || backArmholeLengthCm <= 0.0 ||
            !bicepsPatternWidthCm.isFinite() || bicepsPatternWidthCm <= 0.0 ||
            !capHeightCm.isFinite() || capHeightCm <= 0.0 ||
            !armholeAllowanceCm.isFinite() || armholeAllowanceCm < 0.0
        ) return Result(
            status = Status.INVALID_INPUT,
            message = "Sleeve-triangle inputs must be finite and positive; allowance cannot be negative."
        )

        val armholeMeasurement = (frontArmholeLengthCm + backArmholeLengthCm) / 2.0 +
            armholeAllowanceCm
        val halfBicepsMark = bicepsPatternWidthCm / 2.0
        if (!armholeMeasurement.isFinite() || !halfBicepsMark.isFinite()) {
            return Result(
                status = Status.INVALID_INPUT,
                message = "Sleeve-triangle reference calculation exceeded the numeric range."
            )
        }

        if (capHeightCm > armholeMeasurement + GEOMETRY_TOLERANCE_CM) {
            return Result(
                status = Status.CAP_HEIGHT_EXCEEDS_ARMHOLE_MEASUREMENT,
                armholeMeasurementCm = armholeMeasurement,
                capHeightCm = capHeightCm,
                halfBicepsMarkCm = halfBicepsMark,
                message = "The A-to-biceps armhole ruler length is shorter than the supplied cap height; the armhole mark cannot intersect the biceps line."
            )
        }

        val horizontalSquared = (armholeMeasurement - capHeightCm) *
            (armholeMeasurement + capHeightCm)
        if (!horizontalSquared.isFinite() || horizontalSquared < -GEOMETRY_TOLERANCE_CM) {
            return Result(
                status = Status.INVALID_INPUT,
                armholeMeasurementCm = armholeMeasurement,
                capHeightCm = capHeightCm,
                halfBicepsMarkCm = halfBicepsMark,
                message = "The sleeve-triangle reference marks could not be calculated reliably."
            )
        }
        val armholeMark = sqrt(horizontalSquared.coerceAtLeast(0.0))
        val difference = halfBicepsMark - armholeMark
        val minimum = minOf(halfBicepsMark, armholeMark)
        val maximum = maxOf(halfBicepsMark, armholeMark)
        val coincident = abs(difference) <= GEOMETRY_TOLERANCE_CM

        return Result(
            status = if (coincident) Status.MARKS_COINCIDE else Status.MARKS_NEED_BALANCING,
            armholeMeasurementCm = armholeMeasurement,
            capHeightCm = capHeightCm,
            halfBicepsMarkCm = halfBicepsMark,
            armholeMarkFromCenterCm = armholeMark,
            bicepsLineMinimumOffsetCm = minimum,
            bicepsLineMaximumOffsetCm = maximum,
            signedMarkDifferenceCm = difference,
            message = if (coincident) {
                "The two source construction marks coincide."
            } else {
                "The source construction marks differ; the final biceps line must be selected within the reported interval after the approved fitting policy is applied."
            }
        )
    }

    /**
     * Resolve the source triangle from an explicit Armstrong chart grade.
     * Grade selection is never inferred from a single customer measurement.
     */
    fun resolveForGrade(
        frontArmholeLengthCm: Double,
        backArmholeLengthCm: Double,
        grade: Int
    ): Result {
        val chart = ArmstrongSleeveMeasurementChart.forGrade(grade)
            ?: return Result(
                status = Status.INVALID_INPUT,
                message = "Sleeve chart grade $grade is not present in the supported source table."
            )
        return resolve(
            frontArmholeLengthCm = frontArmholeLengthCm,
            backArmholeLengthCm = backArmholeLengthCm,
            bicepsPatternWidthCm = chart.bicepsPatternWidthCm,
            capHeightCm = chart.capHeightCm
        ).copy(sourceGrade = grade)
    }

    const val ARMHOLE_REFERENCE_ALLOWANCE_CM = 0.635 // 1/4 inch
    private const val GEOMETRY_TOLERANCE_CM = 1e-9
}
