package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PatternSleeveWalkingPatternIntegratorTest {
    private fun bodyPiece(id: String, seamEdgeId: String, title: String) =
        PatternPieceGeometry(
            id = id,
            title = title,
            edges = listOf(
                PatternEdge(seamEdgeId, listOf(
                    PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0))
                ), 1.0),
                PatternEdge("right-$id", listOf(
                    PatternSegment.Line(PatternPointCm(10.0, 0.0), PatternPointCm(10.0, 10.0))
                ), 1.0),
                PatternEdge("hem-$id", listOf(
                    PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0))
                ), 1.0),
                PatternEdge("left-$id", listOf(
                    PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
                ), 1.0)
            ),
            notches = listOf(PatternNotch("legacy-$id", seamEdgeId, 5.0)),
            label = PatternLabel(title)
        )

    private fun sleevePiece() = PatternPieceGeometry(
        id = "sleeve",
        title = "Sleeve",
        edges = listOf(
            PatternEdge("sleeve-cap-front", listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0))
            ), 1.0),
            PatternEdge("sleeve-side-right", listOf(
                PatternSegment.Line(PatternPointCm(10.0, 0.0), PatternPointCm(10.0, 10.0))
            ), 1.0),
            PatternEdge("sleeve-cap-back", listOf(
                PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0))
            ), 1.0),
            PatternEdge("sleeve-side-left", listOf(
                PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
            ), 1.0)
        ),
        notches = listOf(
            PatternNotch("old-front", "sleeve-cap-front", 5.0),
            PatternNotch("old-back", "sleeve-cap-back", 5.0)
        ),
        label = PatternLabel("Sleeve")
    )

    private fun document() = TailorPatternDocument(
        id = "test",
        garmentId = "w_blouse",
        designVersion = "test",
        revision = 1,
        pieces = listOf(
            bodyPiece("front", "front-armhole", "Front"),
            bodyPiece("back", "back-armhole", "Back"),
            sleevePiece()
        ),
        seamJoins = listOf(
            PatternSeamJoin(
                "front-sleeve-cap-to-armhole",
                PatternSeamPath(listOf(PatternSeamEdgeRef("front", "front-armhole"))),
                PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "sleeve-cap-front")))
            ),
            PatternSeamJoin(
                "back-sleeve-cap-to-armhole",
                PatternSeamPath(listOf(PatternSeamEdgeRef("back", "back-armhole"))),
                PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "sleeve-cap-back")))
            )
        )
    )

    private fun stations() = PatternSleeveWalkingNotchResolver.Result(
        status = PatternSleeveWalkingNotchResolver.Status.RESOLVED,
        front = listOf(PatternSleeveWalkingNotchResolver.NotchStation(
            PatternSleeveWalkingSide.FRONT, 0, 4.0, 4.5, 0.5
        )),
        back = listOf(PatternSleeveWalkingNotchResolver.NotchStation(
            PatternSleeveWalkingSide.BACK, 0, 3.5, 4.0, 0.5
        ))
    )

    @Test
    fun replacesPercentageNotchesWithMeasuredPairedStations() {
        val result = PatternSleeveWalkingPatternIntegrator.apply(document(), stations())
        assertEquals(PatternSleeveWalkingPatternIntegrator.Status.APPLIED, result.status)
        val updated = result.document!!
        val frontBody = updated.pieces.single { it.id == "front" }
        val sleeve = updated.pieces.single { it.id == "sleeve" }
        assertNull(frontBody.notches.singleOrNull { it.id == "legacy-front" })
        assertNotNull(frontBody.notches.singleOrNull { it.id == "front-armhole-walk-000" })
        assertNotNull(sleeve.notches.singleOrNull { it.id == "front-sleeve-cap-walk-000" })
        assertNotNull(sleeve.notches.singleOrNull { it.id == "back-sleeve-cap-walk-000" })
    }

    @Test
    fun rejectsStationsBeyondTheMeasuredSeamLength() {
        val invalid = stations().copy(
            front = listOf(PatternSleeveWalkingNotchResolver.NotchStation(
                PatternSleeveWalkingSide.FRONT, 0, 100.0, 4.5, 0.5
            ))
        )
        assertEquals(
            PatternSleeveWalkingPatternIntegrator.Status.NOTCH_OUTSIDE_EDGE,
            PatternSleeveWalkingPatternIntegrator.apply(document(), invalid).status
        )
    }

    @Test
    fun rejectsUnresolvedWalkingOutput() {
        val invalid = stations().copy(
            status = PatternSleeveWalkingNotchResolver.Status.INCOMPLETE_SEQUENCE
        )
        assertEquals(
            PatternSleeveWalkingPatternIntegrator.Status.INVALID_NOTCH_RESULT,
            PatternSleeveWalkingPatternIntegrator.apply(document(), invalid).status
        )
    }
    @Test
    fun rejectsPatternWhenMeasuredSeamEaseDoesNotMatchDesign() {
        val mismatched = document().copy(
            seamJoins = document().seamJoins.map { it.copy(expectedEaseCm = 1.75) }
        )
        val result = PatternSleeveWalkingPatternIntegrator.apply(mismatched, stations())

        assertEquals(
            PatternSleeveWalkingPatternIntegrator.Status.SEAM_EASE_MISMATCH,
            result.status
        )
        assertNull(result.document)
        assertEquals(2, result.seamChecks.size)
        assertEquals(false, result.seamChecks.all { it.withinTolerance })
    }

    @Test
    fun returnsAdaptiveSeamChecksForAcceptedPattern() {
        val result = PatternSleeveWalkingPatternIntegrator.apply(document(), stations())

        assertEquals(PatternSleeveWalkingPatternIntegrator.Status.APPLIED, result.status)
        assertEquals(2, result.seamChecks.size)
        assertEquals(true, result.seamChecks.all { it.withinTolerance })
    }

}
