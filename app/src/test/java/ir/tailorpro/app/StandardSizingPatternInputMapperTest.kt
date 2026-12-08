package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandardSizingPatternInputMapperTest {

    private fun profile(values: Map<GarmentMeasurementKey, Double>) = StandardSizingProfile(
        profileId = "women-blouse-map-test",
        version = 1,
        group = StandardSizingGroup.WOMEN,
        garmentTypes = setOf(StandardSizingGarmentType.BLOUSE),
        sourceSizeCode = "M",
        displaySizeLabel = "M",
        sourceStandardId = "TEST",
        sourceEdition = "2025",
        sourceUrl = "https://example.org",
        rightsStatus = StandardSizingRightsStatus.PUBLICLY_REUSABLE,
        status = StandardSizingProfileStatus.VERIFIED,
        bodyDimensions = StandardBodyDimensions(values)
    )

    @Test
    fun onlyUnambiguousCircumferencesAreMappedDirectly() {
        val result = StandardSizingPatternInputMapper.map(profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0,
            GarmentMeasurementKey.SHOULDER to 38.0,
            GarmentMeasurementKey.NECK to 34.0
        )))
        assertEquals(
            setOf(
                GarmentMeasurementKey.BUST,
                GarmentMeasurementKey.WAIST,
                GarmentMeasurementKey.HIP
            ),
            result.mappedValuesCm.keys
        )
        assertFalse(result.isCompleteForCurrentBlouseEngine)
    }

    @Test
    fun standardProfileCannotInventTheRemainingBlouseInputs() {
        val result = StandardSizingPatternInputMapper.map(profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0
        )))
        assertEquals(26, result.unresolvedKeys.size)
        assertEquals(setOf(GarmentMeasurementKey.DRESS_LENGTH), result.designInputsRequired)
    }

    @Test
    fun invalidSourceValuesAreNotMapped() {
        val result = StandardSizingPatternInputMapper.map(profile(mapOf(
            GarmentMeasurementKey.BUST to Double.NaN,
            GarmentMeasurementKey.WAIST to 0.0,
            GarmentMeasurementKey.HIP to 96.0
        )))
        assertTrue(result.mappedValuesCm.isEmpty())
        assertTrue(result.unresolvedKeys.containsAll(setOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP
        )))
    }

    @Test
    fun attachingMappingsDoesNotChangeBodyReferenceValues() {
        val original = profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0
        ))
        val attached = StandardSizingPatternInputMapper.attachExactMappings(original)
        assertEquals(original.bodyDimensions, attached.bodyDimensions)
        assertEquals(3, attached.patternInputs?.valuesCm?.size)
    }
    @Test
    fun draftProfileCannotProduceAnyPatternInputMapping() {
        val draft = profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0
        )).copy(status = StandardSizingProfileStatus.DRAFT)

        val result = StandardSizingPatternInputMapper.map(draft)
        assertTrue(result.mappedValuesCm.isEmpty())
        assertEquals(29, result.unresolvedKeys.size)
    }

    @Test
    fun invalidVerifiedProfileCannotProduceAnyPatternInputMapping() {
        val invalid = profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0
        )).copy(sourceUrl = "")

        val result = StandardSizingPatternInputMapper.map(invalid)
        assertTrue(result.mappedValuesCm.isEmpty())
        assertEquals(29, result.unresolvedKeys.size)
    }

    @Test
    fun nonWomenProfileCannotMapToCurrentWomensBlouseEngine() {
        val profile = profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0
        )).copy(group = StandardSizingGroup.MEN)

        val result = StandardSizingPatternInputMapper.map(profile)
        assertTrue(result.mappedValuesCm.isEmpty())
        assertEquals(29, result.unresolvedKeys.size)
    }

    @Test
    fun nonBlouseProfileCannotMapToCurrentBlouseEngine() {
        val profile = profile(mapOf(
            GarmentMeasurementKey.BUST to 88.0,
            GarmentMeasurementKey.WAIST to 70.0,
            GarmentMeasurementKey.HIP to 96.0
        )).copy(garmentTypes = setOf(StandardSizingGarmentType.DRESS))

        val result = StandardSizingPatternInputMapper.map(profile)
        assertTrue(result.mappedValuesCm.isEmpty())
        assertEquals(29, result.unresolvedKeys.size)
    }

}
