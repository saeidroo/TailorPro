package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternWalkingPathLocationResolverTest {
    @Test
    fun retainsDistinctPathBranchesThatShareTheSameCoordinate() {
        val origin = PatternPointCm(0.0, 0.0)
        val path = listOf(
            PatternSegment.Line(origin, PatternPointCm(4.0, 0.0)),
            PatternSegment.Line(origin, PatternPointCm(0.0, 4.0))
        )

        val locations = PatternWalkingPathLocationResolver.findLocations(
            path, origin, 1e-8
        )

        assertEquals(2, locations.size)
        assertTrue(
            PatternWalkingPathLocationResolver.samePathLocation(
                locations[0],
                PatternWalkingPathLocationResolver.Location(0, 0.0)
            )
        )
        assertFalse(
            PatternWalkingPathLocationResolver.samePathLocation(
                locations[0],
                locations[1]
            )
        )
    }

    @Test
    fun mergesOnlyAdjacentSegmentEndpointRepresentations() {
        val first = PatternWalkingPathLocationResolver.Location(0, 1.0)
        val next = PatternWalkingPathLocationResolver.Location(1, 0.0)
        val separate = PatternWalkingPathLocationResolver.Location(2, 0.0)

        assertTrue(PatternWalkingPathLocationResolver.samePathLocation(first, next))
        assertFalse(PatternWalkingPathLocationResolver.samePathLocation(first, separate))
    }

    @Test
    fun findsCubicParameterForKnownPoint() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 3.0),
            PatternPointCm(3.0, 3.0),
            PatternPointCm(3.0, 0.0)
        )
        val t = 0.375
        val u = 1.0 - t
        val point = PatternPointCm(
            9.0 * u * t * t + 3.0 * t * t * t,
            9.0 * u * u * t + 9.0 * u * t * t
        )

        val locations = PatternWalkingPathLocationResolver.findLocations(
            listOf(curve), point, 1e-7
        )

        assertTrue(locations.any { kotlin.math.abs(it.parameter - t) < 1e-6 })
    }
}
