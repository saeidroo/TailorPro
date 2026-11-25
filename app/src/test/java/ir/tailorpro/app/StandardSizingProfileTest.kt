package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandardSizingProfileTest {

    private fun profile(
        status: StandardSizingProfileStatus = StandardSizingProfileStatus.DRAFT,
        rights: StandardSizingRightsStatus = StandardSizingRightsStatus.UNKNOWN,
        body: Map<GarmentMeasurementKey, Double> = mapOf(GarmentMeasurementKey.BUST to 88.0)
    ) = StandardSizingProfile(
        profileId = "women-blouse-test-m",
        version = 1,
        group = StandardSizingGroup.WOMEN,
        garmentTypes = setOf(StandardSizingGarmentType.BLOUSE),
        sourceSizeCode = "M",
        displaySizeLabel = "M",
        ageMinYears = 18,
        ageMaxYears = 99,
        sourceStandardId = "TEST-STANDARD",
        sourceEdition = "2025",
        sourceUrl = "https://example.org/standard",
        rightsStatus = rights,
        status = status,
        bodyDimensions = StandardBodyDimensions(body)
    )

    @Test
    fun draftProfileIsNeverSelectable() {
        val candidate = profile()
        assertTrue(StandardSizingProfileValidator.validate(candidate).isValid)
        assertFalse(candidate.isEligibleForSelection)
        assertNull(StandardSizingProfileCatalog.findUnique(
            StandardSizingQuery(StandardSizingGroup.WOMEN, StandardSizingGarmentType.BLOUSE, 30)
        ))
    }

    @Test
    fun verifiedProfileRequiresExplicitReuseRights() {
        val candidate = profile(
            status = StandardSizingProfileStatus.VERIFIED,
            rights = StandardSizingRightsStatus.UNKNOWN
        )
        assertFalse(candidate.isEligibleForSelection)
        assertFalse(StandardSizingProfileValidator.validate(candidate).isValid)
    }

    @Test
    fun garmentDimensionsCannotBeStoredAsBodyReference() {
        val candidate = profile(body = mapOf(GarmentMeasurementKey.DRESS_LENGTH to 100.0))
        assertFalse(StandardSizingProfileValidator.validate(candidate).isValid)
    }

    @Test
    fun invalidBodyValuesAreRejected() {
        val candidate = profile(body = mapOf(GarmentMeasurementKey.BUST to Double.NaN))
        assertFalse(StandardSizingProfileValidator.validate(candidate).isValid)
    }

    @Test
    fun basicBlouseCannotBeDraftedFromOnlyBustAndWaistReferences() {
        val candidate = profile(
            status = StandardSizingProfileStatus.VERIFIED,
            rights = StandardSizingRightsStatus.PUBLICLY_REUSABLE,
            body = mapOf(
                GarmentMeasurementKey.BUST to 88.0,
                GarmentMeasurementKey.WAIST to 70.0
            )
        )
        assertFalse(StandardSizingProfileCatalog.canDraftBasicBlouse(candidate))
        assertEquals(29, StandardSizingProfileCatalog.missingBasicBlousePatternInputs(candidate).size)
    }
}
