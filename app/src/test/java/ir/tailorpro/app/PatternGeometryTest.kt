package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternGeometryTest {
    private fun rectangleDocument(): TailorPatternDocument {
        val points = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(100.0, 0.0),
            PatternPointCm(100.0, 60.0),
            PatternPointCm(0.0, 60.0)
        )
        val edges = points.indices.map { index ->
            PatternEdge(
                id = "edge-${index + 1}",
                segments = listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size])),
                seamAllowanceCm = 10.0
            )
        }
        return TailorPatternDocument(
            id = "synthetic-rectangle-v1",
            garmentId = "synthetic-test",
            designVersion = "test-1",
            revision = 1,
            pieces = listOf(
                PatternPieceGeometry(
                    id = "front",
                    title = "قطعه آزمایشی جلو",
                    edges = edges,
                    grainline = PatternGrainline(
                        PatternPointCm(50.0, 10.0),
                        PatternPointCm(50.0, 50.0)
                    ),
                    label = PatternLabel("جلو", cutQuantity = 1)
                )
            )
        )
    }

    @Test
    fun lineArcLengthAndInverseParameterAreExact() {
        val line = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(30.0, 40.0)
        )
        assertEquals(50.0, PatternSegmentArcLengthOperations.length(line), 1e-10)
        assertEquals(0.25, PatternSegmentArcLengthOperations.parameterAtLength(line, 12.5), 1e-8)
    }

    @Test
    fun cubicBezierArcLengthParameterRoundTripIsStable() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 30.0),
            PatternPointCm(40.0, 30.0),
            PatternPointCm(40.0, 0.0)
        )
        val total = PatternSegmentArcLengthOperations.length(curve, toleranceCm = 1e-9)
        val target = total * 0.37
        val t = PatternSegmentArcLengthOperations.parameterAtLength(
            curve, target, toleranceCm = 1e-8
        )
        val recovered = PatternSegmentArcLengthOperations.length(
            curve, 0.0, t, toleranceCm = 1e-9
        )
        assertTrue(t > 0.0 && t < 1.0)
        assertEquals(target, recovered, 2e-7)
    }

    @Test
    fun notchSourceLocatorUsesSegmentOwnershipAtMultiSegmentBoundary() {
        val edge = PatternEdge(
            id = "multi",
            segments = listOf(
                PatternSegment.Line(
                    PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)
                ),
                PatternSegment.CubicBezier(
                    PatternPointCm(10.0, 0.0),
                    PatternPointCm(10.0, 5.0),
                    PatternPointCm(15.0, 5.0),
                    PatternPointCm(15.0, 0.0)
                )
            )
        )
        val notch = PatternNotch("boundary-notch", "multi", 10.0)
        val location = PatternNotchSourceLocator.locate(notch, edge)
        assertEquals("multi", location.edgeId)
        assertEquals(1, location.segmentIndex)
        assertEquals(0.0, location.t, 1e-10)
    }

    @Test
    fun notchSourceLocatorInvertsBezierArcLengthWithoutSampling() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 30.0),
            PatternPointCm(40.0, 30.0),
            PatternPointCm(40.0, 0.0)
        )
        val edge = PatternEdge("curve-edge", listOf(curve))
        val length = PatternSegmentArcLengthOperations.length(curve)
        val notch = PatternNotch("curve-notch", "curve-edge", length * 0.63)
        val location = PatternNotchSourceLocator.locate(notch, edge)
        val recovered = PatternSegmentArcLengthOperations.length(curve, 0.0, location.t)
        assertEquals(0, location.segmentIndex)
        assertEquals(notch.offsetCm, recovered, 2e-6)
    }

    @Test
    fun notchOwnershipRemapsAcrossThreeEdgeSplitAndPreservesExactSplitVertices() {
        val source = PatternEdge(
            id = "source",
            segments = listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)),
                PatternSegment.Line(PatternPointCm(10.0, 0.0), PatternPointCm(20.0, 0.0)),
                PatternSegment.Line(PatternPointCm(20.0, 0.0), PatternPointCm(30.0, 0.0))
            )
        )
        val first = PatternEdgeAnchor("source", 0, 0.25)
        val second = PatternEdgeAnchor("source", 2, 0.75)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "before", "interval", "after"
        )

        val before = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("source", 0, 0.125, 1.25),
            first, second, split
        )
        assertEquals(PatternNotchOwnership.OnEdge("before", 0, 0.5), before)

        val intervalStartSegment = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("source", 0, 0.625, 6.25),
            first, second, split
        )
        assertEquals(
            PatternNotchOwnership.OnEdge("interval", 0, 0.5),
            intervalStartSegment
        )

        val middle = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("source", 1, 0.4, 4.0),
            first, second, split
        )
        assertEquals(PatternNotchOwnership.OnEdge("interval", 1, 0.4), middle)

        val exactFirstVertex = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("source", 0, 0.25, 2.5),
            first, second, split
        )
        assertEquals(
            PatternNotchOwnership.OnSplitVertex(
                "source", 0, 0.25, "before", "interval"
            ),
            exactFirstVertex
        )

        val exactSecondVertex = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("source", 2, 0.75, 7.5),
            first, second, split
        )
        assertEquals(
            PatternNotchOwnership.OnSplitVertex(
                "source", 2, 0.75, "interval", "after"
            ),
            exactSecondVertex
        )

        val after = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("source", 2, 0.9, 9.0),
            first, second, split
        )
        assertTrue(after is PatternNotchOwnership.OnEdge)
        after as PatternNotchOwnership.OnEdge
        assertEquals("after", after.edgeId)
        assertEquals(0, after.segmentIndex)
        assertEquals(0.6, after.t, 1e-12)
    }

    @Test
    fun notchOwnershipRemapsInsideSingleSegmentIntervalAndRejectsNearSplitAmbiguity() {
        val source = PatternEdge(
            "single",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val first = PatternEdgeAnchor("single", 0, 0.2)
        val second = PatternEdgeAnchor("single", 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "left", "middle", "right"
        )
        val inside = PatternNotchSplitOwnershipResolver.resolve(
            source,
            PatternNotchSourceLocation("single", 0, 0.5, 50.0),
            first, second, split
        )
        assertTrue(inside is PatternNotchOwnership.OnEdge)
        inside as PatternNotchOwnership.OnEdge
        assertEquals("middle", inside.edgeId)
        assertEquals(0, inside.segmentIndex)
        assertEquals(0.5, inside.t, 1e-12)

        var rejected = false
        try {
            PatternNotchSplitOwnershipResolver.resolve(
                source,
                PatternNotchSourceLocation("single", 0, 0.2 + 5e-13, 20.0 + 5e-11),
                first, second, split
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun cubicBezierNotchParameterRemainsOnTheSameGeometricPointAfterSplit() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 80.0),
            PatternPointCm(100.0, 80.0),
            PatternPointCm(100.0, 0.0)
        )
        val source = PatternEdge("bezier-source", listOf(curve))
        val first = PatternEdgeAnchor("bezier-source", 0, 0.2)
        val second = PatternEdgeAnchor("bezier-source", 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "bezier-before", "bezier-middle", "bezier-after"
        )
        val sourceOffset = PatternSegmentArcLengthOperations.length(curve, 0.0, 0.5)
        val location = PatternNotchSourceLocation("bezier-source", 0, 0.5, sourceOffset)
        val ownership = PatternNotchSplitOwnershipResolver.resolve(
            source, location, first, second, split
        )
        assertTrue(ownership is PatternNotchOwnership.OnEdge)
        ownership as PatternNotchOwnership.OnEdge
        assertEquals("bezier-middle", ownership.edgeId)
        assertEquals(0, ownership.segmentIndex)
        assertEquals(0.5, ownership.t, 1e-12)

        fun evaluate(segment: PatternSegment.CubicBezier, t: Double): PatternPointCm {
            val u = 1.0 - t
            val a = u * u * u
            val b = 3.0 * u * u * t
            val c = 3.0 * u * t * t
            val d = t * t * t
            return PatternPointCm(
                a * segment.start.x + b * segment.control1.x +
                    c * segment.control2.x + d * segment.end.x,
                a * segment.start.y + b * segment.control1.y +
                    c * segment.control2.y + d * segment.end.y
            )
        }
        val remappedSegment = split.interval.segments.single() as PatternSegment.CubicBezier
        assertTrue(
            evaluate(curve, 0.5).distanceTo(evaluate(remappedSegment, 0.5)) < 1e-9
        )
    }

    @Test
    fun notchOwnershipRejectsSplitWithDifferentBezierControlsEvenWhenEndpointsMatch() {
        val source = PatternEdge(
            "source-check",
            listOf(PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(20.0, 80.0),
                PatternPointCm(80.0, 80.0),
                PatternPointCm(100.0, 0.0)
            ))
        )
        val first = PatternEdgeAnchor("source-check", 0, 0.25)
        val second = PatternEdgeAnchor("source-check", 0, 0.75)
        val unrelated = PatternEdge(
            "source-check",
            listOf(PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(20.0, 10.0),
                PatternPointCm(80.0, 10.0),
                PatternPointCm(100.0, 0.0)
            ))
        )
        val forgedSplit = PatternEdgeIntervalOperations.splitBetween(
            unrelated, first, second, "pre", "mid", "post"
        )
        var rejected = false
        try {
            PatternNotchSplitOwnershipResolver.resolve(
                source,
                PatternNotchSourceLocation("source-check", 0, 0.5, 50.0),
                first, second, forgedSplit
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun batchNotchOwnershipTransfersEverySourceNotchAndLeavesOtherEdgesOut() {
        val source = PatternEdge(
            "batch-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val unrelated = PatternEdge(
            "unrelated",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 10.0), PatternPointCm(100.0, 10.0)
            ))
        )
        val piece = PatternPieceGeometry(
            id = "batch-piece",
            title = "آزمایش انتقال گروهی",
            edges = listOf(source, unrelated),
            notches = listOf(
                PatternNotch("n-before", "batch-source", 10.0),
                PatternNotch("n-first-vertex", "batch-source", 20.0),
                PatternNotch("n-middle", "batch-source", 50.0),
                PatternNotch("n-second-vertex", "batch-source", 80.0),
                PatternNotch("n-after", "batch-source", 90.0),
                PatternNotch("n-unrelated", "unrelated", 40.0)
            ),
            label = PatternLabel("قطعه آزمایشی")
        )
        val first = PatternEdgeAnchor("batch-source", 0, 0.2)
        val second = PatternEdgeAnchor("batch-source", 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "batch-before", "batch-middle", "batch-after"
        )

        val result = PatternNotchBatchOwnershipResolver.resolve(
            piece, "batch-source", first, second, split
        )

        assertEquals("batch-piece", result.pieceId)
        assertEquals("batch-source", result.sourceEdgeId)
        assertEquals(
            listOf(
                "n-before", "n-first-vertex", "n-middle",
                "n-second-vertex", "n-after"
            ),
            result.entries.map { it.notchId }
        )
        val ownership = result.entries.map { it.ownership }
        assertEquals(5, ownership.size)
        assertEquals(PatternNotchOwnership.OnEdge("batch-before", 0, 0.5), ownership[0])
        assertEquals(
            PatternNotchOwnership.OnSplitVertex(
                "batch-source", 0, 0.2, "batch-before", "batch-middle"
            ), ownership[1]
        )
        val middle = ownership[2] as PatternNotchOwnership.OnEdge
        assertEquals("batch-middle", middle.edgeId)
        assertEquals(0, middle.segmentIndex)
        assertEquals(0.5, middle.t, 1e-12)
        assertEquals(
            PatternNotchOwnership.OnSplitVertex(
                "batch-source", 0, 0.8, "batch-middle", "batch-after"
            ), ownership[3]
        )
        assertEquals(PatternNotchOwnership.OnEdge("batch-after", 0, 0.5), ownership[4])
        assertEquals(
            listOf(10.0, 20.0, 50.0, 80.0, 90.0),
            result.entries.map { it.sourceOffsetCm }
        )
    }

    @Test
    fun batchNotchOwnershipRejectsWholeBatchWhenOneNotchIsAmbiguousOrOutputIdCollides() {
        val source = PatternEdge(
            "batch-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val first = PatternEdgeAnchor("batch-source", 0, 0.2)
        val second = PatternEdgeAnchor("batch-source", 0, 0.8)
        val split = PatternEdgeIntervalOperations.splitBetween(
            source, first, second, "batch-before", "batch-middle", "batch-after"
        )
        val ambiguousPiece = PatternPieceGeometry(
            id = "ambiguous-piece",
            title = "قطعه آزمایشی",
            edges = listOf(source),
            notches = listOf(
                PatternNotch("safe", "batch-source", 10.0),
                PatternNotch("ambiguous", "batch-source", 20.0 + 1e-11)
            ),
            label = PatternLabel("قطعه")
        )
        var ambiguityRejected = false
        try {
            PatternNotchBatchOwnershipResolver.resolve(
                ambiguousPiece, "batch-source", first, second, split,
                ambiguityToleranceT = 1e-12
            )
        } catch (_: IllegalArgumentException) {
            ambiguityRejected = true
        }
        assertTrue(ambiguityRejected)

        val collisionPiece = ambiguousPiece.copy(
            notches = listOf(PatternNotch("safe", "batch-source", 10.0)),
            edges = listOf(
                source,
                PatternEdge("batch-middle", listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 5.0), PatternPointCm(1.0, 5.0)
                )))
            )
        )
        var collisionRejected = false
        try {
            PatternNotchBatchOwnershipResolver.resolve(
                collisionPiece, "batch-source", first, second, split
            )
        } catch (_: IllegalArgumentException) {
            collisionRejected = true
        }
        assertTrue(collisionRejected)
    }

    @Test
    fun emptyBatchStillRejectsAnchorsThatDoNotBelongToSourceEdge() {
        val source = PatternEdge(
            "empty-source",
            listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0)
            ))
        )
        val piece = PatternPieceGeometry(
            id = "empty-piece",
            title = "قطعه بدون علامت",
            edges = listOf(source),
            notches = emptyList(),
            label = PatternLabel("قطعه")
        )
        val unrelatedFirst = PatternEdgeAnchor("other-edge", 0, 0.2)
        val unrelatedSecond = PatternEdgeAnchor("other-edge", 0, 0.8)
        val forgedSplit = PatternEdgeIntervalOperations.splitBetween(
            PatternEdge(
                "other-edge",
                listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 10.0), PatternPointCm(100.0, 10.0)
                ))
            ),
            unrelatedFirst, unrelatedSecond, "pre", "mid", "post"
        )
        var rejected = false
        try {
            PatternNotchBatchOwnershipResolver.resolve(
                piece, "empty-source", unrelatedFirst, unrelatedSecond, forgedSplit
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun seamPathResolverAppliesReverseDirectionAndExplicitRigidTransform() {
        val document = rectangleDocument()
        val path = PatternSeamPath(
            listOf(
                PatternSeamEdgeRef("front", "edge-2", reversed = true),
                PatternSeamEdgeRef("front", "edge-1", reversed = true)
            )
        )
        val transform = PatternRigidTransform2D(
            rotationRadians = 0.0,
            translateXcm = 10.0,
            translateYcm = 20.0
        )

        val resolved = PatternSeamPathResolver.resolve(
            document, path, mapOf("front" to transform)
        )

        assertEquals(2, resolved.segments.size)
        assertEquals(PatternPointCm(110.0, 80.0), resolved.segments.first().start)
        assertEquals(PatternPointCm(110.0, 20.0), resolved.segments.first().end)
        assertEquals(PatternPointCm(110.0, 20.0), resolved.segments.last().start)
        assertEquals(PatternPointCm(10.0, 20.0), resolved.segments.last().end)
    }

    @Test
    fun seamPathResolverRejectsMissingPieceTransform() {
        val document = rectangleDocument()
        val path = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "edge-1")))

        assertTrue(runCatching {
            PatternSeamPathResolver.resolve(document, path, emptyMap())
        }.isFailure)
    }

    @Test
    fun seamPathResolverRejectsDiscontinuousAssembledEdges() {
        val document = rectangleDocument()
        val path = PatternSeamPath(
            listOf(
                PatternSeamEdgeRef("front", "edge-1"),
                PatternSeamEdgeRef("front", "edge-3")
            )
        )

        assertTrue(runCatching {
            PatternSeamPathResolver.resolve(
                document, path, mapOf("front" to PatternRigidTransform2D())
            )
        }.isFailure)
    }

    @Test
    fun seamPathResolverRejectsUnknownPieceAndUnknownEdge() {
        val document = rectangleDocument()
        val missingPiece = PatternSeamPath(
            listOf(PatternSeamEdgeRef("missing-piece", "edge-1"))
        )
        val missingEdge = PatternSeamPath(
            listOf(PatternSeamEdgeRef("front", "missing-edge"))
        )
        val transforms = mapOf("front" to PatternRigidTransform2D())

        assertTrue(runCatching {
            PatternSeamPathResolver.resolve(document, missingPiece, transforms)
        }.isFailure)
        assertTrue(runCatching {
            PatternSeamPathResolver.resolve(document, missingEdge, transforms)
        }.isFailure)
    }

    @Test
    fun seamPathResolverReversesCubicBezierControlPointsAndEndpoints() {
        val document = rectangleDocument().let { source ->
            val piece = source.pieces.single()
            val changed = piece.edges.map { edge ->
                if (edge.id == "edge-1") edge.copy(segments = listOf(
                    PatternSegment.CubicBezier(
                        PatternPointCm(0.0, 0.0),
                        PatternPointCm(20.0, 10.0),
                        PatternPointCm(80.0, 10.0),
                        PatternPointCm(100.0, 0.0)
                    )
                )) else edge
            }
            source.copy(pieces = listOf(piece.copy(edges = changed)))
        }
        val resolved = PatternSeamPathResolver.resolve(
            document,
            PatternSeamPath(listOf(PatternSeamEdgeRef("front", "edge-1", reversed = true))),
            mapOf("front" to PatternRigidTransform2D())
        )
        val curve = resolved.segments.single() as PatternSegment.CubicBezier

        assertEquals(PatternPointCm(100.0, 0.0), curve.start)
        assertEquals(PatternPointCm(80.0, 10.0), curve.control1)
        assertEquals(PatternPointCm(20.0, 10.0), curve.control2)
        assertEquals(PatternPointCm(0.0, 0.0), curve.end)
    }

    @Test
    fun seamPathResolverRejectsDiscontinuousSegmentsInsideReversedEdge() {
        val document = rectangleDocument().let { source ->
            val piece = source.pieces.single()
            val changed = piece.edges.map { edge ->
                if (edge.id == "edge-1") edge.copy(segments = listOf(
                    PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(40.0, 0.0)),
                    PatternSegment.Line(PatternPointCm(41.0, 0.0), PatternPointCm(100.0, 0.0))
                )) else edge
            }
            source.copy(pieces = listOf(piece.copy(edges = changed)))
        }

        assertTrue(runCatching {
            PatternSeamPathResolver.resolve(
                document,
                PatternSeamPath(listOf(PatternSeamEdgeRef("front", "edge-1", reversed = true))),
                mapOf("front" to PatternRigidTransform2D())
            )
        }.isFailure)
    }

    @Test
    fun closedRectangleWithCentimetreGeometryIsValid() {
        assertTrue(rectangleDocument().validate().toString(), rectangleDocument().validate().isEmpty())
    }

    @Test
    fun zeroLengthLinearBoundarySegmentIsRejected() {
        val document = rectangleDocument().let { source ->
            val piece = source.pieces.single()
            val changed = piece.edges.toMutableList()
            changed[0] = changed[0].copy(
                segments = listOf(
                    PatternSegment.Line(
                        PatternPointCm(0.0, 0.0),
                        PatternPointCm(0.0, 0.0)
                    )
                )
            )
            source.copy(pieces = listOf(piece.copy(edges = changed)))
        }

        assertTrue(document.validate().any { it.contains("طول صفر") })
    }

    @Test
    fun openPieceBoundaryIsRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                piece.copy(edges = piece.edges.dropLast(1))
            }
        )

        assertTrue(document.validate().any { it.contains("بسته نیست") })
    }

    @Test
    fun disconnectedBoundaryEdgesAreRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                val changed = piece.edges.toMutableList()
                changed[1] = changed[1].copy(
                    segments = listOf(
                        PatternSegment.Line(
                            PatternPointCm(101.0, 0.0),
                            PatternPointCm(100.0, 60.0)
                        )
                    )
                )
                piece.copy(edges = changed)
            }
        )

        assertTrue(document.validate().any { it.contains("متصل نیستند") })
    }

    @Test
    fun duplicatePieceIdsAreRejected() {
        val document = rectangleDocument()
        val duplicate = document.pieces.single().copy(title = "قطعه تکراری")
        assertTrue(document.copy(pieces = document.pieces + duplicate)
            .validate().any { it.contains("شناسه قطعات") })
    }

    @Test
    fun seamPairMustReferenceExistingEdgesOnDifferentPieces() {
        val document = rectangleDocument().copy(
            seamPairs = listOf(
                PatternSeamPair(
                    id = "side-seam",
                    firstPieceId = "front",
                    firstEdgeId = "edge-1",
                    secondPieceId = "missing-piece",
                    secondEdgeId = "edge-x"
                )
            )
        )

        assertTrue(document.validate().any { it.contains("edge ناموجود") })
    }

    @Test
    fun nonFiniteCurveControlPointIsRejected() {
        val document = rectangleDocument().let { source ->
            val piece = source.pieces.single()
            val changed = piece.edges.toMutableList()
            changed[0] = changed[0].copy(
                segments = listOf(
                    PatternSegment.CubicBezier(
                        start = PatternPointCm(0.0, 0.0),
                        control1 = PatternPointCm(Double.NaN, 10.0),
                        control2 = PatternPointCm(80.0, 10.0),
                        end = PatternPointCm(100.0, 0.0)
                    )
                )
            )
            source.copy(pieces = listOf(piece.copy(edges = changed)))
        }

        assertTrue(document.validate().any { it.contains("نقاط کنترل منحنی") })
    }

    @Test
    fun notchBeyondReferencedEdgeLengthIsRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                piece.copy(notches = listOf(PatternNotch("bad-notch", "edge-1", 100.5)))
            }
        )
        assertTrue(document.validate().any { it.contains("از طول لبه بیشتر") })
    }

    @Test
    fun duplicateNotchIdsWithinPieceAreRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                piece.copy(notches = listOf(
                    PatternNotch("same-notch", "edge-1", 20.0),
                    PatternNotch("same-notch", "edge-2", 30.0)
                ))
            }
        )
        assertTrue(document.validate().any { it.contains("شناسه علامت‌های تطبیق") })
    }

    @Test
    fun twoNotchesAtTheSameOffsetOnOneEdgeAreRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                piece.copy(notches = listOf(
                    PatternNotch("first-notch", "edge-1", 20.0),
                    PatternNotch("second-notch", "edge-1", 20.0)
                ))
            }
        )
        assertTrue(document.validate().any { it.contains("موقعیت یکسان") })
    }

    @Test
    fun zeroLengthGrainlineIsRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                piece.copy(
                    grainline = PatternGrainline(
                        PatternPointCm(20.0, 20.0),
                        PatternPointCm(20.0, 20.0)
                    )
                )
            }
        )

        assertTrue(document.validate().any { it.contains("خط راه پارچه") })
    }

    @Test
    fun documentValidationRejectsDegenerateDartLegsAndZeroIntake() {
        val valid = PatternDart(
            id = "valid-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(4.0, 0.0),
            legEnd = PatternPointCm(6.0, 0.0)
        )
        val basePiece = rectangleDocument().pieces.single()

        val zeroFirstLeg = valid.copy(legStart = valid.apex)
        val zeroSecondLeg = valid.copy(legEnd = valid.apex)
        val zeroIntake = valid.copy(legEnd = valid.legStart)

        listOf(zeroFirstLeg, zeroSecondLeg, zeroIntake).forEach { invalidDart ->
            val document = rectangleDocument().copy(
                pieces = listOf(basePiece.copy(darts = listOf(invalidDart)))
            )
            assertTrue(
                "Degenerate dart ${invalidDart.id} must be rejected",
                document.validate().any { it.contains("پنس") && it.contains(invalidDart.id) }
            )
        }
    }

    @Test
    fun documentValidationRejectsUnequalLegsForRigidFoldDarts() {
        val invalidRigidDart = PatternDart(
            id = "unequal-rigid-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(5.0, 0.0),
            legEnd = PatternPointCm(11.0, 5.0),
            foldMethod = PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM
        )
        val document = rectangleDocument().copy(
            pieces = listOf(rectangleDocument().pieces.single().copy(
                darts = listOf(invalidRigidDart)
            ))
        )

        assertTrue(
            document.validate().any { it.contains("ساق‌های پنس unequal-rigid-dart") }
        )
    }

    @Test
    fun legacyDartsWithoutAttachmentReferenceRemainValid() {
        val piece = rectangleDocument().pieces.single().copy(
            darts = listOf(
                PatternDart(
                    id = "legacy-dart",
                    apex = PatternPointCm(5.0, 5.0),
                    legStart = PatternPointCm(4.0, 0.0),
                    legEnd = PatternPointCm(6.0, 0.0)
                )
            )
        )
        val document = rectangleDocument().copy(pieces = listOf(piece))
        assertTrue(document.validate().isEmpty())
    }

    @Test
    fun duplicateConstructionLineIdsAreRejected() {
        val line = PatternInternalLine(
            id = "waistline",
            points = listOf(PatternPointCm(0.0, 10.0), PatternPointCm(20.0, 10.0))
        )
        val piece = rectangleDocument().pieces.single().copy(
            internalLines = listOf(line, line.copy(points = listOf(
                PatternPointCm(0.0, 12.0), PatternPointCm(20.0, 12.0)
            )))
        )
        val document = rectangleDocument().copy(pieces = listOf(piece))
        assertTrue(document.validate().any { it.contains("شناسه خطوط سازنده") })
    }

    @Test
    fun geometryToleranceMustBeFiniteAndNonNegative() {
        val errors = rectangleDocument().validate(Double.NaN)
        assertEquals(1, errors.size)
        assertTrue(errors.single().contains("تلرانس هندسی"))
    }

    @Test
    fun dartFoldMapsMovingLegToFixedLegAndPreservesDistances() {
        val dart = PatternDart(
            id = "fold-test",
            apex = PatternPointCm(0.0, 0.0),
            legStart = PatternPointCm(0.0, 10.0),
            legEnd = PatternPointCm(10.0, 0.0)
        )
        val transform = PatternDartFoldTransform.from(dart)
        val foldedLegEnd = transform.fold(dart.legEnd)
        val foldedPoint = transform.fold(PatternPointCm(10.0, 10.0))

        assertEquals(dart.legStart.x, foldedLegEnd.x, 0.000001)
        assertEquals(dart.legStart.y, foldedLegEnd.y, 0.000001)
        assertEquals(dart.apex, transform.fold(dart.apex))
        assertEquals(
            dart.apex.distanceTo(PatternPointCm(10.0, 10.0)),
            dart.apex.distanceTo(foldedPoint),
            0.000001
        )
        val restored = transform.unfold(foldedPoint)
        assertEquals(10.0, restored.x, 0.000001)
        assertEquals(10.0, restored.y, 0.000001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dartFoldRejectsUnequalLegLengthsBecauseRigidClosureWouldBeImpossible() {
        PatternDartFoldTransform.from(
            PatternDart(
                id = "unequal-fold-legs",
                apex = PatternPointCm(0.0, 0.0),
                legStart = PatternPointCm(0.0, 5.0),
                legEnd = PatternPointCm(6.0, 0.0)
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun dartFoldRejectsZeroLengthLeg() {
        PatternDartFoldTransform.from(
            PatternDart(
                id = "invalid-fold",
                apex = PatternPointCm(2.0, 2.0),
                legStart = PatternPointCm(2.0, 2.0),
                legEnd = PatternPointCm(5.0, 2.0)
            )
        )
    }


    @Test
    fun dartFoldRigidTransformMatchesPointAndBezierFold() {
        val dart = PatternDart(
            id = "rigid-fold-equivalence",
            apex = PatternPointCm(5.0, 7.0),
            legStart = PatternPointCm(15.0, 7.0),
            legEnd = PatternPointCm(5.0, 17.0)
        )
        val fold = PatternDartFoldTransform.from(dart)
        val rigid = fold.asRigidTransform()
        val probe = PatternPointCm(8.0, 19.0)
        val source = PatternSegment.CubicBezier(
            dart.legEnd,
            PatternPointCm(7.0, 20.0),
            PatternPointCm(11.0, 12.0),
            PatternPointCm(13.0, 9.0)
        )
        val expected = fold.fold(source) as PatternSegment.CubicBezier
        val actual = PatternPieceRigidTransformOperations.transform(
            PatternPieceGeometry(
                id = "fold-piece",
                title = "قطعه آزمون",
                edges = listOf(PatternEdge("fold-edge", listOf(source))),
                label = PatternLabel("آزمون")
            ),
            rigid
        ).edges.single().segments.single() as PatternSegment.CubicBezier

        assertEquals(dart.apex.x, rigid.transformPoint(dart.apex).x, 0.000001)
        assertEquals(dart.apex.y, rigid.transformPoint(dart.apex).y, 0.000001)
        assertEquals(dart.legStart.x, rigid.transformPoint(dart.legEnd).x, 0.000001)
        assertEquals(dart.legStart.y, rigid.transformPoint(dart.legEnd).y, 0.000001)
        assertEquals(fold.fold(probe).x, rigid.transformPoint(probe).x, 0.000001)
        assertEquals(fold.fold(probe).y, rigid.transformPoint(probe).y, 0.000001)
        assertEquals(expected.control1.x, actual.control1.x, 0.000001)
        assertEquals(expected.control1.y, actual.control1.y, 0.000001)
        assertEquals(expected.control2.x, actual.control2.x, 0.000001)
        assertEquals(expected.control2.y, actual.control2.y, 0.000001)
    }

    @Test
    fun dartFoldTransformsBezierControlsAndUnfoldsWholeSegment() {
        val dart = PatternDart(
            id = "curve-fold-test",
            apex = PatternPointCm(2.0, 3.0),
            legStart = PatternPointCm(2.0, 13.0),
            legEnd = PatternPointCm(12.0, 3.0)
        )
        val transform = PatternDartFoldTransform.from(dart)
        val original = PatternSegment.CubicBezier(
            start = PatternPointCm(12.0, 3.0),
            control1 = PatternPointCm(15.0, 5.0),
            control2 = PatternPointCm(8.0, 11.0),
            end = PatternPointCm(2.0, 13.0)
        )

        val folded = transform.fold(original) as PatternSegment.CubicBezier
        val restored = transform.unfold(folded) as PatternSegment.CubicBezier

        assertEquals(dart.legStart.x, folded.start.x, 0.000001)
        assertEquals(dart.legStart.y, folded.start.y, 0.000001)
        assertEquals(original.control1.x, restored.control1.x, 0.000001)
        assertEquals(original.control1.y, restored.control1.y, 0.000001)
        assertEquals(original.control2.x, restored.control2.x, 0.000001)
        assertEquals(original.control2.y, restored.control2.y, 0.000001)
        assertEquals(original.end.x, restored.end.x, 0.000001)
        assertEquals(original.end.y, restored.end.y, 0.000001)
        assertEquals(
            original.start.distanceTo(original.control1),
            folded.start.distanceTo(folded.control1),
            0.000001
        )
    }


    @Test
    fun dartFoldHandlesNegativeRotationAndTranslatedCoordinates() {
        val dart = PatternDart(
            id = "negative-angle-fold",
            apex = PatternPointCm(5.0, 7.0),
            legStart = PatternPointCm(15.0, 7.0),
            legEnd = PatternPointCm(5.0, 17.0)
        )
        val transform = PatternDartFoldTransform.from(dart)
        val probe = PatternPointCm(8.0, 19.0)
        val foldedLeg = transform.fold(dart.legEnd)
        val foldedProbe = transform.fold(probe)
        val restoredProbe = transform.unfold(foldedProbe)

        assertTrue(transform.angleRadians < 0.0)
        assertEquals(dart.legStart.x, foldedLeg.x, 0.000001)
        assertEquals(dart.legStart.y, foldedLeg.y, 0.000001)
        assertEquals(probe.x, restoredProbe.x, 0.000001)
        assertEquals(probe.y, restoredProbe.y, 0.000001)
        assertEquals(
            dart.apex.distanceTo(probe),
            dart.apex.distanceTo(foldedProbe),
            0.000001
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun dartFoldRejectsNonFiniteInputPoint() {
        val transform = PatternDartFoldTransform.from(
            PatternDart(
                id = "finite-input-only",
                apex = PatternPointCm(0.0, 0.0),
                legStart = PatternPointCm(0.0, 5.0),
                legEnd = PatternPointCm(5.0, 0.0)
            )
        )
        transform.fold(PatternPointCm(Double.NaN, 1.0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun dartFoldRejectsNonPositiveOrNonFiniteTolerance() {
        PatternDartFoldTransform.from(
            PatternDart(
                id = "invalid-tolerance",
                apex = PatternPointCm(0.0, 0.0),
                legStart = PatternPointCm(0.0, 5.0),
                legEnd = PatternPointCm(5.0, 0.0)
            ),
            toleranceCm = Double.POSITIVE_INFINITY
        )
    }


    @Test
    fun reversingLineSwapsEndpointsWithoutChangingLength() {
        val line = PatternSegment.Line(
            PatternPointCm(2.0, -3.0),
            PatternPointCm(12.0, 5.0)
        )

        val reversed = PatternSegmentOperations.reversed(line)

        assertEquals(line.end, reversed.start)
        assertEquals(line.start, reversed.end)
        assertEquals(line.start.distanceTo(line.end),
            reversed.start.distanceTo(reversed.end), 0.0)
    }

    @Test
    fun reversingCubicBezierSwapsEndpointsAndControlPoints() {
        val curve = PatternSegment.CubicBezier(
            start = PatternPointCm(1.0, 2.0),
            control1 = PatternPointCm(3.0, 9.0),
            control2 = PatternPointCm(8.0, -4.0),
            end = PatternPointCm(11.0, 5.0)
        )

        val reversed = PatternSegmentOperations.reversed(curve) as PatternSegment.CubicBezier

        assertEquals(curve.end, reversed.start)
        assertEquals(curve.control2, reversed.control1)
        assertEquals(curve.control1, reversed.control2)
        assertEquals(curve.start, reversed.end)
    }

    @Test
    fun reversingMultiSegmentPathReversesOrderAndKeepsContinuity() {
        val first = PatternSegment.Line(
            PatternPointCm(0.0, 0.0), PatternPointCm(4.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            start = first.end,
            control1 = PatternPointCm(5.0, 2.0),
            control2 = PatternPointCm(7.0, 2.0),
            end = PatternPointCm(8.0, 0.0)
        )

        val reversed = PatternSegmentOperations.reversed(listOf(first, second))

        assertEquals(2, reversed.size)
        assertEquals(second.end, reversed.first().start)
        assertEquals(first.start, reversed.last().end)
        assertEquals(reversed.first().end, reversed.last().start)
        assertEquals(first.start, PatternSegmentOperations.reversed(reversed).first().start)
        assertEquals(listOf(first, second), PatternSegmentOperations.reversed(reversed))
    }

    @Test
    fun splitLineAtInteriorParameterPreservesEndpointsAndJoinsExactly() {
        val line = PatternSegment.Line(
            PatternPointCm(2.0, 4.0),
            PatternPointCm(12.0, 14.0)
        )
        val split = PatternSegmentOperations.splitAt(line, 0.3)
        assertEquals(line.start, split.first.start)
        assertEquals(line.end, split.second.end)
        assertEquals(split.first.end, split.second.start)
        assertEquals(split.splitPoint, split.first.end)
        assertEquals(5.0, split.splitPoint.x, 0.000001)
        assertEquals(7.0, split.splitPoint.y, 0.000001)
    }

    @Test
    fun splitCubicBezierWithDeCasteljauPreservesOriginalCurveOnBothSides() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(1.0, 2.0),
            PatternPointCm(3.0, 10.0),
            PatternPointCm(9.0, -2.0),
            PatternPointCm(12.0, 5.0)
        )
        val t = 0.37
        val split = PatternSegmentOperations.splitAt(curve, t)
        val first = split.first as PatternSegment.CubicBezier
        val second = split.second as PatternSegment.CubicBezier

        fun evaluate(c: PatternSegment.CubicBezier, u: Double): PatternPointCm {
            val v = 1.0 - u
            return PatternPointCm(
                v * v * v * c.start.x + 3.0 * v * v * u * c.control1.x +
                    3.0 * v * u * u * c.control2.x + u * u * u * c.end.x,
                v * v * v * c.start.y + 3.0 * v * v * u * c.control1.y +
                    3.0 * v * u * u * c.control2.y + u * u * u * c.end.y
            )
        }

        assertEquals(split.splitPoint, first.end)
        assertEquals(split.splitPoint, second.start)
        assertEquals(curve.start, first.start)
        assertEquals(curve.end, second.end)
        for (index in 0..20) {
            val u = index / 20.0
            val originalFirst = evaluate(curve, t * u)
            val splitFirst = evaluate(first, u)
            assertEquals(originalFirst.x, splitFirst.x, 0.000001)
            assertEquals(originalFirst.y, splitFirst.y, 0.000001)

            val originalSecond = evaluate(curve, t + (1.0 - t) * u)
            val splitSecond = evaluate(second, u)
            assertEquals(originalSecond.x, splitSecond.x, 0.000001)
            assertEquals(originalSecond.y, splitSecond.y, 0.000001)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun segmentSplitRejectsEndpointParameter() {
        PatternSegmentOperations.splitAt(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 1.0)),
            1.0
        )
    }


    @Test
    fun splittingBoundaryEdgePreservesClosedPieceAndSeamAllowance() {
        val source = rectangleDocument()
        val piece = source.pieces.single()
        val original = piece.edges.first()
        val split = PatternEdgeOperations.splitAt(
            edge = original,
            segmentIndex = 0,
            t = 0.25,
            firstEdgeId = "edge-1-a",
            secondEdgeId = "edge-1-b"
        )
        val changedPiece = piece.copy(
            edges = listOf(split.first, split.second) + piece.edges.drop(1)
        )
        val changed = source.copy(pieces = listOf(changedPiece))

        assertEquals(original.seamAllowanceCm, split.first.seamAllowanceCm, 0.0)
        assertEquals(original.seamAllowanceCm, split.second.seamAllowanceCm, 0.0)
        assertEquals(split.first.segments.last().end, split.second.segments.first().start)
        assertTrue(changed.validate().toString(), changed.validate().isEmpty())
    }

    @Test
    fun splittingMultiSegmentBezierEdgePreservesOrderAndTotalArcLength() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(3.0, 1.0)
        val p2 = PatternPointCm(7.0, 1.0)
        val p3 = PatternPointCm(10.0, 0.0)
        val edge = PatternEdge(
            id = "waist-candidate",
            segments = listOf(
                PatternSegment.Line(PatternPointCm(-2.0, 0.0), p0),
                PatternSegment.CubicBezier(p0, p1, p2, p3),
                PatternSegment.Line(p3, PatternPointCm(12.0, 0.0))
            ),
            seamAllowanceCm = 1.2
        )

        val split = PatternEdgeOperations.splitAt(
            edge = edge,
            segmentIndex = 1,
            t = 0.4,
            firstEdgeId = "waist-before-dart",
            secondEdgeId = "waist-after-dart"
        )

        assertEquals(2, split.first.segments.size)
        assertEquals(2, split.second.segments.size)
        assertEquals(split.first.segments.last().end, split.second.segments.first().start)
        assertEquals(edge.seamAllowanceCm, split.first.seamAllowanceCm, 0.0)
        assertEquals(edge.seamAllowanceCm, split.second.seamAllowanceCm, 0.0)
        val originalLength = PatternGeometryMetrics.edgeLengthCm(edge, curveSteps = 1024)
        val splitLength = PatternGeometryMetrics.edgeLengthCm(split.first, curveSteps = 1024) +
            PatternGeometryMetrics.edgeLengthCm(split.second, curveSteps = 1024)
        assertEquals(originalLength, splitLength, 0.00001)
    }

    @Test
    fun intervalSplitOnSingleCubicPreservesExactCurveAndSeamAllowance() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0, 8.0),
            PatternPointCm(8.0, 8.0),
            PatternPointCm(10.0, 0.0)
        )
        val edge = PatternEdge("waist", listOf(curve), 1.4)
        val split = PatternEdgeIntervalOperations.splitBetween(
            edge,
            PatternEdgeAnchor("waist", 0, 0.2),
            PatternEdgeAnchor("waist", 0, 0.75),
            "before", "dart-opening", "after"
        )
        assertEquals(curve.start, split.before.segments.first().start)
        assertEquals(curve.end, split.after.segments.last().end)
        assertEquals(split.before.segments.last().end, split.interval.segments.first().start)
        assertEquals(split.interval.segments.last().end, split.after.segments.first().start)
        listOf(split.before, split.interval, split.after).forEach {
            assertEquals(1.4, it.seamAllowanceCm, 0.0)
        }
        val original = PatternGeometryMetrics.edgeLengthCm(edge, curveSteps = 1024)
        val pieces = listOf(split.before, split.interval, split.after)
            .sumOf { PatternGeometryMetrics.edgeLengthCm(it, curveSteps = 1024) }
        assertEquals(original, pieces, 0.00001)
    }

    @Test
    fun intervalSplitWithinSameCubicPreservesOriginalCurveParameterization() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 10.0),
            PatternPointCm(10.0, 10.0),
            PatternPointCm(10.0, 0.0)
        )
        val edge = PatternEdge("curve", listOf(curve), 0.9)
        val split = PatternEdgeIntervalOperations.splitBetween(
            edge,
            PatternEdgeAnchor("curve", 0, 0.25),
            PatternEdgeAnchor("curve", 0, 0.75),
            "left", "middle", "right"
        )
        fun evaluate(c: PatternSegment.CubicBezier, u: Double): PatternPointCm {
            val v = 1.0 - u
            return PatternPointCm(
                v*v*v*c.start.x + 3*v*v*u*c.control1.x + 3*v*u*u*c.control2.x + u*u*u*c.end.x,
                v*v*v*c.start.y + 3*v*v*u*c.control1.y + 3*v*u*u*c.control2.y + u*u*u*c.end.y
            )
        }
        val left = split.before.segments.single() as PatternSegment.CubicBezier
        val middle = split.interval.segments.single() as PatternSegment.CubicBezier
        val right = split.after.segments.single() as PatternSegment.CubicBezier
        for (index in 0..20) {
            val u = index / 20.0
            val checks = listOf(
                evaluate(left, u) to evaluate(curve, 0.25 * u),
                evaluate(middle, u) to evaluate(curve, 0.25 + 0.5 * u),
                evaluate(right, u) to evaluate(curve, 0.75 + 0.25 * u)
            )
            checks.forEach { (actual, expected) ->
                assertEquals(expected.x, actual.x, 0.000001)
                assertEquals(expected.y, actual.y, 0.000001)
            }
        }
    }

    @Test
    fun intervalSplitRejectsDiscontinuousOrNonFiniteSourceEdges() {
        val discontinuous = PatternEdge(
            "broken",
            listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)),
                PatternSegment.Line(PatternPointCm(2.0, 0.0), PatternPointCm(3.0, 0.0))
            )
        )
        assertTrue(runCatching {
            PatternEdgeIntervalOperations.splitBetween(
                discontinuous, PatternEdgeAnchor("broken", 0, 0.5),
                PatternEdgeAnchor("broken", 1, 0.5), "a", "b", "c"
            )
        }.isFailure)
    }

    @Test
    fun intervalSplitAcrossMultipleSegmentsPreservesSegmentOrderAndJoins() {
        val a = PatternPointCm(0.0, 0.0)
        val b = PatternPointCm(4.0, 0.0)
        val c = PatternPointCm(8.0, 0.0)
        val d = PatternPointCm(12.0, 0.0)
        val edge = PatternEdge(
            "multi",
            listOf(
                PatternSegment.Line(a, b),
                PatternSegment.CubicBezier(b, PatternPointCm(5.0, 2.0), PatternPointCm(7.0, 2.0), c),
                PatternSegment.Line(c, d)
            ),
            0.7
        )
        val split = PatternEdgeIntervalOperations.splitBetween(
            edge,
            PatternEdgeAnchor("multi", 0, 0.5),
            PatternEdgeAnchor("multi", 2, 0.5),
            "before", "opening", "after"
        )
        assertEquals(a, split.before.segments.first().start)
        assertEquals(d, split.after.segments.last().end)
        assertEquals(split.before.segments.last().end, split.interval.segments.first().start)
        assertEquals(split.interval.segments.last().end, split.after.segments.first().start)
        assertTrue(split.interval.segments.any { it is PatternSegment.CubicBezier })
        assertEquals(0.7, split.before.seamAllowanceCm, 0.0)
        assertEquals(0.7, split.interval.seamAllowanceCm, 0.0)
        assertEquals(0.7, split.after.seamAllowanceCm, 0.0)
    }

    @Test
    fun intervalSplitRejectsReversedAndCrossEdgeAnchors() {
        val edge = PatternEdge(
            "source",
            listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(5.0, 0.0)),
                PatternSegment.Line(PatternPointCm(5.0, 0.0), PatternPointCm(10.0, 0.0))
            )
        )
        assertTrue(runCatching {
            PatternEdgeIntervalOperations.splitBetween(
                edge, PatternEdgeAnchor("source", 1, 0.5),
                PatternEdgeAnchor("source", 0, 0.5), "a", "b", "c"
            )
        }.isFailure)
        assertTrue(runCatching {
            PatternEdgeIntervalOperations.splitBetween(
                edge, PatternEdgeAnchor("other", 0, 0.5),
                PatternEdgeAnchor("source", 1, 0.5), "a", "b", "c"
            )
        }.isFailure)
    }

    @Test
    fun boundaryEdgeSplitRejectsDuplicateOutputIds() {
        val edge = PatternEdge(
            "edge",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)))
        )
        assertTrue(runCatching {
            PatternEdgeOperations.splitAt(edge, 0, 0.5, "same", "same")
        }.isFailure)
    }

    @Test
    fun boundaryEdgeSplitRejectsInvalidSegmentIndex() {
        val edge = PatternEdge(
            "edge",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)))
        )
        assertTrue(runCatching {
            PatternEdgeOperations.splitAt(edge, 1, 0.5, "first", "second")
        }.isFailure)
    }


    @Test
    fun dartSeamTracerFoldsMovingBoundaryAndJoinsFixedBoundaryContinuously() {
        val dart = PatternDart(
            id = "trace-seam",
            apex = PatternPointCm(0.0, 0.0),
            legStart = PatternPointCm(0.0, 10.0),
            legEnd = PatternPointCm(10.0, 0.0)
        )
        val moving = listOf(
            PatternSegment.Line(PatternPointCm(20.0, 0.0), dart.legEnd)
        )
        val fixed = listOf(
            PatternSegment.Line(dart.legStart, PatternPointCm(-10.0, 10.0))
        )

        val traced = PatternDartSeamTracer.trace(dart, moving, fixed)
        val foldedMoving = traced.segments.first() as PatternSegment.Line
        val fixedPart = traced.segments.last() as PatternSegment.Line

        assertTrue(dart.legStart.distanceTo(foldedMoving.end) < 1e-9)
        assertTrue(fixedPart.start.distanceTo(traced.foldJoin) < 1e-9)
        assertEquals(2, traced.segments.size)
        assertEquals(10.0, foldedMoving.start.distanceTo(foldedMoving.end), 0.000001)
    }

    @Test
    fun dartSeamJoinAnalyzerRecognizesCollinearTangents() {
        val seam = PatternDartFoldedSeam(
            segments = listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)),
                PatternSegment.Line(PatternPointCm(1.0, 0.0), PatternPointCm(2.0, 0.0))
            ),
            foldJoin = PatternPointCm(1.0, 0.0),
            movingSegmentCount = 1
        )

        val analysis = PatternDartSeamJoinAnalyzer.analyze(seam)

        assertEquals(0.0, analysis.absoluteTurnRadians, 1e-12)
        assertTrue(analysis.isTangentContinuous)
    }

    @Test
    fun dartSeamJoinAnalyzerReportsCornerWithoutClaimingTrueing() {
        val seam = PatternDartFoldedSeam(
            segments = listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(-1.0, 0.0),
                    PatternPointCm(-0.5, 0.0),
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(1.0, 0.0)
                ),
                PatternSegment.Line(
                    PatternPointCm(1.0, 0.0),
                    PatternPointCm(1.0, 2.0)
                )
            ),
            foldJoin = PatternPointCm(1.0, 0.0),
            movingSegmentCount = 1
        )

        val analysis = PatternDartSeamJoinAnalyzer.analyze(seam)

        assertEquals(kotlin.math.PI / 2.0, analysis.absoluteTurnRadians, 1e-12)
        assertTrue(!analysis.isTangentContinuous)
        assertEquals(1, seam.movingSegmentCount)
        assertEquals(PatternPointCm(1.0, 0.0), seam.foldJoin)
    }

    @Test
    fun dartSeamJoinAnalyzerRejectsDegenerateTangentAndInvalidJoinIndex() {
        val degenerate = PatternDartFoldedSeam(
            segments = listOf(
                PatternSegment.Line(PatternPointCm(1.0, 0.0), PatternPointCm(1.0, 0.0)),
                PatternSegment.Line(PatternPointCm(1.0, 0.0), PatternPointCm(2.0, 0.0))
            ),
            foldJoin = PatternPointCm(1.0, 0.0),
            movingSegmentCount = 1
        )
        assertTrue(runCatching {
            PatternDartSeamJoinAnalyzer.analyze(degenerate)
        }.isFailure)
        assertTrue(runCatching {
            PatternDartSeamJoinAnalyzer.analyze(degenerate.copy(movingSegmentCount = 0))
        }.isFailure)
    }

    @Test
    fun dartSeamTracerPreservesBezierControlsUnderRigidFold() {
        val dart = PatternDart(
            id = "trace-bezier",
            apex = PatternPointCm(0.0, 0.0),
            legStart = PatternPointCm(0.0, 5.0),
            legEnd = PatternPointCm(5.0, 0.0)
        )
        val moving = listOf(
            PatternSegment.CubicBezier(
                start = PatternPointCm(10.0, -2.0),
                control1 = PatternPointCm(8.0, -1.0),
                control2 = PatternPointCm(7.0, -0.5),
                end = dart.legEnd
            )
        )
        val fixed = listOf(
            PatternSegment.Line(dart.legStart, PatternPointCm(-5.0, 5.0))
        )

        val traced = PatternDartSeamTracer.trace(dart, moving, fixed)
        val folded = traced.segments.first() as PatternSegment.CubicBezier
        val restored = PatternDartFoldTransform.from(dart).unfold(folded) as PatternSegment.CubicBezier

        assertEquals(moving.single().control1.x, restored.control1.x, 0.000001)
        assertEquals(moving.single().control1.y, restored.control1.y, 0.000001)
        assertEquals(moving.single().control2.x, restored.control2.x, 0.000001)
        assertEquals(moving.single().control2.y, restored.control2.y, 0.000001)
        assertTrue(dart.legStart.distanceTo(folded.end) < 1e-9)
    }

    @Test
    fun dartSeamTracerRejectsMovingPathThatDoesNotReachDartLeg() {
        val dart = PatternDart(
            id = "trace-invalid-end",
            apex = PatternPointCm(0.0, 0.0),
            legStart = PatternPointCm(0.0, 5.0),
            legEnd = PatternPointCm(5.0, 0.0)
        )
        val moving = listOf(
            PatternSegment.Line(PatternPointCm(10.0, 0.0), PatternPointCm(4.0, 0.0))
        )
        val fixed = listOf(
            PatternSegment.Line(dart.legStart, PatternPointCm(-5.0, 5.0))
        )

        assertTrue(runCatching {
            PatternDartSeamTracer.trace(dart, moving, fixed)
        }.isFailure)
    }

    @Test
    fun dartSeamTracerRejectsDiscontinuousInputPath() {
        val dart = PatternDart(
            id = "trace-disconnected",
            apex = PatternPointCm(0.0, 0.0),
            legStart = PatternPointCm(0.0, 5.0),
            legEnd = PatternPointCm(5.0, 0.0)
        )
        val moving = listOf(
            PatternSegment.Line(PatternPointCm(10.0, 0.0), PatternPointCm(8.0, 0.0)),
            PatternSegment.Line(PatternPointCm(7.0, 0.0), dart.legEnd)
        )
        val fixed = listOf(
            PatternSegment.Line(dart.legStart, PatternPointCm(-5.0, 5.0))
        )

        assertTrue(runCatching {
            PatternDartSeamTracer.trace(dart, moving, fixed)
        }.isFailure)
    }



    @Test
    fun dartSeamTraceResolverLoadsExplicitPathsAndTransformsDartIntoAssembly() {
        val document = dartTraceResolverDocument()
        val transform = PatternRigidTransform2D(
            rotationRadians = 0.37,
            translateXcm = 100.0,
            translateYcm = -25.0
        )
        val movingPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "moving")))
        val fixedPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "fixed")))

        val result = PatternDartSeamTraceResolver.resolve(
            document = document,
            pieceId = "front",
            dartId = "waist-dart",
            movingPath = movingPath,
            fixedPath = fixedPath,
            pieceTransforms = mapOf("front" to transform)
        )
        val expectedJoin = transform.transformPoint(PatternPointCm(0.0, 0.0))
        val foldedMoving = result.foldedSeam.segments.first()
        val fixed = result.foldedSeam.segments.last()

        assertEquals("front", result.pieceId)
        assertEquals("waist-dart", result.dartId)
        assertTrue(expectedJoin.distanceTo(result.foldedSeam.foldJoin) < 1e-9)
        assertTrue(expectedJoin.distanceTo(foldedMoving.end) < 1e-9)
        assertTrue(expectedJoin.distanceTo(fixed.start) < 1e-9)
        assertEquals(2, result.foldedSeam.segments.size)
    }

    @Test
    fun dartSeamTraceResolverRejectsMissingAssemblyTransform() {
        val document = dartTraceResolverDocument()
        val movingPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "moving")))
        val fixedPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "fixed")))

        assertTrue(runCatching {
            PatternDartSeamTraceResolver.resolve(
                document, "front", "waist-dart", movingPath, fixedPath, emptyMap()
            )
        }.isFailure)
    }

    @Test
    fun dartSeamTraceResolverRejectsOverlappingMovingAndFixedEdges() {
        val document = dartTraceResolverDocument()
        val samePath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "moving")))

        assertTrue(runCatching {
            PatternDartSeamTraceResolver.resolve(
                document, "front", "waist-dart", samePath, samePath,
                mapOf("front" to PatternRigidTransform2D())
            )
        }.isFailure)
    }

    @Test
    fun dartSeamTraceResolverFailureLeavesSourceDocumentUnchanged() {
        val document = dartTraceResolverDocument()
        val original = document.copy()
        val movingPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "moving")))
        val wrongFixedPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "wrong-fixed")))

        assertTrue(runCatching {
            PatternDartSeamTraceResolver.resolve(
                document, "front", "waist-dart", movingPath, wrongFixedPath,
                mapOf("front" to PatternRigidTransform2D())
            )
        }.isFailure)
        assertEquals(original, document)
    }

    @Test
    fun dartBoundaryAnchorResolverAcceptsExactLineAndBezierParameters() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(0.0, 0.0),
            legEnd = PatternPointCm(10.0, 0.0)
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge("moving-edge", listOf(PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(6.6666666667, 0.0),
                    PatternPointCm(13.3333333333, 0.0),
                    PatternPointCm(20.0, 0.0)
                ))),
                PatternEdge("fixed-edge", listOf(PatternSegment.Line(
                    PatternPointCm(-10.0, 0.0), PatternPointCm(10.0, 0.0)
                )))
            ),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )

        val result = PatternDartBoundaryAnchorResolver.resolve(
            piece,
            "waist-dart",
            PatternEdgeAnchor("moving-edge", 0, 0.5),
            PatternEdgeAnchor("fixed-edge", 0, 0.5)
        )

        assertTrue(result.movingPoint.distanceTo(dart.legEnd) <= 0.000001)
        assertTrue(result.fixedPoint.distanceTo(dart.legStart) <= 0.000001)
    }

    @Test
    fun dartBoundaryAnchorResolverRejectsApproximateOrWrongParameter() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(0.0, 0.0),
            legEnd = PatternPointCm(10.0, 0.0)
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge("moving-edge", listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 0.0), PatternPointCm(20.0, 0.0)
                ))),
                PatternEdge("fixed-edge", listOf(PatternSegment.Line(
                    PatternPointCm(-10.0, 0.0), PatternPointCm(10.0, 0.0)
                )))
            ),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )

        assertTrue(runCatching {
            PatternDartBoundaryAnchorResolver.resolve(
                piece, "waist-dart",
                PatternEdgeAnchor("moving-edge", 0, 0.4),
                PatternEdgeAnchor("fixed-edge", 0, 0.5)
            )
        }.isFailure)
    }

    @Test
    fun dartBoundaryAnchorResolverRejectsUnknownEdgesAndEndpointParameters() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(0.0, 0.0),
            legEnd = PatternPointCm(10.0, 0.0)
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge("moving-edge", listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 0.0), PatternPointCm(20.0, 0.0)
                ))),
                PatternEdge("fixed-edge", listOf(PatternSegment.Line(
                    PatternPointCm(-10.0, 0.0), PatternPointCm(10.0, 0.0)
                )))
            ),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )

        assertTrue(runCatching {
            PatternDartBoundaryAnchorResolver.resolve(
                piece, "waist-dart",
                PatternEdgeAnchor("missing-edge", 0, 0.5),
                PatternEdgeAnchor("fixed-edge", 0, 0.5)
            )
        }.isFailure)
        assertTrue(runCatching {
            PatternDartBoundaryAnchorResolver.resolve(
                piece, "waist-dart",
                PatternEdgeAnchor("moving-edge", 0, 0.0),
                PatternEdgeAnchor("fixed-edge", 0, 0.5)
            )
        }.isFailure)
    }

    @Test
    fun dartInternalLineAnchorResolverAcceptsExactExplicitWaistlineParameters() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(2.0, 0.0),
            legEnd = PatternPointCm(8.0, 0.0),
            attachmentLineId = "front-waistline"
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = emptyList(),
            darts = listOf(dart),
            internalLines = listOf(PatternInternalLine(
                "front-waistline",
                listOf(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0))
            )),
            label = PatternLabel("جلو")
        )

        val result = PatternDartInternalLineAnchorResolver.resolve(
            piece,
            dart.id,
            PatternInternalLineAnchor("front-waistline", 0, 0.2),
            PatternInternalLineAnchor("front-waistline", 0, 0.8)
        )

        assertEquals("front-waistline", result.lineId)
    }

    @Test
    fun dartInternalLineAnchorResolverRejectsUnmatchedLegAndWrongLine() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(2.0, 0.0),
            legEnd = PatternPointCm(8.0, 0.0),
            attachmentLineId = "front-waistline"
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = emptyList(),
            darts = listOf(dart),
            internalLines = listOf(PatternInternalLine(
                "front-waistline",
                listOf(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0))
            )),
            label = PatternLabel("جلو")
        )

        assertTrue(runCatching {
            PatternDartInternalLineAnchorResolver.resolve(
                piece,
                dart.id,
                PatternInternalLineAnchor("front-waistline", 0, 0.3),
                PatternInternalLineAnchor("front-waistline", 0, 0.8)
            )
        }.isFailure)
        assertTrue(runCatching {
            PatternDartInternalLineAnchorResolver.resolve(
                piece,
                dart.id,
                PatternInternalLineAnchor("other-line", 0, 0.2),
                PatternInternalLineAnchor("front-waistline", 0, 0.8)
            )
        }.isFailure)
    }

    private fun dartTraceResolverDocument(): TailorPatternDocument {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(0.0, 0.0),
            legEnd = PatternPointCm(10.0, 0.0),
            foldDirection = PatternDartFoldDirection.TOWARD_CENTERLINE,
            excessSide = PatternDartExcessSide.BACK_SIDE_OF_PATTERN,
            foldMethod = PatternDartFoldMethod.CUP_PATTERN_AND_TRACE_SEAM
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge("moving", listOf(
                    PatternSegment.Line(PatternPointCm(10.0, 10.0), dart.legEnd)
                )),
                PatternEdge("fixed", listOf(
                    PatternSegment.Line(dart.legStart, PatternPointCm(0.0, 10.0))
                )),
                PatternEdge("wrong-fixed", listOf(
                    PatternSegment.Line(PatternPointCm(1.0, 1.0), PatternPointCm(0.0, 10.0))
                ))
            ),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )
        return TailorPatternDocument(
            id = "dart-trace-resolver-test",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )
    }


    @Test
    fun dartBoundaryIntervalResolverCutsOnlyAfterBothAnchorsMatchTheSameDart() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(2.0, 0.0),
            legEnd = PatternPointCm(8.0, 0.0)
        )
        val edge = PatternEdge(
            "waist",
            listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0))),
            seamAllowanceCm = 1.2
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(edge),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )
        val result = PatternDartBoundaryIntervalResolver.resolve(
            piece = piece,
            edgeId = "waist",
            dartId = dart.id,
            movingAnchor = PatternEdgeAnchor("waist", 0, 0.8),
            fixedAnchor = PatternEdgeAnchor("waist", 0, 0.2),
            beforeEdgeId = "waist-before",
            openingEdgeId = "dart-opening",
            afterEdgeId = "waist-after"
        )
        assertEquals(dart.legEnd, result.movingPoint)
        assertEquals(dart.legStart, result.fixedPoint)
        assertEquals(dart.legStart, result.split.interval.segments.first().start)
        assertEquals(dart.legEnd, result.split.interval.segments.last().end)
        assertEquals(1.2, result.split.interval.seamAllowanceCm, 0.0)
        assertEquals(dart.legStart, result.openingSegmentsFixedToMoving().first().start)
        assertEquals(dart.legEnd, result.openingSegmentsFixedToMoving().last().end)
        assertEquals(dart.legEnd, result.openingSegmentsMovingToFixed().first().start)
        assertEquals(dart.legStart, result.openingSegmentsMovingToFixed().last().end)
    }

    @Test
    fun dartBoundaryIntervalResolverRejectsAnchorThatDoesNotMatchDartLeg() {
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(2.0, 0.0),
            legEnd = PatternPointCm(8.0, 0.0)
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge(
                    "waist",
                    listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)))
                )
            ),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )
        assertTrue(runCatching {
            PatternDartBoundaryIntervalResolver.resolve(
                piece = piece,
                edgeId = "waist",
                dartId = dart.id,
                movingAnchor = PatternEdgeAnchor("waist", 0, 0.7),
                fixedAnchor = PatternEdgeAnchor("waist", 0, 0.2),
                beforeEdgeId = "before",
                openingEdgeId = "opening",
                afterEdgeId = "after"
            )
        }.isFailure)
    }


    @Test
    fun dartBoundaryIntervalResolverSupportsMovingLegBeforeFixedLegOnEdge() {
        val dart = PatternDart(
            id = "waist-dart-reversed",
            apex = PatternPointCm(5.0, 5.0),
            legStart = PatternPointCm(8.0, 0.0),
            legEnd = PatternPointCm(2.0, 0.0)
        )
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge(
                    "waist",
                    listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)))
                )
            ),
            darts = listOf(dart),
            label = PatternLabel("جلو")
        )
        val result = PatternDartBoundaryIntervalResolver.resolve(
            piece = piece,
            edgeId = "waist",
            dartId = dart.id,
            movingAnchor = PatternEdgeAnchor("waist", 0, 0.2),
            fixedAnchor = PatternEdgeAnchor("waist", 0, 0.8),
            beforeEdgeId = "before",
            openingEdgeId = "opening",
            afterEdgeId = "after"
        )
        assertTrue(!result.intervalRunsFixedToMoving)
        assertEquals(dart.legEnd, result.split.interval.segments.first().start)
        assertEquals(dart.legStart, result.split.interval.segments.last().end)
        assertEquals(dart.legStart, result.openingSegmentsFixedToMoving().first().start)
        assertEquals(dart.legEnd, result.openingSegmentsFixedToMoving().last().end)
        assertEquals(dart.legEnd, result.openingSegmentsMovingToFixed().first().start)
        assertEquals(dart.legStart, result.openingSegmentsMovingToFixed().last().end)
    }


    @Test
    fun rigidPieceTransformMovesEveryGeometricLayerAndPreservesMetadata() {
        val base = rectangleDocument().pieces.single()
        val piece = base.copy(
            darts = listOf(PatternDart(
                id = "waist-dart",
                apex = PatternPointCm(5.0, 5.0),
                legStart = PatternPointCm(5.0, 15.0),
                legEnd = PatternPointCm(15.0, 5.0),
                attachmentLineId = "waist-guide"
            )),
            internalLines = listOf(PatternInternalLine(
                "waist-guide",
                listOf(PatternPointCm(1.0, 2.0), PatternPointCm(3.0, 2.0))
            )),
            notches = listOf(PatternNotch("notch-1", "edge-1", 12.5)),
            grainline = PatternGrainline(
                PatternPointCm(50.0, 10.0), PatternPointCm(50.0, 50.0)
            ),
            internalPaths = listOf(PatternInternalPath(
                "curved-guide",
                listOf(PatternSegment.CubicBezier(
                    PatternPointCm(1.0, 1.0),
                    PatternPointCm(2.0, 3.0),
                    PatternPointCm(4.0, 3.0),
                    PatternPointCm(5.0, 1.0)
                ))
            ))
        )
        val transform = PatternRigidTransform2D(
            rotationRadians = Math.PI / 2.0,
            translateXcm = 10.0,
            translateYcm = 20.0
        )

        val moved = PatternPieceRigidTransformOperations.transform(piece, transform)

        assertTrue(PatternPointCm(10.0, 20.0).distanceTo(moved.edges.first().segments.first().start) < 1e-9)
        assertEquals(10.0, moved.edges.first().seamAllowanceCm, 0.0)
        assertTrue(PatternPointCm(5.0, 25.0).distanceTo(moved.darts.single().apex) < 1e-9)
        assertTrue(PatternPointCm(-5.0, 25.0).distanceTo(moved.darts.single().legStart) < 1e-9)
        assertTrue(PatternPointCm(5.0, 35.0).distanceTo(moved.darts.single().legEnd) < 1e-9)
        assertTrue(PatternPointCm(8.0, 21.0).distanceTo(moved.internalLines.single().points.first()) < 1e-9)
        assertEquals(0.0, moved.grainline!!.start.x, 1e-9)
        assertEquals(70.0, moved.grainline!!.start.y, 1e-9)
        val movedCurve = moved.internalPaths.single().segments.single() as PatternSegment.CubicBezier
        assertTrue(PatternPointCm(9.0, 21.0).distanceTo(movedCurve.start) < 1e-9)
        assertTrue(PatternPointCm(7.0, 22.0).distanceTo(movedCurve.control1) < 1e-9)
        assertTrue(PatternPointCm(9.0, 25.0).distanceTo(movedCurve.end) < 1e-9)
        assertEquals(piece.notches, moved.notches)
        assertEquals(piece.label, moved.label)
        assertEquals(piece.id, moved.id)
    }

    @Test
    fun boundaryTopologyAnalyzerAcceptsClosedOrderedLineAndBezierBoundary() {
        val edges = listOf(
            PatternEdge("top", listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)
            ))),
            PatternEdge("right", listOf(PatternSegment.CubicBezier(
                PatternPointCm(10.0, 0.0), PatternPointCm(12.0, 2.0),
                PatternPointCm(12.0, 8.0), PatternPointCm(10.0, 10.0)
            ))),
            PatternEdge("bottom", listOf(PatternSegment.Line(
                PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)
            ))),
            PatternEdge("left", listOf(PatternSegment.Line(
                PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0)
            )))
        )
        val result = PatternBoundaryTopologyAnalyzer.analyze(edges)
        assertTrue(result.isValid)
        assertEquals(4, result.edgeCount)
        assertEquals(4, result.segmentCount)
    }

    @Test
    fun boundaryTopologyAnalyzerRejectsOpenOrDiscontinuousBoundary() {
        val open = listOf(
            PatternEdge("first", listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)
            ))),
            PatternEdge("second", listOf(PatternSegment.Line(
                PatternPointCm(10.0, 1.0), PatternPointCm(10.0, 10.0)
            )))
        )
        val result = PatternBoundaryTopologyAnalyzer.analyze(open)
        assertTrue(!result.isValid)
        assertTrue(result.errors.any { it.contains("به هم متصل نیستند") })
        assertTrue(result.errors.any { it.contains("بسته") })
    }

    @Test
    fun boundaryTopologyAnalyzerRejectsDuplicateIdsAndInvalidAllowance() {
        val edges = listOf(
            PatternEdge("same", listOf(PatternSegment.Line(
                PatternPointCm(0.0, 0.0), PatternPointCm(1.0, 0.0)
            )), seamAllowanceCm = -1.0),
            PatternEdge("same", listOf(PatternSegment.Line(
                PatternPointCm(1.0, 0.0), PatternPointCm(0.0, 0.0)
            )))
        )
        val result = PatternBoundaryTopologyAnalyzer.analyze(edges)
        assertTrue(!result.isValid)
        assertTrue(result.errors.any { it.contains("یکتا") })
        assertTrue(result.errors.any { it.contains("زاپاس") })
    }


    @Test
    fun boundaryTopologyAnalyzerAllowsClosedCubicLoopWithDistinctControlPoints() {
        val loop = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(4.0, 0.0),
            PatternPointCm(4.0, 4.0),
            PatternPointCm(0.0, 0.0)
        )
        val edges = listOf(
            PatternEdge("loop", listOf(loop))
        )
        assertTrue(PatternBoundaryTopologyAnalyzer.analyze(edges).isValid)
    }

    @Test
    fun boundaryTopologyAnalyzerRejectsFullyCollapsedCubicSegment() {
        val point = PatternPointCm(2.0, 3.0)
        val collapsed = PatternSegment.CubicBezier(point, point, point, point)
        val result = PatternBoundaryTopologyAnalyzer.analyze(
            listOf(PatternEdge("collapsed", listOf(collapsed)))
        )
        assertTrue(!result.isValid)
        assertTrue(result.errors.any { it.contains("طول هندسی") })
    }



    @Test
    fun dartClosurePreflightAcceptsClosedPieceAndExplicitMatchingBoundaryAnchors() {
        val base = rectangleDocument().pieces.single()
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 12.0),
            legStart = PatternPointCm(2.0, 0.0),
            legEnd = PatternPointCm(8.0, 0.0)
        )
        val piece = base.copy(darts = listOf(dart))

        val result = PatternDartClosurePreflight.analyze(
            piece = piece,
            edgeId = "edge-1",
            dartId = dart.id,
            movingAnchor = PatternEdgeAnchor("edge-1", 0, 0.08),
            fixedAnchor = PatternEdgeAnchor("edge-1", 0, 0.02),
            beforeEdgeId = "edge-1-before",
            openingEdgeId = "edge-1-opening",
            afterEdgeId = "edge-1-after"
        )

        assertTrue(result.isValid)
        assertTrue(result.topology.isValid)
        assertEquals(dart.legEnd, result.boundaryInterval!!.movingPoint)
        assertEquals(dart.legStart, result.boundaryInterval.fixedPoint)
    }

    @Test
    fun dartClosurePreflightRejectsOpenPieceBeforeResolvingDartAnchors() {
        val base = rectangleDocument().pieces.single()
        val dart = PatternDart(
            id = "waist-dart",
            apex = PatternPointCm(5.0, 12.0),
            legStart = PatternPointCm(2.0, 0.0),
            legEnd = PatternPointCm(8.0, 0.0)
        )
        val lastEdge = base.edges.last()
        val lastSegment = lastEdge.segments.single() as PatternSegment.Line
        val openPiece = base.copy(
            darts = listOf(dart),
            edges = base.edges.dropLast(1) + lastEdge.copy(
                segments = listOf(lastSegment.copy(end = PatternPointCm(1.0, 0.0)))
            )
        )

        val result = PatternDartClosurePreflight.analyze(
            piece = openPiece,
            edgeId = "edge-1",
            dartId = dart.id,
            movingAnchor = PatternEdgeAnchor("edge-1", 0, 0.08),
            fixedAnchor = PatternEdgeAnchor("edge-1", 0, 0.02),
            beforeEdgeId = "before",
            openingEdgeId = "opening",
            afterEdgeId = "after"
        )

        assertTrue(!result.isValid)
        assertTrue(result.boundaryInterval == null)
        assertTrue(result.errors.any { it.contains("بسته نیست") })
    }



    private fun boundaryChainTestPiece(): PatternPieceGeometry {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val p2 = PatternPointCm(10.0, 10.0)
        val p3 = PatternPointCm(0.0, 10.0)
        val dart = PatternDart("chain-dart", PatternPointCm(5.0, 5.0),
            PatternPointCm(2.0, 0.0), PatternPointCm(8.0, 0.0))
        return PatternPieceGeometry(
            id = "chain-piece", title = "تست زنجیره",
            edges = listOf(
                PatternEdge("bottom", listOf(PatternSegment.Line(p0, p1))),
                PatternEdge("right", listOf(PatternSegment.Line(p1, p2))),
                PatternEdge("top", listOf(PatternSegment.Line(p2, p3))),
                PatternEdge("left", listOf(PatternSegment.Line(p3, p0)))
            ), darts = listOf(dart), label = PatternLabel("تست")
        )
    }

    @Test
    fun movingBoundaryChainAcceptsExplicitForwardPath() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8), PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(result.message ?: "مسیر صریح باید معتبر باشد.", result.isValid)
        assertEquals(chain, result.chain)
    }

    @Test
    fun movingBoundaryChainAcceptsExplicitReversePath() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(0.0, 8.0), legEnd = PatternPointCm(2.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.2), PatternEdgeAnchor("left", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.REVERSE),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.REVERSE)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(result.message ?: "مسیر معکوس باید معتبر باشد.", result.isValid)
    }

    @Test
    fun movingBoundaryChainRejectsDisconnectedTraversal() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8), PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(!result.isValid)
        assertEquals(PatternBoundaryChainFailure.DISCONNECTED_CHAIN, result.failure)
    }

    @Test
    fun movingBoundaryChainRejectsMixedDirections() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8), PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.REVERSE),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(!result.isValid)
        assertEquals(PatternBoundaryChainFailure.MIXED_TRAVERSAL_DIRECTION, result.failure)
    }

    @Test
    fun movingBoundaryChainRejectsInvalidAnchorParameter() {
        val piece = boundaryChainTestPiece()
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 1.0), PatternEdgeAnchor("right", 0, 0.5),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(!result.isValid)
        assertEquals(PatternBoundaryChainFailure.INVALID_ANCHOR, result.failure)
    }



    @Test
    fun movingBoundaryChainAcceptsSameEdgeDirectReverseInterval() {
        val piece = boundaryChainTestPiece()
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("bottom", 0, 0.2),
            listOf(PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.REVERSE))
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(result.message ?: "بازه مستقیم معکوس باید معتبر باشد.", result.isValid)
    }

    @Test
    fun movingBoundaryChainAcceptsExplicitSameEdgeContourWrap() {
        val piece = boundaryChainTestPiece()
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("bottom", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(result.message ?: "دور کامل contour باید با انتخاب صریح پذیرفته شود.", result.isValid)
    }

    @Test
    fun movingBoundaryChainRejectsIncompleteSameEdgeWrap() {
        val piece = boundaryChainTestPiece()
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("bottom", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD)
            )
        )
        val result = PatternDartMovingBoundaryChainResolver.resolve(piece, "chain-dart", chain)
        assertTrue(!result.isValid)
        assertEquals(PatternBoundaryChainFailure.INVALID_SAME_EDGE_ROUTE, result.failure)
    }


    @Test
    fun boundaryChainExtractorPreservesForwardPartialAndFullEdges() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )

        val extracted = PatternBoundaryChainGeometryExtractor.extract(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(8.0, 0.0), extracted.start)
        assertEquals(PatternPointCm(2.0, 10.0), extracted.end)
        assertEquals(3, extracted.segments.size)
        assertEquals(PatternPointCm(10.0, 0.0), extracted.segments[0].end)
        assertEquals(PatternPointCm(10.0, 10.0), extracted.segments[1].end)
        assertEquals(PatternPointCm(2.0, 10.0), extracted.segments[2].end)
    }

    @Test
    fun boundaryChainExtractorPreservesReverseTraversalOrientation() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(0.0, 8.0),
            legEnd = PatternPointCm(2.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.2),
            PatternEdgeAnchor("left", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.REVERSE),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.REVERSE)
            )
        )

        val extracted = PatternBoundaryChainGeometryExtractor.extract(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(2.0, 0.0), extracted.start)
        assertEquals(PatternPointCm(0.0, 8.0), extracted.end)
        assertEquals(2, extracted.segments.size)
        assertEquals(PatternPointCm(0.0, 0.0), extracted.segments[0].end)
        assertEquals(PatternPointCm(0.0, 8.0), extracted.segments[1].end)
    }

    @Test
    fun boundaryChainExtractorSupportsExplicitSameEdgeContourWrap() {
        val piece = boundaryChainTestPiece()
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("bottom", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD)
            )
        )

        val extracted = PatternBoundaryChainGeometryExtractor.extract(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(8.0, 0.0), extracted.start)
        assertEquals(PatternPointCm(2.0, 0.0), extracted.end)
        assertEquals(5, extracted.segments.size)
        assertEquals(PatternPointCm(10.0, 0.0), extracted.segments[0].end)
        assertEquals(PatternPointCm(10.0, 10.0), extracted.segments[1].end)
        assertEquals(PatternPointCm(0.0, 10.0), extracted.segments[2].end)
        assertEquals(PatternPointCm(0.0, 0.0), extracted.segments[3].end)
    }

    @Test
    fun boundaryChainExtractorUsesExactDeCasteljauSubcurve() {
        val p0 = PatternPointCm(0.0, 0.0)
        val p1 = PatternPointCm(10.0, 0.0)
        val curve = PatternSegment.CubicBezier(
            p0, PatternPointCm(2.0, 8.0), PatternPointCm(8.0, 8.0), p1
        )
        val splitAtThreeQuarters = PatternSegmentOperations.splitAt(curve, 0.75).first
        val expected = PatternSegmentOperations.splitAt(
            splitAtThreeQuarters, 1.0 / 3.0
        ).second
        val firstPoint = PatternSegmentOperations.splitAt(curve, 0.25).splitPoint
        val lastPoint = PatternSegmentOperations.splitAt(curve, 0.75).splitPoint
        val base = boundaryChainTestPiece()
        val piece = base.copy(
            edges = listOf(
                PatternEdge("bottom", listOf(curve)),
                base.edges[1], base.edges[2], base.edges[3]
            ),
            darts = listOf(base.darts.single().copy(
                legStart = lastPoint, legEnd = firstPoint
            ))
        )
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.25),
            PatternEdgeAnchor("bottom", 0, 0.75),
            listOf(PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD))
        )

        val extracted = PatternBoundaryChainGeometryExtractor.extract(piece, "chain-dart", chain)

        assertEquals(listOf(expected), extracted.segments)
        assertEquals(firstPoint, extracted.start)
        assertEquals(lastPoint, extracted.end)
        assertEquals(
            listOf(
                PatternBoundarySegmentOwnership(
                    "bottom", 0, 0.25, 0.75,
                    PatternBoundaryTraversalDirection.FORWARD
                )
            ),
            extracted.ownership
        )
    }


    @Test
    fun boundaryChainPartitionProducesComplementaryForwardPaths() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )

        val partition = PatternBoundaryChainGeometryExtractor.partition(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(8.0, 0.0), partition.moving.start)
        assertEquals(PatternPointCm(2.0, 10.0), partition.moving.end)
        assertEquals(PatternPointCm(2.0, 10.0), partition.fixed.start)
        assertEquals(PatternPointCm(8.0, 0.0), partition.fixed.end)
        assertEquals(listOf("bottom", "right", "top"), partition.movingSourceEdgeIds)
        assertEquals(listOf("top", "left", "bottom"), partition.fixedSourceEdgeIds)
        assertEquals(PatternPointCm(0.0, 0.0), partition.fixed.segments[1].end)
    }

    @Test
    fun boundaryChainPartitionProducesComplementaryReversePaths() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(0.0, 8.0),
            legEnd = PatternPointCm(2.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.2),
            PatternEdgeAnchor("left", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.REVERSE),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.REVERSE)
            )
        )

        val partition = PatternBoundaryChainGeometryExtractor.partition(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(2.0, 0.0), partition.moving.start)
        assertEquals(PatternPointCm(0.0, 8.0), partition.moving.end)
        assertEquals(PatternPointCm(0.0, 8.0), partition.fixed.start)
        assertEquals(PatternPointCm(2.0, 0.0), partition.fixed.end)
        assertEquals(listOf("left", "top", "right", "bottom"), partition.fixedSourceEdgeIds)
        assertEquals(
            listOf("left", "top", "right", "bottom"),
            partition.fixed.ownership.map { it.sourceEdgeId }
        )
        assertTrue(partition.fixed.ownership.all {
            it.traversalDirection == PatternBoundaryTraversalDirection.REVERSE
        })
        val fixedOwnership = partition.fixed.ownership
        assertEquals(0.0, fixedOwnership.first().sourceTStart, 1e-12)
        assertEquals(0.2, fixedOwnership.first().sourceTEnd, 1e-12)
        assertEquals(0.2, fixedOwnership.last().sourceTStart, 1e-12)
        assertEquals(1.0, fixedOwnership.last().sourceTEnd, 1e-12)
        assertTrue(fixedOwnership.subList(1, fixedOwnership.lastIndex).all {
            it.sourceTStart == 0.0 && it.sourceTEnd == 1.0
        })
    }

    @Test
    fun reverseBoundaryOwnershipFollowsReversedMultiSegmentSourceOrder() {
        val base = boundaryChainTestPiece()
        val leftMiddle = PatternPointCm(0.0, 5.0)
        val topMiddle = PatternPointCm(5.0, 10.0)
        val piece = base.copy(
            edges = listOf(
                base.edges[0],
                base.edges[1],
                PatternEdge("top", listOf(
                    PatternSegment.Line(PatternPointCm(10.0, 10.0), topMiddle),
                    PatternSegment.Line(topMiddle, PatternPointCm(0.0, 10.0))
                )),
                PatternEdge("left", listOf(
                    PatternSegment.Line(PatternPointCm(0.0, 10.0), leftMiddle),
                    PatternSegment.Line(leftMiddle, PatternPointCm(0.0, 0.0))
                ))
            ),
            darts = listOf(base.darts.single().copy(
                legStart = PatternPointCm(2.0, 10.0),
                legEnd = PatternPointCm(2.0, 0.0)
            ))
        )
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.2),
            PatternEdgeAnchor("top", 1, 0.6),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.REVERSE),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.REVERSE),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.REVERSE)
            )
        )

        val moving = PatternBoundaryChainGeometryExtractor.extract(piece, "chain-dart", chain)

        assertEquals(
            listOf(
                "bottom" to 0,
                "left" to 1,
                "left" to 0,
                "top" to 1
            ),
            moving.ownership.map { it.sourceEdgeId to it.sourceSegmentIndex }
        )
        assertEquals(0.0, moving.ownership[0].sourceTStart, 1e-9)
        assertEquals(0.2, moving.ownership[0].sourceTEnd, 1e-9)
        assertEquals(0.6, moving.ownership.last().sourceTStart, 1e-9)
        assertEquals(1.0, moving.ownership.last().sourceTEnd, 1e-9)
        assertTrue(moving.ownership.all {
            it.traversalDirection == PatternBoundaryTraversalDirection.REVERSE
        })
    }

    @Test
    fun boundaryChainPartitionComplementsSameEdgeDirectIntervalWithContourWrap() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(8.0, 0.0), legEnd = PatternPointCm(2.0, 0.0)
        )))
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.2),
            PatternEdgeAnchor("bottom", 0, 0.8),
            listOf(PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD))
        )

        val partition = PatternBoundaryChainGeometryExtractor.partition(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(2.0, 0.0), partition.moving.start)
        assertEquals(PatternPointCm(8.0, 0.0), partition.moving.end)
        assertEquals(PatternPointCm(8.0, 0.0), partition.fixed.start)
        assertEquals(PatternPointCm(2.0, 0.0), partition.fixed.end)
        assertEquals(listOf("bottom", "right", "top", "left", "bottom"), partition.fixedSourceEdgeIds)
        assertEquals(5, partition.fixed.segments.size)
    }

    @Test
    fun boundaryChainPartitionComplementsSameEdgeFullContourWrapWithDirectInterval() {
        val piece = boundaryChainTestPiece()
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("bottom", 0, 0.2),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("left", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD)
            )
        )

        val partition = PatternBoundaryChainGeometryExtractor.partition(piece, "chain-dart", chain)

        assertEquals(PatternPointCm(8.0, 0.0), partition.moving.start)
        assertEquals(PatternPointCm(2.0, 0.0), partition.moving.end)
        assertEquals(PatternPointCm(2.0, 0.0), partition.fixed.start)
        assertEquals(PatternPointCm(8.0, 0.0), partition.fixed.end)
        assertEquals(listOf("bottom"), partition.fixedSourceEdgeIds)
        assertEquals(1, partition.fixed.segments.size)
    }


    @Test
    fun dartClosureMetadataPreflightAllowsPieceWithoutSpatialMetadata() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(darts = listOf(base.darts.single().copy(
            legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
        )))
        val document = TailorPatternDocument(
            id = "metadata-preflight-doc",
            garmentId = "test-garment",
            designVersion = "test-1",
            revision = 1,
            pieces = listOf(piece)
        )
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )

        val result = PatternDartClosureMetadataPreflight.analyze(
            document, piece.id, "chain-dart", chain
        )

        assertTrue(result.isSafeToProceed)
        assertTrue(result.blockers.isEmpty())
        assertEquals(piece.label, result.preservedLabel)
    }

    @Test
    fun dartClosureMetadataPreflightBlocksUnmappedPieceAndDocumentReferences() {
        val base = boundaryChainTestPiece()
        val piece = base.copy(
            darts = listOf(
                base.darts.single().copy(
                    legStart = PatternPointCm(2.0, 10.0), legEnd = PatternPointCm(8.0, 0.0)
                ),
                PatternDart(
                    "other-dart", PatternPointCm(5.0, 5.0),
                    PatternPointCm(3.0, 0.0), PatternPointCm(7.0, 0.0)
                )
            ),
            notches = listOf(PatternNotch("n1", "bottom", 5.0)),
            internalLines = listOf(PatternInternalLine("internal-line", listOf(
                PatternPointCm(1.0, 1.0), PatternPointCm(2.0, 2.0)
            ))),
            internalPaths = listOf(PatternInternalPath("internal-path", listOf(
                PatternSegment.Line(PatternPointCm(1.0, 1.0), PatternPointCm(2.0, 2.0))
            ))),
            grainline = PatternGrainline(PatternPointCm(3.0, 3.0), PatternPointCm(3.0, 7.0))
        )
        val document = TailorPatternDocument(
            id = "metadata-preflight-doc",
            garmentId = "test-garment",
            designVersion = "test-1",
            revision = 1,
            pieces = listOf(piece),
            seamPairs = listOf(PatternSeamPair(
                "pair", piece.id, "bottom", "other-piece", "other-edge"
            )),
            seamJoins = listOf(PatternSeamJoin(
                id = "join",
                firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef(piece.id, "right"))),
                secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("other-piece", "other-edge")))
            ))
        )
        val chain = PatternDartMovingBoundaryChain(
            PatternEdgeAnchor("bottom", 0, 0.8),
            PatternEdgeAnchor("top", 0, 0.8),
            listOf(
                PatternBoundaryTraversal("bottom", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("right", PatternBoundaryTraversalDirection.FORWARD),
                PatternBoundaryTraversal("top", PatternBoundaryTraversalDirection.FORWARD)
            )
        )

        val result = PatternDartClosureMetadataPreflight.analyze(
            document, piece.id, "chain-dart", chain
        )

        assertTrue(!result.isSafeToProceed)
        assertEquals(
            setOf(
                PatternDartClosureMetadataBlocker.NOTCH_REQUIRES_EDGE_REMAP,
                PatternDartClosureMetadataBlocker.INTERNAL_LINE_REQUIRES_GEOMETRY_REMAP,
                PatternDartClosureMetadataBlocker.INTERNAL_PATH_REQUIRES_ANCHOR_REMAP,
                PatternDartClosureMetadataBlocker.GRAINLINE_REQUIRES_TRANSFORM_POLICY,
                PatternDartClosureMetadataBlocker.OTHER_DART_REQUIRES_TOPOLOGY_REMAP,
                PatternDartClosureMetadataBlocker.SEAM_PAIR_REQUIRES_DOCUMENT_REMAP,
                PatternDartClosureMetadataBlocker.SEAM_JOIN_REQUIRES_DOCUMENT_REMAP
            ),
            result.blockers
        )
        assertEquals(piece.label, result.preservedLabel)
    }

}
