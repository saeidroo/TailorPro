package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveCapLandmarkBuilderTest {
    private fun validTriangle() =
        PatternSleeveCapTrianglePreflight.resolveForGrade(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            grade = 14
        )

    @Test
    fun createsSourceTriangleAndSixQuarterStationCurveGuideMarks() {
        val preflight = validTriangle()
        val halfWidth = (
            preflight.bicepsLineMinimumOffsetCm!! +
                preflight.bicepsLineMaximumOffsetCm!!
            ) / 2.0
        val result = PatternSleeveCapLandmarkBuilder.resolve(
            frontArmholeLengthCm = 20.0,
            backArmholeLengthCm = 22.0,
            grade = 14,
            selectedBicepsHalfWidthCm = halfWidth
        )

        assertEquals(PatternSleeveCapLandmarkBuilder.Status.READY, result.status)
        assertEquals(14, result.sourceGrade)
        assertEquals(15.24, result.capHeightCm!!, 1e-9)
        assertEquals(PatternPointCm(0.0, 0.0), result.pointA)
        assertEquals(PatternPointCm(0.0, 15.24), result.pointC)
        assertEquals(PatternPointCm(-halfWidth, 15.24), result.pointE)
        assertEquals(PatternPointCm(halfWidth, 15.24), result.pointF)

        assertEquals(5.0 / 8.0 * 2.54, result.backK!!.signedOffsetCm, 1e-9)
        assertEquals(1.0 / 4.0 * 2.54, result.backH!!.signedOffsetCm, 1e-9)
        assertEquals(-3.0 / 8.0 * 2.54, result.backG!!.signedOffsetCm, 1e-9)
        assertEquals(3.0 / 4.0 * 2.54, result.frontL!!.signedOffsetCm, 1e-9)
        assertEquals(3.0 / 16.0 * 2.54, result.frontM!!.signedOffsetCm, 1e-9)
        assertEquals(-1.0 / 2.0 * 2.54, result.frontN!!.signedOffsetCm, 1e-9)
    }

    @Test
    fun eachGuideMarkUsesItsSpecifiedQuarterStationAndPerpendicularOffset() {
        val preflight = validTriangle()
        val halfWidth = (
            preflight.bicepsLineMinimumOffsetCm!! +
                preflight.bicepsLineMaximumOffsetCm!!
            ) / 2.0
        val result = PatternSleeveCapLandmarkBuilder.resolve(20.0, 22.0, 14, halfWidth)
        val a = result.pointA!!

        listOf(
            Triple(result.backK!!, 0.25, -1.0),
            Triple(result.backH!!, 0.50, -1.0),
            Triple(result.backG!!, 0.75, -1.0),
            Triple(result.frontL!!, 0.25, 1.0),
            Triple(result.frontM!!, 0.50, 1.0),
            Triple(result.frontN!!, 0.75, 1.0)
        ).forEach { (landmark, fraction, sideSign) ->
            assertEquals(
                result.selectedBicepsHalfWidthCm!! * fraction * sideSign,
                landmark.basePoint.x,
                1e-9
            )
            assertEquals(
                a.y + (result.capHeightCm!! * fraction),
                landmark.basePoint.y,
                1e-9
            )
            assertEquals(
                kotlin.math.abs(landmark.signedOffsetCm),
                landmark.point.distanceTo(landmark.basePoint),
                1e-9
            )
            val dx = landmark.basePoint.x - a.x
            val dy = landmark.basePoint.y - a.y
            val ox = landmark.point.x - landmark.basePoint.x
            val oy = landmark.point.y - landmark.basePoint.y
            assertEquals(0.0, dx * ox + dy * oy, 1e-7)
        }
    }

    @Test
    fun rejectsSelectedBicepsLineOutsideTheTwoSourceMarks() {
        val preflight = validTriangle()
        val below = preflight.bicepsLineMinimumOffsetCm!! - 0.1
        val result = PatternSleeveCapLandmarkBuilder.resolve(20.0, 22.0, 14, below)

        assertEquals(
            PatternSleeveCapLandmarkBuilder.Status.BICEPS_LINE_OUTSIDE_REFERENCE_MARKS,
            result.status
        )
        assertNull(result.pointA)
        assertNull(result.frontL)
    }

    @Test
    fun rejectsUnknownChartGradeWithoutCreatingCurveLandmarks() {
        val result = PatternSleeveCapLandmarkBuilder.resolve(20.0, 22.0, 13, 16.0)

        assertEquals(
            PatternSleeveCapLandmarkBuilder.Status.TRIANGLE_PRECHECK_REJECTED,
            result.status
        )
        assertNull(result.pointA)
        assertNull(result.backK)
    }

    @Test
    fun exposesAllRequiredLandmarksOnlyWhenPreflightPasses() {
        val preflight = validTriangle()
        val halfWidth = (
            preflight.bicepsLineMinimumOffsetCm!! +
                preflight.bicepsLineMaximumOffsetCm!!
            ) / 2.0
        val result = PatternSleeveCapLandmarkBuilder.resolve(20.0, 22.0, 14, halfWidth)

        listOf(
            result.pointA, result.pointC, result.pointE, result.pointF,
            result.backG?.point, result.backH?.point, result.backK?.point,
            result.frontL?.point, result.frontM?.point, result.frontN?.point
        ).forEach { point -> assertNotNull(point) }
        assertTrue(listOf(
            result.backG!!.point, result.backH!!.point, result.backK!!.point,
            result.frontL!!.point, result.frontM!!.point, result.frontN!!.point
        ).all { it.isFinite() })
    }
}
