package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSubdivisionGraphTest {
    private fun blouseMeasurements() = mapOf(
        GarmentMeasurementKey.BUST to 92.0,
        GarmentMeasurementKey.WAIST to 74.0,
        GarmentMeasurementKey.HIP to 98.0,
        GarmentMeasurementKey.WAIST_TO_HIP to 18.0,
        GarmentMeasurementKey.NECK to 36.0,
        GarmentMeasurementKey.BACK_NECK_WIDTH to 8.255,
        GarmentMeasurementKey.FRONT_ACROSS_SHOULDER to 21.5,
        GarmentMeasurementKey.BACK_ACROSS_SHOULDER to 22.0,
        GarmentMeasurementKey.FRONT_SHOULDER_SLOPE to 44.5,
        GarmentMeasurementKey.BACK_SHOULDER_SLOPE to 44.5,
        GarmentMeasurementKey.SHOULDER_LENGTH to 14.5,
        GarmentMeasurementKey.FRONT_BUST_ARC to 25.4,
        GarmentMeasurementKey.BACK_ARC to 21.9075,
        GarmentMeasurementKey.FRONT_BUST_DEPTH to 24.0,
        GarmentMeasurementKey.FRONT_BUST_SPAN to 9.5,
        GarmentMeasurementKey.FRONT_WAIST_ARC to 17.78,
        GarmentMeasurementKey.BACK_WAIST_ARC to 16.8275,
        GarmentMeasurementKey.FRONT_DART_PLACEMENT to 8.255,
        GarmentMeasurementKey.BACK_DART_PLACEMENT to 8.255,
        GarmentMeasurementKey.FRONT_STRAP to 38.0,
        GarmentMeasurementKey.SIDE_LENGTH to 20.0,
        GarmentMeasurementKey.FRONT_CROSS to 32.0,
        GarmentMeasurementKey.BACK_CROSS to 36.0,
        GarmentMeasurementKey.BACK_BODICE_LENGTH to 42.5,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH to 37.0,
        GarmentMeasurementKey.FRONT_FULL_LENGTH to 45.0,
        GarmentMeasurementKey.BACK_FULL_LENGTH to 44.5,
        GarmentMeasurementKey.SLEEVE_LENGTH to 58.0,
        GarmentMeasurementKey.UPPER_ARM to 30.0,
        GarmentMeasurementKey.WRIST to 17.0,
        GarmentMeasurementKey.DRESS_LENGTH to 65.0
    )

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
    fun rejectsFaceBoundaryCyclesSharingAVertex() {
        val outer = squareGraph()
        val innerPoints = listOf(
            PatternPointCm(0.0, 0.0), PatternPointCm(2.0, 0.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(0.0, 2.0)
        )
        val innerVertices = innerPoints.mapIndexed { index, point ->
            if (index == 0) outer.vertices.first()
            else PatternSubdivisionVertex("inner-v$index", point)
        }
        val innerEdges = innerPoints.indices.map { index ->
            val next = (index + 1) % innerPoints.size
            PatternSubdivisionEdge(
                "inner-e$index", innerVertices[index].id, innerVertices[next].id,
                PatternSegment.Line(innerPoints[index], innerPoints[next]),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, "inner-e$index", 0, 0.0, 1.0
                ),
                rightFaceId = "fabric"
            )
        }
        val face = outer.faces.single().copy(
            additionalBoundaries = listOf(
                innerEdges.map { PatternSubdivisionBoundaryUse(it.id, forward = false) }
            )
        )
        val graph = outer.copy(
            vertices = outer.vertices + innerVertices.drop(1),
            edges = outer.edges + innerEdges,
            faces = listOf(face)
        )
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("share a vertex") })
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
        val waistGuide = graph.guides.single { it.id == "internal-line:waistline-guide" }
        assertTrue(waistGuide.segments.size == 1)
        assertTrue(waistGuide.segments.single().source.kind == PatternSubdivisionSourceKind.INTERNAL_LINE)
        assertTrue(waistGuide.segments.single().source.sourceId == "waistline-guide")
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
            internalPaths = listOf(
                PatternInternalPath("curve-guide", listOf(
                    PatternSegment.CubicBezier(
                        PatternPointCm(1.0, 1.0),
                        PatternPointCm(2.0, 4.0),
                        PatternPointCm(8.0, 4.0),
                        PatternPointCm(9.0, 1.0)
                    )
                ))
            ),
            label = PatternLabel("Curved")
        )

        val graph = PatternSubdivisionGraphFactory.fromPieceContour(piece)
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertTrue(result.errors.joinToString(), result.isValid)
        assertTrue(graph.edges.any { it.geometry is PatternSegment.CubicBezier })
        val curveGuide = graph.guides.single { it.id == "internal-path:curve-guide" }
        assertTrue(curveGuide.segments.single().geometry is PatternSegment.CubicBezier)
        assertTrue(curveGuide.segments.single().source.kind == PatternSubdivisionSourceKind.INTERNAL_PATH)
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
    fun acceptsFaceWithClockwiseHoleBoundaryAndComputesNetArea() {
        val points = linkedMapOf(
            "o0" to PatternPointCm(0.0, 0.0),
            "o1" to PatternPointCm(10.0, 0.0),
            "o2" to PatternPointCm(10.0, 10.0),
            "o3" to PatternPointCm(0.0, 10.0),
            "i0" to PatternPointCm(3.0, 3.0),
            "i1" to PatternPointCm(3.0, 7.0),
            "i2" to PatternPointCm(7.0, 7.0),
            "i3" to PatternPointCm(7.0, 3.0)
        )
        val vertices = points.map { (id, point) -> PatternSubdivisionVertex(id, point) }
        val outerIds = listOf("o0", "o1", "o2", "o3")
        val holeIds = listOf("i0", "i1", "i2", "i3")
        val outerEdges = outerIds.indices.map { index ->
            val from = outerIds[index]
            val to = outerIds[(index + 1) % outerIds.size]
            PatternSubdivisionEdge(
                "outer-$index", from, to,
                PatternSegment.Line(points.getValue(from), points.getValue(to)),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.CONTOUR_EDGE, "outer", index, 0.0, 1.0),
                leftFaceId = "material"
            )
        }
        // Clockwise around the hole, so the material remains on the left of each directed edge.
        val holeEdges = holeIds.indices.map { index ->
            val from = holeIds[index]
            val to = holeIds[(index + 1) % holeIds.size]
            PatternSubdivisionEdge(
                "hole-$index", from, to,
                PatternSegment.Line(points.getValue(from), points.getValue(to)),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT, "dart-hole", index, 0.0, 1.0),
                leftFaceId = "material"
            )
        }
        val graph = PatternSubdivisionGraph(
            vertices = vertices,
            edges = outerEdges + holeEdges,
            faces = listOf(
                PatternSubdivisionFace(
                    id = "material",
                    boundary = outerEdges.map { PatternSubdivisionBoundaryUse(it.id, true) },
                    additionalBoundaries = listOf(
                        holeEdges.map { PatternSubdivisionBoundaryUse(it.id, true) }
                    )
                )
            )
        )

        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertTrue(result.errors.joinToString(), result.isValid)
        val netArea = PatternSubdivisionGeometryMetrics.signedArea(
            outerEdges.map { it.geometry }
        ) + PatternSubdivisionGeometryMetrics.signedArea(
            holeEdges.map { it.geometry }
        )
        assertTrue(kotlin.math.abs(netArea - 84.0) < 1e-8)
    }


    @Test
    fun rejectsAdditionalFaceBoundaryWithOuterBoundaryOrientation() {
        val graph = squareGraph()
        val innerPoints = listOf(
            PatternPointCm(3.0, 3.0),
            PatternPointCm(7.0, 3.0),
            PatternPointCm(7.0, 7.0),
            PatternPointCm(3.0, 7.0)
        )
        val innerVertices = innerPoints.mapIndexed { index, point ->
            PatternSubdivisionVertex("inner-$index", point)
        }
        val innerEdges = innerPoints.indices.map { index ->
            val next = (index + 1) % innerPoints.size
            PatternSubdivisionEdge(
                id = "inner-edge-$index",
                startVertexId = innerVertices[index].id,
                endVertexId = innerVertices[next].id,
                geometry = PatternSegment.Line(innerPoints[index], innerPoints[next]),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT,
                    "inner-boundary",
                    index,
                    0.0,
                    1.0
                ),
                leftFaceId = "fabric"
            )
        }
        val face = graph.faces.single().copy(
            additionalBoundaries = listOf(
                innerEdges.map { PatternSubdivisionBoundaryUse(it.id, true) }
            )
        )
        val expanded = graph.copy(
            vertices = graph.vertices + innerVertices,
            edges = graph.edges + innerEdges,
            faces = listOf(face)
        )

        val result = PatternSubdivisionGraphValidator.validate(expanded)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("orientation opposite") })
    }


    @Test
    fun rejectsFaceWhoseHoleCancelsItsOuterBoundaryArea() {
        val graph = squareGraph()
        val holeEdges = graph.edges.mapIndexed { index, edge ->
            edge.copy(
                id = "hole-$index",
                startVertexId = edge.endVertexId,
                endVertexId = edge.startVertexId,
                geometry = when (val segment = edge.geometry) {
                    is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
                    is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                        segment.end, segment.control2, segment.control1, segment.start
                    )
                },
                source = edge.source.copy(sourceId = "hole-source-$index"),
                leftFaceId = "fabric",
                rightFaceId = null
            )
        }
        val face = graph.faces.single().copy(
            additionalBoundaries = listOf(
                holeEdges.reversed().map { PatternSubdivisionBoundaryUse(it.id, true) }
            )
        )
        val expanded = graph.copy(
            edges = graph.edges + holeEdges,
            faces = listOf(face)
        )
        val result = PatternSubdivisionGraphValidator.validate(expanded)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("net signed area") })
    }



    @Test
    fun rejectsDuplicateSourceEdgeIdsDuringContourExtraction() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val piece = PatternPieceGeometry(
            id = "duplicate-edge-block",
            title = "Duplicate edge ids",
            edges = listOf(
                PatternEdge("edge", listOf(PatternSegment.Line(p0, p1))),
                PatternEdge("edge", listOf(PatternSegment.Line(p1, p2))),
                PatternEdge("bottom", listOf(PatternSegment.Line(p2, p3))),
                PatternEdge("left", listOf(PatternSegment.Line(p3, p0)))
            ),
            label = PatternLabel("Duplicate")
        )

        val error = runCatching {
            PatternSubdivisionGraphFactory.fromPieceContour(piece)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("یکتا") == true)
    }

    @Test
    fun rejectsNonFiniteBezierControlPointsInSubdivisionGraph() {
        val graph = squareGraph()
        val first = graph.edges.first()
        val invalid = first.copy(
            geometry = PatternSegment.CubicBezier(
                first.geometry.start,
                PatternPointCm(Double.NaN, 1.0),
                PatternPointCm(2.0, 1.0),
                first.geometry.end
            )
        )
        val result = PatternSubdivisionGraphValidator.validate(
            graph.copy(edges = listOf(invalid) + graph.edges.drop(1))
        )
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("non-finite curve control points") })
    }



    @Test
    fun resolvesDartAnchorsAgainstInternalBezierPathGuide() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val guideSegment = PatternSegment.CubicBezier(
            PatternPointCm(2.0, 5.0),
            PatternPointCm(3.0, 5.0),
            PatternPointCm(7.0, 5.0),
            PatternPointCm(8.0, 5.0)
        )
        val legStart = PatternSegmentOperations.splitAt(guideSegment, 0.25).splitPoint
        val legEnd = PatternSegmentOperations.splitAt(guideSegment, 0.75).splitPoint
        val piece = PatternPieceGeometry(
            id = "path-dart-block",
            title = "Path dart",
            edges = listOf(
                PatternEdge("top", listOf(PatternSegment.Line(p0, p1))),
                PatternEdge("right", listOf(PatternSegment.Line(p1, p2))),
                PatternEdge("bottom", listOf(PatternSegment.Line(p2, p3))),
                PatternEdge("left", listOf(PatternSegment.Line(p3, p0)))
            ),
            darts = listOf(
                PatternDart(
                    id = "path-dart",
                    apex = PatternPointCm(5.0, 2.0),
                    legStart = legStart,
                    legEnd = legEnd,
                    internalPathAnchors = PatternDartInternalPathAnchorPair(
                        legStart = PatternInternalPathAnchor("dart-path", 0, 0.25),
                        legEnd = PatternInternalPathAnchor("dart-path", 0, 0.75)
                    )
                )
            ),
            internalPaths = listOf(PatternInternalPath("dart-path", listOf(guideSegment))),
            label = PatternLabel("Path")
        )
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(piece)

        val resolved = PatternSubdivisionDartGuideAnchorResolver.resolve(
            piece = piece,
            graph = graph,
            dartId = "path-dart"
        )

        assertTrue(resolved.legStart.guideId == "internal-path:dart-path")
        assertTrue(resolved.legEnd.guideId == "internal-path:dart-path")
        assertTrue(resolved.legStart.point.distanceTo(legStart) < 1e-7)
        assertTrue(resolved.legEnd.point.distanceTo(legEnd) < 1e-7)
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

    @Test
    fun resolvesSemanticBackDartFeatureForEveryNativeBlouseModelWithoutCreatingCuts() {
        listOf("w_blouse", "w_shirt", "w_tunic").forEach { garmentId ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, blouseMeasurements())
            val back = document.pieces.single { it.id == "back" }
            val dart = back.darts.single()
            val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
            val feature = PatternSubdivisionDartFeatureResolver.resolve(back, graph, dart.id)

            assertEquals(dart.id, feature.dartId)
            assertEquals(dart.apex, feature.apex)
            assertEquals(dart.legStart, feature.legStart)
            assertEquals(dart.legEnd, feature.legEnd)
            assertEquals(PatternDartFoldDirection.TOWARD_CENTERLINE, feature.foldDirection)
            assertEquals(PatternDartExcessSide.BACK_SIDE_OF_PATTERN, feature.excessSide)
            assertEquals(PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM, feature.foldMethod)
            assertEquals("internal-line:back-waistline", feature.legStartAnchor.guideId)
            assertEquals("internal-line:back-waistline", feature.legEndAnchor.guideId)
            assertTrue(graph.edges.none {
                it.source.sourceId == "back-waistline" || it.id.contains(dart.id)
            })
        }
    }

    @Test
    fun semanticDartFeatureRejectsUnspecifiedFoldInstructions() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val unspecifiedPiece = back.copy(
            darts = listOf(dart.copy(foldDirection = PatternDartFoldDirection.UNSPECIFIED))
        )
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(unspecifiedPiece)
        val error = runCatching {
            PatternSubdivisionDartFeatureResolver.resolve(unspecifiedPiece, graph, dart.id)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("جهت خواب پنس مشخص نشده") == true)
    }


    @Test
    fun semanticDartFeatureCarriesVerifiedRigidFoldTransform() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)

        val feature = PatternSubdivisionDartFeatureResolver.resolve(back, graph, dart.id)
        val closedEnd = feature.foldTransform.fold(dart.legEnd)

        assertTrue(closedEnd.distanceTo(dart.legStart) <= PatternDartFoldTransform.DEFAULT_TOLERANCE_CM)
        assertTrue(feature.foldTransform.unfold(closedEnd).distanceTo(dart.legEnd) <=
            PatternDartFoldTransform.DEFAULT_TOLERANCE_CM)
    }

    @Test
    fun semanticDartFeatureRejectsUnequalRadialLegLengths() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val invalidPiece = back.copy(
            darts = listOf(dart.copy(legEnd = PatternPointCm(
                dart.legEnd.x,
                dart.legEnd.y + 0.5
            )))
        )
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(invalidPiece)

        val error = runCatching {
            PatternSubdivisionDartFeatureResolver.resolve(invalidPiece, graph, dart.id)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("فاصله دو انتهای ساق از رأس باید برابر باشد") == true)
    }


    private fun twoFaceCutGraphForFoldPlan(): PatternSubdivisionGraph {
        val coordinates = listOf(
            "v0" to PatternPointCm(0.0, 0.0),
            "vb" to PatternPointCm(5.0, 0.0),
            "v1" to PatternPointCm(10.0, 0.0),
            "v2" to PatternPointCm(10.0, 10.0),
            "vt" to PatternPointCm(5.0, 10.0),
            "v3" to PatternPointCm(0.0, 10.0)
        )
        val vertices = coordinates.map { PatternSubdivisionVertex(it.first, it.second) }
        fun edge(id: String, from: String, to: String, left: String?, right: String? = null) =
            PatternSubdivisionEdge(
                id = id,
                startVertexId = from,
                endVertexId = to,
                geometry = PatternSegment.Line(
                    vertices.single { it.id == from }.point,
                    vertices.single { it.id == to }.point
                ),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, id, 0, 0.0, 1.0
                ),
                leftFaceId = left,
                rightFaceId = right
            )
        val edges = listOf(
            edge("bottom-left", "v0", "vb", "left"),
            edge("bottom-right", "vb", "v1", "right"),
            edge("right", "v1", "v2", "right"),
            edge("top-right", "v2", "vt", "right"),
            edge("top-left", "vt", "v3", "left"),
            edge("left", "v3", "v0", "left"),
            edge("cut", "vb", "vt", "left", "right")
        )
        return PatternSubdivisionGraph(
            vertices = vertices,
            edges = edges,
            faces = listOf(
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
    }

    @Test
    fun resolvesFoldRegionOnlyFromExplicitSharedGeneratedCutBoundary() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), dart.id
        )
        val graph = twoFaceCutGraphForFoldPlan()

        val plan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature = feature,
            graph = graph,
            movingFaceId = "left",
            stationaryFaceId = "right",
            sharedBoundary = listOf(PatternSubdivisionBoundaryUse("cut", forward = true))
        )

        assertEquals(dart.id, plan.dartId)
        assertEquals("left", plan.movingFaceId)
        assertEquals("right", plan.stationaryFaceId)
        assertEquals(listOf("cut"), plan.sharedBoundary.map { it.edgeId })
        assertTrue(plan.foldTransform.fold(dart.legEnd).distanceTo(dart.legStart) <=
            PatternDartFoldTransform.DEFAULT_TOLERANCE_CM)
    }

    @Test
    fun foldRegionPlanRejectsReversedOwnershipAndGuideEdges() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), dart.id
        )
        val graph = twoFaceCutGraphForFoldPlan()

        val reversed = runCatching {
            PatternSubdivisionDartFoldRegionPlanResolver.resolve(
                feature, graph, "left", "right",
                listOf(PatternSubdivisionBoundaryUse("cut", forward = false))
            )
        }.exceptionOrNull()
        assertTrue(reversed is IllegalArgumentException)

        val guideGraph = graph.copy(edges = graph.edges.map { edge ->
            if (edge.id == "cut") edge.copy(
                source = edge.source.copy(kind = PatternSubdivisionSourceKind.INTERNAL_LINE)
            ) else edge
        })
        val guideError = runCatching {
            PatternSubdivisionDartFoldRegionPlanResolver.resolve(
                feature, guideGraph, "left", "right",
                listOf(PatternSubdivisionBoundaryUse("cut", forward = true))
            )
        }.exceptionOrNull()
        assertTrue(guideError is IllegalArgumentException)
        assertTrue(guideError?.message?.contains("برش تولیدشده") == true)
    }

    @Test
    fun nativeBackContourCannotInventMovingRegionForDartFold() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val feature = PatternSubdivisionDartFeatureResolver.resolve(back, graph, dart.id)

        val error = runCatching {
            PatternSubdivisionDartFoldRegionPlanResolver.resolve(
                feature, graph, "moving", "stationary",
                listOf(PatternSubdivisionBoundaryUse("back-waistline", true))
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }


    @Test
    fun foldRegionPlanRequiresOrderedConnectedSharedBoundaryChain() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val dart = back.darts.single()
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), dart.id
        )
        val coordinates = listOf(
            "v0" to PatternPointCm(0.0, 0.0),
            "vb" to PatternPointCm(5.0, 0.0),
            "vm" to PatternPointCm(5.0, 5.0),
            "vt" to PatternPointCm(5.0, 10.0),
            "v1" to PatternPointCm(10.0, 0.0),
            "v2" to PatternPointCm(10.0, 10.0),
            "v3" to PatternPointCm(0.0, 10.0)
        )
        val vertices = coordinates.map { PatternSubdivisionVertex(it.first, it.second) }
        fun edge(id: String, from: String, to: String, left: String?, right: String? = null) =
            PatternSubdivisionEdge(
                id, from, to,
                PatternSegment.Line(
                    vertices.single { it.id == from }.point,
                    vertices.single { it.id == to }.point
                ),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, id, 0, 0.0, 1.0
                ),
                left, right
            )
        val edges = listOf(
            edge("bottom-left", "v0", "vb", "left"),
            edge("bottom-right", "vb", "v1", "right"),
            edge("right", "v1", "v2", "right"),
            edge("top-right", "v2", "vt", "right"),
            edge("top-left", "vt", "v3", "left"),
            edge("left", "v3", "v0", "left"),
            edge("cut-lower", "vb", "vm", "left", "right"),
            edge("cut-upper", "vm", "vt", "left", "right")
        )
        val graph = PatternSubdivisionGraph(
            vertices, edges,
            listOf(
                PatternSubdivisionFace("left", listOf(
                    PatternSubdivisionBoundaryUse("bottom-left", true),
                    PatternSubdivisionBoundaryUse("cut-lower", true),
                    PatternSubdivisionBoundaryUse("cut-upper", true),
                    PatternSubdivisionBoundaryUse("top-left", true),
                    PatternSubdivisionBoundaryUse("left", true)
                )),
                PatternSubdivisionFace("right", listOf(
                    PatternSubdivisionBoundaryUse("bottom-right", true),
                    PatternSubdivisionBoundaryUse("right", true),
                    PatternSubdivisionBoundaryUse("top-right", true),
                    PatternSubdivisionBoundaryUse("cut-upper", false),
                    PatternSubdivisionBoundaryUse("cut-lower", false)
                ))
            )
        )
        val valid = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right",
            listOf(
                PatternSubdivisionBoundaryUse("cut-lower", true),
                PatternSubdivisionBoundaryUse("cut-upper", true)
            )
        )
        assertEquals(listOf("cut-lower", "cut-upper"), valid.sharedBoundary.map { it.edgeId })

        val disconnected = runCatching {
            PatternSubdivisionDartFoldRegionPlanResolver.resolve(
                feature, graph, "left", "right",
                listOf(
                    PatternSubdivisionBoundaryUse("cut-upper", true),
                    PatternSubdivisionBoundaryUse("cut-lower", true)
                )
            )
        }.exceptionOrNull()
        assertTrue(disconnected is IllegalArgumentException)
        assertTrue(disconnected?.message?.contains("پیوسته نیست") == true)
    }


    @Test
    fun metadataPreflightRequiresCompleteExplicitOwnershipForEveryInventoryItem() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val document = drafted.copy(
            seamPairs = listOf(
                PatternSeamPair(
                    "front-back-side",
                    back.id, back.edges.first().id,
                    front.id, front.edges.first().id
                )
            ),
            seamJoins = listOf(
                PatternSeamJoin(
                    "armhole-join",
                    PatternSeamPath(listOf(PatternSeamEdgeRef(back.id, back.edges.first().id))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef(front.id, front.edges.first().id)))
                )
            )
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), back.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val inventory = PatternSubdivisionMetadataOwnershipPreflight.inventory(document, back)
        assertTrue(inventory.metadataIds.contains("grainline:back"))
        assertTrue(inventory.metadataIds.contains("seam-pair:front-back-side:first"))
        assertTrue(inventory.metadataIds.contains("seam-join:armhole-join:first:0:${back.edges.first().id}"))

        val incomplete = runCatching {
            PatternSubdivisionMetadataOwnershipPreflight.resolve(
                document, back, foldPlan, emptyList()
            )
        }.exceptionOrNull()
        assertTrue(incomplete is IllegalArgumentException)
        assertTrue(incomplete?.message?.contains("تعیین مالکیت metadata ناقص") == true)

        val completeAssignments = inventory.metadataIds.map {
            PatternSubdivisionMetadataAssignment(
                it, PatternSubdivisionMetadataDisposition.STATIONARY_FACE
            )
        }
        val plan = PatternSubdivisionMetadataOwnershipPreflight.resolve(
            document, back, foldPlan, completeAssignments
        )
        assertEquals(inventory.metadataIds.toSet(), plan.assignments.map { it.metadataId }.toSet())
        assertEquals(inventory.metadataIds.size, plan.assignments.size)
    }

    @Test
    fun metadataPreflightRejectsUnresolvedOrSplitRequiredItems() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), back.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val inventory = PatternSubdivisionMetadataOwnershipPreflight.inventory(drafted, back)
        val base = inventory.metadataIds.map {
            PatternSubdivisionMetadataAssignment(
                it, PatternSubdivisionMetadataDisposition.STATIONARY_FACE
            )
        }
        val target = inventory.metadataIds.first()

        listOf(
            PatternSubdivisionMetadataDisposition.UNRESOLVED,
            PatternSubdivisionMetadataDisposition.REQUIRES_SPLIT
        ).forEach { disposition ->
            val assignments = base.map {
                if (it.metadataId == target) it.copy(disposition = disposition) else it
            }
            val error = runCatching {
                PatternSubdivisionMetadataOwnershipPreflight.resolve(
                    drafted, back, foldPlan, assignments
                )
            }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
        }
    }


    @Test
    fun metadataInventoryRejectsPieceSnapshotThatDiffersFromDocument() {
        val document = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = document.pieces.single { it.id == "back" }
        val stalePiece = back.copy(title = back.title + "-stale")

        val error = runCatching {
            PatternSubdivisionMetadataOwnershipPreflight.inventory(document, stalePiece)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("snapshot متفاوت") == true)
    }


    @Test
    fun subdivisionNotchRemappingUsesExactBatchOwnershipWithoutMutatingPiece() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val source = PatternEdge(
            "subdivision-notch-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val piece = base.copy(
            edges = base.edges + source,
            notches = listOf(
                PatternNotch("n-before", source.id, 10.0),
                PatternNotch("n-at-cut", source.id, 20.0),
                PatternNotch("n-middle", source.id, 50.0),
                PatternNotch("n-after", source.id, 90.0)
            )
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val first = PatternEdgeAnchor(source.id, 0, 0.2)
        val second = PatternEdgeAnchor(source.id, 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "notch-before", "notch-middle", "notch-after"
        )

        val plan = PatternSubdivisionNotchRemappingPlanResolver.resolve(
            piece, foldPlan,
            PatternSubdivisionNotchSplitRequest(source.id, first, second, split)
        )

        assertEquals(piece.id, plan.ownership.pieceId)
        assertEquals(
            listOf("n-before", "n-at-cut", "n-middle", "n-after"),
            plan.ownership.entries.map { it.notchId }
        )
        assertEquals(
            listOf(
                PatternNotchOwnership.OnEdge("notch-before", 0, 0.5),
                PatternNotchOwnership.OnSplitVertex(
                    source.id, 0, 0.2, "notch-before", "notch-middle"
                ),
                PatternNotchOwnership.OnEdge("notch-middle", 0, 0.5),
                PatternNotchOwnership.OnEdge("notch-after", 0, 0.5)
            ),
            plan.ownership.entries.map { it.ownership }
        )
        assertEquals(4, piece.notches.size)
        assertEquals(source, piece.edges.last())
    }

    @Test
    fun seamPairLegacyAndPathJsonRoundTripAreBackwardCompatible() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val legacy = drafted.copy(seamPairs = listOf(
            PatternSeamPair("legacy", back.id, back.edges.first().id, front.id, front.edges.first().id)
        ))
        val legacyJson = org.json.JSONObject(PatternDocumentJsonCodec.toJson(legacy))
        val legacyPair = legacyJson.getJSONArray("seamPairs").getJSONObject(0)
        legacyPair.remove("firstPath")
        legacyPair.remove("secondPath")
        assertEquals(legacy.seamPairs, PatternDocumentJsonCodec.fromJson(legacyJson.toString()).seamPairs)

        val explicit = legacy.copy(seamPairs = listOf(legacy.seamPairs.single().copy(
            firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef(back.id, back.edges.first().id))),
            secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef(front.id, front.edges.first().id)))
        )))
        assertEquals(explicit, PatternDocumentJsonCodec.fromJson(PatternDocumentJsonCodec.toJson(explicit)))
    }

    @Test
    fun documentEdgeSplitRemapsSeamPairForwardAndReversedPaths() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val source = back.edges.first()
        val a = PatternEdgeAnchor(source.id, 0, 0.2)
        val b = PatternEdgeAnchor(source.id, 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(source, a, b, "pair-a", "pair-b", "pair-c")
        val forward = PatternSeamPair("pair-forward", back.id, source.id, front.id, front.edges.first().id)
        val reverse = forward.copy(id = "pair-reverse", firstPath = PatternSeamPath(
            listOf(PatternSeamEdgeRef(back.id, source.id, reversed = true))
        ))
        val document = drafted.copy(seamPairs = listOf(forward, reverse))
        val ownership = PatternNotchBatchOwnershipResolver.resolve(back, source.id, a, b, split)
        val updated = PatternDocumentEdgeSplitOperations.apply(document, back.id, split, ownership)
        assertEquals(listOf("pair-a", "pair-b", "pair-c"),
            updated.seamPairs[0].resolvedFirstPath().edges.map { it.edgeId })
        assertEquals(listOf("pair-c", "pair-b", "pair-a"),
            updated.seamPairs[1].resolvedFirstPath().edges.map { it.edgeId })
        assertTrue(updated.seamPairs[1].resolvedFirstPath().edges.all { it.reversed })
        assertTrue(updated.validate().isEmpty())
        assertEquals(drafted.revision, document.revision)
        assertEquals(source, document.pieces.single { it.id == back.id }.edges.first())
        assertEquals(null, document.seamPairs.first().firstPath)
    }

    @Test
    fun seamPairMetadataInventoryTracksEveryEdgeInExpandedPaths() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val pair = PatternSeamPair(
            "inventory-pair", back.id, back.edges.first().id, front.id, front.edges.first().id,
            firstPath = PatternSeamPath(listOf(
                PatternSeamEdgeRef(back.id, back.edges[0].id),
                PatternSeamEdgeRef(back.id, back.edges[1].id)
            ))
        )
        val document = drafted.copy(seamPairs = listOf(pair))
        val inventory = PatternSubdivisionMetadataOwnershipPreflight.inventory(document, back)
        assertTrue(inventory.metadataIds.contains("seam-pair:inventory-pair:first:0:${back.edges[0].id}"))
        assertTrue(inventory.metadataIds.contains("seam-pair:inventory-pair:first:1:${back.edges[1].id}"))
    }

    @Test
    fun seamPairPathValidationRejectsMissingDuplicateAndDisconnectedEdges() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val base = PatternSeamPair("bad-path", back.id, back.edges.first().id, front.id, front.edges.first().id)
        val missing = base.copy(firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef(back.id, "missing"))))
        assertTrue(drafted.copy(seamPairs = listOf(missing)).validate().isNotEmpty())
        val duplicate = base.copy(firstPath = PatternSeamPath(listOf(
            PatternSeamEdgeRef(back.id, back.edges.first().id),
            PatternSeamEdgeRef(back.id, back.edges.first().id)
        )))
        assertTrue(drafted.copy(seamPairs = listOf(duplicate)).validate().isNotEmpty())
        val disconnected = base.copy(firstPath = PatternSeamPath(listOf(
            PatternSeamEdgeRef(back.id, back.edges.first().id),
            PatternSeamEdgeRef(back.id, back.edges.last().id)
        )))
        assertTrue(drafted.copy(seamPairs = listOf(disconnected)).validate().isNotEmpty())
    }

    @Test
    fun documentEdgeSplitExpandsReversedSeamJoinReferencesInTraversalOrder() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val source = back.edges.first()
        val first = PatternEdgeAnchor(source.id, 0, 0.2)
        val second = PatternEdgeAnchor(source.id, 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "seam-before", "seam-middle", "seam-after"
        )
        val front = drafted.pieces.single { it.id == "front" }
        val document = drafted.copy(
            seamJoins = listOf(
                PatternSeamJoin(
                    "split-seam-join",
                    PatternSeamPath(listOf(PatternSeamEdgeRef(back.id, source.id, reversed = true))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef(front.id, front.edges.first().id)))
                )
            )
        )
        val ownership = PatternNotchBatchOwnershipResolver.resolve(
            back, source.id, first, second, split
        )
        val updated = PatternDocumentEdgeSplitOperations.apply(document, back.id, split, ownership)
        assertEquals(
            listOf(
                PatternSeamEdgeRef(back.id, "seam-after", reversed = true),
                PatternSeamEdgeRef(back.id, "seam-middle", reversed = true),
                PatternSeamEdgeRef(back.id, "seam-before", reversed = true)
            ),
            updated.seamJoins.single().firstPath.edges
        )
        assertEquals(document.revision + 1, updated.revision)
        assertTrue(updated.validate().isEmpty())
        assertFalse(updated.pieces.single { it.id == back.id }.edges.any { it.id == source.id })
    }

    @Test
    fun documentEdgeSplitExpandsForwardSeamJoinAndPreservesUnrelatedPieceMetadata() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val source = back.edges.first()
        val first = PatternEdgeAnchor(source.id, 0, 0.15)
        val second = PatternEdgeAnchor(source.id, 0, 0.75)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "forward-before", "forward-middle", "forward-after"
        )
        val document = drafted.copy(
            seamJoins = listOf(
                PatternSeamJoin(
                    "forward-join",
                    PatternSeamPath(listOf(PatternSeamEdgeRef(back.id, source.id))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef(front.id, front.edges.first().id)))
                )
            )
        )
        val ownership = PatternNotchBatchOwnershipResolver.resolve(
            back, source.id, first, second, split
        )
        val updated = PatternDocumentEdgeSplitOperations.apply(document, back.id, split, ownership)
        val refs = updated.seamJoins.single().firstPath.edges
        assertEquals(
            listOf(
                PatternSeamEdgeRef(back.id, "forward-before"),
                PatternSeamEdgeRef(back.id, "forward-middle"),
                PatternSeamEdgeRef(back.id, "forward-after")
            ),
            refs
        )
        assertEquals(front, updated.pieces.single { it.id == front.id })
        assertEquals(back.darts, updated.pieces.single { it.id == back.id }.darts)
        assertEquals(back.internalLines, updated.pieces.single { it.id == back.id }.internalLines)
        assertEquals(back.internalPaths, updated.pieces.single { it.id == back.id }.internalPaths)
        assertEquals(back.grainline, updated.pieces.single { it.id == back.id }.grainline)
        val changed = updated.pieces.single { it.id == back.id }
        val ordered = refs.map { ref -> changed.edges.single { it.id == ref.edgeId } }
        assertTrue(ordered.zipWithNext().all { (a, b) ->
            a.segments.last().end.distanceTo(b.segments.first().start) <= 1e-6
        })
        assertTrue(updated.validate().isEmpty())
    }

    @Test
    fun documentEdgeSplitRemapsLegacySeamPairWithoutMutatingInput() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val source = back.edges.first()
        val first = PatternEdgeAnchor(source.id, 0, 0.2)
        val second = PatternEdgeAnchor(source.id, 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "pair-before", "pair-middle", "pair-after"
        )
        val document = drafted.copy(seamPairs = listOf(
            PatternSeamPair("legacy-pair", back.id, source.id, front.id, front.edges.first().id)
        ))
        val ownership = PatternNotchBatchOwnershipResolver.resolve(back, source.id, first, second, split)
        val updated = PatternDocumentEdgeSplitOperations.apply(document, back.id, split, ownership)
        assertEquals(listOf("pair-before", "pair-middle", "pair-after"),
            updated.seamPairs.single().resolvedFirstPath().edges.map { it.edgeId })
        assertEquals(source, document.pieces.single { it.id == back.id }.edges.first())
        assertEquals(source.id, document.seamPairs.single().firstEdgeId)
        assertEquals(null, document.seamPairs.single().firstPath)
        assertTrue(updated.validate().isEmpty())
    }

    @Test
    fun applyingNotchBatchOwnershipRebuildsPieceAndPreservesPhysicalOffsets() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val source = PatternEdge(
            "notch-apply-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val customNotches = listOf(
            PatternNotch("apply-before", source.id, 10.0),
            PatternNotch("apply-at-first-cut", source.id, 20.0),
            PatternNotch("apply-middle", source.id, 50.0),
            PatternNotch("apply-after", source.id, 90.0)
        )
        val piece = base.copy(edges = base.edges + source, notches = base.notches + customNotches)
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val first = PatternEdgeAnchor(source.id, 0, 0.2)
        val second = PatternEdgeAnchor(source.id, 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "apply-before-edge", "apply-middle-edge", "apply-after-edge"
        )
        val plan = PatternSubdivisionNotchRemappingPlanResolver.resolve(
            piece, foldPlan,
            PatternSubdivisionNotchSplitRequest(source.id, first, second, split)
        )
        val updated = PatternNotchBatchRemappingOperations.apply(
            piece, split, plan.ownership
        )
        val actual = updated.notches.filter { it.id.startsWith("apply-") }
            .associate { it.id to (it.edgeId to it.offsetCm) }

        assertEquals(
            mapOf(
                "apply-before" to ("apply-before-edge" to 10.0),
                "apply-at-first-cut" to ("apply-before-edge" to 20.0),
                "apply-middle" to ("apply-middle-edge" to 30.0),
                "apply-after" to ("apply-after-edge" to 10.0)
            ),
            actual
        )
        assertEquals(
            base.edges.map { it.id } + listOf(
                "apply-before-edge", "apply-middle-edge", "apply-after-edge"
            ),
            updated.edges.map { it.id }
        )
        assertEquals(base.notches, updated.notches.filter { it.id in base.notches.map(PatternNotch::id) })
        assertFalse(updated.edges.any { it.id == source.id })
        assertEquals(4, updated.notches.count { it.id.startsWith("apply-") })

        val incompletePlan = plan.ownership.copy(entries = plan.ownership.entries.dropLast(1))
        val incompleteError = runCatching {
            PatternNotchBatchRemappingOperations.apply(piece, split, incompletePlan)
        }.exceptionOrNull()
        assertTrue("Incomplete ownership must not return a partially remapped piece",
            incompleteError is IllegalArgumentException)
        assertEquals(base.notches + customNotches, piece.notches)

        val staleEntry = plan.ownership.entries.first().copy(sourceOffsetCm = 10.5)
        val stalePlan = plan.ownership.copy(
            entries = listOf(staleEntry) + plan.ownership.entries.drop(1)
        )
        val staleError = runCatching {
            PatternNotchBatchRemappingOperations.apply(piece, split, stalePlan)
        }.exceptionOrNull()
        assertTrue("Stale source offsets must fail closed", staleError is IllegalArgumentException)

        val alteredSplit = split.copy(
            interval = split.interval.copy(
                segments = listOf(PatternSegment.Line(
                    PatternPointCm(20.0, 0.0), PatternPointCm(81.0, 0.0)
                ))
            )
        )
        val alteredGeometryError = runCatching {
            PatternNotchBatchRemappingOperations.apply(piece, alteredSplit, plan.ownership)
        }.exceptionOrNull()
        assertTrue("A plan must not be applied to a different split geometry",
            alteredGeometryError is IllegalArgumentException)
    }


    @Test
    fun notchBatchOwnershipRejectsDuplicateIdsCollidingOutputsAndReversedAnchors() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val source = PatternEdge(
            "notch-integrity-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val first = PatternEdgeAnchor(source.id, 0, 0.2)
        val second = PatternEdgeAnchor(source.id, 0, 0.8)
        val duplicateNotchPiece = base.copy(
            edges = base.edges + source,
            notches = listOf(
                PatternNotch("duplicate-notch", source.id, 10.0),
                PatternNotch("duplicate-notch", source.id, 90.0)
            )
        )
        val validSplit = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "notch-integrity-before",
            "notch-integrity-middle", "notch-integrity-after"
        )
        val duplicateError = runCatching {
            PatternNotchBatchOwnershipResolver.resolve(
                duplicateNotchPiece, source.id, first, second, validSplit
            )
        }.exceptionOrNull()
        assertTrue("Duplicate notch IDs must fail closed", duplicateError is IllegalArgumentException)
        assertTrue(duplicateError?.message?.contains("تکراری") == true)

        val collisionSplit = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, base.edges.first().id,
            "notch-integrity-collision-middle", "notch-integrity-collision-after"
        )
        val collisionError = runCatching {
            PatternNotchBatchOwnershipResolver.resolve(
                base.copy(edges = base.edges + source),
                source.id, first, second, collisionSplit
            )
        }.exceptionOrNull()
        assertTrue("Output edge IDs must not collide with another piece edge",
            collisionError is IllegalArgumentException)
        assertTrue(collisionError?.message?.contains("تداخل") == true)

        val reversedAnchorError = runCatching {
            PatternEdgeIntervalOperations.splitBetween(
                source, second, first, "reversed-before",
                "reversed-middle", "reversed-after"
            )
        }.exceptionOrNull()
        assertTrue("Reversed anchors must not silently reorder the source interval",
            reversedAnchorError is IllegalArgumentException)
    }


    @Test
    fun subdivisionNotchRemappingRejectsMissingDartAndInvalidSplitAtomically() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val source = PatternEdge(
            "subdivision-notch-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val piece = base.copy(
            edges = base.edges + source,
            notches = listOf(PatternNotch("ambiguous", source.id, 20.0 + 1e-11))
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val first = PatternEdgeAnchor(source.id, 0, 0.2)
        val second = PatternEdgeAnchor(source.id, 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "notch-before", "notch-middle", "notch-after"
        )
        val missingDartError = runCatching {
            PatternSubdivisionNotchRemappingPlanResolver.resolve(
                piece.copy(darts = emptyList()), foldPlan,
                PatternSubdivisionNotchSplitRequest(source.id, first, second, split)
            )
        }.exceptionOrNull()
        assertTrue(missingDartError is IllegalArgumentException)

        val wrongPieceError = runCatching {
            PatternSubdivisionNotchRemappingPlanResolver.resolve(
                piece.copy(id = "different-piece"), foldPlan,
                PatternSubdivisionNotchSplitRequest(source.id, first, second, split)
            )
        }.exceptionOrNull()
        assertTrue(wrongPieceError is IllegalArgumentException)
        assertTrue(wrongPieceError?.message?.contains("قطعهٔ دیگری") == true)

        val ambiguousError = runCatching {
            PatternSubdivisionNotchRemappingPlanResolver.resolve(
                piece, foldPlan,
                PatternSubdivisionNotchSplitRequest(source.id, first, second, split)
            )
        }.exceptionOrNull()
        assertTrue(ambiguousError is IllegalArgumentException)
        assertTrue(ambiguousError?.message?.contains("بسیار نزدیک") == true)
    }


    @Test
    fun grainlineOwnershipAcceptsSegmentStrictlyInsideExplicitFace() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val piece = base.copy(
            grainline = PatternGrainline(PatternPointCm(2.0, 5.0), PatternPointCm(4.0, 5.0))
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val plan = PatternSubdivisionGrainlineOwnershipResolver.resolve(
            piece, foldPlan, graph, "left"
        )
        assertEquals(piece.id, plan.pieceId)
        assertEquals("left", plan.ownerFaceId)
        assertEquals(piece.grainline, plan.grainline)
    }

    @Test
    fun grainlineOwnershipRejectsBoundaryCrossingAndWrongFace() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val crossing = base.copy(
            grainline = PatternGrainline(PatternPointCm(2.0, 5.0), PatternPointCm(8.0, 5.0))
        )
        val crossingError = runCatching {
            PatternSubdivisionGrainlineOwnershipResolver.resolve(crossing, foldPlan, graph, "left")
        }.exceptionOrNull()
        assertTrue(crossingError is IllegalArgumentException)
        assertTrue(crossingError?.message?.contains("تقاطع") == true)

        val wrongFaceError = runCatching {
            PatternSubdivisionGrainlineOwnershipResolver.resolve(crossing, foldPlan, graph, "not-a-face")
        }.exceptionOrNull()
        assertTrue(wrongFaceError is IllegalArgumentException)
    }

    @Test
    fun grainlineOwnershipFailsClosedForCurvedFaceBoundary() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val piece = base.copy(
            grainline = PatternGrainline(PatternPointCm(2.0, 5.0), PatternPointCm(4.0, 5.0))
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val curvedEdge = graph.edges.first().copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 1.0),
                PatternPointCm(4.0, 1.0), PatternPointCm(5.0, 0.0)
            )
        )
        val curvedGraph = graph.copy(edges = graph.edges.map {
            if (it.id == curvedEdge.id) curvedEdge else it
        })
        val error = runCatching {
            PatternSubdivisionGrainlineOwnershipResolver.resolve(piece, foldPlan, curvedGraph, "left")
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("Bézier") == true)
    }


    @Test
    fun internalLineOwnershipAcceptsPolylineWhollyInsideOneFace() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val piece = base.copy(
            internalLines = listOf(
                PatternInternalLine(
                    "inside-line",
                    listOf(PatternPointCm(1.0, 2.0), PatternPointCm(2.0, 3.0), PatternPointCm(4.0, 3.0))
                )
            )
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val plan = PatternSubdivisionInternalLineOwnershipResolver.resolve(
            piece, foldPlan, graph, "inside-line", "left"
        )
        assertEquals("inside-line", plan.internalLineId)
        assertEquals(2, plan.segmentCount)
        assertEquals("left", plan.ownerFaceId)
    }

    @Test
    fun internalLineOwnershipRejectsPolylineCrossingFaceBoundary() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val piece = base.copy(
            internalLines = listOf(
                PatternInternalLine(
                    "crossing-line",
                    listOf(PatternPointCm(1.0, 5.0), PatternPointCm(8.0, 5.0))
                )
            )
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val error = runCatching {
            PatternSubdivisionInternalLineOwnershipResolver.resolve(
                piece, foldPlan, graph, "crossing-line", "left"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("تقاطع") == true)
    }


    @Test
    fun internalPathOwnershipAcceptsConnectedLinearSegmentsInsideFace() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val piece = base.copy(
            internalPaths = listOf(
                PatternInternalPath(
                    "linear-path",
                    listOf(
                        PatternSegment.Line(PatternPointCm(1.0, 2.0), PatternPointCm(2.0, 3.0)),
                        PatternSegment.Line(PatternPointCm(2.0, 3.0), PatternPointCm(4.0, 3.0))
                    )
                )
            )
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val plan = PatternSubdivisionInternalPathOwnershipResolver.resolve(
            piece, foldPlan, graph, "linear-path", "left"
        )
        assertEquals("linear-path", plan.internalPathId)
        assertEquals(2, plan.segmentCount)
    }

    @Test
    fun internalPathOwnershipRejectsBezierAndDisconnectedSegments() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val base = drafted.pieces.single { it.id == "back" }
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            base, PatternSubdivisionGraphFactory.fromPieceContour(base), base.darts.single().id
        )
        val graph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, graph, "left", "right", listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val bezierPiece = base.copy(
            internalPaths = listOf(
                PatternInternalPath(
                    "bezier-path",
                    listOf(
                        PatternSegment.CubicBezier(
                            PatternPointCm(1.0, 1.0), PatternPointCm(2.0, 1.0),
                            PatternPointCm(3.0, 1.0), PatternPointCm(4.0, 1.0)
                        )
                    )
                )
            )
        )
        val bezierError = runCatching {
            PatternSubdivisionInternalPathOwnershipResolver.resolve(
                bezierPiece, foldPlan, graph, "bezier-path", "left"
            )
        }.exceptionOrNull()
        assertTrue(bezierError is IllegalArgumentException)
        assertTrue(bezierError?.message?.contains("Bézier") == true)

        val disconnectedPiece = base.copy(
            internalPaths = listOf(
                PatternInternalPath(
                    "disconnected-path",
                    listOf(
                        PatternSegment.Line(PatternPointCm(1.0, 1.0), PatternPointCm(2.0, 1.0)),
                        PatternSegment.Line(PatternPointCm(3.0, 1.0), PatternPointCm(4.0, 1.0))
                    )
                )
            )
        )
        val disconnectedError = runCatching {
            PatternSubdivisionInternalPathOwnershipResolver.resolve(
                disconnectedPiece, foldPlan, graph, "disconnected-path", "left"
            )
        }.exceptionOrNull()
        assertTrue(disconnectedError is IllegalArgumentException)
        assertTrue(disconnectedError?.message?.contains("پیوسته") == true)
    }


    @Test
    fun seamReferencePreflightPreservesSourceCoverageAndReversedPathOrder() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val front = drafted.pieces.single { it.id == "front" }
        val backEdge = back.edges.first()
        val frontEdge = front.edges.first()
        val document = drafted.copy(
            seamPairs = listOf(
                PatternSeamPair(
                    "side-seam", back.id, backEdge.id, front.id, frontEdge.id
                )
            ),
            seamJoins = listOf(
                PatternSeamJoin(
                    "armhole-join",
                    PatternSeamPath(listOf(PatternSeamEdgeRef(back.id, backEdge.id, reversed = true))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef(front.id, frontEdge.id)))
                )
            )
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), back.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)

        val plan = PatternSubdivisionSeamReferencePreflightResolver.resolve(
            document, back, foldPlan, graph
        )

        assertEquals(back.id, plan.pieceId)
        assertEquals(back.darts.single().id, plan.dartId)
        assertEquals(2, plan.mappings.size)
        val pairMapping = plan.mappings.single { it.referenceKey == "seam-pair:side-seam:first" }
        assertEquals(backEdge.id, pairMapping.sourceEdgeId)
        assertEquals(backEdge.segments.size, pairMapping.mappedEdges.size)
        assertTrue(pairMapping.mappedEdges.all { it.forward })
        val reversedJoin = plan.mappings.single { it.referenceKey == "seam-join:armhole-join:first:0" }
        assertEquals(backEdge.segments.lastIndex, reversedJoin.mappedEdges.first().sourceSegmentIndex)
        assertTrue(reversedJoin.mappedEdges.all { !it.forward })
    }


    @Test
    fun seamReferencePreflightRejectsParametricGap() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val edge = back.edges.first()
        val document = drafted.copy(
            seamPairs = listOf(PatternSeamPair("gap-pair", back.id, edge.id, back.id, edge.id))
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), back.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val originalGraph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val firstMapped = originalGraph.edges.indexOfFirst {
            it.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE &&
                it.source.sourceId == edge.id
        }
        assertTrue(firstMapped >= 0)
        val alteredEdges = originalGraph.edges.toMutableList()
        val first = alteredEdges[firstMapped]
        alteredEdges[firstMapped] = first.copy(source = first.source.copy(startT = 0.1))
        val brokenGraph = originalGraph.copy(edges = alteredEdges)

        val error = runCatching {
            PatternSubdivisionSeamReferencePreflightResolver.resolve(document, back, foldPlan, brokenGraph)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("شکاف یا هم‌پوشانی") == true)
    }

    @Test
    fun seamReferencePreflightRejectsDisconnectedMappedFragmentEndpoints() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val edge = back.edges.first()
        val document = drafted.copy(
            seamPairs = listOf(PatternSeamPair("disconnect-pair", back.id, edge.id, back.id, edge.id))
        )
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, PatternSubdivisionGraphFactory.fromPieceContour(back), back.darts.single().id
        )
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, twoFaceCutGraphForFoldPlan(), "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val mappedIndex = graph.edges.indexOfFirst {
            it.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE &&
                it.source.sourceId == edge.id
        }
        assertTrue(mappedIndex >= 0)
        val mapped = graph.edges[mappedIndex]
        val otherVertex = graph.vertices.first { it.id != mapped.endVertexId }
        val brokenEdges = graph.edges.toMutableList()
        brokenEdges[mappedIndex] = mapped.copy(endVertexId = otherVertex.id)

        val error = runCatching {
            PatternSubdivisionSeamReferencePreflightResolver.resolve(
                document, back, foldPlan, graph.copy(edges = brokenEdges)
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }


    @Test
    fun sourceGeometryPreflightAcceptsExactContourSubdivision() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val result = PatternSubdivisionSourceGeometryPreflightResolver.resolve(back, graph)
        assertEquals(back.edges.sumOf { it.segments.size }, result.validatedFragmentCount)
        assertEquals(0.0, result.maximumControlPointDeviationCm, 1e-10)
    }

    @Test
    fun sourceGeometryPreflightRejectsAlteredBezierControlPoint() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val index = graph.edges.indexOfFirst { it.geometry is PatternSegment.CubicBezier }
        assertTrue(index >= 0)
        val edges = graph.edges.toMutableList()
        val edge = edges[index]
        val curve = edge.geometry as PatternSegment.CubicBezier
        edges[index] = edge.copy(
            geometry = curve.copy(control1 = PatternPointCm(curve.control1.x + 0.25, curve.control1.y))
        )
        val error = runCatching {
            PatternSubdivisionSourceGeometryPreflightResolver.resolve(back, graph.copy(edges = edges))
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("تطابق ندارد") == true)
    }


    @Test
    fun integratedSeamPreflightRejectsFoldPlanFromDifferentGraph() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val contourGraph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val feature = PatternSubdivisionDartFeatureResolver.resolve(
            back, contourGraph, back.darts.single().id
        )
        val foldGraph = twoFaceCutGraphForFoldPlan()
        val foldPlan = PatternSubdivisionDartFoldRegionPlanResolver.resolve(
            feature, foldGraph, "left", "right",
            listOf(PatternSubdivisionBoundaryUse("cut", true))
        )
        val error = runCatching {
            PatternSubdivisionSeamMeasurementPreflightResolver.resolve(
                drafted, back, foldPlan, contourGraph
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message?.contains("گراف دیگری") == true)
    }


    @Test
    fun edgeSplitPlanPreservesFaceTopologyAndExactSourceParameter() {
        val original = squareGraph()
        val plan = PatternSubdivisionEdgeSplitPlanResolver.resolve(
            graph = original,
            edgeId = "e0",
            t = 0.25,
            firstEdgeId = "e0-first",
            secondEdgeId = "e0-second",
            splitVertexId = "v-split"
        )
        assertEquals(2.5, plan.splitVertex.point.x, 1e-10)
        assertEquals(0.0, plan.splitVertex.point.y, 1e-10)
        assertEquals(0.25, plan.sourceParameterAtSplit, 1e-10)
        assertEquals(0.0, plan.firstEdge.source.startT, 1e-10)
        assertEquals(0.25, plan.firstEdge.source.endT, 1e-10)
        assertEquals(0.25, plan.secondEdge.source.startT, 1e-10)
        assertEquals(1.0, plan.secondEdge.source.endT, 1e-10)
        assertEquals(
            listOf(
                PatternSubdivisionBoundaryUse("e0-first", true),
                PatternSubdivisionBoundaryUse("e0-second", true),
                PatternSubdivisionBoundaryUse("e1", true),
                PatternSubdivisionBoundaryUse("e2", true),
                PatternSubdivisionBoundaryUse("e3", true)
            ),
            plan.updatedGraph.faces.single().boundary
        )
        assertTrue(
            PatternSubdivisionGraphValidator.validate(plan.updatedGraph).isValid
        )
    }

    @Test
    fun edgeSplitPlanPreservesReverseFaceTraversal() {
        val original = squareGraph()
        val reversed = original.copy(
            edges = original.edges.map { edge ->
                if (edge.id == "e0") edge.copy(
                    startVertexId = edge.endVertexId,
                    endVertexId = edge.startVertexId,
                    geometry = PatternSegmentOperations.reversed(edge.geometry),
                    source = edge.source.copy(
                        startT = edge.source.endT,
                        endT = edge.source.startT
                    ),
                    leftFaceId = null,
                    rightFaceId = "fabric"
                ) else edge
            },
            faces = original.faces.map { face ->
                face.copy(boundary = face.boundary.map { use ->
                    if (use.edgeId == "e0") use.copy(forward = false) else use
                })
            }
        )
        val plan = PatternSubdivisionEdgeSplitPlanResolver.resolve(
            graph = reversed,
            edgeId = "e0",
            t = 0.4,
            firstEdgeId = "e0-a",
            secondEdgeId = "e0-b",
            splitVertexId = "v-split-reverse"
        )
        assertEquals(
            listOf(
                PatternSubdivisionBoundaryUse("e0-b", false),
                PatternSubdivisionBoundaryUse("e0-a", false)
            ),
            plan.updatedGraph.faces.single().boundary.take(2)
        )
        assertTrue(
            PatternSubdivisionGraphValidator.validate(plan.updatedGraph).isValid
        )
    }


    @Test
    fun edgeSplitPlanKeepsBezierFragmentsExactlyMappedToSource() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val original = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val curveEdge = original.edges.first { it.geometry is PatternSegment.CubicBezier }
        val plan = PatternSubdivisionEdgeSplitPlanResolver.resolve(
            graph = original,
            edgeId = curveEdge.id,
            t = 0.37,
            firstEdgeId = "${curveEdge.id}:a",
            secondEdgeId = "${curveEdge.id}:b",
            splitVertexId = "${curveEdge.id}:split"
        )
        val proof = PatternSubdivisionSourceGeometryPreflightResolver.resolve(
            back, plan.updatedGraph
        )
        assertEquals(original.edges.size + 1, proof.validatedFragmentCount)
        assertTrue(
            PatternSubdivisionGraphValidator.validate(plan.updatedGraph).isValid
        )
    }


    @Test
    fun boundaryIntervalExtractsOrderedFragmentsAcrossMultipleEdges() {
        val plan = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph = squareGraph(),
            faceId = "fabric",
            start = PatternSubdivisionBoundaryAnchor("e0", 0.2),
            end = PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        assertEquals(listOf("e0", "e1"), plan.fragments.map { it.sourceEdgeId })
        assertEquals(0.2, plan.fragments.first().fromTraversalT, 1e-10)
        assertEquals(0.5, plan.fragments.last().toTraversalT, 1e-10)
        assertEquals(13.0, plan.totalLengthCm, 1e-10)
        assertEquals(0.2, plan.fragments.first().source.startT, 1e-10)
        assertEquals(1.0, plan.fragments.first().source.endT, 1e-10)
    }

    @Test
    fun boundaryIntervalSupportsExplicitCycleWrap() {
        val plan = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph = squareGraph(),
            faceId = "fabric",
            start = PatternSubdivisionBoundaryAnchor("e3", 0.25),
            end = PatternSubdivisionBoundaryAnchor("e0", 0.25),
            wrapsCycle = true
        )
        assertEquals(listOf("e3", "e0"), plan.fragments.map { it.sourceEdgeId })
        assertEquals(10.0, plan.totalLengthCm, 1e-10)
        assertTrue(plan.wrapsCycle)
    }

    @Test
    fun boundaryIntervalRejectsImplicitWrapAndPreservesReverseTraversal() {
        val graph = squareGraph()
        val rejected = runCatching {
            PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
                graph, "fabric",
                PatternSubdivisionBoundaryAnchor("e3", 0.25),
                PatternSubdivisionBoundaryAnchor("e0", 0.25)
            )
        }.exceptionOrNull()
        assertTrue(rejected is IllegalArgumentException)

        val reverseGraph = graph.copy(
            edges = graph.edges.map { edge ->
                edge.copy(
                    leftFaceId = null,
                    rightFaceId = "fabric",
                    geometry = PatternSegmentOperations.reversed(edge.geometry),
                    startVertexId = edge.endVertexId,
                    endVertexId = edge.startVertexId,
                    source = edge.source.copy(
                        startT = edge.source.endT,
                        endT = edge.source.startT
                    )
                )
            },
            faces = graph.faces.map { face ->
                face.copy(boundary = face.boundary.map {
                    PatternSubdivisionBoundaryUse(it.edgeId, false)
                })
            }
        )
        val reverse = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            reverseGraph, "fabric",
            PatternSubdivisionBoundaryAnchor("e1", 0.5),
            PatternSubdivisionBoundaryAnchor("e0", 0.8),
            wrapsCycle = true
        )
        assertEquals(13.0, reverse.totalLengthCm, 1e-10)
        assertFalse(reverse.fragments.first().boundaryForward)
    }


    @Test
    fun boundaryIntervalExtractsExactBezierSubsegmentAndSourceRange() {
        val drafted = PatternDraftingEngine.draftBasicBlouse("w_blouse", blouseMeasurements())
        val back = drafted.pieces.single { it.id == "back" }
        val graph = PatternSubdivisionGraphFactory.fromPieceContour(back)
        val curve = graph.edges.first { it.geometry is PatternSegment.CubicBezier }
        val plan = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph = graph,
            faceId = graph.faces.single().id,
            start = PatternSubdivisionBoundaryAnchor(curve.id, 0.2),
            end = PatternSubdivisionBoundaryAnchor(curve.id, 0.8)
        )
        assertEquals(1, plan.fragments.size)
        assertEquals(0.2, plan.fragments.single().source.startT, 1e-10)
        assertEquals(0.8, plan.fragments.single().source.endT, 1e-10)
        assertTrue(plan.totalLengthCm > 0.0)
        val expected = PatternSegmentOperations.splitAt(curve.geometry, 0.8).first
        val expectedSubsegment = PatternSegmentOperations.splitAt(expected, 0.2 / 0.8).second
        assertEquals(expectedSubsegment, plan.fragments.single().geometry)
    }


    @Test
    fun boundaryIntervalSplitCreatesBothAnchorsAtomicallyOnSameEdge() {
        val graph = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e0", 0.8)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            graph, interval, "same-edge"
        )
        assertEquals("same-edge:e0:0:vertex", split.startVertexId)
        assertEquals("same-edge:e0:1:vertex", split.endVertexId)
        assertEquals(
            listOf(
                "same-edge:e0:0:left",
                "same-edge:e0:1:left",
                "same-edge:e0:1:right"
            ),
            split.splitEdgeIdsBySourceEdge.getValue("e0")
        )
        assertEquals(6, split.updatedGraph.edges.size)
        assertTrue(PatternSubdivisionGraphValidator.validate(split.updatedGraph).isValid)
    }

    @Test
    fun boundaryIntervalSplitHandlesDifferentEdgesAndVertexAnchors() {
        val graph = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            graph, interval, "multi-edge"
        )
        assertEquals("multi-edge:e0:0:vertex", split.startVertexId)
        assertEquals("multi-edge:e1:0:vertex", split.endVertexId)
        assertEquals(listOf("multi-edge:e0:0:left", "multi-edge:e0:0:right"),
            split.splitEdgeIdsBySourceEdge.getValue("e0"))
        assertEquals(listOf("multi-edge:e1:0:left", "multi-edge:e1:0:right"),
            split.splitEdgeIdsBySourceEdge.getValue("e1"))
        assertTrue(PatternSubdivisionGraphValidator.validate(split.updatedGraph).isValid)

        val vertexInterval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.0),
            PatternSubdivisionBoundaryAnchor("e1", 1.0)
        )
        val vertexSplit = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            graph, vertexInterval, "vertex-only"
        )
        assertEquals("v0", vertexSplit.startVertexId)
        assertEquals("v2", vertexSplit.endVertexId)
        assertTrue(vertexSplit.splitEdgeIdsBySourceEdge.values.all { it.size == 1 })
        assertEquals(graph.edges.size, vertexSplit.updatedGraph.edges.size)
    }

    @Test
    fun boundaryIntervalSplitRejectsStalePlanWithoutMutatingInput() {
        val graph = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val staleGraph = graph.copy(edges = graph.edges.map { edge ->
            if (edge.id == "e0") edge.copy(
                source = edge.source.copy(startT = 0.1)
            ) else edge
        })
        val error = runCatching {
            PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
                staleGraph, interval, "stale"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertEquals(4, graph.edges.size)
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }


    @Test
    fun boundaryIntervalSplitRejectsCollidingGeneratedIds() {
        val base = squareGraph()
        val collisionId = "collision:e0:0:left"
        val graph = base.copy(
            edges = base.edges.map { edge ->
                if (edge.id == "e2") edge.copy(id = collisionId) else edge
            },
            faces = base.faces.map { face ->
                face.copy(boundary = face.boundary.map { use ->
                    if (use.edgeId == "e2") use.copy(edgeId = collisionId) else use
                })
            }
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val error = runCatching {
            PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
                graph, interval, "collision"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
        assertEquals(4, graph.edges.size)
    }

    @Test
    fun boundaryIntervalReportsOnlyActualCycleWrapping() {
        val plan = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph = squareGraph(),
            faceId = "fabric",
            start = PatternSubdivisionBoundaryAnchor("e0", 0.2),
            end = PatternSubdivisionBoundaryAnchor("e1", 0.5),
            wrapsCycle = true
        )
        assertFalse(plan.wrapsCycle)
        assertEquals(listOf("e0", "e1"), plan.fragments.map { it.sourceEdgeId })
    }

    @Test
    fun boundaryCutPathReconstructsExactMultiEdgeIntervalAfterAnchorSplit() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "cut-path"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        assertEquals(2, path.boundaryUses.size)
        assertEquals(split.startVertexId, path.startVertexId)
        assertEquals(split.endVertexId, path.endVertexId)
        assertEquals(listOf("outer-edge-0", "outer-edge-1"),
            path.sourceRefs.map { it.sourceId })
        assertEquals(interval.totalLengthCm, path.totalLengthCm, 1e-7)
        assertTrue(PatternSubdivisionGraphValidator.validate(split.updatedGraph).isValid)
    }

    @Test
    fun boundaryCutPathRejectsAlteredSourceMapping() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "cut-proof"
        )
        val changed = split.updatedGraph.copy(edges = split.updatedGraph.edges.map { edge ->
            if (edge.id == "e0" || edge.id.startsWith("cut-proof:e0:"))
                edge.copy(source = edge.source.copy(sourceId = "forged-source"))
            else edge
        })
        val error = runCatching {
            PatternSubdivisionBoundaryCutPathPlanResolver.resolve(changed, interval, split)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }


    @Test
    fun cutEdgeCandidateUsesExactAnchorVerticesAndDoesNotMutateGraph() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "candidate-cut"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val before = split.updatedGraph
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            before, path, "candidate-cut-edge"
        )
        assertEquals(split.startVertexId, candidate.edge.startVertexId)
        assertEquals(split.endVertexId, candidate.edge.endVertexId)
        assertEquals(PatternSubdivisionSourceKind.GENERATED_CUT, candidate.edge.source.kind)
        assertEquals(kotlin.math.sqrt(89.0), candidate.lengthCm, 1e-7)
        assertEquals(before, split.updatedGraph)
        assertTrue(PatternSubdivisionGraphValidator.validate(before).isValid)
        assertTrue(before.edges.none { it.id == candidate.edge.id })
    }

    @Test
    fun cutEdgeCandidateRejectsDuplicateId() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "candidate-reject"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val duplicate = runCatching {
            val existingEdgeId = split.updatedGraph.edges.first().id
            PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
                split.updatedGraph, path, existingEdgeId
            )
        }.exceptionOrNull()
        assertTrue(duplicate is IllegalArgumentException)
    }


    @Test
    fun cutChordPlanarPreflightAcceptsInteriorChordOnLinearFace() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "planar-cut"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "planar-cut-edge"
        )
        val result = PatternSubdivisionCutChordPlanarPreflightResolver.resolve(
            split.updatedGraph, candidate
        )
        assertTrue(result.midpointInsideFace)
        assertEquals(6, result.checkedBoundaryEdgeCount)
    }

    @Test
    fun cutChordPlanarPreflightAcceptsBezierBoundaryWhenChordDoesNotTouchIt() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "curved-safe"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "curved-safe-cut"
        )
        val edge = split.updatedGraph.edges.first { it.id == "e2" }
        val curved = edge.copy(geometry = PatternSegment.CubicBezier(
            edge.geometry.start,
            PatternPointCm(11.0, 10.5),
            PatternPointCm(9.0, 10.5),
            edge.geometry.end
        ))
        val graph = split.updatedGraph.copy(edges =
            split.updatedGraph.edges.map { if (it.id == "e2") curved else it })
        val result = PatternSubdivisionCutChordPlanarPreflightResolver.resolve(graph, candidate)
        assertTrue(result.midpointInsideFace)
    }

    @Test
    fun cutChordPlanarPreflightRejectsBezierTangencyOrCrossing() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "curved-cross"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "curved-cross-cut"
        )
        val edge = split.updatedGraph.edges.first { it.id == "e2" }
        val crossing = edge.copy(geometry = PatternSegment.CubicBezier(
            edge.geometry.start,
            PatternPointCm(8.0, -5.0),
            PatternPointCm(4.0, -5.0),
            edge.geometry.end
        ))
        val graph = split.updatedGraph.copy(edges =
            split.updatedGraph.edges.map { if (it.id == "e2") crossing else it })
        val error = runCatching {
            PatternSubdivisionCutChordPlanarPreflightResolver.resolve(graph, candidate)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }


    @Test
    fun cutChordPlanarPreflightRejectsStaleOrForgedCandidatePath() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "stale-candidate"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "stale-candidate-edge"
        )
        val forgedPath = path.copy(endVertexId = path.startVertexId)
        val forged = candidate.copy(boundaryPath = forgedPath)
        val error = runCatching {
            PatternSubdivisionCutChordPlanarPreflightResolver.resolve(
                split.updatedGraph, forged
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }



    @Test
    fun cutChordPlanarPreflightChecksHoleCyclesInsteadOfIgnoringThem() {
        val original = squareGraph()
        val face = original.faces.single()
        val holePoints = listOf(
            PatternPointCm(3.0, 5.0), PatternPointCm(3.0, 6.0),
            PatternPointCm(4.0, 6.0), PatternPointCm(4.0, 5.0)
        )
        val holeVertices = holePoints.mapIndexed { index, point ->
            PatternSubdivisionVertex("hole-v$index", point)
        }
        val holeEdges = holePoints.indices.map { index ->
            val next = (index + 1) % holePoints.size
            PatternSubdivisionEdge(
                id = "hole-e$index",
                startVertexId = "hole-v$index",
                endVertexId = "hole-v$next",
                geometry = PatternSegment.Line(holePoints[index], holePoints[next]),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT,
                    "hole-e$index", 0, 0.0, 1.0
                ),
                leftFaceId = face.id
            )
        }
        val holeCycle = holeEdges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, face.id,
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "hole-check"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "hole-check-cut"
        )
        val graphWithHole = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + holeVertices,
            edges = split.updatedGraph.edges + holeEdges,
            faces = listOf(split.updatedGraph.faces.single().copy(
                additionalBoundaries = listOf(holeCycle)
            ))
        )
        val result = PatternSubdivisionCutChordPlanarPreflightResolver.resolve(
            graphWithHole, candidate
        )
        assertTrue(result.midpointInsideFace)
        assertEquals(10, result.checkedBoundaryEdgeCount)
    }


    @Test
    fun cutChordPlanarPreflightRejectsIntersectionWithHoleBoundary() {
        val original = squareGraph()
        val face = original.faces.single()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, face.id,
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "hole-cross"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "hole-cross-cut"
        )
        val points = listOf(
            PatternPointCm(6.0, 2.5), PatternPointCm(6.0, 3.5),
            PatternPointCm(7.0, 3.5), PatternPointCm(7.0, 2.5)
        )
        val vertices = points.mapIndexed { i, point -> PatternSubdivisionVertex("cross-v$i", point) }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "cross-e$i", "cross-v$i", "cross-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                    "cross-e$i", 0, 0.0, 1.0),
                leftFaceId = face.id
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(split.updatedGraph.faces.single().copy(
                additionalBoundaries = listOf(split.updatedGraph.faces.single().boundary, hole)
            ))
        )
        val error = runCatching {
            PatternSubdivisionCutChordPlanarPreflightResolver.resolve(graph, candidate)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }


    @Test
    fun faceSplitAssignsHoleToContainingChildAndPreservesNetArea() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "hole-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "hole-split-cut"
        )
        // حفره در ناحیهٔ پایین-راست (Face اول) قرار دارد؛ جهت ساعت‌گرد است.
        val points = listOf(
            PatternPointCm(6.0, 1.0), PatternPointCm(6.0, 2.0),
            PatternPointCm(7.0, 2.0), PatternPointCm(7.0, 1.0)
        )
        val vertices = points.mapIndexed { i, point ->
            PatternSubdivisionVertex("split-hole-v$i", point)
        }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "split-hole-e$i", "split-hole-v$i", "split-hole-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                    "split-hole-e$i", 0, 0.0, 1.0),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole)))
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            graph, candidate, "hole-moving", "hole-stationary"
        )
        val moving = result.updatedGraph.faces.single { it.id == "hole-moving" }
        val stationary = result.updatedGraph.faces.single { it.id == "hole-stationary" }
        assertEquals(1, moving.additionalBoundaries.size)
        assertTrue(stationary.additionalBoundaries.isEmpty())
        assertEquals(99.0, result.sourceFaceAreaCm2, 1e-7)
        assertEquals(result.sourceFaceAreaCm2,
            result.firstFaceAreaCm2 + result.secondFaceAreaCm2, 1e-7)
        assertTrue(PatternSubdivisionGraphValidator.validate(result.updatedGraph).isValid)
    }



    @Test
    fun faceSplitRejectsSelfIntersectingHoleCycle() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric", PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "self-hole"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(split.updatedGraph, interval, split)
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "self-hole-cut"
        )
        val points = listOf(
            PatternPointCm(7.5, 1.0), PatternPointCm(7.5, 3.0),
            PatternPointCm(9.5, 1.0), PatternPointCm(8.0, 2.0),
            PatternPointCm(9.5, 3.0)
        )
        val vertices = points.mapIndexed { i, p -> PatternSubdivisionVertex("self-v$i", p) }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "self-e$i", "self-v$i", "self-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                    "self-e$i", 0, 0.0, 1.0),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole)))
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "self-moving", "self-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("خودتقاطع"))
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }



    @Test
    fun faceSplitRejectsAdjacentCollinearBacktrackingHoleEdges() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric", PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "backtrack-hole"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(split.updatedGraph, interval, split)
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "backtrack-cut"
        )
        // Interior boundaries are stored clockwise; retain the deliberate
        // adjacent backtracking while using the correct hole winding.
        val points = listOf(
            PatternPointCm(7.5, 3.0), PatternPointCm(8.5, 3.0),
            PatternPointCm(8.5, 1.0), PatternPointCm(9.5, 1.0),
            PatternPointCm(7.5, 1.0)
        )
        val vertices = points.mapIndexed { i, p -> PatternSubdivisionVertex("back-v$i", p) }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "back-e$i", "back-v$i", "back-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                    "back-e$i", 0, 0.0, 1.0),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole)))
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "back-moving", "back-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("خودتقاطع"))
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }

    @Test
    fun faceSplitRejectsNestedHoleCyclesWithoutChangingInput() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric", PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "nested-holes"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(split.updatedGraph, interval, split)
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "nested-holes-cut"
        )
        fun addClockwiseRing(prefix: String, x1: Double, y1: Double, x2: Double, y2: Double):
            Pair<List<PatternSubdivisionVertex>, List<PatternSubdivisionEdge>> {
            val points = listOf(
                PatternPointCm(x1, y1), PatternPointCm(x1, y2),
                PatternPointCm(x2, y2), PatternPointCm(x2, y1)
            )
            val vertices = points.mapIndexed { i, p -> PatternSubdivisionVertex("$prefix-v$i", p) }
            val edges = points.indices.map { i ->
                val next = (i + 1) % points.size
                PatternSubdivisionEdge(
                    "$prefix-e$i", "$prefix-v$i", "$prefix-v$next",
                    PatternSegment.Line(points[i], points[next]),
                    PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                        "$prefix-e$i", 0, 0.0, 1.0),
                    leftFaceId = "fabric"
                )
            }
            return vertices to edges
        }
        val outer = addClockwiseRing("outer-hole", 7.5, 1.0, 9.5, 3.0)
        val inner = addClockwiseRing("inner-hole", 8.0, 1.5, 8.5, 2.0)
        val allEdges = outer.second + inner.second
        val holes = listOf(outer.second, inner.second).map { ring ->
            ring.map { PatternSubdivisionBoundaryUse(it.id, true) }
        }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + outer.first + inner.first,
            edges = split.updatedGraph.edges + allEdges,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = holes))
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "nested-moving", "nested-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("تو‌در‌تو"))
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }

    @Test
    fun faceSplitRejectsCurvedHoleAssignmentWithoutGuessing() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "curved-hole"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "curved-hole-cut"
        )
        val points = listOf(
            PatternPointCm(6.0, 1.0), PatternPointCm(6.0, 2.0),
            PatternPointCm(7.0, 2.0), PatternPointCm(7.0, 1.0)
        )
        val vertices = points.mapIndexed { i, point ->
            PatternSubdivisionVertex("curved-hole-v$i", point)
        }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "curved-hole-e$i", "curved-hole-v$i", "curved-hole-v$next",
                if (i == 0) PatternSegment.CubicBezier(
                    points[i], PatternPointCm(5.5, 1.3),
                    PatternPointCm(5.5, 1.7), points[next]
                ) else PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                    "curved-hole-e$i", 0, 0.0, 1.0),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole)))
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "curved-moving", "curved-stationary"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("چرخهٔ منحنی‌دار"))
    }

    @Test
    fun faceSplitRejectsHoleCrossingTheCutWithoutChangingInput() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "hole-cross-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "hole-cross-split-cut"
        )
        val points = listOf(
            PatternPointCm(5.5, 2.5), PatternPointCm(5.5, 3.5),
            PatternPointCm(6.5, 3.5), PatternPointCm(6.5, 2.5)
        )
        val vertices = points.mapIndexed { i, point ->
            PatternSubdivisionVertex("cross-hole-v$i", point)
        }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "cross-hole-e$i", "cross-hole-v$i", "cross-hole-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(PatternSubdivisionSourceKind.GENERATED_CUT,
                    "cross-hole-e$i", 0, 0.0, 1.0),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole)))
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "cross-moving", "cross-stationary"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }

    @Test
    fun faceSplitCreatesTwoOwnedFacesAndPreservesArea() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "face-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "face-split-cut"
        )
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            split.updatedGraph, candidate, "dart-moving", "dart-stationary"
        )
        assertEquals(2, result.updatedGraph.faces.size)
        assertEquals(100.0, result.sourceFaceAreaCm2, 1e-7)
        assertEquals(result.sourceFaceAreaCm2,
            result.firstFaceAreaCm2 + result.secondFaceAreaCm2, 1e-7)
        val cut = result.updatedGraph.edges.single { it.id == result.cutEdgeId }
        assertEquals("dart-stationary", cut.leftFaceId)
        assertEquals("dart-moving", cut.rightFaceId)
        assertTrue(PatternSubdivisionGraphValidator.validate(result.updatedGraph).isValid)
    }



    @Test
    fun faceSplitPreservesGuideIdentityAndCompleteContourSourceParameterCoverage() {
        val base = squareGraph()
        val guide = PatternSubdivisionGuide(
            id = "internal-path:grainline-source",
            segments = listOf(
                PatternSubdivisionGuideSegment(
                    PatternSegment.Line(
                        PatternPointCm(2.0, 2.0),
                        PatternPointCm(8.0, 8.0)
                    ),
                    PatternSubdivisionSourceRef(
                        PatternSubdivisionSourceKind.INTERNAL_PATH,
                        "grainline-source",
                        0,
                        0.15,
                        0.85
                    )
                ),
                PatternSubdivisionGuideSegment(
                    PatternSegment.Line(
                        PatternPointCm(8.0, 8.0),
                        PatternPointCm(9.0, 8.0)
                    ),
                    PatternSubdivisionSourceRef(
                        PatternSubdivisionSourceKind.INTERNAL_PATH,
                        "grainline-source",
                        1,
                        0.0,
                        1.0
                    )
                )
            )
        )
        val graph = base.copy(guides = listOf(guide))
        val guidesReference = graph.guides
        val guidesSnapshot = graph.guides.toList()
        val originalSources = graph.edges.associate { it.source.sourceId to it.source }
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            graph, interval, "guide-preservation"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "guide-preservation-cut"
        )
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            split.updatedGraph, candidate, "guide-child-a", "guide-child-b"
        )
        val updated = result.updatedGraph

        assertTrue("Guide list should be structurally shared by immutable graph copy",
            updated.guides === guidesReference)
        assertEquals(guidesSnapshot, updated.guides)
        assertEquals(guide, updated.guides.single { it.id == guide.id })
        assertEquals(originalSources.keys, updated.edges
            .filter { it.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE }
            .map { it.source.sourceId }.toSet())

        originalSources.forEach { (sourceId, source) ->
            val fragments = updated.edges.filter { edge ->
                edge.source.kind == source.kind &&
                    edge.source.sourceId == sourceId &&
                    edge.source.segmentIndex == source.segmentIndex
            }.map { edge ->
                minOf(edge.source.startT, edge.source.endT) to
                    maxOf(edge.source.startT, edge.source.endT)
            }.sortedBy { it.first }
            assertTrue("Source $sourceId lost all fragments", fragments.isNotEmpty())
            assertEquals("Source $sourceId must begin at zero", 0.0, fragments.first().first, 1e-9)
            assertEquals("Source $sourceId must end at one", 1.0, fragments.last().second, 1e-9)
            fragments.zipWithNext().forEach { (left, right) ->
                assertEquals("Source $sourceId has a gap or overlap",
                    left.second, right.first, 1e-9)
            }
        }
        assertTrue(PatternSubdivisionGraphValidator.validate(updated).isValid)
    }

    @Test
    fun faceSplitIsInvariantWhenEveryStoredBoundaryEdgeDirectionIsReversed() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "direction-invariant-face-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "direction-invariant-cut"
        )
        val e2 = split.updatedGraph.edges.first { it.id == "e2" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(10.0, 10.0),
                PatternPointCm(20.0 / 3.0, 10.0),
                PatternPointCm(10.0 / 3.0, 10.0),
                PatternPointCm(0.0, 10.0)
            )
        )
        val e3 = split.updatedGraph.edges.first { it.id == "e3" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(0.0, 20.0 / 3.0),
                PatternPointCm(0.0, 10.0 / 3.0),
                PatternPointCm(0.0, 0.0)
            )
        )
        val curvedGraph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            when (it.id) {
                "e2" -> e2
                "e3" -> e3
                else -> it
            }
        })
        val curvedCandidate = candidate.copy(
            boundaryPath = candidate.boundaryPath.copy(
                directedSegments = candidate.boundaryPath.boundaryUses.map { use ->
                    val edge = curvedGraph.edges.single { it.id == use.edgeId }
                    if (use.forward) edge.geometry else PatternSegmentOperations.reversed(edge.geometry)
                }
            )
        )
        val baseline = PatternSubdivisionFaceSplitPlanResolver.resolve(
            curvedGraph, curvedCandidate, "direction-moving", "direction-fixed"
        )

        fun reverseSegment(segment: PatternSegment): PatternSegment =
            PatternSegmentOperations.reversed(segment)
        fun reverseSource(source: PatternSubdivisionSourceRef) = source.copy(
            startT = source.endT,
            endT = source.startT
        )
        val reversedGraph = curvedGraph.copy(
            edges = curvedGraph.edges.map { edge ->
                edge.copy(
                    startVertexId = edge.endVertexId,
                    endVertexId = edge.startVertexId,
                    geometry = reverseSegment(edge.geometry),
                    source = reverseSource(edge.source),
                    leftFaceId = edge.rightFaceId,
                    rightFaceId = edge.leftFaceId
                )
            },
            faces = curvedGraph.faces.map { face ->
                face.copy(
                    boundary = face.boundary.map { it.copy(forward = !it.forward) },
                    additionalBoundaries = face.additionalBoundaries.map { cycle ->
                        cycle.map { it.copy(forward = !it.forward) }
                    }
                )
            }
        )
        val reversedPath = curvedCandidate.boundaryPath.copy(
            boundaryUses = curvedCandidate.boundaryPath.boundaryUses.map {
                it.copy(forward = !it.forward)
            },
            sourceRefs = curvedCandidate.boundaryPath.sourceRefs.map(::reverseSource)
        )
        val reversedCandidate = curvedCandidate.copy(boundaryPath = reversedPath)

        assertTrue(PatternSubdivisionGraphValidator.validate(reversedGraph).isValid)
        val reversedResult = PatternSubdivisionFaceSplitPlanResolver.resolve(
            reversedGraph, reversedCandidate, "direction-moving", "direction-fixed"
        )

        assertEquals(baseline.sourceFaceAreaCm2, reversedResult.sourceFaceAreaCm2, 1e-7)
        assertEquals(baseline.firstFaceAreaCm2, reversedResult.firstFaceAreaCm2, 1e-7)
        assertEquals(baseline.secondFaceAreaCm2, reversedResult.secondFaceAreaCm2, 1e-7)
        assertEquals(baseline.cutEdgeId, reversedResult.cutEdgeId)
        assertEquals(2, reversedResult.updatedGraph.faces.size)
        assertTrue(PatternSubdivisionGraphValidator.validate(baseline.updatedGraph).isValid)
        assertTrue(PatternSubdivisionGraphValidator.validate(reversedResult.updatedGraph).isValid)

        val baselineCut = baseline.updatedGraph.edges.single { it.id == baseline.cutEdgeId }
        val reversedCut = reversedResult.updatedGraph.edges.single { it.id == reversedResult.cutEdgeId }
        assertEquals(baselineCut.startVertexId, reversedCut.startVertexId)
        assertEquals(baselineCut.endVertexId, reversedCut.endVertexId)
        assertEquals(baselineCut.leftFaceId, reversedCut.leftFaceId)
        assertEquals(baselineCut.rightFaceId, reversedCut.rightFaceId)
    }

    @Test
    fun cubicChordIntersectionIgnoresCrossingBeyondLongChordEndpointTolerance() {
        val chord = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1000.0, 0.0)
        )
        // منحنی از خط y=0 در x=-0.00005cm عبور می‌کند؛ این نقطه بیرون قطعهٔ وتر است.
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(-1.00005, 1.0),
            PatternPointCm(-0.3333833333333333, 1.0 / 3.0),
            PatternPointCm(0.3332833333333333, -1.0 / 3.0),
            PatternPointCm(0.99995, -1.0)
        )
        assertTrue(
            !PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                chord, curve, 1e-7
            )
        )
    }

    @Test
    fun cutChordPlanarPreflightRejectsExactBezierTangency() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "bezier-tangent"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "bezier-tangent-cut"
        )
        val edge = split.updatedGraph.edges.first { it.id == "e2" }
        // f(t)=(t-0.5)^2*(200t+160)؛ تماس مماسی دقیق با خط وتر در t=0.5.
        val tangent = edge.copy(geometry = PatternSegment.CubicBezier(
            PatternPointCm(10.0, 10.0),
            PatternPointCm(20.0 / 3.0, 10.0 / 3.0),
            PatternPointCm(10.0 / 3.0, -5.0),
            PatternPointCm(0.0, 10.0)
        ))
        val graph = split.updatedGraph.copy(edges =
            split.updatedGraph.edges.map { if (it.id == "e2") tangent else it })
        val error = runCatching {
            PatternSubdivisionCutChordPlanarPreflightResolver.resolve(graph, candidate)
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("تماس داخلی"))
    }

    @Test
    fun cutChordPlanarPreflightIgnoresCurveCrossingOnlyTheChordExtension() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "bezier-extension"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "bezier-extension-cut"
        )
        val edge = split.updatedGraph.edges.first { it.id == "e2" }
        val curve = edge.copy(geometry = PatternSegment.CubicBezier(
            PatternPointCm(10.0, 10.0),
            PatternPointCm(20.0 / 3.0, 12.0),
            PatternPointCm(10.0 / 3.0, 12.0),
            PatternPointCm(0.0, 10.0)
        ))
        val graph = split.updatedGraph.copy(edges =
            split.updatedGraph.edges.map { if (it.id == "e2") curve else it })
        val result = PatternSubdivisionCutChordPlanarPreflightResolver.resolve(graph, candidate)
        assertTrue(result.midpointInsideFace)
    }

    @Test
    fun faceSplitRejectsSecondaryContactBetweenAdjacentBezierBoundaries() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "adjacent-bezier-contact"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "adjacent-bezier-contact-cut"
        )
        // e2 و e3 در رأس (0,10) مجاورند؛ e3 علاوه بر رأس مشترک،
        // در t=0.5 دوباره با e2 مماس می‌شود.
        val e2 = split.updatedGraph.edges.first { it.id == "e2" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(10.0, 10.0),
                PatternPointCm(20.0 / 3.0, 10.0),
                PatternPointCm(10.0 / 3.0, 10.0),
                PatternPointCm(0.0, 10.0)
            )
        )
        val e3 = split.updatedGraph.edges.first { it.id == "e3" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(4.0, 20.0 / 3.0),
                PatternPointCm(8.0 / 3.0, 50.0 / 3.0),
                PatternPointCm(0.0, 0.0)
            )
        )
        val graph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            when (it.id) {
                "e2" -> e2
                "e3" -> e3
                else -> it
            }
        })
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "adjacent-moving", "adjacent-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("مجاور"))
    }

    @Test
    fun faceSplitAcceptsNaturalAdjacentBezierBoundaryEndpoints() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "natural-adjacent-bezier"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "natural-adjacent-bezier-cut"
        )

        // دو ضلع مجاور چرخه را به Bézierهای خطی دقیق تبدیل می‌کنیم؛
        // رأس مشترک باید مجاز بماند و کل Face split باید از preflight عبور کند.
        val e2 = split.updatedGraph.edges.first { it.id == "e2" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(10.0, 10.0),
                PatternPointCm(20.0 / 3.0, 10.0),
                PatternPointCm(10.0 / 3.0, 10.0),
                PatternPointCm(0.0, 10.0)
            )
        )
        val e3 = split.updatedGraph.edges.first { it.id == "e3" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(0.0, 20.0 / 3.0),
                PatternPointCm(0.0, 10.0 / 3.0),
                PatternPointCm(0.0, 0.0)
            )
        )
        val graph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            when (it.id) {
                "e2" -> e2
                "e3" -> e3
                else -> it
            }
        })
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            graph, candidate, "natural-adjacent-moving", "natural-adjacent-fixed"
        )
        // این resolver باید دقیقاً دو Face جایگزین بسازد، Face منبع را حذف کند
        // و گراف خروجی را با حفظ مساحت و یال برش معتبر نگه دارد.
        assertEquals(2, result.updatedGraph.faces.size)
        assertEquals(
            setOf("natural-adjacent-moving", "natural-adjacent-fixed"),
            result.updatedGraph.faces.map { it.id }.toSet()
        )
        assertEquals(2, result.updatedGraph.faces.count { face ->
            face.boundary.any { it.edgeId == candidate.edge.id }
        })
        assertEquals(
            result.sourceFaceAreaCm2,
            result.firstFaceAreaCm2 + result.secondFaceAreaCm2,
            1e-6
        )
        assertTrue(
            PatternSubdivisionGraphValidator.validate(result.updatedGraph).isValid
        )
        assertTrue(result.updatedGraph.edges.any { it.id == candidate.edge.id })
    }

    @Test
    fun faceSplitAcceptsNaturalAdjacentBezierEndpointsAcrossCycleWrapAround() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e1", 0.2),
            PatternSubdivisionBoundaryAnchor("e2", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "wrap-adjacent-bezier"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "wrap-adjacent-bezier-cut"
        )

        // e3 آخرین و e0 اولین یال چرخه‌اند؛ رأس مشترک آن‌ها در مرز wrap-around است.
        val e0 = split.updatedGraph.edges.first { it.id == "e0" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0 / 3.0, 0.0),
                PatternPointCm(20.0 / 3.0, 0.0),
                PatternPointCm(10.0, 0.0)
            )
        )
        val e3 = split.updatedGraph.edges.first { it.id == "e3" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(0.0, 20.0 / 3.0),
                PatternPointCm(0.0, 10.0 / 3.0),
                PatternPointCm(0.0, 0.0)
            )
        )
        val graph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            when (it.id) {
                "e0" -> e0
                "e3" -> e3
                else -> it
            }
        })

        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            graph, candidate, "wrap-moving", "wrap-fixed"
        )
        assertEquals(2, result.updatedGraph.faces.size)
        assertEquals(
            setOf("wrap-moving", "wrap-fixed"),
            result.updatedGraph.faces.map { it.id }.toSet()
        )
        assertEquals(
            result.sourceFaceAreaCm2,
            result.firstFaceAreaCm2 + result.secondFaceAreaCm2,
            1e-6
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(result.updatedGraph).isValid)
    }

    @Test
    fun faceSplitRejectsSecondaryIntersectionBetweenWrapAroundAdjacentBeziers() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e1", 0.2),
            PatternSubdivisionBoundaryAnchor("e2", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "wrap-secondary-contact"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "wrap-secondary-contact-cut"
        )

        // e0 و e3 در مبدأ رأس طبیعی مشترک دارند، اما هر دو در t=0.5
        // دقیقاً از نقطهٔ (5,5) عبور می‌کنند؛ این تقاطع دوم باید رد شود.
        val e0 = split.updatedGraph.edges.first { it.id == "e0" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(0.0, 20.0 / 3.0),
                PatternPointCm(10.0, 20.0 / 3.0),
                PatternPointCm(10.0, 0.0)
            )
        )
        val e3 = split.updatedGraph.edges.first { it.id == "e3" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(20.0 / 3.0, 10.0),
                PatternPointCm(20.0 / 3.0, 0.0),
                PatternPointCm(0.0, 0.0)
            )
        )
        val e0Midpoint = PatternSegmentOperations.splitAt(e0.geometry, 0.5).splitPoint
        val e3Midpoint = PatternSegmentOperations.splitAt(e3.geometry, 0.5).splitPoint
        assertTrue(e0Midpoint.distanceTo(PatternPointCm(5.0, 5.0)) <= 1e-9)
        assertTrue(e3Midpoint.distanceTo(PatternPointCm(5.0, 5.0)) <= 1e-9)

        val graph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            when (it.id) {
                "e0" -> e0
                "e3" -> e3
                else -> it
            }
        })

        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "wrap-secondary-moving", "wrap-secondary-fixed"
            )
        }.exceptionOrNull()
        assertTrue("تقاطع دوم در جفت wrap-around باید رد شود.", error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("مجاور"))
        assertEquals(
            PatternSubdivisionGraphValidator.validate(split.updatedGraph).isValid,
            true
        )
    }

    @Test
    fun faceSplitRejectsSecondaryContactBetweenAdjacentBezierAndLineBoundaries() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "adjacent-mixed-contact"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "adjacent-mixed-contact-cut"
        )
        // e2 منحنی است و e3 خط؛ این دو در رأس (0,10) مجاورند،
        // اما منحنی e2 پیش از رسیدن به رأس، خط x=0 را دوباره قطع می‌کند.
        val e2 = split.updatedGraph.edges.first { it.id == "e2" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(10.0, 10.0),
                PatternPointCm(-10.0, 8.0),
                PatternPointCm(-10.0, 8.0),
                PatternPointCm(0.0, 10.0)
            )
        )
        val graph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            if (it.id == "e2") e2 else it
        })
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "mixed-moving", "mixed-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("مجاور"))
    }

    @Test
    fun faceSplitPreservesBezierBoundaryGeometryAndArea() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "bezier-face-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "bezier-face-cut"
        )
        val curved = split.updatedGraph.edges.first { it.id == "e2" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(10.0, 10.0),
                PatternPointCm(8.0, 11.0),
                PatternPointCm(2.0, 11.0),
                PatternPointCm(0.0, 10.0)
            )
        )
        val curvedGraph = split.updatedGraph.copy(edges =
            split.updatedGraph.edges.map { if (it.id == "e2") curved else it })
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            curvedGraph, candidate, "bezier-moving", "bezier-fixed"
        )
        assertTrue(result.firstFaceAreaCm2 > 0.0)
        assertTrue(result.secondFaceAreaCm2 > 0.0)
        assertEquals(result.sourceFaceAreaCm2,
            result.firstFaceAreaCm2 + result.secondFaceAreaCm2, 1e-6)
        assertTrue(result.updatedGraph.edges.single { it.id == "e2" }.geometry is PatternSegment.CubicBezier)
    }

    @Test
    fun faceSplitRejectsDuplicateFaceIdsAndUnsupportedHoles() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "face-split-reject"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "face-split-reject-cut"
        )
        val duplicate = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                split.updatedGraph, candidate, "fabric", "new-face"
            )
        }.exceptionOrNull()
        assertTrue(duplicate is IllegalArgumentException)
    }





    @Test
    fun faceSplitDistributesMultipleDisjointHolesAcrossBothChildren() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "multi-hole-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "multi-hole-cut"
        )

        fun addClockwiseHole(
            prefix: String,
            points: List<PatternPointCm>
        ): Pair<List<PatternSubdivisionVertex>, List<PatternSubdivisionEdge>> {
            val vertices = points.mapIndexed { index, point ->
                PatternSubdivisionVertex("$prefix-v$index", point)
            }
            val edges = points.indices.map { index ->
                val next = (index + 1) % points.size
                PatternSubdivisionEdge(
                    "$prefix-e$index",
                    vertices[index].id,
                    vertices[next].id,
                    PatternSegment.Line(points[index], points[next]),
                    PatternSubdivisionSourceRef(
                        PatternSubdivisionSourceKind.GENERATED_CUT,
                        "$prefix-e$index",
                        0,
                        0.0,
                        1.0
                    ),
                    leftFaceId = "fabric"
                )
            }
            return vertices to edges
        }

        // یک حفره در هر سمت خط برش؛ هر دو چرخه ساعت‌گرد و کاملاً جدا هستند.
        val first = addClockwiseHole(
            "multi-hole-lower",
            listOf(
                PatternPointCm(6.0, 1.0), PatternPointCm(6.0, 2.0),
                PatternPointCm(7.0, 2.0), PatternPointCm(7.0, 1.0)
            )
        )
        val second = addClockwiseHole(
            "multi-hole-upper",
            listOf(
                PatternPointCm(3.0, 6.0), PatternPointCm(3.0, 7.0),
                PatternPointCm(4.0, 7.0), PatternPointCm(4.0, 6.0)
            )
        )
        val holes = listOf(first, second)
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + holes.flatMap { it.first },
            edges = split.updatedGraph.edges + holes.flatMap { it.second },
            faces = listOf(
                split.updatedGraph.faces.single().copy(
                    additionalBoundaries = holes.map { (_, edges) ->
                        edges.map { PatternSubdivisionBoundaryUse(it.id, forward = true) }
                    }
                )
            )
        )

        assertTrue(PatternSubdivisionGraphValidator.validate(graph).errors.joinToString(),
            PatternSubdivisionGraphValidator.validate(graph).isValid)
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            graph, candidate, "multi-hole-moving", "multi-hole-stationary"
        )
        val moving = result.updatedGraph.faces.single { it.id == "multi-hole-moving" }
        val stationary = result.updatedGraph.faces.single { it.id == "multi-hole-stationary" }

        assertEquals(1, moving.additionalBoundaries.size)
        assertEquals(1, stationary.additionalBoundaries.size)
        assertEquals(98.0, result.sourceFaceAreaCm2, 1e-7)
        assertEquals(
            result.sourceFaceAreaCm2,
            result.firstFaceAreaCm2 + result.secondFaceAreaCm2,
            1e-7
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(result.updatedGraph).isValid)
    }


    @Test
    fun faceSplitRejectsHoleTouchingOuterBoundaryAtDistinctVertexIds() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "touching-hole"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "touching-hole-cut"
        )
        // رأس اول حفره روی مرز بیرونی است، اما شناسهٔ رأس آن عمداً مستقل است.
        val points = listOf(
            PatternPointCm(0.0, 2.0), PatternPointCm(0.0, 3.0),
            PatternPointCm(1.0, 3.0), PatternPointCm(1.0, 2.0)
        )
        val vertices = points.mapIndexed { i, point ->
            PatternSubdivisionVertex("touch-v$i", point)
        }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "touch-e$i", "touch-v$i", "touch-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, "touch-hole", i, 0.0, 1.0
                ),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(
                split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole))
            )
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "touch-moving", "touch-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("داخل مرز بیرونی"))
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }



    @Test
    fun faceSplitAcceptsHoleSeparatedFromOuterBoundaryByMoreThanTolerance() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "valid-clearance-hole"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "valid-clearance-hole-cut"
        )
        // فاصلهٔ ۲e-7 سانتی‌متر از تلورانس ۱e-7 بیشتر است.
        val x = 2e-7
        val points = listOf(
            PatternPointCm(x, 2.0), PatternPointCm(x, 3.0),
            PatternPointCm(1.0, 3.0), PatternPointCm(1.0, 2.0)
        )
        val vertices = points.mapIndexed { i, point ->
            PatternSubdivisionVertex("clearance-v$i", point)
        }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "clearance-e$i", "clearance-v$i", "clearance-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, "valid-clearance-hole", i, 0.0, 1.0
                ),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(
                split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole))
            )
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
        val result = PatternSubdivisionFaceSplitPlanResolver.resolve(
            graph, candidate, "clearance-moving", "clearance-fixed"
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(result.updatedGraph).isValid)
    }

    @Test
    fun faceSplitRejectsHoleWithinGeometricToleranceOfOuterBoundary() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "near-touch-hole"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "near-touch-hole-cut"
        )
        // فاصلهٔ ۵e-8 سانتی‌متر کمتر از تلورانس پیش‌فرض ۱e-7 است.
        val x = 5e-8
        // The hole ring is clockwise; its left edge remains within
        // tolerance of the outer boundary to exercise the clearance check.
        val points = listOf(
            PatternPointCm(x, 3.0), PatternPointCm(1.0, 3.0),
            PatternPointCm(1.0, 2.0), PatternPointCm(x, 2.0)
        )
        val vertices = points.mapIndexed { i, point ->
            PatternSubdivisionVertex("near-touch-v$i", point)
        }
        val edges = points.indices.map { i ->
            val next = (i + 1) % points.size
            PatternSubdivisionEdge(
                "near-touch-e$i", "near-touch-v$i", "near-touch-v$next",
                PatternSegment.Line(points[i], points[next]),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT, "near-touch-hole", i, 0.0, 1.0
                ),
                leftFaceId = "fabric"
            )
        }
        val hole = edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(
                split.updatedGraph.faces.single().copy(additionalBoundaries = listOf(hole))
            )
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "near-touch-moving", "near-touch-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("داخل مرز بیرونی"))
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }


    @Test
    fun faceSplitRejectsDistinctHoleCyclesSeparatedByLessThanTolerance() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric", PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "near-touching-holes"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "near-touching-holes-cut"
        )
        fun addClockwiseHole(
            prefix: String, x1: Double, x2: Double
        ): Pair<List<PatternSubdivisionVertex>, List<PatternSubdivisionEdge>> {
            val points = listOf(
                PatternPointCm(x1, 1.0), PatternPointCm(x1, 2.0),
                PatternPointCm(x2, 2.0), PatternPointCm(x2, 1.0)
            )
            val vertices = points.mapIndexed { i, point ->
                PatternSubdivisionVertex("$prefix-v$i", point)
            }
            val edges = points.indices.map { i ->
                val next = (i + 1) % points.size
                PatternSubdivisionEdge(
                    "$prefix-e$i", vertices[i].id, vertices[next].id,
                    PatternSegment.Line(points[i], points[next]),
                    PatternSubdivisionSourceRef(
                        PatternSubdivisionSourceKind.GENERATED_CUT, prefix, i, 0.0, 1.0
                    ),
                    leftFaceId = "fabric"
                )
            }
            return vertices to edges
        }
        // شکاف ۵e-8 سانتی‌متر است؛ کمتر از تلورانس ۱e-7 سانتی‌متر.
        val first = addClockwiseHole("near-gap-a", 6.0, 6.5)
        val second = addClockwiseHole("near-gap-b", 6.50000005, 7.0)
        val rings = listOf(first.second, second.second).map { edges ->
            edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
        }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + first.first + second.first,
            edges = split.updatedGraph.edges + first.second + second.second,
            faces = listOf(split.updatedGraph.faces.single().copy(additionalBoundaries = rings))
        )
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "near-gap-moving", "near-gap-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("تقاطع یا محصورشدگی"))
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }


    @Test
    fun rejectsFaceBoundaryCycleRepeatingAnEdge() {
        val graph = squareGraph()
        val face = graph.faces.single().copy(
            boundary = graph.faces.single().boundary +
                PatternSubdivisionBoundaryUse("e0", forward = true)
        )
        val result = PatternSubdivisionGraphValidator.validate(graph.copy(faces = listOf(face)))
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("repeats an edge") })
    }


    @Test
    fun rejectsFaceBoundaryCycleRepeatingAVertex() {
        val points = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(4.0, 0.0),
            PatternPointCm(4.0, 3.0),
            PatternPointCm(2.0, 1.0),
            PatternPointCm(0.0, 3.0)
        )
        val vertexIds = listOf("repeat-v0", "repeat-v1", "repeat-v2", "repeat-v3", "repeat-v4")
        val vertices = points.mapIndexed { index, point ->
            PatternSubdivisionVertex(vertexIds[index], point)
        }
        // مسیر v0 -> v1 -> v2 -> v1 -> v4 -> v0 رأس v1 را تکرار می‌کند،
        // اما هر استفاده شناسهٔ یال مستقلی دارد.
        val walk = listOf(0 to 1, 1 to 2, 2 to 1, 1 to 4, 4 to 0)
        val edges = walk.mapIndexed { index, (from, to) ->
            PatternSubdivisionEdge(
                id = "repeat-edge-$index",
                startVertexId = vertexIds[from],
                endVertexId = vertexIds[to],
                geometry = PatternSegment.Line(points[from], points[to]),
                source = PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT,
                    "repeat-vertex-fixture", index, 0.0, 1.0
                ),
                leftFaceId = "repeat-face"
            )
        }
        val graph = PatternSubdivisionGraph(
            vertices = vertices,
            edges = edges,
            faces = listOf(
                PatternSubdivisionFace(
                    "repeat-face",
                    edges.map { PatternSubdivisionBoundaryUse(it.id, forward = true) }
                )
            )
        )
        val result = PatternSubdivisionGraphValidator.validate(graph)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("repeats a boundary vertex") })
    }


    @Test
    fun faceSplitRejectsHoleWithinToleranceOfCutBoundary() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "cut-clearance-split"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "cut-clearance-candidate"
        )

        // مستطیل کاملاً در یک سوی وتر است، اما یکی از اضلاع آن فقط 5e-8cm
        // با خط برش فاصله دارد؛ کمتر از تلورانس پیش‌فرض 1e-7cm.
        val root = kotlin.math.sqrt(89.0)
        val tangent = PatternPointCm(8.0 / root, 5.0 / root)
        val normal = PatternPointCm(-5.0 / root, 8.0 / root)
        val center = PatternPointCm(6.0, 2.5)
        fun point(normalDistance: Double, tangentDistance: Double): PatternPointCm =
            PatternPointCm(
                center.x + normal.x * normalDistance + tangent.x * tangentDistance,
                center.y + normal.y * normalDistance + tangent.y * tangentDistance
            )
        val points = listOf(
            point(0.1, -0.05),
            point(0.1, 0.05),
            point(5e-8, 0.05),
            point(5e-8, -0.05)
        )
        val vertices = points.mapIndexed { index, point ->
            PatternSubdivisionVertex("cut-near-v$index", point)
        }
        val edges = points.indices.map { index ->
            val next = (index + 1) % points.size
            PatternSubdivisionEdge(
                "cut-near-e$index",
                vertices[index].id,
                vertices[next].id,
                PatternSegment.Line(points[index], points[next]),
                PatternSubdivisionSourceRef(
                    PatternSubdivisionSourceKind.GENERATED_CUT,
                    "cut-near-hole",
                    index,
                    0.0,
                    1.0
                ),
                leftFaceId = "fabric"
            )
        }
        val graph = split.updatedGraph.copy(
            vertices = split.updatedGraph.vertices + vertices,
            edges = split.updatedGraph.edges + edges,
            faces = listOf(
                split.updatedGraph.faces.single().copy(
                    additionalBoundaries = listOf(
                        edges.map { PatternSubdivisionBoundaryUse(it.id, true) }
                    )
                )
            )
        )
        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "cut-near-moving", "cut-near-fixed"
            )
        }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }


    @Test
    fun cubicChordIntersectionDetectsTangencyAcrossGeometricScales() {
        listOf(1e-6, 1e-3, 1.0, 1e3, 1e6).forEach { scale ->
            val chord = PatternSegment.Line(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale, 0.0)
            )
            // x(t)=t و y(t)=(t-0.5)^2؛ تماس مماسی دقیق در مرکز وتر.
            val curve = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.25 * scale),
                PatternPointCm(scale / 3.0, -scale / 12.0),
                PatternPointCm(2.0 * scale / 3.0, -scale / 12.0),
                PatternPointCm(scale, 0.25 * scale)
            )
            assertTrue(
                "Tangency must be rejected at scale=$scale",
                PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    chord, curve, 1e-7
                )
            )
        }
    }

    @Test
    fun cubicChordIntersectionDoesNotInventContactAcrossGeometricScales() {
        listOf(1e-6, 1e-3, 1.0, 1e3, 1e6).forEach { scale ->
            val chord = PatternSegment.Line(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale, 0.0)
            )
            // همان منحنی، با فاصلهٔ مثبت 0.1*scale از وتر؛ هیچ تماسی وجود ندارد.
            val curve = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.35 * scale),
                PatternPointCm(scale / 3.0, scale / 60.0),
                PatternPointCm(2.0 * scale / 3.0, scale / 60.0),
                PatternPointCm(scale, 0.35 * scale)
            )
            assertFalse(
                "A separated curve must remain clear at scale=$scale",
                PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    chord, curve, 1e-8
                )
            )
        }
    }

    @Test
    fun cubicChordIntersectionTreatsNearTangencyByGeometricDistanceTolerance() {
        val tolerance = 1e-7
        listOf(1e-3, 1.0, 1e3, 1e6).forEach { scale ->
            val chord = PatternSegment.Line(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale, 0.0)
            )

            fun nearTangent(clearanceCm: Double) = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.25 + clearanceCm),
                PatternPointCm(scale / 3.0, -1.0 / 12.0 + clearanceCm),
                PatternPointCm(2.0 * scale / 3.0, -1.0 / 12.0 + clearanceCm),
                PatternPointCm(scale, 0.25 + clearanceCm)
            )

            assertTrue(
                "A near-tangent within the geometric tolerance must fail closed at scale=$scale",
                PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    chord, nearTangent(tolerance * 0.5), tolerance
                )
            )
            assertFalse(
                "A near-tangent clearly beyond the geometric tolerance must remain clear at scale=$scale",
                PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    chord, nearTangent(tolerance * 2.0), tolerance
                )
            )
        }
    }

    @Test
    fun bezierBezierPreflightRejectsCrossingTangencyAndCoincidence() {
        val horizontal = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0),
            PatternPointCm(7.0, 0.0), PatternPointCm(10.0, 0.0)
        )
        val crossing = PatternSegment.CubicBezier(
            PatternPointCm(5.0, -5.0), PatternPointCm(5.0, -2.0),
            PatternPointCm(5.0, 2.0), PatternPointCm(5.0, 5.0)
        )
        val tangent = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.25), PatternPointCm(10.0 / 3.0, -1.0 / 12.0),
            PatternPointCm(20.0 / 3.0, -1.0 / 12.0), PatternPointCm(10.0, 0.25)
        )
        assertTrue(PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(horizontal, crossing, 1e-7))
        assertTrue(PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(horizontal, tangent, 1e-7))
        assertTrue(PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(horizontal, horizontal, 1e-7))
    }

    @Test
    fun bezierBezierPreflightRejectsThreeDistinctCrossings() {
        val horizontal = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0 / 3.0, 0.0),
            PatternPointCm(20.0 / 3.0, 0.0), PatternPointCm(10.0, 0.0)
        )
        // y(t)=(t-0.2)(t-0.5)(t-0.8): سه ریشهٔ متمایز در بازهٔ منحنی.
        // ضرایب Bernstein متناظر: [-0.08, 0.14, -0.14, 0.08].
        val threeCrossings = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -0.08), PatternPointCm(10.0 / 3.0, 0.14),
            PatternPointCm(20.0 / 3.0, -0.14), PatternPointCm(10.0, 0.08)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                horizontal, threeCrossings, 1e-7
            )
        )
    }

    @Test
    fun bezierBezierPreflightProvesNearDoubleTangencySeparatedBeyondTolerance() {
        val tolerance = 1e-7
        val baseline = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0 / 3.0, 0.0),
            PatternPointCm(20.0 / 3.0, 0.0), PatternPointCm(10.0, 0.0)
        )
        // منحنی پایه در t=0.5 مماس مضاعف دارد؛ انتقال ۲× تلورانس
        // باید با پالایش پوش‌های کنترل، جدایی را اثبات کند.
        val nearTangentButClear = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.25 + 2.0 * tolerance),
            PatternPointCm(10.0 / 3.0, -1.0 / 12.0 + 2.0 * tolerance),
            PatternPointCm(20.0 / 3.0, -1.0 / 12.0 + 2.0 * tolerance),
            PatternPointCm(10.0, 0.25 + 2.0 * tolerance)
        )
        assertFalse(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                baseline, nearTangentButClear, tolerance
            )
        )
    }

    @Test
    fun bezierBezierPreflightProvesClearlySeparatedCurvesAcrossScales() {
        listOf(1e-3, 1.0, 1e3, 1e6).forEach { scale ->
            val first = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0), PatternPointCm(scale / 3.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, 0.0), PatternPointCm(scale, 0.0)
            )
            val second = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.1 * scale), PatternPointCm(scale / 3.0, 0.1 * scale),
                PatternPointCm(2.0 * scale / 3.0, 0.1 * scale), PatternPointCm(scale, 0.1 * scale)
            )
            assertFalse(
                "Separated curves must be proven clear at scale=$scale",
                PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(first, second, 1e-7)
            )
        }
    }

    @Test
    fun bezierBezierPreflightProvesSeparationAcrossTinyAndLargeScales() {
        listOf(1e-6, 1e-3, 1.0, 1e3, 1e6).forEach { scale ->
            val clearance = scale * 0.1
            val tolerance = scale * 1e-7
            val first = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale / 3.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, 0.0),
                PatternPointCm(scale, 0.0)
            )
            val second = PatternSegment.CubicBezier(
                PatternPointCm(0.0, clearance),
                PatternPointCm(scale / 3.0, clearance),
                PatternPointCm(2.0 * scale / 3.0, clearance),
                PatternPointCm(scale, clearance)
            )
            assertFalse(
                "A separated pair must be proven clear with scale-relative tolerance at scale=$scale",
                PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                    first, second, tolerance
                )
            )
        }
    }

    @Test
    fun bezierBezierPreflightIsStableUnderLargeCoordinateTranslation() {
        val tolerance = 1e-7
        val clearance = 1e-3
        for (origin in listOf(0.0, 1e6, 1e9, 1e12)) {
            val first = PatternSegment.CubicBezier(
                PatternPointCm(origin, origin),
                PatternPointCm(origin + 10.0 / 3.0, origin),
                PatternPointCm(origin + 20.0 / 3.0, origin),
                PatternPointCm(origin + 10.0, origin)
            )
            val second = PatternSegment.CubicBezier(
                PatternPointCm(origin, origin + clearance),
                PatternPointCm(origin + 10.0 / 3.0, origin + clearance),
                PatternPointCm(origin + 20.0 / 3.0, origin + clearance),
                PatternPointCm(origin + 10.0, origin + clearance)
            )
            assertFalse(
                "A clearly separated pair must remain clear after translation by origin=$origin",
                PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                    first, second, tolerance
                )
            )
        }
    }

    @Test
    fun bezierBezierPreflightRefinesOverlappingControlBoundsBeforeAcceptingSeparation() {
        val baseline = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0 / 3.0, 0.0),
            PatternPointCm(20.0 / 3.0, 0.0), PatternPointCm(10.0, 0.0)
        )
        // پوش جعبهٔ کنترل با محور y=0 هم‌پوشانی دارد، اما خود منحنی از محور جدا می‌ماند.
        val separatedCurve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.35), PatternPointCm(10.0 / 3.0, -0.1),
            PatternPointCm(20.0 / 3.0, 0.8), PatternPointCm(10.0, 0.35)
        )
        assertFalse(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                baseline, separatedCurve, 1e-7
            )
        )
    }

    @Test
    fun adjacentBezierPreflightAllowsOnlySharedEndpointNeighborhood() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.0), PatternPointCm(4.0, 1.0),
            PatternPointCm(5.0, 1.0), PatternPointCm(6.0, 1.0)
        )
        assertFalse(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, 1e-5, firstSharedAtStart = false, secondSharedAtStart = true
            )
        )
    }

    @Test
    fun adjacentBezierPreflightAcceptsAllFourSharedEndpointOrientations() {
        fun curve(
            sharedAtStart: Boolean,
            shared: PatternPointCm,
            destination: PatternPointCm
        ): PatternSegment.CubicBezier {
            val firstControl = PatternPointCm(
                shared.x + (destination.x - shared.x) / 3.0,
                shared.y + (destination.y - shared.y) / 3.0
            )
            val secondControl = PatternPointCm(
                shared.x + 2.0 * (destination.x - shared.x) / 3.0,
                shared.y + 2.0 * (destination.y - shared.y) / 3.0
            )
            return if (sharedAtStart) {
                PatternSegment.CubicBezier(shared, firstControl, secondControl, destination)
            } else {
                PatternSegment.CubicBezier(destination, secondControl, firstControl, shared)
            }
        }

        val shared = PatternPointCm(0.0, 0.0)
        val firstOut = PatternPointCm(3.0, 0.0)
        val secondOut = PatternPointCm(0.0, 3.0)
        for (firstAtStart in listOf(false, true)) {
            for (secondAtStart in listOf(false, true)) {
                val first = curve(firstAtStart, shared, firstOut)
                val second = curve(secondAtStart, shared, secondOut)
                assertFalse(
                    "Natural shared endpoint must be accepted for firstAtStart=$firstAtStart, secondAtStart=$secondAtStart",
                    PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                        first,
                        second,
                        1e-5,
                        firstSharedAtStart = firstAtStart,
                        secondSharedAtStart = secondAtStart
                    )
                )
            }
        }
    }

    @Test
    fun adjacentBezierPreflightRejectsSecondaryIntersectionUnderEveryDirectionReversal() {
        val tolerance = 1e-5
        val length = 1.8 * tolerance
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, 0.0),
            PatternPointCm(2.0 * length / 3.0, 0.0),
            PatternPointCm(length, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, -5.0 * length / 18.0),
            PatternPointCm(2.0 * length / 3.0, -2.0 * length / 9.0),
            PatternPointCm(length, length / 6.0)
        )
        fun reversed(curve: PatternSegment.CubicBezier) = PatternSegment.CubicBezier(
            curve.end, curve.control2, curve.control1, curve.start
        )
        for (reverseMask in 0..3) {
            val reverseFirst = reverseMask and 1 != 0
            val reverseSecond = reverseMask and 2 != 0
            assertTrue(
                "Secondary intersection changed under reverseMask=$reverseMask",
                PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                    if (reverseFirst) reversed(first) else first,
                    if (reverseSecond) reversed(second) else second,
                    tolerance,
                    firstSharedAtStart = !reverseFirst,
                    secondSharedAtStart = !reverseSecond
                )
            )
        }
    }

    @Test
    fun adjacentBezierPreflightAcceptsNaturalEndpointUnderEveryDirectionReversal() {
        val shared = PatternPointCm(0.0, 0.0)
        val first = PatternSegment.CubicBezier(
            shared, PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            shared, PatternPointCm(0.0, 1.0),
            PatternPointCm(0.0, 2.0), PatternPointCm(0.0, 3.0)
        )
        fun reversed(curve: PatternSegment.CubicBezier) = PatternSegment.CubicBezier(
            curve.end, curve.control2, curve.control1, curve.start
        )
        for (reverseMask in 0..3) {
            val reverseFirst = reverseMask and 1 != 0
            val reverseSecond = reverseMask and 2 != 0
            assertFalse(
                "Natural endpoint was rejected under reverseMask=$reverseMask",
                PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                    if (reverseFirst) reversed(first) else first,
                    if (reverseSecond) reversed(second) else second,
                    1e-5,
                    firstSharedAtStart = !reverseFirst,
                    secondSharedAtStart = !reverseSecond
                )
            )
        }
    }

    @Test
    fun failedFaceSplitDoesNotMutateInputGraphCollectionsOrContents() {
        val original = squareGraph()
        val interval = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            original, "fabric",
            PatternSubdivisionBoundaryAnchor("e0", 0.2),
            PatternSubdivisionBoundaryAnchor("e1", 0.5)
        )
        val split = PatternSubdivisionBoundaryIntervalSplitPlanResolver.resolve(
            original, interval, "adjacent-bezier-no-mutation"
        )
        val path = PatternSubdivisionBoundaryCutPathPlanResolver.resolve(
            split.updatedGraph, interval, split
        )
        val candidate = PatternSubdivisionCutEdgeCandidatePlanResolver.resolve(
            split.updatedGraph, path, "adjacent-bezier-no-mutation-cut"
        )
        val e2 = split.updatedGraph.edges.first { it.id == "e2" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(10.0, 10.0),
                PatternPointCm(20.0 / 3.0, 10.0),
                PatternPointCm(10.0 / 3.0, 10.0),
                PatternPointCm(0.0, 10.0)
            )
        )
        val e3 = split.updatedGraph.edges.first { it.id == "e3" }.copy(
            geometry = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 10.0),
                PatternPointCm(4.0, 20.0 / 3.0),
                PatternPointCm(8.0 / 3.0, 50.0 / 3.0),
                PatternPointCm(0.0, 0.0)
            )
        )
        val graph = split.updatedGraph.copy(edges = split.updatedGraph.edges.map {
            when (it.id) {
                "e2" -> e2
                "e3" -> e3
                else -> it
            }
        })
        val verticesRef = graph.vertices
        val edgesRef = graph.edges
        val facesRef = graph.faces
        val guidesRef = graph.guides
        val verticesBefore = graph.vertices.toList()
        val edgesBefore = graph.edges.toList()
        val facesBefore = graph.faces.toList()
        val guidesBefore = graph.guides.toList()

        val error = runCatching {
            PatternSubdivisionFaceSplitPlanResolver.resolve(
                graph, candidate, "no-mutation-moving", "no-mutation-fixed"
            )
        }.exceptionOrNull()

        assertTrue("Invalid adjacent curves must make Face-split fail", error is IllegalArgumentException)
        assertTrue("Vertex collection reference changed", graph.vertices === verticesRef)
        assertTrue("Edge collection reference changed", graph.edges === edgesRef)
        assertTrue("Face collection reference changed", graph.faces === facesRef)
        assertTrue("Guide collection reference changed", graph.guides === guidesRef)
        assertEquals(verticesBefore, graph.vertices)
        assertEquals(edgesBefore, graph.edges)
        assertEquals(facesBefore, graph.faces)
        assertEquals(guidesBefore, graph.guides)
        assertTrue(PatternSubdivisionGraphValidator.validate(graph).isValid)
    }

    @Test
    fun adjacentBezierPreflightRejectsSecondaryIntersectionOutsideSharedEndpointTolerance() {
        val tolerance = 1e-5
        val length = 1.8 * tolerance
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, 0.0),
            PatternPointCm(2.0 * length / 3.0, 0.0),
            PatternPointCm(length, 0.0)
        )
        // y(t)=t*(t-5/6)*length: علاوه بر رأس مشترک t=0،
        // در t=5/6 و فاصلهٔ 1.5× tolerance دوباره منحنی اول را قطع می‌کند.
        // تمام نقاط کنترل هر دو منحنی داخل شعاع 2× tolerance هستند.
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, -5.0 * length / 18.0),
            PatternPointCm(2.0 * length / 3.0, -2.0 * length / 9.0),
            PatternPointCm(length, length / 6.0)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, tolerance,
                firstSharedAtStart = true,
                secondSharedAtStart = true
            )
        )
    }

    @Test
    fun adjacentBezierPreflightRejectsSecondaryTangencyWithDifferentCurvature() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0),
            PatternPointCm(3.0, 0.0)
        )
        // x(t)=3t و y(t)=t(t-0.5)^2؛
        // علاوه بر رأس مشترک t=0، در t=0.5 تماس مماسی با انحنای متفاوت دارد.
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 1.0 / 12.0),
            PatternPointCm(2.0, -1.0 / 6.0),
            PatternPointCm(3.0, 0.25)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, 1e-5,
                firstSharedAtStart = true,
                secondSharedAtStart = true
            )
        )
    }

    @Test
    fun adjacentBezierPreflightRejectsSecondaryIntersectionExactlyAtToleranceBoundary() {
        val tolerance = 1e-5
        // x(t)=length*t و y(t)=length*t*(t-5/6)؛ ریشهٔ دوم در
        // x=5*length/6=tolerance دقیقاً روی مرز همسایگی رأس قرار می‌گیرد.
        val length = 1.2 * tolerance
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, 0.0),
            PatternPointCm(2.0 * length / 3.0, 0.0),
            PatternPointCm(length, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, -5.0 * length / 18.0),
            PatternPointCm(2.0 * length / 3.0, -2.0 * length / 9.0),
            PatternPointCm(length, length / 6.0)
        )
        val firstAtRoot = PatternSegmentOperations.splitAt(first, 5.0 / 6.0).splitPoint
        val secondAtRoot = PatternSegmentOperations.splitAt(second, 5.0 / 6.0).splitPoint
        assertTrue(
            "The fixture must place the secondary intersection exactly at the tolerance boundary",
            firstAtRoot.distanceTo(secondAtRoot) <= 1e-12
        )
        assertEquals(tolerance, firstAtRoot.distanceTo(PatternPointCm(0.0, 0.0)), 1e-12)
        assertTrue(
            "A secondary contact on the endpoint-neighborhood boundary must not be hidden",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, tolerance,
                firstSharedAtStart = true,
                secondSharedAtStart = true
            )
        )
    }

    @Test
    fun adjacentBezierPreflightRejectsNearEndpointSecondaryIntersectionInWrapAroundOrientation() {
        val tolerance = 1e-5
        val length = 1.8 * tolerance
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(length / 3.0, 0.0),
            PatternPointCm(2.0 * length / 3.0, 0.0),
            PatternPointCm(length, 0.0)
        )
        // همان منحنی متقاطع قبلی معکوس شده است تا رأس مشترک در انتهای منحنی دوم باشد:
        // first.start == second.end و تقاطع ثانویه در فاصلهٔ 1.5× tolerance قرار دارد.
        val second = PatternSegment.CubicBezier(
            PatternPointCm(length, length / 6.0),
            PatternPointCm(2.0 * length / 3.0, -2.0 * length / 9.0),
            PatternPointCm(length / 3.0, -5.0 * length / 18.0),
            PatternPointCm(0.0, 0.0)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, tolerance,
                firstSharedAtStart = true,
                secondSharedAtStart = false
            )
        )
    }

    @Test
    fun adjacentBezierPreflightRejectsSecondaryTangencyInWrapAroundOrientation() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0),
            PatternPointCm(3.0, 0.0)
        )
        // منحنی دوم معکوس شده تا endpoint مشترک آن در انتها باشد؛
        // در کنار رأس طبیعی، در x=1.5 یک تماس مماسی با انحنای متفاوت دارد.
        val second = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.25),
            PatternPointCm(2.0, -1.0 / 6.0),
            PatternPointCm(1.0, 1.0 / 12.0),
            PatternPointCm(0.0, 0.0)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, 1e-5,
                firstSharedAtStart = true,
                secondSharedAtStart = false
            )
        )
    }

    @Test
    fun adjacentBezierPreflightFailsClosedForMismatchedEndpointsNonFiniteInputAndBudgetExhaustion() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.8),
            PatternPointCm(2.0, -0.8), PatternPointCm(3.0, 0.0)
        )
        val mismatched = PatternSegment.CubicBezier(
            PatternPointCm(3.01, 0.0), PatternPointCm(4.0, 1.0),
            PatternPointCm(5.0, 1.0), PatternPointCm(6.0, 1.0)
        )
        assertTrue(
            "Declared shared endpoints farther apart than tolerance must be rejected",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, mismatched, 1e-5,
                firstSharedAtStart = false, secondSharedAtStart = true
            )
        )

        val nonFinite = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.0),
            PatternPointCm(Double.POSITIVE_INFINITY, 0.0),
            PatternPointCm(4.0, 1.0),
            PatternPointCm(5.0, 1.0)
        )
        assertTrue(
            "Non-finite control points must fail closed",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, nonFinite, 1e-5,
                firstSharedAtStart = false, secondSharedAtStart = true
            )
        )

        val crossing = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.0), PatternPointCm(4.0, 2.0),
            PatternPointCm(5.0, -2.0), PatternPointCm(6.0, 0.0)
        )
        assertTrue(
            "Exhausting the node budget must fail closed",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, crossing, 1e-5,
                firstSharedAtStart = false, secondSharedAtStart = true,
                maxNodes = 1
            )
        )
    }

    @Test
    fun adjacentBezierPreflightRejectsSecondaryIntersectionAwayFromSharedEndpoint() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(2.0, 0.0),
            PatternPointCm(4.0, 0.0), PatternPointCm(6.0, 0.0)
        )
        // رأس مشترک در ابتدا؛ منحنی دوم پس از خروج از همسایگی رأس دوباره محور را قطع می‌کند.
        val second = PatternSegment.CubicBezier(
            PatternPointCm(8.0, 0.0), PatternPointCm(6.0, 4.0),
            PatternPointCm(2.0, -4.0), PatternPointCm(0.0, 0.0)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContactAtSharedEndpoint(
                first, second, 1e-4, firstSharedAtStart = true, secondSharedAtStart = false
            )
        )
    }

    @Test
    fun bezierBezierPreflightRejectsReverseAndPartialCoincidence() {
        val forward = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 2.0),
            PatternPointCm(2.0, 2.0),
            PatternPointCm(3.0, 0.0)
        )
        val reversed = PatternSegment.CubicBezier(
            forward.end, forward.control2, forward.control1, forward.start
        )
        assertTrue(
            "A curve and its reverse parameterization are coincident",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                forward, reversed, 1e-7
            )
        )

        // قطعهٔ دوم دقیقاً زیرقطعهٔ نیمهٔ راست منحنی اول است (تقسیم De Casteljau).
        val rightHalf = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 1.5),
            PatternPointCm(2.0, 1.5),
            PatternPointCm(2.5, 1.0),
            forward.end
        )
        assertTrue(
            "An exact shared subcurve must not be treated as separated",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                forward, rightHalf, 1e-7
            )
        )
    }

    @Test
    fun bezierBezierPreflightProvesReverseParameterizationSeparatedBeyondTolerance() {
        val tolerance = 1e-7
        val clearance = 2.0 * tolerance
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.5),
            PatternPointCm(2.0, 0.5),
            PatternPointCm(3.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(3.0, clearance),
            PatternPointCm(2.0, 0.5 + clearance),
            PatternPointCm(1.0, 0.5 + clearance),
            PatternPointCm(0.0, clearance)
        )
        assertFalse(
            "Reverse parameterization with a constant clearance above tolerance must be proven separate",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                first, second, tolerance
            )
        )
    }

    @Test
    fun bezierBezierPreflightHonorsDistanceToleranceForNearParallelCurves() {
        val baseline = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        fun offset(distance: Double) = PatternSegment.CubicBezier(
            PatternPointCm(0.0, distance), PatternPointCm(1.0, distance),
            PatternPointCm(2.0, distance), PatternPointCm(3.0, distance)
        )
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                baseline, offset(0.5e-7), 1e-7
            )
        )
        assertFalse(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                baseline, offset(2.0e-7), 1e-7
            )
        )
    }

    @Test
    fun cubicChordIntersectionFailsClosedForExtremeAndUnderflowingArithmetic() {
        val overflowChord = PatternSegment.Line(
            PatternPointCm(-1e308, 0.0),
            PatternPointCm(1e308, 0.0)
        )
        val ordinaryCurve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0), PatternPointCm(1.0, 1.0),
            PatternPointCm(2.0, -1.0), PatternPointCm(3.0, -1.0)
        )
        assertTrue(
            "An overflowing chord vector must not be classified as clear",
            PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                overflowChord, ordinaryCurve, 1e-7
            )
        )

        val tinyChord = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1e-200, 0.0)
        )
        val tinyCurve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1e-200), PatternPointCm(3e-201, 1e-200),
            PatternPointCm(7e-201, -1e-200), PatternPointCm(1e-200, -1e-200)
        )
        assertTrue(
            "Underflow in squared chord length must fail closed",
            PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                tinyChord, tinyCurve, 1e-210
            )
        )

        val invalidCurve = ordinaryCurve.copy(
            control1 = PatternPointCm(Double.NaN, 0.0)
        )
        val normalChord = PatternSegment.Line(
            PatternPointCm(-10.0, 0.0), PatternPointCm(10.0, 0.0)
        )
        assertTrue(
            "Non-finite curve controls must fail closed",
            PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                normalChord, invalidCurve, 1e-7
            )
        )
    }

    @Test
    fun bezierBezierPreflightFailsClosedForExtremeFiniteCoordinatesAndUnderflowingTolerance() {
        val huge = PatternSegment.CubicBezier(
            PatternPointCm(1e308, 1e308),
            PatternPointCm(1e308, 1e308),
            PatternPointCm(1e308, 1e308),
            PatternPointCm(1e308, 1e308)
        )
        assertTrue(
            "Degenerate finite curves at extreme coordinates must remain fail-closed",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(huge, huge, 1e-7)
        )

        val tinyFirst = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1e-200, 0.0),
            PatternPointCm(2e-200, 0.0), PatternPointCm(3e-200, 0.0)
        )
        val tinySecond = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1e-200), PatternPointCm(1e-200, 1e-200),
            PatternPointCm(2e-200, 1e-200), PatternPointCm(3e-200, 1e-200)
        )
        assertTrue(
            "Underflowing squared tolerance must not be treated as proof of separation",
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                tinyFirst, tinySecond, 1e-200
            )
        )
    }

    @Test
    fun bezierBezierPreflightFailsClosedForEndpointsNonFiniteAndBudgetExhaustion() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0)
        )
        val endpointContact = PatternSegment.CubicBezier(
            PatternPointCm(3.0, 0.0), PatternPointCm(4.0, 1.0),
            PatternPointCm(5.0, 1.0), PatternPointCm(6.0, 1.0)
        )
        val nonFinite = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 2.0), PatternPointCm(Double.NaN, 2.0),
            PatternPointCm(2.0, 2.0), PatternPointCm(3.0, 2.0)
        )
        val crossing = PatternSegment.CubicBezier(
            PatternPointCm(1.5, -2.0), PatternPointCm(1.5, -1.0),
            PatternPointCm(1.5, 1.0), PatternPointCm(1.5, 2.0)
        )
        assertTrue(PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(first, endpointContact, 1e-7))
        assertTrue(PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(first, nonFinite, 1e-7))
        assertTrue(
            PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                first, crossing, 1e-7, maxDepth = 1, maxNodes = 1
            )
        )
    }

    @Test
    fun pointOnSegmentToleranceUsesDistanceUnitsAcrossLongSegments() {
        val tolerance = 1e-7
        val start = PatternPointCm(0.0, 0.0)
        val end = PatternPointCm(1_000_000.0, 0.0)
        val within = PatternPointCm(500_000.0, tolerance * 0.5)
        val outside = PatternPointCm(500_000.0, tolerance * 1.5)

        assertTrue(
            patternSubdivisionPointOnSegmentWithinTolerance(within, start, end, tolerance)
        )
        assertFalse(
            patternSubdivisionPointOnSegmentWithinTolerance(outside, start, end, tolerance)
        )

        val shortStart = PatternPointCm(0.0, 0.0)
        val shortEnd = PatternPointCm(1e-6, 0.0)
        assertTrue(
            patternSubdivisionPointOnSegmentWithinTolerance(
                PatternPointCm(5e-7, tolerance * 0.5),
                shortStart,
                shortEnd,
                tolerance
            )
        )
        assertFalse(
            patternSubdivisionPointOnSegmentWithinTolerance(
                PatternPointCm(5e-7, tolerance * 1.5),
                shortStart,
                shortEnd,
                tolerance
            )
        )
    }

    @Test
    fun pointOnSegmentToleranceRejectsDegenerateAndNonFiniteSegments() {
        val tolerance = 1e-7
        val point = PatternPointCm(0.0, 0.0)
        assertFalse(
            patternSubdivisionPointOnSegmentWithinTolerance(
                PatternPointCm(0.0, 0.0),
                point,
                PatternPointCm(tolerance * 0.5, 0.0),
                tolerance
            )
        )
        assertFalse(
            patternSubdivisionPointOnSegmentWithinTolerance(
                PatternPointCm(0.0, 0.0),
                point,
                PatternPointCm(Double.POSITIVE_INFINITY, 0.0),
                tolerance
            )
        )
    }

    @Test
    fun pointOnSegmentToleranceFailsClosedForOverflowAndNonFinitePoints() {
        assertFalse(
            patternSubdivisionPointOnSegmentWithinTolerance(
                PatternPointCm(5e199, 1e200),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(1e200, 0.0),
                1e155
            )
        )
        assertFalse(
            patternSubdivisionPointOnSegmentWithinTolerance(
                PatternPointCm(Double.NaN, 0.0),
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0, 0.0),
                1e-7
            )
        )
    }

    @Test
    fun cubicChordIntersectionPreservesNearbyRootAfterSharedEndpointRoot() {
        val chord = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
        )
        val secondRoot = 5e-9
        // y(t)=t*(t-secondRoot): ریشهٔ اول روی انتهای مشترک است،
        // ریشهٔ دوم با فاصلهٔ پارامتری کمتر از آستانهٔ ادغام قدیمی داخل وتر است.
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, -secondRoot / 3.0),
            PatternPointCm(2.0 / 3.0, (1.0 - 2.0 * secondRoot) / 3.0),
            PatternPointCm(1.0, 1.0 - secondRoot)
        )
        assertTrue(
            "A second crossing near the shared endpoint must not be merged away",
            PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                chord, curve, 1e-10
            )
        )
    }

    @Test
    fun cubicChordIntersectionIsInvariantWhenCurveDirectionIsReversed() {
        val chord = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)
        )
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -2.0),
            PatternPointCm(3.0, 3.0),
            PatternPointCm(7.0, -3.0),
            PatternPointCm(10.0, 2.0)
        )
        val reversed = PatternSegment.CubicBezier(
            curve.end, curve.control2, curve.control1, curve.start
        )
        val forwardResult =
            PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                chord, curve, 1e-7
            )
        val reverseResult =
            PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                chord, reversed, 1e-7
            )
        assertEquals(forwardResult, reverseResult)
        assertTrue(forwardResult)
    }

    @Test
    fun signedAreaIsStableUnderLargeCoordinateTranslation() {
        val base = listOf(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)),
            PatternSegment.Line(PatternPointCm(10.0, 0.0), PatternPointCm(10.0, 10.0)),
            PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)),
            PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
        )
        assertEquals(100.0, PatternSubdivisionGeometryMetrics.signedArea(base), 1e-10)

        for (origin in listOf(1e6, 1e9, 1e12, 1e15)) {
            val translated = base.map { segment ->
                fun shift(point: PatternPointCm) =
                    PatternPointCm(point.x + origin, point.y + origin)
                when (segment) {
                    is PatternSegment.Line -> PatternSegment.Line(shift(segment.start), shift(segment.end))
                    is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                        shift(segment.start), shift(segment.control1),
                        shift(segment.control2), shift(segment.end)
                    )
                }
            }
            assertEquals(
                "Translated square area must remain invariant at origin=$origin",
                100.0,
                PatternSubdivisionGeometryMetrics.signedArea(translated),
                1e-8
            )
        }
    }

}
