package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveCapHeightFromArmholeDepthTest {
    @Test
    fun derivesCapHeightFromVerticalArmholeDepthPlusThreeEighthsInch() {
        val result = PatternSleeveCapHeightFromArmholeDepth.resolve(
            frontShoulderTip = PatternPointCm(10.0, 4.0),
            frontArmholeDepthPoint = PatternPointCm(16.0, 19.0),
            backShoulderTip = PatternPointCm(8.0, 5.0),
            backArmholeDepthPoint = PatternPointCm(14.0, 20.0)
        )

        assertEquals(PatternSleeveCapHeightFromArmholeDepth.Status.READY, result.status)
        assertEquals(15.0, result.frontVerticalDepthCm!!, 1e-9)
        assertEquals(15.0, result.backVerticalDepthCm!!, 1e-9)
        assertEquals(15.9525, result.frontCapHeightCm!!, 1e-9)
        assertEquals(15.9525, result.backCapHeightCm!!, 1e-9)
        assertEquals(15.9525, result.capHeightCm!!, 1e-9)
        assertEquals(0.0, result.differenceCm!!, 1e-9)
    }

    @Test
    fun comparesVerticalDistanceAndDoesNotUseDiagonalPointDistance() {
        val result = PatternSleeveCapHeightFromArmholeDepth.resolve(
            frontShoulderTip = PatternPointCm(0.0, 3.0),
            frontArmholeDepthPoint = PatternPointCm(50.0, 18.0),
            backShoulderTip = PatternPointCm(200.0, 9.0),
            backArmholeDepthPoint = PatternPointCm(-20.0, 24.0)
        )

        assertEquals(PatternSleeveCapHeightFromArmholeDepth.Status.READY, result.status)
        assertEquals(15.0, result.frontVerticalDepthCm!!, 1e-9)
        assertEquals(15.0, result.backVerticalDepthCm!!, 1e-9)
    }

    @Test
    fun refusesToAverageFrontAndBackDepthMismatch() {
        val result = PatternSleeveCapHeightFromArmholeDepth.resolve(
            frontShoulderTip = PatternPointCm(0.0, 5.821804031958116),
            frontArmholeDepthPoint = PatternPointCm(20.0, 13.755676718228202),
            backShoulderTip = PatternPointCm(0.0, 5.934387443742125),
            backArmholeDepthPoint = PatternPointCm(20.0, 25.138195659919166)
        )

        assertEquals(
            PatternSleeveCapHeightFromArmholeDepth.Status.FRONT_BACK_DEPTH_MISMATCH,
            result.status
        )
        assertEquals(7.933872686270086, result.frontVerticalDepthCm!!, 1e-9)
        assertEquals(19.20380821617704, result.backVerticalDepthCm!!, 1e-9)
        assertEquals(
            0.9525 + 7.933872686270086,
            result.frontCapHeightCm!!,
            1e-9
        )
        assertEquals(
            0.9525 + 19.20380821617704,
            result.backCapHeightCm!!,
            1e-9
        )
        assertTrue(result.differenceCm!! > 11.0)
        assertNull(result.capHeightCm)
    }

    @Test
    fun numericalToleranceOnlyAllowsSubToleranceCoordinateDrift() {
        val accepted = PatternSleeveCapHeightFromArmholeDepth.resolve(
            PatternPointCm(0.0, 1.0),
            PatternPointCm(0.0, 16.0),
            PatternPointCm(0.0, 1.0000005),
            PatternPointCm(0.0, 16.0000005)
        )
        val rejected = PatternSleeveCapHeightFromArmholeDepth.resolve(
            PatternPointCm(0.0, 1.0),
            PatternPointCm(0.0, 16.0),
            PatternPointCm(0.0, 1.00001),
            PatternPointCm(0.0, 16.00002)
        )

        assertEquals(PatternSleeveCapHeightFromArmholeDepth.Status.READY, accepted.status)
        assertEquals(
            PatternSleeveCapHeightFromArmholeDepth.Status.FRONT_BACK_DEPTH_MISMATCH,
            rejected.status
        )
        assertNull(rejected.capHeightCm)
    }

    @Test
    fun rejectsInvalidOrAboveShoulderArmholeDepthPoints() {
        val invalid = listOf(
            PatternSleeveCapHeightFromArmholeDepth.resolve(
                PatternPointCm(0.0, Double.NaN),
                PatternPointCm(0.0, 18.0),
                PatternPointCm(0.0, 1.0),
                PatternPointCm(0.0, 18.0)
            ),
            PatternSleeveCapHeightFromArmholeDepth.resolve(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(0.0, 10.0),
                PatternPointCm(0.0, 1.0),
                PatternPointCm(0.0, 18.0)
            ),
            PatternSleeveCapHeightFromArmholeDepth.resolve(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(0.0, 9.0),
                PatternPointCm(0.0, 1.0),
                PatternPointCm(0.0, 18.0)
            ),
            PatternSleeveCapHeightFromArmholeDepth.resolve(
                PatternPointCm(0.0, 1.0),
                PatternPointCm(0.0, 18.0),
                PatternPointCm(0.0, 1.0),
                PatternPointCm(0.0, 18.0),
                numericalToleranceCm = -1.0
            )
        )

        assertTrue(invalid.all {
            it.status == PatternSleeveCapHeightFromArmholeDepth.Status.INVALID_INPUT
        })
        assertTrue(invalid.all { it.capHeightCm == null })
    }
    @Test
    fun currentNativeBodiceFixtureDoesNotProvideOneSharedArmholeDepthCapHeight() {
        // Mirror the current native draft's source-measurement input fixture.
        val frontCenter = BodiceCenterlineLandmarks.front(
            fullLengthCm = 45.0,
            centerLengthCm = 37.0
        )
        val backCenter = BodiceCenterlineLandmarks.back(
            fullLengthCm = 44.5,
            centerLengthCm = 42.5
        )
        val frontShoulder = BodiceShoulderLandmarks.front(
            centerline = frontCenter,
            acrossShoulderCm = 21.5,
            shoulderSlopeCm = 44.5,
            shoulderLengthCm = 14.5
        )
        val backShoulder = BodiceShoulderLandmarks.back(
            centerline = backCenter,
            acrossShoulderCm = 22.0,
            shoulderSlopeCm = 44.5,
            shoulderLengthCm = 14.5,
            backNeckWidthCm = 8.255
        )
        val frontBustWidth = 25.4 + 0.635
        val frontStrap = BodiceFrontStrapLandmark.locateN(
            pointI = frontShoulder.neckPoint,
            eLineX = frontBustWidth,
            newStrapCm = 38.0,
            waistlineY = frontCenter.pointB.y
        )
        val frontUnderarm = PatternPointCm(
            frontStrap.pointN.x,
            frontStrap.pointN.y - 20.0
        )

        val backWaistWidth = 16.8275 + 0.635 + 3.81
        val backUnderarmWidth = 21.9075 + 1.905
        val backPointM = PatternPointCm(backWaistWidth, backCenter.pointB.y + 0.47625)
        val horizontalRun = backUnderarmWidth - backPointM.x
        val verticalRun = kotlin.math.sqrt(20.0 * 20.0 - horizontalRun * horizontalRun)
        val backUnderarm = PatternPointCm(
            backUnderarmWidth,
            backPointM.y - verticalRun
        )

        val result = PatternSleeveCapHeightFromArmholeDepth.resolve(
            frontShoulderTip = frontShoulder.shoulderTip,
            frontArmholeDepthPoint = frontUnderarm,
            backShoulderTip = backShoulder.shoulderTip,
            backArmholeDepthPoint = backUnderarm
        )

        assertEquals(
            PatternSleeveCapHeightFromArmholeDepth.Status.FRONT_BACK_DEPTH_MISMATCH,
            result.status
        )
        assertEquals(7.933872686270086, result.frontVerticalDepthCm!!, 1e-8)
        assertEquals(19.20380821617704, result.backVerticalDepthCm!!, 1e-8)
        assertTrue(result.differenceCm!! > 11.0)
        assertNull(result.capHeightCm)
    }

}
