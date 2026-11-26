package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PatternSleeveWalkingDraftingIntegratorTest {
    private fun edge(id: String, x: Double) = PatternEdge(
        id,
        listOf(PatternSegment.Line(PatternPointCm(x, 0.0), PatternPointCm(x, 5.0)))
    )

    private fun piece(id: String, vararg edges: PatternEdge) = PatternPieceGeometry(
        id = id, title = id, edges = edges.toList(), label = PatternLabel(id)
    )

    private fun validDocument(): TailorPatternDocument {
        val frontArmhole = edge("front-armhole", 0.0)
        val backArmhole = edge("back-armhole", 10.0)
        val frontCap = edge("sleeve-cap-front", 20.0)
        val backCap = edge("sleeve-cap-back", 30.0)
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
