package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PatternSleeveWalkingDraftingInputFactoryTest {
    private fun edge(id: String, x: Double, y: Double) = PatternEdge(
        id, listOf(PatternSegment.Line(PatternPointCm(x, y), PatternPointCm(x, y + 5.0)))
    )

    private fun piece(id: String, vararg edges: PatternEdge) = PatternPieceGeometry(
        id = id, title = id, edges = edges.toList(), label = PatternLabel(id)
    )

    private fun document(backReversed: Boolean = false): TailorPatternDocument {
        val frontBody = edge("front-armhole", 0.0, 0.0)
        val backBody = edge("back-armhole", 10.0, 0.0)
        val frontCap = edge("sleeve-cap-front", 20.0, 0.0)
        val backCap = edge("sleeve-cap-back", 30.0, 0.0)
        return TailorPatternDocument(
            id = "walking-test", garmentId = "blouse", designVersion = "test",
            revision = 1,
            pieces = listOf(
                piece("front", frontBody), piece("back", backBody),
                piece("sleeve", frontCap, backCap)
            ),
            seamJoins = listOf(
                PatternSeamJoin(
                    "front-sleeve-cap-to-armhole",
                    PatternSeamPath(listOf(PatternSeamEdgeRef("front", frontBody.id, reversed = true))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", frontCap.id))),
                    1.75
                ),
                PatternSeamJoin(
                    "back-sleeve-cap-to-armhole",
                    PatternSeamPath(listOf(PatternSeamEdgeRef("back", backBody.id, backReversed))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", backCap.id))),
                    1.25
                )
            )
        )
    }

    @Test
    fun extractsBothHalvesAndUsesDocumentEase() {
        val result = PatternSleeveWalkingDraftingInputFactory.create(document())
        assertEquals(PatternSleeveWalkingDraftingInputFactory.Status.READY, result.status)
        val front = result.front!!
        val back = result.back!!
        assertEquals(PatternSleeveWalkingSide.FRONT, front.state.side)
        assertEquals(PatternSleeveWalkingSide.BACK, back.state.side)
        assertEquals(1.75, front.expectedEaseCm, 0.0)
        assertEquals(1.25, back.expectedEaseCm, 0.0)
        assertNotNull(front.sleeveCapPath.single())
        assertEquals(PatternPointCm(0.0, 5.0), front.armholePath.single().start)
        assertNotNull(back.armholePath.single())
    }

    @Test
    fun appliesExplicitReverseFlagToReferencedEdge() {
        val result = PatternSleeveWalkingDraftingInputFactory.create(document(backReversed = true))
        assertEquals(PatternSleeveWalkingDraftingInputFactory.Status.READY, result.status)
        val path = result.back!!.armholePath.single()
        assertEquals(PatternPointCm(10.0, 5.0), path.start)
        assertEquals(PatternPointCm(10.0, 0.0), path.end)
    }

    @Test
    fun failsClosedWhenBackJoinIsMissing() {
        val source = document()
        val incomplete = source.copy(seamJoins = source.seamJoins.filterNot {
            it.id == "back-sleeve-cap-to-armhole"
        })
        val result = PatternSleeveWalkingDraftingInputFactory.create(incomplete)
        assertEquals(PatternSleeveWalkingDraftingInputFactory.Status.MISSING_OR_DUPLICATE_JOIN, result.status)
        assertNull(result.front)
        assertNull(result.back)
    }

    @Test
    fun rejectsMultiEdgeSeamUntilPathWalkingIsSupported() {
        val source = document()
        val join = source.seamJoins.first()
        val invalid = source.copy(seamJoins = source.seamJoins.map {
            if (it.id == join.id) it.copy(firstPath = PatternSeamPath(listOf(
                join.firstPath.edges.single(), PatternSeamEdgeRef("front", "front-armhole")
            ))) else it
        })
        val result = PatternSleeveWalkingDraftingInputFactory.create(invalid)
        assertEquals(PatternSleeveWalkingDraftingInputFactory.Status.MULTI_EDGE_PATH_UNSUPPORTED, result.status)
    }
}
