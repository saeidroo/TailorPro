package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSubdivisionSeamLengthMetricsTest {
    private fun graphWithEdges(): PatternSubdivisionGraph {
        val vertices = listOf(
            PatternSubdivisionVertex("a", PatternPointCm(0.0, 0.0)),
            PatternSubdivisionVertex("b", PatternPointCm(3.0, 0.0)),
            PatternSubdivisionVertex("c", PatternPointCm(6.0, 0.0))
        )
        val edges = listOf(
            PatternSubdivisionEdge(
                id = "line",
                startVertexId = "a",
                endVertexId = "b",
                geometry = PatternSegment.Line(vertices[0].point, vertices[1].point),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.CONTOUR_EDGE, "edge", 0, 0.0, 1.0
                )
            ),
            PatternSubdivisionEdge(
                id = "curve",
                startVertexId = "b",
                endVertexId = "c",
                geometry = PatternSegment.CubicBezier(
                    PatternPointCm(3.0, 0.0),
                    PatternPointCm(4.0, 2.0),
                    PatternPointCm(5.0, 2.0),
                    PatternPointCm(6.0, 0.0)
                ),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.CONTOUR_EDGE, "edge", 1, 0.0, 1.0
                )
            )
        )
        return PatternSubdivisionGraph(vertices, edges, emptyList())
    }

    private fun mapping(vararg uses: PatternSubdivisionSeamMappedEdge) =
        PatternSubdivisionSeamReferenceMapping(
            referenceKey = "test-seam",
            pieceId = "back",
            sourceEdgeId = "edge",
            reversed = false,
            mappedEdges = uses.toList()
        )

    @Test
    fun measuresOrderedLineAndBezierPath() {
        val graph = graphWithEdges()
        val result = PatternSubdivisionSeamLengthMetrics.measure(
            mapping(
                PatternSubdivisionSeamMappedEdge("line", true, 0, 0.0, 1.0),
                PatternSubdivisionSeamMappedEdge("curve", true, 1, 0.0, 1.0)
            ),
            graph
        )
        val expected = PatternSegmentArcLengthOperations.length(graph.edges[0].geometry) +
            PatternSegmentArcLengthOperations.length(graph.edges[1].geometry)
        assertEquals(expected, result.lengthCm, 1e-8)
        assertEquals(2, result.mappedEdgeCount)
        assertTrue(result.lengthCm > 6.0)
    }

    @Test
    fun reversedSingleEdgeHasSameGeometricLength() {
        val graph = graphWithEdges()
        val forward = PatternSubdivisionSeamLengthMetrics.measure(
            mapping(PatternSubdivisionSeamMappedEdge("curve", true, 1, 0.0, 1.0)), graph
        )
        val reversed = PatternSubdivisionSeamLengthMetrics.measure(
            mapping(PatternSubdivisionSeamMappedEdge("curve", false, 1, 1.0, 0.0)), graph
        )
        assertEquals(forward.lengthCm, reversed.lengthCm, 1e-10)
    }

    @Test
    fun rejectsDisconnectedPathOrder() {
        val graph = graphWithEdges()
        val error = runCatching {
            PatternSubdivisionSeamLengthMetrics.measure(
                mapping(
                    PatternSubdivisionSeamMappedEdge("curve", true, 1, 0.0, 1.0),
                    PatternSubdivisionSeamMappedEdge("line", true, 0, 0.0, 1.0)
                ),
                graph
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("پیوسته") == true)
    }
}
