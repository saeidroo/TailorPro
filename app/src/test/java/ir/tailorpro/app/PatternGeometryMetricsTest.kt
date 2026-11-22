package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternGeometryMetricsTest {
    private fun rectanglePiece(id: String, width: Double, height: Double): PatternPieceGeometry {
        val points = listOf(
            PatternPointMm(0.0, 0.0),
            PatternPointMm(width, 0.0),
            PatternPointMm(width, height),
            PatternPointMm(0.0, height)
        )
        val edges = points.indices.map { index ->
            PatternEdge(
                id = "e${index + 1}",
                segments = listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size]))
            )
        }
        return PatternPieceGeometry(
            id = id,
            title = id,
            edges = edges,
            label = PatternLabel(id)
        )
    }

    @Test
    fun rectanglePerimeterIsCalculatedInMillimetres() {
        assertEquals(320.0, PatternGeometryMetrics.piecePerimeterMm(rectanglePiece("a", 100.0, 60.0)), 0.001)
    }

    @Test
    fun rectangleAreaAndBoundsAreCalculated() {
        val piece = rectanglePiece("a", 100.0, 60.0)
        assertEquals(6000.0, PatternGeometryMetrics.pieceSignedAreaMm2(piece), 0.001)
        val bounds = PatternGeometryMetrics.pieceBoundsMm(piece)!!
        assertEquals(100.0, bounds.widthMm, 0.001)
        assertEquals(60.0, bounds.heightMm, 0.001)
    }

    @Test
    fun reversedBoundaryHasNegativeSignedArea() {
        val piece = rectanglePiece("a", 100.0, 60.0)
        val reversed = piece.copy(edges = piece.edges.reversed().map { edge ->
            edge.copy(segments = edge.segments.map { segment ->
                PatternSegment.Line(segment.end, segment.start)
            })
        })
        assertTrue(PatternGeometryMetrics.pieceSignedAreaMm2(piece) > 0.0)
        assertTrue(PatternGeometryMetrics.pieceSignedAreaMm2(reversed) < 0.0)
    }

    @Test
    fun cubicBezierLengthIsLongerThanItsChord() {
        val curve = PatternEdge(
            id = "curve",
            segments = listOf(
                PatternSegment.CubicBezier(
                    PatternPointMm(0.0, 0.0),
                    PatternPointMm(0.0, 100.0),
                    PatternPointMm(100.0, 100.0),
                    PatternPointMm(100.0, 0.0)
                )
            )
        )
        val length = PatternGeometryMetrics.edgeLengthMm(curve)
        assertTrue(length > 100.0)
        assertTrue(length < 250.0)
    }

    @Test
    fun pairedSeamsReportLengthMismatchWithoutChangingPattern() {
        val first = rectanglePiece("front", 100.0, 60.0)
        val second = rectanglePiece("back", 110.0, 60.0)
        val document = TailorPatternDocument(
            id = "seam-check",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(first, second),
            seamPairs = listOf(
                PatternSeamPair("side", "front", "e1", "back", "e1")
            )
        )

        val check = PatternGeometryMetrics.checkPairedSeamLengths(document).single()
        assertEquals(10.0, check.differenceMm, 0.001)
        assertFalse(check.withinTolerance)
        assertEquals(100.0, PatternGeometryMetrics.edgeLengthMm(first.edges.first()), 0.001)
    }

    @Test
    fun seamWithinTolerancePasses() {
        val first = rectanglePiece("front", 100.0, 60.0)
        val second = rectanglePiece("back", 102.0, 60.0)
        val document = TailorPatternDocument(
            id = "seam-ok",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(first, second),
            seamPairs = listOf(PatternSeamPair("side", "front", "e1", "back", "e1"))
        )
        assertTrue(PatternGeometryMetrics.checkPairedSeamLengths(document).single().withinTolerance)
    }

    @Test
    fun emptyPieceHasNoBoundsAndZeroArea() {
        val empty = PatternPieceGeometry("empty", "empty", emptyList(), label = PatternLabel("empty"))
        assertEquals(null, PatternGeometryMetrics.pieceBoundsMm(empty))
        assertEquals(0.0, PatternGeometryMetrics.pieceSignedAreaMm2(empty), 0.0)
    }
}
