package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementSessionValidatorTest {
    private fun session(
        status: MeasurementSessionStatus = MeasurementSessionStatus.IN_PROGRESS
    ) = MeasurementSession(
        sessionId = "session-1",
        customerId = 12L,
        capturedAt = 1_800_000_000_000L,
        schemaVersion = 1,
        method = MeasurementCaptureMethod.BODY_TAPE,
        posture = MeasurementPosture.STANDING,
        status = status
    )

    private fun observation(
        key: GarmentMeasurementKey,
        value: Double = 20.0,
        side: MeasurementSide? = null,
        origin: MeasurementObservationOrigin = MeasurementObservationOrigin.DIRECT,
        correctionNote: String? = null,
        sessionId: String = "session-1",
        id: String = key.name
    ): MeasurementObservation {
        val protocol = MeasurementProtocolCatalog.definition(key)
        return MeasurementObservation(
            observationId = id,
            sessionId = sessionId,
            measurementKey = key,
            valueCm = value,
            side = side,
            startLandmarkId = protocol.startLandmarkId,
            endLandmarkId = protocol.endLandmarkId,
            techniqueId = protocol.techniqueId,
            origin = origin,
            correctionNote = correctionNote
        )
    }

    @Test
    fun storedEnumDecodingRejectsUnknownValuesWithoutFallback() {
        assertEquals(
            MeasurementSessionStatus.IN_PROGRESS,
            readStoredMeasurementEnum<MeasurementSessionStatus>("IN_PROGRESS", "status")
        )
        val failure = try {
            readStoredMeasurementEnum<MeasurementSessionStatus>("FUTURE_STATUS", "status")
            null
        } catch (error: IllegalStateException) {
            error
        }
        assertTrue(failure?.message?.contains("FUTURE_STATUS") == true)
        assertTrue(failure?.message?.contains("status") == true)
    }

    @Test
    fun storedMeasurementKeyDecodingRejectsUnknownKeys() {
        val failure = try {
            readStoredMeasurementEnum<GarmentMeasurementKey>("UNKNOWN_MEASURE", "measurement_key")
            null
        } catch (error: IllegalStateException) {
            error
        }
        assertTrue(failure?.message?.contains("UNKNOWN_MEASURE") == true)
    }

    @Test
    fun newSessionsMustStartInProgress() {
        assertTrue(MeasurementSessionValidator.validateForCreation(
            session(MeasurementSessionStatus.IN_PROGRESS)
        ).isEmpty())
        assertTrue(MeasurementSessionValidator.validateForCreation(
            session(MeasurementSessionStatus.COMPLETE)
        ).isNotEmpty())
        assertTrue(MeasurementSessionValidator.validateForCreation(
            session(MeasurementSessionStatus.ARCHIVED)
        ).isNotEmpty())
    }

    @Test
    fun statusTransitionsFollowTheSessionLifecycle() {
        assertTrue(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.IN_PROGRESS, MeasurementSessionStatus.COMPLETE
        ))
        assertTrue(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.COMPLETE, MeasurementSessionStatus.REVIEW_REQUIRED
        ))
        assertTrue(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.REVIEW_REQUIRED, MeasurementSessionStatus.IN_PROGRESS
        ))
        assertFalse(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.ARCHIVED, MeasurementSessionStatus.IN_PROGRESS
        ))
        assertFalse(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.ARCHIVED, MeasurementSessionStatus.COMPLETE
        ))
        assertFalse(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.ARCHIVED, MeasurementSessionStatus.ARCHIVED
        ))
        assertFalse(MeasurementSessionValidator.isAllowedStatusTransition(
            MeasurementSessionStatus.COMPLETE, MeasurementSessionStatus.IN_PROGRESS
        ))
    }

    @Test
    fun acceptsAValidScalarBodyObservation() {
        val result = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.BUST, 92.5))
        )
        assertTrue(result.isValid)
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun rejectsObservationsFromAnotherSession() {
        val result = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.BUST, sessionId = "other"))
        )
        assertFalse(result.isValid)
    }

    @Test
    fun rejectsInvalidValuesAndNonBodyFields() {
        val result = MeasurementSessionValidator.validate(
            session(),
            listOf(
                observation(GarmentMeasurementKey.BUST, Double.NaN),
                observation(GarmentMeasurementKey.DRESS_LENGTH, 65.0, id = "garment-length")
            )
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("عدد مثبت") })
        assertTrue(result.errors.any { it.contains("ابعاد لباس") })
    }

    @Test
    fun leftAndRightValuesRemainIndependentAndWarnWhenCounterpartIsMissing() {
        val left = observation(
            GarmentMeasurementKey.SIDE_LENGTH_LEFT, 19.5, MeasurementSide.LEFT
        ).copy(
            startLandmarkId = "left_underarm_side",
            endLandmarkId = "left_waist_side",
            techniqueId = "side_contour_left"
        )
        val result = MeasurementSessionValidator.validate(session(), listOf(left))
        assertTrue(result.isValid)
        assertTrue(result.warnings.any { it.contains("سمت مقابل") })

        val both = MeasurementSessionValidator.validate(
            session(),
            listOf(
                left,
                observation(GarmentMeasurementKey.SIDE_LENGTH_RIGHT, 21.0, MeasurementSide.RIGHT).copy(
                    startLandmarkId = "right_underarm_side",
                    endLandmarkId = "right_waist_side",
                    techniqueId = "side_contour_right"
                )
            )
        )
        assertTrue(both.isValid)
        assertTrue(both.warnings.isEmpty())
    }

    @Test
    fun completeSessionCannotContainUnpairedSideMeasurement() {
        val result = MeasurementSessionValidator.validate(
            session(MeasurementSessionStatus.COMPLETE),
            listOf(observation(
                GarmentMeasurementKey.SIDE_LENGTH_LEFT, 19.5, MeasurementSide.LEFT
            ))
        )
        assertFalse(result.isValid)
    }

    @Test
    fun completeSessionRequiresVersionedProfileAndAllRequiredMeasurements() {
        val complete = session(MeasurementSessionStatus.COMPLETE)
        val oneMeasurement = listOf(observation(GarmentMeasurementKey.BUST, 92.0))

        val withoutProfile = MeasurementSessionValidator.validate(complete, oneMeasurement)
        assertFalse(withoutProfile.isValid)
        assertTrue(withoutProfile.errors.any { it.contains("پروفایل نسخه‌دار") })

        val withIncompleteProfile = MeasurementSessionValidator.validate(
            complete,
            oneMeasurement,
            setOf(GarmentMeasurementKey.BUST, GarmentMeasurementKey.WAIST)
        )
        assertFalse(withIncompleteProfile.isValid)
        assertTrue(withIncompleteProfile.errors.any { it.contains("اندازه‌های ضروری پروفایل") })

        val withCompleteProfile = MeasurementSessionValidator.validate(
            complete,
            listOf(
                observation(GarmentMeasurementKey.BUST, 92.0),
                observation(GarmentMeasurementKey.WAIST, 74.0)
            ),
            setOf(GarmentMeasurementKey.BUST, GarmentMeasurementKey.WAIST)
        )
        assertTrue(withCompleteProfile.isValid)
    }

    @Test
    fun catalogFailsClosedForUnclassifiedMeasurementKeys() {
        assertFalse(MeasurementCatalog.isBodyMeasurement(GarmentMeasurementKey.DRESS_LENGTH))
        assertFalse(MeasurementCatalog.isBodyMeasurement(GarmentMeasurementKey.FRONT_CROSS_BACK))
        assertTrue(MeasurementCatalog.isBodyMeasurement(GarmentMeasurementKey.BUST))
    }

    @Test
    fun requiredProfileCannotContainGarmentOrLegacyKeys() {
        val result = MeasurementSessionValidator.validate(
            session(MeasurementSessionStatus.COMPLETE),
            listOf(observation(GarmentMeasurementKey.BUST, 92.0)),
            setOf(GarmentMeasurementKey.BUST, GarmentMeasurementKey.DRESS_LENGTH)
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("فقط می‌تواند کلیدهای مربوط به بدن") })
    }

    @Test
    fun completeSessionRequiresKnownCaptureMethod() {
        val unknownMethod = session(MeasurementSessionStatus.COMPLETE).copy(
            method = MeasurementCaptureMethod.UNKNOWN
        )
        val result = MeasurementSessionValidator.validate(
            unknownMethod,
            listOf(observation(GarmentMeasurementKey.BUST, 92.0))
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("روش برداشت نامشخص") })
    }

    @Test
    fun completeSessionCannotPromoteUnclassifiedLegacyData() {
        val result = MeasurementSessionValidator.validate(
            session(MeasurementSessionStatus.COMPLETE),
            listOf(observation(
                GarmentMeasurementKey.BUST, 92.0,
                origin = MeasurementObservationOrigin.LEGACY_UNCLASSIFIED
            ))
        )
        assertFalse(result.isValid)
    }

    @Test
    fun correctionRequiresAnExplanation() {
        val invalid = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(
                GarmentMeasurementKey.BUST, 92.0,
                origin = MeasurementObservationOrigin.CORRECTED
            ))
        )
        assertFalse(invalid.isValid)

        val valid = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(
                GarmentMeasurementKey.BUST, 92.0,
                origin = MeasurementObservationOrigin.CORRECTED,
                correctionNote = "اندازه‌گیری مجدد و اصلاح ثبت"
            ))
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun rejectsDuplicateMeasurementKeysAndObservationIds() {
        val result = MeasurementSessionValidator.validate(
            session(),
            listOf(
                observation(GarmentMeasurementKey.BUST, 92.0, id = "same"),
                observation(GarmentMeasurementKey.BUST, 93.0, id = "same")
            )
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("بیش از یک بار") })
        assertTrue(result.errors.any { it.contains("شناسه مشاهده‌ها") })
    }

    @Test
    fun snapshotAcceptsOnlyValidBodyMeasurements() {
        val errors = MeasurementSessionValidator.validateSnapshotValues(
            mapOf(
                GarmentMeasurementKey.BUST to 92.0,
                GarmentMeasurementKey.WAIST to 74.0
            )
        )
        assertTrue(errors.isEmpty())
    }

    @Test
    fun snapshotRejectsGarmentLegacyAndInvalidBodyValues() {
        val errors = MeasurementSessionValidator.validateSnapshotValues(
            mapOf(
                GarmentMeasurementKey.DRESS_LENGTH to 65.0,
                GarmentMeasurementKey.FRONT_CROSS_BACK to 32.0,
                GarmentMeasurementKey.BUST to Double.NaN
            )
        )
        assertEquals(2, errors.size)
        assertFalse(MeasurementCatalog.isBodyMeasurement(GarmentMeasurementKey.FRONT_CROSS_BACK))
        assertTrue(errors.any { it.contains("فقط می‌تواند شامل اندازه‌های بدن") })
        assertTrue(errors.any { it.contains("عدد معتبر") })
    }

    @Test
    fun requiredKeysAreEvaluatedWithoutInventingMissingValues() {
        val required = setOf(
            GarmentMeasurementKey.BUST,
            GarmentMeasurementKey.WAIST,
            GarmentMeasurementKey.HIP
        )
        val missing = MeasurementSessionValidator.missingRequiredKeys(
            required,
            listOf(observation(GarmentMeasurementKey.BUST, 92.0))
        )
        assertEquals(setOf(GarmentMeasurementKey.WAIST, GarmentMeasurementKey.HIP), missing)
    }

    @Test
    fun rejectsBlankLandmarksAndBlankTechniqueIds() {
        val blankLandmarks = observation(GarmentMeasurementKey.BUST).copy(
            startLandmarkId = " ",
            endLandmarkId = " "
        )
        val blankTechnique = observation(GarmentMeasurementKey.WAIST).copy(
            techniqueId = "  "
        )
        val result = MeasurementSessionValidator.validate(
            session(), listOf(blankLandmarks, blankTechnique)
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("شناسه نقاط ابتدا و انتها") })
        assertTrue(result.errors.any { it.contains("شناسه روش اندازه‌گیری") })
    }

    @Test
    fun geometryOnlyProtocolsRequireTheirDocumentedTechnique() {
        val missingTechnique = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.BUST).copy(techniqueId = null))
        )
        assertFalse(missingTechnique.isValid)
        assertTrue(missingTechnique.errors.any { it.contains("شناسه روش برداشت") })

        val wrongTechnique = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.BUST).copy(
                techniqueId = "unverified_circumference_method"
            ))
        )
        assertFalse(wrongTechnique.isValid)
        assertTrue(wrongTechnique.errors.any { it.contains("روش ثبت‌شده") })
    }

    @Test
    fun documentedEndpointProtocolsRequireBothLandmarksAndTechnique() {
        val missing = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.HEIGHT).copy(
                startLandmarkId = null,
                endLandmarkId = null,
                techniqueId = null
            ))
        )
        assertFalse(missing.isValid)
        assertTrue(missing.errors.any { it.contains("ثبت هر دو نقطه") })
        assertTrue(missing.errors.any { it.contains("شناسه روش مستند") })

        val missingTechnique = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.HEIGHT).copy(
                startLandmarkId = "head_top",
                endLandmarkId = "floor",
                techniqueId = null
            ))
        )
        assertFalse(missingTechnique.isValid)
        assertTrue(missingTechnique.errors.any { it.contains("شناسه روش مستند") })
    }

    @Test
    fun observationsMustMatchDocumentedLandmarksAndTechniques() {
        val valid = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.HEIGHT).copy(
                startLandmarkId = "head_top",
                endLandmarkId = "floor",
                techniqueId = "vertical_standing"
            ))
        )
        assertTrue(valid.isValid)

        val wrongEndpoints = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.HEIGHT).copy(
                startLandmarkId = "front_neck_point",
                endLandmarkId = "floor"
            ))
        )
        assertFalse(wrongEndpoints.isValid)
        assertTrue(wrongEndpoints.errors.any { it.contains("نقاط ثبت‌شده") })

        val wrongTechnique = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.HEIGHT).copy(
                techniqueId = "guessed_method"
            ))
        )
        assertFalse(wrongTechnique.isValid)
        assertTrue(wrongTechnique.errors.any { it.contains("روش ثبت‌شده") })

        val unresolved = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.BUST_HEIGHT).copy(
                startLandmarkId = "left_neck_shoulder_junction",
                endLandmarkId = "left_bust_apex"
            ))
        )
        assertFalse(unresolved.isValid)
        assertTrue(unresolved.errors.any { it.contains("تا تکمیل مستندات") })
    }

    @Test
    fun protocolCatalogCoversEveryMeasurementKeyWithoutInventingUnknownEndpoints() {
        assertEquals(GarmentMeasurementKey.entries.size, MeasurementProtocolCatalog.allDefinitions.size)
        assertEquals(
            GarmentMeasurementKey.entries.toSet(),
            MeasurementProtocolCatalog.allDefinitions.map { it.key }.toSet()
        )
        assertEquals(21, MeasurementProtocolCatalog.documentedEndpointDefinitions.size)
        assertEquals(
            31,
            MeasurementProtocolCatalog.allDefinitions.count {
                it.status == MeasurementProtocolStatus.DOCUMENTED_GEOMETRY_ONLY
            }
        )
        assertEquals(
            setOf(
                GarmentMeasurementKey.BUST_HEIGHT,
                GarmentMeasurementKey.NECK_TO_WAIST,
                GarmentMeasurementKey.ARMHOLE_DEPTH,
                GarmentMeasurementKey.FRONT_ACROSS_SHOULDER,
                GarmentMeasurementKey.BACK_ACROSS_SHOULDER,
                GarmentMeasurementKey.FRONT_SHOULDER_SLOPE,
                GarmentMeasurementKey.BACK_SHOULDER_SLOPE,
                GarmentMeasurementKey.SHOULDER_LENGTH,
                GarmentMeasurementKey.FRONT_STRAP,
                GarmentMeasurementKey.SIDE_LENGTH
            ),
            MeasurementProtocolCatalog.unresolvedBodyKeys
        )
        assertEquals(10, MeasurementProtocolCatalog.unresolvedBodyKeys.size)
        assertEquals(
            5,
            MeasurementProtocolCatalog.allDefinitions.count {
                it.status == MeasurementProtocolStatus.NOT_APPLICABLE
            }
        )
        assertTrue(
            MeasurementProtocolCatalog.definition(GarmentMeasurementKey.FRONT_CROSS_BACK).status ==
                MeasurementProtocolStatus.NOT_APPLICABLE
        )

        MeasurementProtocolCatalog.documentedEndpointDefinitions.forEach { definition ->
            assertTrue(MeasurementLandmarkCatalog.isKnown(definition.startLandmarkId!!))
            assertTrue(MeasurementLandmarkCatalog.isKnown(definition.endLandmarkId!!))
            assertTrue(definition.techniqueId!!.isNotBlank())
        }
        assertEquals(
            MeasurementProtocolStatus.NEEDS_SOURCE_REVIEW,
            MeasurementProtocolCatalog.definition(GarmentMeasurementKey.BUST_HEIGHT).status
        )
        assertEquals(
            MeasurementProtocolStatus.NOT_APPLICABLE,
            MeasurementProtocolCatalog.definition(GarmentMeasurementKey.DRESS_LENGTH).status
        )
    }

    @Test
    fun landmarkIdsMustComeFromTheDocumentedCatalog() {
        assertTrue(MeasurementLandmarkCatalog.isKnown("front_neck_point"))
        assertTrue(MeasurementLandmarkCatalog.isKnown("left_shoulder_tip"))
        assertTrue(MeasurementLandmarkCatalog.isKnown("left_front_neck_shoulder_junction"))
        assertTrue(MeasurementLandmarkCatalog.isKnown("right_back_neck_shoulder_junction"))
        assertFalse(MeasurementLandmarkCatalog.isKnown("invented_point"))

        val result = MeasurementSessionValidator.validate(
            session(),
            listOf(observation(GarmentMeasurementKey.BUST).copy(
                startLandmarkId = "invented_point",
                endLandmarkId = "right_bust_apex"
            ))
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("فرهنگ نقاط استاندارد") })
    }

    @Test
    fun legacySnapshotMustExactlyMatchStructuredObservations() {
        val observations = listOf(
            observation(GarmentMeasurementKey.BUST, 92.0),
            observation(GarmentMeasurementKey.WAIST, 74.0)
        )
        val matching = mapOf(
            GarmentMeasurementKey.BUST to 92.0,
            GarmentMeasurementKey.WAIST to 74.0
        )
        assertTrue(
            MeasurementSessionValidator.validateSnapshotConsistency(matching, observations).isEmpty()
        )
        assertTrue(
            MeasurementSessionValidator.validateSnapshotConsistency(
                mapOf(GarmentMeasurementKey.BUST to 92.0), observations
            ).isNotEmpty()
        )
        assertTrue(
            MeasurementSessionValidator.validateSnapshotConsistency(
                matching + (GarmentMeasurementKey.WAIST to 75.0), observations
            ).isNotEmpty()
        )
        assertTrue(
            MeasurementSessionValidator.validateSnapshotConsistency(
                matching + (GarmentMeasurementKey.HIP to 98.0), observations
            ).isNotEmpty()
        )
    }

    @Test
    fun rejectsMismatchedSideMetadataAndIncompleteLandmarkPair() {
        val wrongSide = observation(
            GarmentMeasurementKey.SIDE_LENGTH_LEFT, 20.0, MeasurementSide.RIGHT
        )
        val partialLandmarks = wrongSide.copy(
            measurementKey = GarmentMeasurementKey.BUST,
            side = null,
            startLandmarkId = "neck",
            endLandmarkId = null
        )
        val result = MeasurementSessionValidator.validate(
            session(), listOf(wrongSide, partialLandmarks)
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("سمت مشاهده") })
        assertTrue(result.errors.any { it.contains("نقاط ابتدا و انتها") })
    }
}
