package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildSizingAndFabricCatalogTest {

    @Test
    fun existingChildBodyReferencesRemainExplicitlyUnverified() {
        assertEquals(listOf(2, 4, 6, 8, 10, 12), ChildSizingCatalog.bodyReferences.map { it.ageYears })
        assertTrue(ChildSizingCatalog.bodyReferences.all {
            it.referenceStatus == SizingReferenceStatus.USER_SUPPLIED_UNVERIFIED
        })
        assertTrue(ChildSizingCatalog.bodyReferences.none { it.eligibleForStandardSizing })
    }

    @Test
    fun standardLookupDoesNotExposeUnverifiedChildMeasurements() {
        assertNull(ChildSizingCatalog.standardBodyReferenceForAge(2))
        assertNull(ChildSizingCatalog.standardBodyReferenceForAge(6))
        assertNull(ChildSizingCatalog.standardBodyReferenceForAge(12))
    }

    @Test
    fun verifiedReferenceRequiresAnExplicitSourceIdentifier() {
        val withoutSource = ChildBodySizeReference(
            ageYears = 8,
            bustCm = 68.5,
            waistCm = 58.5,
            hipCm = 71.0,
            backBodiceLengthCm = 30.5,
            armholeDepthCm = 14.5,
            headCircumferenceCm = 52.0,
            referenceStatus = SizingReferenceStatus.STANDARD_VERIFIED
        )
        val withSource = withoutSource.copy(sourceStandardId = "ASTM-D8521-23")

        assertFalse(withoutSource.eligibleForStandardSizing)
        assertTrue(withSource.eligibleForStandardSizing)
    }

    @Test
    fun ageLookupDoesNotInventOrInterpolateMissingAges() {
        assertNull(ChildSizingCatalog.bodyReferenceForAge(3))
        assertNull(ChildSizingCatalog.bodyReferenceForAge(5))
        assertNull(ChildSizingCatalog.bodyReferenceForAge(14))
    }
}
