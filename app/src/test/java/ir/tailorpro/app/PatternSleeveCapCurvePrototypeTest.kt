package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveCapCurvePrototypeTest {
    private fun selectedHalfWidth(
        frontArmholeCm: Double,
        backArmholeCm: Double,
        grade: Int
    ): Double {
        val preflight = PatternSleeveCapTrianglePreflight.resolveForGrade(
            frontArmholeLengthCm = frontArmholeCm,
            backArmholeLengthCm = backArmholeCm,
            grade = grade
        )
        return (
            preflight.bicepsLineMinimumOffsetCm!! +
                preflight.bicepsLineMaximumOffsetCm!!
            ) / 2.0
    }

    @Test
    fun createsFourSmoothCubicSegmentsPerCapHalfThroughAllSourceGuideMarks() {
        val frontLength = 25.0
        val backLength = 25.0
        val grade = 18
        val halfWidth = selectedHalfWidth(frontLength, backLength, grade)
        val landmarks = PatternSleeveCapLandmarkBuilder.resolve(
            frontArmholeLengthCm = frontLength,
            backArmholeLengthCm = backLength,
            grade = grade,
            selectedBicepsHalfWidthCm = halfWidth
        )
        val result = PatternSleeveCapCurvePrototype.create(
            frontArmholeLengthCm = frontLength,
            backArmholeLengthCm = backLength,
            grade = grade,
            selectedBicepsHalfWidthCm = halfWidth,
            interpolationTension = 0.5
        )

        assertEquals(PatternSleeveCapCurvePrototype.Status.READY, result.status)
        val front = result.frontCapEdge!!
        val back = result.backCapEdge!!
        assertEquals(4, front.segments.size)
        assertEquals(4, back.segments.size)
        assertEquals(
            listOf(
                landmarks.pointA,
                landmarks.frontL!!.point,
                landmarks.frontM!!.point,
                landmarks.frontN!!.point,
                landmarks.pointF
            ),
            listOf(front.segments.first().start) + front.segments.map { it.end }
        )
        assertEquals(
            listOf(
                landmarks.pointA,
                landmarks.backK!!.point,
                landmarks.backH!!.point,
                landmarks.backG!!.point,
                landmarks.pointE
            ),
            listOf(back.segments.first().start) + back.segments.map { it.end }
        )

        listOf(front, back).forEach { edge ->
            edge.segments.zipWithNext().forEach { (first, second) ->
                val firstCubic = first as PatternSegment.CubicBezier
                val secondCubic = second as PatternSegment.CubicBezier
                assertEquals(firstCubic.end, secondCubic.start)
                assertEquals(
                    firstCubic.end.x - firstCubic.control2.x,
                    secondCubic.control1.x - secondCubic.start.x,
                    1e-8
                )
                assertEquals(
                    firstCubic.end.y - firstCubic.control2.y,
                    secondCubic.control1.y - secondCubic.start.y,
                    1e-8
                )
            }
        }
        assertNotNull(result.frontCapLengthCm)
        assertNotNull(result.backCapLengthCm)
    }

    @Test
    fun evaluatesTotalCapEaseAgainstSourceGradeRangeWithoutSplittingItByHalf() {
        val frontLength = 22.881180676
        val backLength = 22.285
        val grade = 16
        val result = PatternSleeveCapCurvePrototype.create(
            frontArmholeLengthCm = frontLength,
            backArmholeLengthCm = backLength,
            grade = grade,
            selectedBicepsHalfWidthCm = selectedHalfWidth(frontLength, backLength, grade),
            interpolationTension = 0.5
        )

        assertEquals(PatternSleeveCapCurvePrototype.Status.READY, result.status)
        assertEquals(3.175, result.sourceEaseMinimumCm!!, 1e-9)
        assertEquals(3.81, result.sourceEaseMaximumCm!!, 1e-9)
        assertTrue("totalEase=${result.totalCapEaseCm}", result.totalCapEaseCm!! in 3.175..3.81)
        assertEquals(
            PatternSleeveCapCurvePrototype.SourceEaseAssessment.WITHIN_SOURCE_RANGE,
            result.easeAssessment
        )
    }

    @Test
    fun reportsExcessiveTotalEaseForAnIncompatibleBodyAndChartGrade() {
        val frontLength = 22.881180676
        val backLength = 22.285
        val grade = 18
        val result = PatternSleeveCapCurvePrototype.create(
            frontArmholeLengthCm = frontLength,
            backArmholeLengthCm = backLength,
            grade = grade,
            selectedBicepsHalfWidthCm = selectedHalfWidth(frontLength, backLength, grade),
            interpolationTension = 0.5
        )

        assertEquals(PatternSleeveCapCurvePrototype.Status.READY, result.status)
        assertTrue("totalEase=${result.totalCapEaseCm}", result.totalCapEaseCm!! > result.sourceEaseMaximumCm!!)
        assertEquals(
            PatternSleeveCapCurvePrototype.SourceEaseAssessment.ABOVE_SOURCE_RANGE,
            result.easeAssessment
        )
        assertTrue(result.frontCapLengthCm!! > 0.0)
        assertTrue(result.backCapLengthCm!! > 0.0)
    }

    @Test
    fun rejectsInvalidTensionUnknownGradeAndOutOfIntervalBicepsLine() {
        val invalidTension = PatternSleeveCapCurvePrototype.create(
            frontArmholeLengthCm = 25.0,
            backArmholeLengthCm = 25.0,
            grade = 18,
            selectedBicepsHalfWidthCm = 19.5,
            interpolationTension = 0.0
        )
        assertEquals(
            PatternSleeveCapCurvePrototype.Status.INVALID_INPUT,
            invalidTension.status
        )

        val unknownGrade = PatternSleeveCapCurvePrototype.create(
            frontArmholeLengthCm = 25.0,
            backArmholeLengthCm = 25.0,
            grade = 17,
            selectedBicepsHalfWidthCm = 19.5,
            interpolationTension = 0.5
        )
        assertEquals(
            PatternSleeveCapCurvePrototype.Status.LANDMARK_PRECHECK_REJECTED,
            unknownGrade.status
        )

        val outsideMarks = PatternSleeveCapCurvePrototype.create(
            frontArmholeLengthCm = 25.0,
            backArmholeLengthCm = 25.0,
            grade = 18,
            selectedBicepsHalfWidthCm = 1.0,
            interpolationTension = 0.5
        )
        assertEquals(
            PatternSleeveCapCurvePrototype.Status.LANDMARK_PRECHECK_REJECTED,
            outsideMarks.status
        )
    }

    @Test
    fun sourceEaseRangesAreGradeDependent() {
        assertEquals(
            1.125 * 2.54,
            PatternSleeveCapCurvePrototype.sourceEaseRangeCm(8).first,
            1e-9
        )
        assertEquals(
            1.25 * 2.54,
            PatternSleeveCapCurvePrototype.sourceEaseRangeCm(8).second,
            1e-9
        )
        assertEquals(
            1.25 * 2.54,
            PatternSleeveCapCurvePrototype.sourceEaseRangeCm(10).first,
            1e-9
        )
        assertEquals(
            1.5 * 2.54,
            PatternSleeveCapCurvePrototype.sourceEaseRangeCm(10).second,
            1e-9
        )
    }
}
