package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternWalkingContactSolverTest {
    private fun line(x1: Double, y1: Double, x2: Double, y2: Double) =
        PatternSegment.Line(PatternPointCm(x1, y1), PatternPointCm(x2, y2))

    @Test
    fun detectsProperCrossingAndReturnsBothSegmentParameters() {
        val result = PatternWalkingContactSolver.solve(
            listOf(line(0.0, 0.0, 10.0, 0.0)), PatternRigidTransform2D(),
            listOf(line(5.0, -5.0, 5.0, 5.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.CROSSING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(5.0, result.contacts.single().point.x, 1e-9)
        assertEquals(0.5, result.contacts.single().firstParameter, 1e-9)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-9)
    }

    @Test
    fun distinguishesEndpointTouchFromCrossing() {
        val result = PatternWalkingContactSolver.solve(
            listOf(line(0.0, 0.0, 5.0, 0.0)), PatternRigidTransform2D(),
            listOf(line(5.0, 0.0, 5.0, 4.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(5.0, result.contacts.single().point.x, 1e-9)
    }

    @Test
    fun reportsCollinearOverlapInsteadOfInventingSingleContact() {
        val result = PatternWalkingContactSolver.solve(
            listOf(line(0.0, 0.0, 10.0, 0.0)), PatternRigidTransform2D(),
            listOf(line(4.0, 0.0, 8.0, 0.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.OVERLAPPING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(6.0, result.contacts.single().point.x, 1e-9)
    }

    @Test
    fun reportsNoContactOnlyWhenAllPairsAreSupported() {
        val result = PatternWalkingContactSolver.solve(
            listOf(line(0.0, 0.0, 2.0, 0.0)), PatternRigidTransform2D(),
            listOf(line(0.0, 2.0, 2.0, 2.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.NO_CONTACT, result.status)
        assertTrue(result.contacts.isEmpty())
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun detectsTwoCrossingsBetweenHorizontalLineAndCubicArch() {
        val cubic = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 4.0),
            PatternPointCm(4.0, 4.0), PatternPointCm(4.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(cubic), PatternRigidTransform2D(),
            listOf(line(-1.0, 2.0, 5.0, 2.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.MULTIPLE_CONTACTS, result.status)
        assertEquals(2, result.contacts.size)
        assertTrue(result.contacts.all { it.status == PatternWalkingContactStatus.CROSSING })
        assertEquals(0, result.unsupportedSegmentPairs)
        assertEquals(2.0, result.contacts[0].point.y, 1e-7)
        assertEquals(2.0, result.contacts[1].point.y, 1e-7)
    }

    @Test
    fun detectsCubicTangencyAtStationaryPointWithoutDoubleCounting() {
        val cubic = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 4.0),
            PatternPointCm(4.0, 4.0), PatternPointCm(4.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(cubic), PatternRigidTransform2D(),
            listOf(line(-1.0, 3.0, 5.0, 3.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(2.0, result.contacts.single().point.x, 1e-7)
        assertEquals(3.0, result.contacts.single().point.y, 1e-7)
        assertEquals(0.5, result.contacts.single().firstParameter, 1e-7)
    }

    @Test
    fun detectsCubicEndpointTouch() {
        val cubic = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 1.0), PatternPointCm(3.0, 1.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(cubic), PatternRigidTransform2D(),
            listOf(line(-1.0, 0.0, 1.0, 0.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(0.0, result.contacts.single().point.x, 1e-9)
        assertEquals(0.0, result.contacts.single().point.y, 1e-9)
    }

    @Test
    fun collinearCubicAndLineRemainAmbiguousInsteadOfBeingCalledTouching() {
        val cubic = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(cubic), PatternRigidTransform2D(),
            listOf(line(-1.0, 0.0, 4.0, 0.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.AMBIGUOUS, result.status)
        assertEquals(PatternWalkingContactStatus.AMBIGUOUS, result.contacts.single().status)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-9)
    }

    @Test
    fun mergesSameContactReportedByAdjacentCubicSegments() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(0.3, 0.0),
            PatternPointCm(0.7, 0.0), PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 0.0), PatternPointCm(1.3, 0.0),
            PatternPointCm(1.7, 0.0), PatternPointCm(2.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first, second), PatternRigidTransform2D(),
            listOf(line(1.0, -1.0, 1.0, 1.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(1.0, result.contacts.single().point.x, 1e-8)
        assertEquals(0.0, result.contacts.single().point.y, 1e-8)
    }

    @Test
    fun doesNotMergeDistinctContactsCloserThanSpatialTolerance() {
        val result = PatternWalkingContactSolver.solve(
            listOf(
                line(0.0, 0.0, 2.0, 0.0),
                line(0.0, 5e-8, 2.0, 5e-8)
            ),
            PatternRigidTransform2D(),
            listOf(line(1.0, -1.0, 1.0, 1.0)),
            PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.MULTIPLE_CONTACTS, result.status)
        assertEquals(2, result.contacts.size)
        assertEquals(0, result.contacts[0].firstSegmentIndex)
        assertEquals(1, result.contacts[1].firstSegmentIndex)
        assertTrue(result.contacts[0].point.distanceTo(result.contacts[1].point) < 1e-7)
    }

    @Test
    fun provesNoContactWhenCubicControlBoundsAreDisjoint() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 5.0), PatternPointCm(1.0, 7.0),
            PatternPointCm(2.0, 7.0), PatternPointCm(3.0, 5.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.NO_CONTACT, result.status)
        assertTrue(result.contacts.isEmpty())
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun cubicCubicPairFindsTwoTransverseCrossings() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(1.0, -1.0),
            PatternPointCm(2.0, -1.0), PatternPointCm(3.0, 1.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.MULTIPLE_CONTACTS, result.status)
        assertEquals(2, result.contacts.size)
        assertTrue(result.contacts.all { it.status == PatternWalkingContactStatus.CROSSING })
        assertEquals(0, result.unsupportedSegmentPairs)
        assertEquals(0.2752551, result.contacts.first().point.x, 1e-5)
        assertEquals(2.7247449, result.contacts.last().point.x, 1e-5)
    }

    @Test
    fun detectsTangencyBetweenTwoCurvedCubics() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        // منحنی دوم در t=0.5 با اول مماس است، اما انحنای متفاوتی دارد.
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.95), PatternPointCm(1.0, 1.35),
            PatternPointCm(2.0, 1.35), PatternPointCm(3.0, 1.95)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(1.5, result.contacts.single().point.x, 1e-6)
        assertEquals(1.5, result.contacts.single().point.y, 1e-6)
        assertEquals(0.5, result.contacts.single().firstParameter, 1e-5)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-5)
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun doesNotInventContactForSeparatedCurvedCubics() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.9501), PatternPointCm(1.0, 1.3501),
            PatternPointCm(2.0, 1.3501), PatternPointCm(3.0, 1.9501)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.NO_CONTACT, result.status)
        assertTrue(result.contacts.isEmpty())
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun cubicCubicTangencyAgainstUniformStraightCubicIsDetectedExactly() {
        val arch = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val tangent = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.5), PatternPointCm(1.0, 1.5),
            PatternPointCm(2.0, 1.5), PatternPointCm(3.0, 1.5)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(arch), PatternRigidTransform2D(),
            listOf(tangent), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(1.5, result.contacts.single().point.x, 1e-7)
        assertEquals(1.5, result.contacts.single().point.y, 1e-7)
        assertEquals(0.5, result.contacts.single().firstParameter, 1e-7)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-7)
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun cubicCubicTangencyIsDetectedWhenStraightCubicIsFirst() {
        val straight = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.5), PatternPointCm(1.0, 1.5),
            PatternPointCm(2.0, 1.5), PatternPointCm(3.0, 1.5)
        )
        val arch = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(straight), PatternRigidTransform2D(),
            listOf(arch), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(1.5, result.contacts.single().point.x, 1e-7)
        assertEquals(1.5, result.contacts.single().point.y, 1e-7)
        assertEquals(0.5, result.contacts.single().firstParameter, 1e-7)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-7)
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun overlappingControlBoundsDoNotCreateFalseCubicContact() {
        val upper = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(1.0, 10.0),
            PatternPointCm(2.0, 10.0), PatternPointCm(3.0, 1.0)
        )
        val lower = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, -10.0),
            PatternPointCm(2.0, -10.0), PatternPointCm(3.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(upper), PatternRigidTransform2D(),
            listOf(lower), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.NO_CONTACT, result.status)
        assertTrue(result.contacts.isEmpty())
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun cubicCubicEndpointTouchIsReportedOnce() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 1.0), PatternPointCm(3.0, 1.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 1.0), PatternPointCm(4.0, 1.0),
            PatternPointCm(5.0, 0.0), PatternPointCm(6.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(3.0, result.contacts.single().point.x, 1e-7)
        assertEquals(1.0, result.contacts.single().point.y, 1e-7)
        assertEquals(1.0, result.contacts.single().firstParameter, 1e-7)
        assertEquals(0.0, result.contacts.single().secondParameter, 1e-7)
    }

    @Test
    fun cubicCubicCrossingsAreFoundAfterRigidTransforms() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(1.0, -1.0),
            PatternPointCm(2.0, -1.0), PatternPointCm(3.0, 1.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(translateXcm = 7.0, translateYcm = -2.0),
            listOf(second), PatternRigidTransform2D(translateXcm = 7.0, translateYcm = -2.0)
        )
        assertEquals(PatternWalkingContactStatus.MULTIPLE_CONTACTS, result.status)
        assertEquals(2, result.contacts.size)
        assertEquals(7.2752551, result.contacts.first().point.x, 1e-5)
        assertEquals(-1.0, result.contacts.first().point.y, 1e-5)
        assertEquals(9.7247449, result.contacts.last().point.x, 1e-5)
        assertEquals(-1.0, result.contacts.last().point.y, 1e-5)
    }

    @Test
    fun detectsCubicEndpointTouchingInteriorOfAnotherCubic() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -1.0), PatternPointCm(2.0 / 3.0, -1.0 / 3.0),
            PatternPointCm(4.0 / 3.0, 1.0 / 3.0), PatternPointCm(2.0, 1.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.TOUCHING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(1.0, result.contacts.single().point.x, 1e-7)
        assertEquals(0.0, result.contacts.single().point.y, 1e-7)
        assertEquals(1.0, result.contacts.single().firstParameter, 1e-7)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-7)
        assertEquals(0, result.unsupportedSegmentPairs)
    }

    @Test
    fun retainsTransverseCrossingWhenAnotherRootIsTangential() {
        // اختلاف عمودی دو منحنی برابر (t - 0.25)^2 * (t - 0.75) است:
        // یک تماس مماسی در t=0.25 و یک تقاطع عرضی در t=0.75.
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -0.046875),
            PatternPointCm(1.0, 0.09895833333333333),
            PatternPointCm(2.0, -0.171875),
            PatternPointCm(3.0, 0.140625)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(first), PatternRigidTransform2D(),
            listOf(second), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.AMBIGUOUS, result.status)
        assertTrue(result.contacts.any {
            kotlin.math.abs(it.firstParameter - 0.75) < 1e-5 &&
                kotlin.math.abs(it.secondParameter - 0.75) < 1e-5 &&
                it.status == PatternWalkingContactStatus.CROSSING
        })
        assertTrue(result.unsupportedSegmentPairs > 0)
    }

    @Test
    fun coincidentCubicCurvesRemainAmbiguous() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 0.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(curve), PatternRigidTransform2D(),
            listOf(curve), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.AMBIGUOUS, result.status)
        assertEquals(1, result.unsupportedSegmentPairs)
    }

    @Test
    fun appliesRigidTransformsBeforeSolvingContact() {
        val result = PatternWalkingContactSolver.solve(
            listOf(line(0.0, 0.0, 2.0, 0.0)),
            PatternRigidTransform2D(translateYcm = 3.0),
            listOf(line(1.0, 0.0, 1.0, 4.0)), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.CROSSING, result.status)
        assertEquals(1.0, result.contacts.single().point.x, 1e-9)
        assertEquals(3.0, result.contacts.single().point.y, 1e-9)
    }

    @Test
    fun detectsCubicCrossingExactlyOnSubdivisionBoundaryWithoutDuplicates() {
        val horizontal = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val vertical = PatternSegment.CubicBezier(
            PatternPointCm(0.5, -1.0), PatternPointCm(0.5, -1.0 / 3.0),
            PatternPointCm(0.5, 1.0 / 3.0), PatternPointCm(0.5, 1.0)
        )
        val result = PatternWalkingContactSolver.solve(
            listOf(horizontal), PatternRigidTransform2D(),
            listOf(vertical), PatternRigidTransform2D()
        )
        assertEquals(PatternWalkingContactStatus.CROSSING, result.status)
        assertEquals(1, result.contacts.size)
        assertEquals(0.5, result.contacts.single().point.x, 1e-7)
        assertEquals(0.0, result.contacts.single().point.y, 1e-7)
        assertEquals(0.5, result.contacts.single().firstParameter, 1e-7)
        assertEquals(0.5, result.contacts.single().secondParameter, 1e-7)
        assertEquals(0, result.unsupportedSegmentPairs)
    }
}
