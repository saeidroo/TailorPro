package ir.tailorpro.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSubdivisionGraphTest {
    private fun squareGraph(): PatternSubdivisionGraph {
        val vertices = listOf(
            PatternSubdivisionVertex("v0", PatternPointCm(0.0, 0.0)),
            PatternSubdivisionVertex("v1", PatternPointCm(10.0, 0.0)),
            PatternSubdivisionVertex("v2", PatternPointCm(10.0, 10.0)),
            PatternSubdivisionVertex("v3", PatternPointCm(0.0, 10.0))
        )
        val points = vertices.map { it.point }
        val edges = points.indices.map { index ->
            val next = (index + 1) % points.size
            PatternSubdivisionEdge(
                id = "e$index",
                startVertexId = vertices[index].id,
                endVertexId = vertices[next].id,
                geometry = PatternSegment.Line(points[index], points[next]),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.CONTOUR_EDGE,
                    "outer-edge-$index",
                    0,
                    0.0,
                    1.0
                ),
                leftFaceId = "fabric"
            )
        }
        return PatternSubdivisionGraph(
            vertices = vertices,
            edges = edges,
            faces = listOf(
                PatternSubdivisionFace(
                    "fabric",
                    edges.map { PatternSubdivisionBoundaryUse(it.id, forward = true) }
                )
            )
        )
    }

    @Test
    fun acceptsClosedFaceWithExplicitDirectedOwnership() {
        val result = PatternSubdivisionGraphValidator.validate(squareGraph())
        assertTrue(result.errors.joinToString(), result.isValid)
        assertTrue(result.vertexCount == 4 && result.edgeCount == 4 && result.faceCount == 1)
    }

    @Test
    fun rejectsDisconnectedFaceBoundary() {
        val graph = squareGraph()
        val face = graph.faces.single().copy(
            boundary = listOf(
                PatternSubdivisionBoundaryUse("e0", true),
                PatternSubdivisionBoundaryUse("e2", true),
                PatternSubdivisionBoundaryUse("e1", true),
                PatternSubdivisionBoundaryUse("e3", true)
            )
        )
        val result = PatternSubdivisionGraphValidator.validate(graph.copy(faces = listOf(face)))
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("disconnected") })
    }

    @Test
    fun rejectsFaceUsingEdgeWithoutOwningItsSide() {
        val graph = squareGraph()
        val face = graph.faces.single().copy(
            boundary = graph.faces.single().boundary.mapIndexed { index, use ->
                if (index == 0) use.copy(forward = false) else use
            }
        )
        val result = PatternSubdivisionGraphValidator.validate(graph.copy(faces = listOf(face)))
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("does not own") })
    }

    @Test
    fun acceptsTwoFacesSharingAnExplicitlyOwnedCutEdge() {
        val coordinates = listOf(
            "v0" to PatternPointCm(0.0, 0.0),
            "vb" to PatternPointCm(5.0, 0.0),
            "v1" to PatternPointCm(10.0, 0.0),
            "v2" to PatternPointCm(10.0, 10.0),
            "vt" to PatternPointCm(5.0, 10.0),
            "v3" to PatternPointCm(0.0, 10.0)
        )
        val vertices = coordinates.map { PatternSubdivisionVertex(it.first, it.second) }
        fun edge(
            id: String,
            from: String,
            to: String,
            left: String?,
            right: String? = null
        ): PatternSubdivisionEdge {
            val start = vertices.single { it.id == from }.point
            val end = vertices.single { it.id == to }.point
            return PatternSubdivisionEdge(
                id, from, to, PatternSegment.Line(start, end),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, id, 0, 0.0, 1.0
                ),
                left, right
            )
        }
        val edges = listOf(
            edge("bottom-left", "v0", "vb", "left"),
            edge("bottom-right", "vb", "v1", "right"),
            edge("right", "v1", "v2", "right"),
            edge("top-right", "v2", "vt", "right"),
            edge("top-left", "vt", "v3", "left"),
            edge("left", "v3", "v0", "left"),
            edge("cut", "vb", "vt", "left", "right")
        )
        val graph = PatternSubdivisionGraph(
            vertices,
            edges,
            listOf(
                PatternSubdivisionFace("left", listOf(
                    PatternSubdivisionBoundaryUse("bottom-left", true),
                    PatternSubdivisionBoundaryUse("cut", true),
                    PatternSubdivisionBoundaryUse("top-left", true),
                    PatternSubdivisionBoundaryUse("left", true)
                )),
                PatternSubdivisionFace("right", listOf(
                    PatternSubdivisionBoundaryUse("bottom-right", true),
                    PatternSubdivisionBoundaryUse("right", true),
                    PatternSubdivisionBoundaryUse("top-right", true),
                    PatternSubdivisionBoundaryUse("cut", false)
                ))
            )
        )
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertTrue(result.errors.joinToString(), result.isValid)
        assertTrue(result.faceCount == 2)
    }

    @Test
    fun buildsClosedContourFromPieceWithoutPromotingInternalGuidesToCuts() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val piece = PatternPieceGeometry(
            id = "back-block",
            title = "Back block",
            edges = listOf(
                PatternEdge("top", listOf(PatternSegment.Line(p0, p1))),
                PatternEdge("right", listOf(PatternSegment.Line(p1, p2))),
                PatternEdge("bottom", listOf(PatternSegment.Line(p2, p3))),
                PatternEdge("left", listOf(PatternSegment.Line(p3, p0)))
            ),
            internalLines = listOf(
                PatternInternalLine("waistline-guide", listOf(
                    PatternPointCm(0.0, 8.0), PatternPointCm(10.0, 8.0)
                ))
            ),
            label = PatternLabel("Back")
        )

        val graph = PatternSubdivisionGraphFactory.fromPieceContour(piece)
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertTrue(result.errors.joinToString(), result.isValid)
        assertTrue(graph.vertices.size == 4)
        assertTrue(graph.edges.size == 4)
        assertTrue(graph.faces.size == 1)
        assertTrue(graph.edges.all { it.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE })
        assertTrue(graph.edges.none { it.source.sourceId == "waistline-guide" })
    }

    @Test
    fun rejectsOpenPieceContourInsteadOfSnappingItsEndpoints() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val piece = PatternPieceGeometry(
            id = "open-block",
            title = "Open block",
            edges = listOf(
                PatternEdge("top", listOf(PatternSegment.Line(p0, p1))),
                PatternEdge("right", listOf(PatternSegment.Line(p1, p2))),
                PatternEdge("bottom", listOf(PatternSegment.Line(p2, p3)))
            ),
            label = PatternLabel("Open")
        )

        val error = runCatching {
            PatternSubdivisionGraphFactory.fromPieceContour(piece)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("بسته نیست") == true)
    }

    @Test
    fun validatesCurvedContourAreaUsingCurveGeometry() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val piece = PatternPieceGeometry(
            id = "curved-block",
            title = "Curved block",
            edges = listOf(
                PatternEdge("top", listOf(PatternSegment.CubicBezier(
                    p0, PatternPointCm(3.0, -2.0), PatternPointCm(7.0, -2.0), p1
                ))),
                PatternEdge("right", listOf(PatternSegment.Line(p1, p2))),
                PatternEdge("bottom", listOf(PatternSegment.Line(p2, p3))),
                PatternEdge("left", listOf(PatternSegment.Line(p3, p0)))
            ),
            label = PatternLabel("Curved")
        )

        val graph = PatternSubdivisionGraphFactory.fromPieceContour(piece)
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertTrue(result.errors.joinToString(), result.isValid)
        assertTrue(graph.edges.any { it.geometry is PatternSegment.CubicBezier })
    }

    @Test
    fun assignsMaterialFaceToRightSideForClockwiseSourceContour() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val piece = PatternPieceGeometry(
            id = "reverse-block",
            title = "Reverse block",
            edges = listOf(
                PatternEdge("left", listOf(PatternSegment.Line(p0, p3))),
                PatternEdge("bottom", listOf(PatternSegment.Line(p3, p2))),
                PatternEdge("right", listOf(PatternSegment.Line(p2, p1))),
                PatternEdge("top", listOf(PatternSegment.Line(p1, p0)))
            ),
            label = PatternLabel("Reverse")
        )

        val graph = PatternSubdivisionGraphFactory.fromPieceContour(piece)
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertTrue(result.errors.joinToString(), result.isValid)
        assertTrue(graph.edges.all { it.rightFaceId == "reverse-block:fabric-face" })
        assertTrue(graph.edges.all { it.leftFaceId == null })
    }

    @Test
    fun rejectsZeroAreaFace() {
        val graph = squareGraph()
        val vertices = graph.vertices.mapIndexed { index, vertex ->
            when (index) {
                2 -> vertex.copy(point = PatternPointCm(20.0, 0.0))
                3 -> vertex.copy(point = PatternPointCm(30.0, 0.0))
                else -> vertex
            }
        }
        val edges = graph.edges.map { edge ->
            val start = vertices.single { it.id == edge.startVertexId }.point
            val end = vertices.single { it.id == edge.endVertexId }.point
            edge.copy(geometry = PatternSegment.Line(start, end))
        }
        val result = PatternSubdivisionGraphValidator.validate(graph.copy(vertices = vertices, edges = edges))
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("zero or negligible area") })
    }
}
