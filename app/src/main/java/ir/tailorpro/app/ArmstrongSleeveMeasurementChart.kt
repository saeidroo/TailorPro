package ir.tailorpro.app

/**
 * Fifth-edition Armstrong basic-sleeve measurement chart (printed page 62).
 *
 * Chart values are source data, converted from inches to centimetres without
 * interpolation or extrapolation. A grade is an explicit sizing choice; the
 * engine must not infer it from one body measurement or silently choose the
 * nearest grade.
 */
data class ArmstrongSleeveGrade(
    val grade: Int,
    val sleeveLengthCm: Double,
    val capHeightCm: Double,
    val bicepsPatternWidthCm: Double
)

object ArmstrongSleeveMeasurementChart {
    const val SOURCE_TITLE = "Patternmaking for Fashion Design"
    const val SOURCE_AUTHOR = "Helen Joseph-Armstrong"
    const val SOURCE_EDITION = "5th edition"
    const val SOURCE_CHAPTER = "14 — Sleeves"
    const val SOURCE_PRINTED_PAGE = 62
    const val INCH_TO_CM = 2.54

    private data class Inches(
        val grade: Int,
        val sleeveLength: Double,
        val capHeight: Double,
        val bicepsPatternWidth: Double
    )

    private val sourceRows = listOf(
        Inches(6, 21.5, 5.5, 12.25),
        Inches(8, 21.75, 5.625, 12.625),
        Inches(10, 22.0, 5.75, 13.0),
        Inches(12, 22.25, 5.875, 13.5),
        Inches(14, 22.5, 6.0, 14.0),
        Inches(16, 22.75, 6.125, 14.5),
        Inches(18, 23.0, 6.25, 15.125)
    )

    val grades: List<ArmstrongSleeveGrade> = sourceRows.map { row ->
        ArmstrongSleeveGrade(
            grade = row.grade,
            sleeveLengthCm = row.sleeveLength * INCH_TO_CM,
            capHeightCm = row.capHeight * INCH_TO_CM,
            bicepsPatternWidthCm = row.bicepsPatternWidth * INCH_TO_CM
        )
    }

    fun forGrade(grade: Int): ArmstrongSleeveGrade? =
        grades.singleOrNull { it.grade == grade }
}
