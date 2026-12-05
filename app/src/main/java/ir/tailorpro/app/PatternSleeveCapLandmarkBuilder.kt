package ir.tailorpro.app

import kotlin.math.hypot

/**
 * Construction landmarks for the Armstrong basic sleeve-cap triangle.
 *
 * The source defines the A/C/E/F triangle and then places the G/H/K and
 * L/M/N curve-guide marks at quarter stations with stated square offsets.
 * This builder returns the construction points only; it deliberately does
 * not pretend that the French-curve instruction defines a unique cubic curve.
 */
object PatternSleeveCapLandmarkBuilder {
    enum class Status {
        READY,
        INVALID_INPUT,
        TRIANGLE_PRECHECK_REJECTED,
        BICEPS_LINE_OUTSIDE_REFERENCE_MARKS
    }

    data class OffsetLandmark(
        val point: PatternPointCm,
        val basePoint: PatternPointCm,
        /** Positive is source "out"; negative is source "in". */
        val signedOffsetCm: Double
    )

    data class Result(
        val status: Status,
        val sourceGrade: Int? = null,
        val capHeightCm: Double? = null,
        val armholeReferenceLengthCm: Double? = null,
        val armholeMarkFromCenterCm: Double? = null,
        val halfBicepsReferenceMarkCm: Double? = null,
        val selectedBicepsHalfWidthCm: Double? = null,
        val pointA: PatternPointCm? = null,
        val pointC: PatternPointCm? = null,
        val pointE: PatternPointCm? = null,
        val pointF: PatternPointCm? = null,
        val backG: OffsetLandmark? = null,
        val backH: OffsetLandmark? = null,
        val backK: OffsetLandmark? = null,
        val frontL: OffsetLandmark? = null,
        val frontM: OffsetLandmark? = null,
        val frontN: OffsetLandmark? = null,
        val message: String? = null
    )

    fun resolve(
        frontArmholeLengthCm: Double,
        backArmholeLengthCm: Double,
        grade: Int,
        selectedBicepsHalfWidthCm: Double
    ): Result {
        if (!selectedBicepsHalfWidthCm.isFinite() || selectedBicepsHalfWidthCm <= 0.0) {
            return Result(
                status = Status.INVALID_INPUT,
                message = "Selected biceps half-width must be finite and positive."
            )
        }

        val triangle = PatternSleeveCapTrianglePreflight.resolveForGrade(
            frontArmholeLengthCm = frontArmholeLengthCm,
            backArmholeLengthCm = backArmholeLengthCm,
            grade = grade
        )
        if (triangle.status != PatternSleeveCapTrianglePreflight.Status.MARKS_NEED_BALANCING &&
            triangle.status != PatternSleeveCapTrianglePreflight.Status.MARKS_COINCIDE
        ) return Result(
            status = Status.TRIANGLE_PRECHECK_REJECTED,
            sourceGrade = triangle.sourceGrade,
            armholeReferenceLengthCm = triangle.armholeMeasurementCm,
            armholeMarkFromCenterCm = triangle.armholeMarkFromCenterCm,
            halfBicepsReferenceMarkCm = triangle.halfBicepsMarkCm,
            message = triangle.message ?: triangle.status.name
        )

        val minimum = triangle.bicepsLineMinimumOffsetCm
            ?: return Result(Status.TRIANGLE_PRECHECK_REJECTED, message = "Missing lower biceps mark.")
        val maximum = triangle.bicepsLineMaximumOffsetCm
            ?: return Result(Status.TRIANGLE_PRECHECK_REJECTED, message = "Missing upper biceps mark.")
        if (selectedBicepsHalfWidthCm < minimum - POSITION_TOLERANCE_CM ||
            selectedBicepsHalfWidthCm > maximum + POSITION_TOLERANCE_CM
        ) return Result(
            status = Status.BICEPS_LINE_OUTSIDE_REFERENCE_MARKS,
            sourceGrade = triangle.sourceGrade,
            capHeightCm = triangle.capHeightCm,
            armholeReferenceLengthCm = triangle.armholeMeasurementCm,
            armholeMarkFromCenterCm = triangle.armholeMarkFromCenterCm,
            halfBicepsReferenceMarkCm = triangle.halfBicepsMarkCm,
            selectedBicepsHalfWidthCm = selectedBicepsHalfWidthCm,
            message = "The selected biceps line must lie between the two source construction marks."
        )

        val capHeight = triangle.capHeightCm
            ?: return Result(Status.TRIANGLE_PRECHECK_REJECTED, message = "Missing cap height.")
        val a = PatternPointCm(0.0, 0.0)
        val c = PatternPointCm(0.0, capHeight)
        val e = PatternPointCm(-selectedBicepsHalfWidthCm, capHeight)
        val f = PatternPointCm(selectedBicepsHalfWidthCm, capHeight)

        fun landmark(
            end: PatternPointCm,
            fraction: Double,
            outwardOffsetCm: Double
        ): OffsetLandmark {
            val dx = end.x - a.x
            val dy = end.y - a.y
            val diagonalLength = hypot(dx, dy)
            check(diagonalLength.isFinite() && diagonalLength > 0.0)
            val base = PatternPointCm(
                a.x + dx * fraction,
                a.y + dy * fraction
            )
            // Outward normals are perpendicular to A–E (back) and A–F
            // (front); the sign encodes the book's "out" / "in" instruction.
            val normalX = if (end.x < 0.0) -dy / diagonalLength else dy / diagonalLength
            val normalY = -kotlin.math.abs(dx) / diagonalLength
            val point = PatternPointCm(
                base.x + normalX * outwardOffsetCm,
                base.y + normalY * outwardOffsetCm
            )
            require(point.isFinite())
            return OffsetLandmark(point, base, outwardOffsetCm)
        }

        return Result(
            status = Status.READY,
            sourceGrade = triangle.sourceGrade,
            capHeightCm = capHeight,
            armholeReferenceLengthCm = triangle.armholeMeasurementCm,
            armholeMarkFromCenterCm = triangle.armholeMarkFromCenterCm,
            halfBicepsReferenceMarkCm = triangle.halfBicepsMarkCm,
            selectedBicepsHalfWidthCm = selectedBicepsHalfWidthCm,
            pointA = a,
            pointC = c,
            pointE = e,
            pointF = f,
            backK = landmark(e, 0.25, 0.625 * INCH_TO_CM),
            backH = landmark(e, 0.50, 0.25 * INCH_TO_CM),
            backG = landmark(e, 0.75, -0.375 * INCH_TO_CM),
            frontL = landmark(f, 0.25, 0.75 * INCH_TO_CM),
            frontM = landmark(f, 0.50, 0.1875 * INCH_TO_CM),
            frontN = landmark(f, 0.75, -0.50 * INCH_TO_CM)
        )
    }

    const val INCH_TO_CM = 2.54
    private const val POSITION_TOLERANCE_CM = 1e-8
}
