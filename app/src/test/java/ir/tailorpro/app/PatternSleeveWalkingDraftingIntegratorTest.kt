package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSleeveWalkingDraftingIntegratorTest {
    private fun edge(id: String, x: Double, lengthCm: Double = 5.0) = PatternEdge(
        id,
        listOf(PatternSegment.Line(PatternPointCm(x, 0.0), PatternPointCm(x, lengthCm)))
    )

    private fun piece(id: String, vararg edges: PatternEdge) = PatternPieceGeometry(
        id = id, title = id, edges = edges.toList(), label = PatternLabel(id)
    )

    private fun validDocument(): TailorPatternDocument {
        val frontArmhole = edge("front-armhole", 0.0)
        val backArmhole = edge("back-armhole", 10.0)
        val frontCap = edge("sleeve-cap-front", 20.0, 6.75)
        val backCap = edge("sleeve-cap-back", 30.0, 6.75)
        return TailorPatternDocument(
            id = "walking-orchestrator-test",
            garmentId = "blouse",
            designVersion = "test",
            revision = 1,
            pieces = listOf(
                piece("front", frontArmhole),
                piece("back", backArmhole),
                piece("sleeve", frontCap, backCap)
            ),
            seamJoins = listOf(
                PatternSeamJoin(
                    "front-sleeve-cap-to-armhole",
                    PatternSeamPath(listOf(PatternSeamEdgeRef("front", frontArmhole.id, true))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", frontCap.id))),
                    1.75
                ),
                PatternSeamJoin(
                    "back-sleeve-cap-to-armhole",
                    PatternSeamPath(listOf(PatternSeamEdgeRef("back", backArmhole.id, true))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", backCap.id))),
                    1.75
                )
            )
        )
    }

    @Test
    fun rejectsInvalidStepLimitBeforeStarting() {
        val result = PatternSleeveWalkingDraftingIntegrator.apply(
            document = validDocument(),
            maximumSteps = 0
        ) { _, _, _ -> null }
        assertEquals(PatternSleeveWalkingDraftingIntegrator.Status.INVALID_INPUT, result.status)
        assertNull(result.document)
    }

    @Test
    fun failsClosedWhenNativeWalkingJoinIsMissing() {
        val source = validDocument()
        val incomplete = source.copy(seamJoins = source.seamJoins.filterNot {
            it.id == "back-sleeve-cap-to-armhole"
        })
        val result = PatternSleeveWalkingDraftingIntegrator.apply(incomplete) { _, _, _ -> null }
        assertEquals(
            PatternSleeveWalkingDraftingIntegrator.Status.INITIAL_PATH_EXTRACTION_FAILED,
            result.status
        )
        assertNull(result.document)
    }

    @Test
    fun rejectsDraftWhenMeasuredHalfSeamEaseDisagreesWithDocument() {
        val source = validDocument()
        val invalid = source.copy(
            pieces = source.pieces.map { piece ->
                if (piece.id != "sleeve") piece else piece.copy(
                    edges = piece.edges.map { edge ->
                        if (edge.id == "sleeve-cap-back") edge.copy(
                            segments = listOf(
                                PatternSegment.Line(
                                    PatternPointCm(30.0, 0.0),
                                    PatternPointCm(30.0, 6.0)
                                )
                            )
                        ) else edge
                    }
                )
            }
        )
        val result = PatternSleeveWalkingDraftingIntegrator.apply(invalid) { _, _, _ ->
            throw IllegalStateException("must not start walking with inconsistent seam ease")
        }
        assertEquals(
            PatternSleeveWalkingDraftingIntegrator.Status.INITIAL_SEAM_EASE_MISMATCH,
            result.status
        )
        assertNull(result.document)
        assertNull(result.walking)
    }


    @Test
    fun automaticIntegratorPreservesPlannerInvalidInputInsteadOfCallingItCompleted() {
        val result = PatternSleeveWalkingDraftingIntegrator.applyAutomatically(
            document = validDocument(),
            policy = PatternSleeveWalkingAutoStepPlanner.Policy(
                minimumDeltaRadians = 1.0,
                maximumDeltaRadians = -1.0
            )
        )
        assertEquals(
            PatternSleeveWalkingDraftingIntegrator.Status.INVALID_INPUT,
            result.status
        )
        assertNull(result.document)
        assertTrue(result.message.orEmpty().contains("INVALID_INPUT"))
    }

    @Test
    fun doesNotPublishDocumentWhenCallerHasNoGeometricStepPlan() {
        val result = PatternSleeveWalkingDraftingIntegrator.apply(validDocument()) { _, _, _ ->
            throw IllegalArgumentException("no verified angular policy")
        }
        assertEquals(PatternSleeveWalkingDraftingIntegrator.Status.WALKING_FAILED, result.status)
        assertNull(result.document)
        assertEquals(
            PatternSleeveWalkingSequenceResolver.Status.INVALID_INPUT,
            result.walking?.status
        )
    }
}
