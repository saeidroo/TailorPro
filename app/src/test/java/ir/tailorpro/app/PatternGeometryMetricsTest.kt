package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternGeometryMetricsTest {
    private fun rectanglePiece(id: String, width: Double, height: Double): PatternPieceGeometry {
        val points = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(width, 0.0),
            PatternPointCm(width, height),
            PatternPointCm(0.0, height)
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
    fun dartDiagnosticsReportRawDimensionsWithoutAssumingEqualLegs() {
        val piece = rectanglePiece("front", 100.0, 60.0).copy(
            darts = listOf(
                PatternDart(
                    id = "waist-dart",
                    apex = PatternPointCm(20.0, 20.0),
                    legStart = PatternPointCm(18.0, 0.0),
                    legEnd = PatternPointCm(23.0, 0.0)
                )
            ),
            internalLines = listOf(
                PatternInternalLine(
                    id = "waistline",
                    points = listOf(PatternPointCm(0.0, 0.0), PatternPointCm(100.0, 0.0))
                )
            )
        )
        val document = TailorPatternDocument(
            id = "dart-diagnostic",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )

        val check = PatternGeometryMetrics.dartGeometryChecks(document).single()
        assertEquals("front", check.pieceId)
        assertEquals("waist-dart", check.dartId)
        assertEquals(kotlin.math.hypot(2.0, 20.0), check.firstLegLengthCm, 1e-9)
        assertEquals(kotlin.math.hypot(3.0, 20.0), check.secondLegLengthCm, 1e-9)
        assertEquals(5.0, check.intakeChordCm, 1e-9)
        assertEquals(
            kotlin.math.abs(check.firstLegLengthCm - check.secondLegLengthCm),
            check.legLengthDifferenceCm,
            1e-9
        )
        assertTrue(check.legLengthDifferenceCm > 0.0)
        assertTrue(document.validate().isEmpty())
    }

    @Test
    fun dartDiagnosticsReportOpeningAngleAndLeaveZeroLengthLegUndefined() {
        val rightAnglePiece = rectanglePiece("front", 100.0, 60.0).copy(
            darts = listOf(
                PatternDart(
                    id = "right-angle",
                    apex = PatternPointCm(10.0, 10.0),
                    legStart = PatternPointCm(10.0, 0.0),
                    legEnd = PatternPointCm(20.0, 10.0)
                )
            )
        )
        val zeroLegPiece = rectanglePiece("back", 100.0, 60.0).copy(
            darts = listOf(
                PatternDart(
                    id = "zero-leg",
                    apex = PatternPointCm(10.0, 10.0),
                    legStart = PatternPointCm(10.0, 10.0),
                    legEnd = PatternPointCm(20.0, 10.0)
                )
            )
        )
        val document = TailorPatternDocument(
            id = "dart-angle-diagnostic",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(rightAnglePiece, zeroLegPiece)
        )

        val checks = PatternGeometryMetrics.dartGeometryChecks(document).associateBy { it.dartId }
        assertEquals(90.0, checks.getValue("right-angle").openingAngleDegrees!!, 1e-9)
        assertEquals(null, checks.getValue("zero-leg").openingAngleDegrees)
    }

    @Test
    fun dartDiagnosticsRejectNonFiniteCoordinates() {
        val piece = rectanglePiece("front", 100.0, 60.0).copy(
            darts = listOf(
                PatternDart(
                    id = "invalid",
                    apex = PatternPointCm(Double.NaN, 1.0),
                    legStart = PatternPointCm(0.0, 0.0),
                    legEnd = PatternPointCm(1.0, 0.0)
                )
            )
        )
        val document = TailorPatternDocument(
            id = "invalid-dart",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )

        try {
            PatternGeometryMetrics.dartGeometryChecks(document)
            throw AssertionError("Expected non-finite dart coordinates to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("محدود"))
        }
    }

    @Test
    fun dartDiagnosticsRejectOverflowingMeasurements() {
        val piece = rectanglePiece("front", 100.0, 60.0).copy(
            darts = listOf(
                PatternDart(
                    id = "overflow",
                    apex = PatternPointCm(Double.MAX_VALUE, 0.0),
                    legStart = PatternPointCm(-Double.MAX_VALUE, 0.0),
                    legEnd = PatternPointCm(0.0, 1.0)
                )
            )
        )
        val document = TailorPatternDocument(
            id = "overflowing-dart",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )

        try {
            PatternGeometryMetrics.dartGeometryChecks(document)
            throw AssertionError("Expected overflowing dart dimensions to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("محدوده"))
        }
    }

    @Test
    fun pointToPolylineDistanceUsesClosestPointOnEverySegment() {
        val line = PatternInternalLine(
            id = "angled",
            points = listOf(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(10.0, 0.0),
                PatternPointCm(10.0, 10.0)
            )
        )

        assertEquals(3.0, PatternGeometryMetrics.pointToPolylineDistanceCm(
            PatternPointCm(5.0, 3.0), line
        ), 1e-9)
        assertEquals(2.0, PatternGeometryMetrics.pointToPolylineDistanceCm(
            PatternPointCm(12.0, 8.0), line
        ), 1e-9)
        assertEquals(5.0, PatternGeometryMetrics.pointToPolylineDistanceCm(
            PatternPointCm(-3.0, 4.0), line
        ), 1e-9)
    }

    @Test
    fun pointToPolylineDistanceAvoidsSquaringLargeFiniteSegments() {
        val line = PatternInternalLine(
            id = "large-but-finite",
            points = listOf(PatternPointCm(0.0, 0.0), PatternPointCm(1e200, 0.0))
        )

        assertEquals(3.0, PatternGeometryMetrics.pointToPolylineDistanceCm(
            PatternPointCm(5e199, 3.0), line
        ), 1e-9)
    }

    @Test
    fun pointToPolylineDistanceHandlesZeroLengthSegments() {
        val line = PatternInternalLine(
            id = "repeated",
            points = listOf(
                PatternPointCm(2.0, 2.0),
                PatternPointCm(2.0, 2.0),
                PatternPointCm(8.0, 2.0)
            )
        )

        assertEquals(3.0, PatternGeometryMetrics.pointToPolylineDistanceCm(
            PatternPointCm(5.0, 5.0), line
        ), 1e-9)
    }

    @Test
    fun pointToPolylineDistanceRejectsNonFiniteGeometry() {
        val line = PatternInternalLine(
            id = "invalid",
            points = listOf(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(Double.POSITIVE_INFINITY, 1.0)
            )
        )
        val error = runCatching {
            PatternGeometryMetrics.pointToPolylineDistanceCm(PatternPointCm(0.0, 0.0), line)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun dartAttachmentDiagnosticReportsTheCurrentTwoMillimetreOffset() {
        val waistline = PatternInternalLine(
            id = "front-waistline",
            points = listOf(PatternPointCm(0.0, 10.0), PatternPointCm(20.0, 10.0))
        )
        val piece = rectanglePiece("front", 30.0, 40.0).copy(
            darts = listOf(
                PatternDart(
                    id = "front-waist-dart",
                    apex = PatternPointCm(8.0, 5.0),
                    legStart = PatternPointCm(4.0, 9.8),
                    legEnd = PatternPointCm(8.0, 9.8),
                    attachmentLineId = waistline.id
                )
            ),
            internalLines = listOf(waistline)
        )
        val document = TailorPatternDocument(
            id = "dart-attachment",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )

        assertTrue(document.validate().isEmpty())
        val check = PatternGeometryMetrics.dartAttachmentChecks(document).single()
        assertTrue(check.lineFound)
        assertEquals(waistline.id, check.attachmentLineId)
        assertEquals(0.2, check.legStartDistanceCm!!, 1e-9)
        assertEquals(0.2, check.legEndDistanceCm!!, 1e-9)
    }

    @Test
    fun dartAttachmentRejectsMissingConstructionLineReference() {
        val piece = rectanglePiece("front", 30.0, 40.0).copy(
            darts = listOf(
                PatternDart(
                    id = "orphan-dart",
                    apex = PatternPointCm(8.0, 5.0),
                    legStart = PatternPointCm(4.0, 10.0),
                    legEnd = PatternPointCm(8.0, 10.0),
                    attachmentLineId = "missing-waistline"
                )
            )
        )
        val document = TailorPatternDocument(
            id = "orphan-dart",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )

        assertTrue(document.validate().any { it.contains("خط اتصال پنس") })
        val check = PatternGeometryMetrics.dartAttachmentChecks(document).single()
        assertFalse(check.lineFound)
        assertEquals(null, check.legStartDistanceCm)
        assertEquals(null, check.legEndDistanceCm)
    }

    @Test
    fun rectanglePerimeterIsCalculatedInCentimetres() {
        assertEquals(320.0, PatternGeometryMetrics.piecePerimeterCm(rectanglePiece("a", 100.0, 60.0)), 0.001)
    }

    @Test
    fun edgeMetricsAndArcLengthSamplerUseTheSameCubicApproximation() {
        val edge = PatternEdge(
            id = "curved-edge",
            segments = listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(0.0, 100.0),
                    PatternPointCm(100.0, 100.0),
                    PatternPointCm(100.0, 0.0)
                )
            )
        )
        val measured = PatternGeometryMetrics.edgeLengthCm(edge)
        val sampled = PatternCurveSampler.sampleAtOffset(edge, 0.0).totalLengthCm
        assertEquals(measured, sampled, 1e-9)
    }

    @Test
    fun explicitArcLengthMetricReturnsConvergenceAndErrorForCurvedEdge() {
        val edge = PatternEdge("reference-curve", listOf(
            PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0, 8.0),
                PatternPointCm(7.0, -3.0),
                PatternPointCm(10.0, 4.0)
            )
        ))

        val measured = PatternGeometryMetrics.edgeArcLengthMeasurementCm(
            edge, absoluteToleranceCm = 1e-9, maxDepth = 24
        )

        assertTrue(measured.converged)
        assertEquals(13.253305796557574, measured.lengthCm, 1e-9)
        assertTrue(measured.estimatedAbsoluteErrorCm <= 1e-9)
        assertTrue(measured.functionEvaluations > 0)
    }

    @Test
    fun edgeMetricsAndSamplerAgreeAcrossMultipleSegments() {
        val edge = PatternEdge(
            id = "mixed-edge",
            segments = listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(3.0, 0.0)),
                PatternSegment.CubicBezier(
                    PatternPointCm(3.0, 0.0),
                    PatternPointCm(3.0, 4.0),
                    PatternPointCm(7.0, 4.0),
                    PatternPointCm(7.0, 0.0)
                )
            )
        )
        val measured = PatternGeometryMetrics.edgeLengthCm(edge)
        val sampled = PatternCurveSampler.sampleAtOffset(edge, 0.0).totalLengthCm
        assertEquals(measured, sampled, 1e-9)
    }

    @Test
    fun cubicEdgeBoundsAndShapeMetricsCaptureCapRiseAndCurvature() {
        val edge = PatternEdge(
            id = "sleeve-half",
            segments = listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 12.0),
                    PatternPointCm(1.0, 4.0),
                    PatternPointCm(8.0, 0.0),
                    PatternPointCm(10.0, 2.0)
                )
            )
        )
        val bounds = PatternGeometryMetrics.edgeBoundsCm(edge)!!
        val shape = PatternGeometryMetrics.edgeGeometryCheck(edge)!!
        assertEquals(10.0, bounds.widthCm, 1e-9)
        assertTrue(bounds.heightCm > 10.0)
        assertEquals(bounds.heightCm, shape.verticalSpanCm, 1e-9)
        assertEquals(bounds.widthCm, shape.horizontalSpanCm, 1e-9)
        assertTrue(shape.arcLengthCm > shape.chordLengthCm)
        assertTrue(shape.arcToChordExcessCm > 0.0)
    }


    @Test
    fun cubicShapeAnalysisFindsAnalyticInflectionAndStationaryParameters() {
        // x(t)=t, y(t)=t^3-1.5t^2+0.5t has an inflection at t=0.5.
        val inflected = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 1.0 / 6.0),
            PatternPointCm(2.0 / 3.0, -1.0 / 6.0),
            PatternPointCm(1.0, 0.0)
        )
        val inflectionCheck = PatternGeometryMetrics.cubicCurveShapeCheck(inflected)
        assertEquals(1, inflectionCheck.inflectionParameters.size)
        assertEquals(0.5, inflectionCheck.inflectionParameters.single(), 1e-9)
        assertTrue(inflectionCheck.stationaryParameters.isEmpty())

        // Both first derivatives vanish at t=0.5: x=(t-0.5)^2, y=(t-0.5)^3.
        val stationary = PatternSegment.CubicBezier(
            PatternPointCm(0.25, -0.125),
            PatternPointCm(-1.0 / 12.0, 0.125),
            PatternPointCm(-1.0 / 12.0, -0.125),
            PatternPointCm(0.25, 0.125)
        )
        val stationaryCheck = PatternGeometryMetrics.cubicCurveShapeCheck(stationary)
        assertTrue(stationaryCheck.stationaryParameters.isNotEmpty())
    }

    @Test
    fun cubicShapeAnalysisRejectsNonFiniteControlPoints() {
        val invalid = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(Double.NaN, 1.0),
            PatternPointCm(2.0, 1.0),
            PatternPointCm(3.0, 0.0)
        )
        try {
            PatternGeometryMetrics.cubicCurveShapeCheck(invalid)
            throw AssertionError("Expected invalid curve coordinates to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("معتبر"))
        }
    }

    @Test
    fun emptyEdgeHasNoShapeDiagnostic() {
        assertEquals(null, PatternGeometryMetrics.edgeBoundsCm(PatternEdge("empty", emptyList())))
        assertEquals(null, PatternGeometryMetrics.edgeGeometryCheck(PatternEdge("empty", emptyList())))
        assertEquals(null, PatternGeometryMetrics.edgeVerticalSpanCm(PatternEdge("empty", emptyList())))
    }

    @Test
    fun rectangleAreaAndBoundsAreCalculated() {
        val piece = rectanglePiece("a", 100.0, 60.0)
        assertEquals(6000.0, PatternGeometryMetrics.pieceSignedAreaCm2(piece), 0.001)
        val bounds = PatternGeometryMetrics.pieceBoundsCm(piece)!!
        assertEquals(100.0, bounds.widthCm, 0.001)
        assertEquals(60.0, bounds.heightCm, 0.001)
    }

    @Test
    fun reversedBoundaryHasNegativeSignedArea() {
        val piece = rectanglePiece("a", 100.0, 60.0)
        val reversed = piece.copy(edges = piece.edges.reversed().map { edge ->
            edge.copy(segments = edge.segments.map { segment ->
                PatternSegment.Line(segment.end, segment.start)
            })
        })
        assertTrue(PatternGeometryMetrics.pieceSignedAreaCm2(piece) > 0.0)
        assertTrue(PatternGeometryMetrics.pieceSignedAreaCm2(reversed) < 0.0)
    }

    @Test
    fun cubicBezierLengthIsLongerThanItsChord() {
        val curve = PatternEdge(
            id = "curve",
            segments = listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(0.0, 100.0),
                    PatternPointCm(100.0, 100.0),
                    PatternPointCm(100.0, 0.0)
                )
            )
        )
        val length = PatternGeometryMetrics.edgeLengthCm(curve)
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
        assertEquals(10.0, check.differenceCm, 0.001)
        assertFalse(check.withinTolerance)
        assertEquals(100.0, PatternGeometryMetrics.edgeLengthCm(first.edges.first()), 0.001)
    }

    @Test
    fun pairedSeamArcCheckUsesAdaptiveCurveLengthInsteadOfPolylineApproximation() {
        val curved = PatternPieceGeometry(
            id = "curved-front",
            title = "جلو",
            label = PatternLabel("جلو", 1),
            edges = listOf(
                PatternEdge(
                    "curve",
                    listOf(
                        PatternSegment.CubicBezier(
                            PatternPointCm(0.0, 0.0),
                            PatternPointCm(0.0, 100.0),
                            PatternPointCm(100.0, 100.0),
                            PatternPointCm(100.0, 0.0)
                        )
                    )
                )
            )
        )
        val straight = PatternPieceGeometry(
            id = "straight-back",
            title = "پشت",
            label = PatternLabel("پشت", 1),
            edges = listOf(
                PatternEdge(
                    "line",
                    listOf(
                        PatternSegment.Line(
                            PatternPointCm(0.0, 0.0),
                            PatternPointCm(100.0, 0.0)
                        )
                    )
                )
            )
        )
        val document = TailorPatternDocument(
            id = "adaptive-seam-check",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(curved, straight),
            seamPairs = listOf(
                PatternSeamPair("curve-vs-line", "curved-front", "curve", "straight-back", "line")
            )
        )

        val check = PatternGeometryMetrics.checkPairedSeamArcLengths(
            document, toleranceCm = 0.01
        ).single()

        assertEquals(200.0, check.firstLengthCm, 1e-5)
        assertEquals(100.0, check.secondLengthCm, 1e-9)
        assertEquals(100.0, check.differenceCm, 1e-5)
        assertFalse(check.withinTolerance)
    }

    @Test
    fun pairedSeamCheckRejectsMissingPieceAndEdgeReferences() {
        val front = rectanglePiece("front", 100.0, 60.0)
        val back = rectanglePiece("back", 100.0, 60.0)
        val document = TailorPatternDocument(
            id = "broken-paired-seam",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(front, back),
            seamPairs = listOf(PatternSeamPair("broken", "front", "missing-edge", "back", "e1"))
        )

        val edgeFailure = runCatching {
            PatternGeometryMetrics.checkPairedSeamLengths(document)
        }.exceptionOrNull()
        assertTrue(edgeFailure is IllegalArgumentException)
        assertTrue(edgeFailure!!.message!!.contains("لبه مرجع"))

        val pieceFailure = runCatching {
            PatternGeometryMetrics.checkPairedSeamLengths(
                document.copy(
                    seamPairs = listOf(PatternSeamPair("broken", "missing-piece", "e1", "back", "e1"))
                )
            )
        }.exceptionOrNull()
        assertTrue(pieceFailure is IllegalArgumentException)
        assertTrue(pieceFailure!!.message!!.contains("قطعه مرجع"))
    }

    @Test
    fun seamWithinTolerancePasses() {
        val first = rectanglePiece("front", 100.0, 60.0)
        val second = rectanglePiece("back", 100.2, 60.0)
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
    fun sleeveCapArcJoinUsesAdaptiveLengthForMultiEdgeArmholePath() {
        fun piece(id: String, edge: PatternEdge) = PatternPieceGeometry(
            id = id,
            title = id,
            edges = listOf(edge),
            label = PatternLabel(id, 1)
        )
        val front = piece(
            "front",
            PatternEdge(
                "front-armhole",
                listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(50.0, 0.0)))
            )
        )
        val back = piece(
            "back",
            PatternEdge(
                "back-armhole",
                listOf(PatternSegment.Line(PatternPointCm(-50.0, 20.0), PatternPointCm(0.0, 20.0)))
            )
        )
        val sleeve = piece(
            "sleeve",
            PatternEdge(
                "sleeve-cap",
                listOf(
                    PatternSegment.CubicBezier(
                        PatternPointCm(0.0, 0.0),
                        PatternPointCm(0.0, 100.0),
                        PatternPointCm(100.0, 100.0),
                        PatternPointCm(100.0, 0.0)
                    )
                )
            )
        )
        val document = TailorPatternDocument(
            id = "adaptive-sleeve-join",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(front, back, sleeve),
            seamJoins = listOf(
                PatternSeamJoin(
                    id = "cap-to-armhole",
                    firstPath = PatternSeamPath(
                        listOf(
                            PatternSeamEdgeRef("front", "front-armhole"),
                            PatternSeamEdgeRef("back", "back-armhole")
                        )
                    ),
                    secondPath = PatternSeamPath(
                        listOf(PatternSeamEdgeRef("sleeve", "sleeve-cap"))
                    ),
                    expectedEaseCm = 100.0
                )
            )
        )

        val check = PatternGeometryMetrics.checkSeamJoinArcLengths(
            document, toleranceCm = 0.01
        ).single()

        assertEquals(100.0, check.firstPathLengthCm, 1e-9)
        assertEquals(200.0, check.secondPathLengthCm, 1e-5)
        assertEquals(100.0, check.actualEaseCm, 1e-5)
        assertEquals(100.0, check.expectedEaseCm, 1e-9)
        assertTrue(check.withinTolerance)
    }

    @Test
    fun adaptiveSeamJoinRejectsDisconnectedConsecutiveEdges() {
        val first = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge(
                    "front-edge",
                    listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)))
                ),
                PatternEdge(
                    "back-edge",
                    listOf(PatternSegment.Line(PatternPointCm(10.1, 0.0), PatternPointCm(20.0, 0.0)))
                )
            ),
            label = PatternLabel("جلو", 1)
        )
        val other = rectanglePiece("other", 10.0, 10.0)
        val document = TailorPatternDocument(
            id = "disconnected-seam-path",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(first, other),
            seamJoins = listOf(
                PatternSeamJoin(
                    "broken-path",
                    PatternSeamPath(
                        listOf(
                            PatternSeamEdgeRef("front", "front-edge"),
                            PatternSeamEdgeRef("front", "back-edge")
                        )
                    ),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("other", "e1"))),
                    expectedEaseCm = 0.0
                )
            )
        )

        val failure = runCatching {
            PatternGeometryMetrics.checkSeamJoinArcLengths(document)
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("متصل نیستند"))
    }

    @Test
    fun adaptiveSeamJoinSupportsReversedEdgeTraversalWithinPiece() {
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge(
                    "first",
                    listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)))
                ),
                PatternEdge(
                    "second",
                    listOf(PatternSegment.Line(PatternPointCm(20.0, 0.0), PatternPointCm(10.0, 0.0)))
                )
            ),
            label = PatternLabel("جلو", 1)
        )
        val other = rectanglePiece("other", 10.0, 10.0)
        val document = TailorPatternDocument(
            id = "reversed-seam-path",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece, other),
            seamJoins = listOf(
                PatternSeamJoin(
                    "reversed-path",
                    PatternSeamPath(
                        listOf(
                            PatternSeamEdgeRef("front", "first"),
                            PatternSeamEdgeRef("front", "second", reversed = true)
                        )
                    ),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("other", "e1"))),
                    expectedEaseCm = -10.0
                )
            )
        )

        val check = PatternGeometryMetrics.checkSeamJoinArcLengths(document).single()
        assertEquals(20.0, check.firstPathLengthCm, 1e-9)
        assertTrue(check.withinTolerance)
    }

    @Test
    fun assembledSeamPathTransformsPointsAndChecksCrossPieceContinuity() {
        val first = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(PatternEdge(
                "armhole",
                listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)))
            )),
            label = PatternLabel("جلو")
        )
        val second = PatternPieceGeometry(
            id = "back",
            title = "پشت",
            edges = listOf(PatternEdge(
                "armhole",
                listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 10.0)))
            )),
            label = PatternLabel("پشت")
        )
        val document = TailorPatternDocument(
            id = "assembled-path", garmentId = "test", designVersion = "1", revision = 1,
            pieces = listOf(first, second)
        )
        val path = PatternSeamPath(listOf(
            PatternSeamEdgeRef("front", "armhole"),
            PatternSeamEdgeRef("back", "armhole")
        ))
        val transforms = mapOf(
            "front" to PatternRigidTransform2D(),
            "back" to PatternRigidTransform2D(
                rotationRadians = Math.PI / 2.0,
                translateXcm = 10.0,
                translateYcm = 0.0
            )
        )

        val sample = PatternGeometryMetrics.sampleSeamPathInAssembly(
            document, path, transforms, distanceCm = 15.0
        )

        assertEquals("back", sample.localSample.pieceId)
        assertEquals(5.0, sample.point.x, 1e-9)
        assertEquals(0.0, sample.point.y, 1e-9)
        assertEquals(-1.0, sample.tangentX, 1e-9)
        assertEquals(0.0, sample.tangentY, 1e-9)

        val disconnected = transforms + ("back" to PatternRigidTransform2D(translateXcm = 20.0))
        val failure = runCatching {
            PatternGeometryMetrics.sampleSeamPathInAssembly(document, path, disconnected, 15.0)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("در دستگاه مونتاژ به هم متصل نیستند"))
    }

    @Test
    fun assembledSeamPathRejectsDiscontinuousSegmentsInsideOneEdge() {
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(PatternEdge(
                "armhole",
                listOf(
                    PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(5.0, 0.0)),
                    PatternSegment.Line(PatternPointCm(6.0, 0.0), PatternPointCm(10.0, 0.0))
                )
            )),
            label = PatternLabel("جلو")
        )
        val document = TailorPatternDocument(
            id = "discontinuous-assembled-edge",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )
        val failure = runCatching {
            PatternGeometryMetrics.sampleSeamPathInAssembly(
                document,
                PatternSeamPath(listOf(PatternSeamEdgeRef("front", "armhole"))),
                mapOf("front" to PatternRigidTransform2D()),
                distanceCm = 2.0
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("قطعات داخلی لبه مسیر پیوسته نیستند"))
    }

    @Test
    fun assembledSeamPathRequiresPlacementForEveryPiece() {
        val piece = rectanglePiece("piece", 10.0, 10.0)
        val document = TailorPatternDocument(
            id = "missing-placement", garmentId = "test", designVersion = "1", revision = 1,
            pieces = listOf(piece)
        )
        val failure = runCatching {
            PatternGeometryMetrics.sampleSeamPathInAssembly(
                document,
                PatternSeamPath(listOf(PatternSeamEdgeRef("piece", "e1"))),
                emptyMap(),
                distanceCm = 2.0
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("تبدیل صلب قطعه مسیر مشخص نشده است"))
    }

    @Test
    fun rigidTransformPreservesDistancesAndRoundTripsPointsAndVectors() {
        val transform = PatternRigidTransform2D(
            rotationRadians = Math.PI / 2.0,
            translateXcm = 12.0,
            translateYcm = -7.0
        )
        val first = PatternPointCm(2.0, 3.0)
        val second = PatternPointCm(7.0, 3.0)
        val transformedFirst = transform.transformPoint(first)
        val transformedSecond = transform.transformPoint(second)

        assertEquals(first.distanceTo(second), transformedFirst.distanceTo(transformedSecond), 1e-9)
        assertEquals(9.0, transformedFirst.x, 1e-9)
        assertEquals(-5.0, transformedFirst.y, 1e-9)

        val vector = transform.transformVector(1.0, 0.0)
        assertEquals(0.0, vector.first, 1e-9)
        assertEquals(1.0, vector.second, 1e-9)

        val restored = transform.inverse().transformPoint(transformedFirst)
        assertEquals(first.x, restored.x, 1e-9)
        assertEquals(first.y, restored.y, 1e-9)
        val restoredVector = transform.inverse().transformVector(vector.first, vector.second)
        assertEquals(1.0, restoredVector.first, 1e-9)
        assertEquals(0.0, restoredVector.second, 1e-9)
    }

    @Test
    fun rigidTransformCanAdvanceAroundAFixedAssemblyPivot() {
        val initial = PatternRigidTransform2D(
            rotationRadians = 0.0,
            translateXcm = 10.0,
            translateYcm = 0.0
        )
        val pivot = PatternPointCm(0.0, 0.0)
        val localPoint = PatternPointCm(2.0, 0.0)
        val before = initial.transformPoint(localPoint)

        val advanced = initial.rotatedAround(pivot, Math.PI / 2.0)
        val after = advanced.transformPoint(localPoint)
        val fixedPivotBefore = initial.transformPoint(PatternPointCm(-10.0, 0.0))
        val fixedPivotAfter = advanced.transformPoint(PatternPointCm(-10.0, 0.0))

        assertEquals(0.0, fixedPivotBefore.x, 1e-9)
        assertEquals(0.0, fixedPivotBefore.y, 1e-9)
        assertEquals(fixedPivotBefore.x, fixedPivotAfter.x, 1e-9)
        assertEquals(fixedPivotBefore.y, fixedPivotAfter.y, 1e-9)
        assertEquals(before.distanceTo(pivot), after.distanceTo(pivot), 1e-9)
        assertEquals(0.0, after.x, 1e-9)
        assertEquals(12.0, after.y, 1e-9)
    }

    @Test
    fun rigidTransformRotatesAroundNonOriginAssemblyPivot() {
        val initial = PatternRigidTransform2D(
            rotationRadians = 0.0,
            translateXcm = 8.0,
            translateYcm = 5.0
        )
        val pivot = PatternPointCm(3.0, 5.0)
        val localPoint = PatternPointCm(2.0, 0.0)
        val before = initial.transformPoint(localPoint)
        val advanced = initial.rotatedAround(pivot, Math.PI / 2.0)
        val after = advanced.transformPoint(localPoint)

        assertEquals(3.0, after.x, 1e-9)
        assertEquals(12.0, after.y, 1e-9)
        assertEquals(before.distanceTo(pivot), after.distanceTo(pivot), 1e-9)
        assertEquals(Math.PI / 2.0, advanced.rotationRadians, 1e-9)
    }

    @Test
    fun assembledSeamPathPreservesReversedTraversalTangent() {
        val piece = PatternPieceGeometry(
            id = "body",
            title = "بالاتنه",
            edges = listOf(
                PatternEdge("front", listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)
                ))),
                PatternEdge("back", listOf(PatternSegment.Line(
                    PatternPointCm(10.0, 10.0), PatternPointCm(10.0, 0.0)
                )))
            ),
            label = PatternLabel("بالاتنه")
        )
        val document = TailorPatternDocument(
            id = "reversed-assembly-path", garmentId = "test", designVersion = "1", revision = 1,
            pieces = listOf(piece)
        )
        val path = PatternSeamPath(listOf(
            PatternSeamEdgeRef("body", "front"),
            PatternSeamEdgeRef("body", "back", reversed = true)
        ))
        val sample = PatternGeometryMetrics.sampleSeamPathInAssembly(
            document, path, mapOf("body" to PatternRigidTransform2D()), distanceCm = 15.0
        )

        assertEquals(10.0, sample.point.x, 1e-9)
        assertEquals(5.0, sample.point.y, 1e-9)
        assertEquals(0.0, sample.tangentX, 1e-9)
        assertEquals(1.0, sample.tangentY, 1e-9)
    }

    @Test
    fun rigidTransformKeepsLocalSleevePinFixedDuringRotation() {
        val transform = PatternRigidTransform2D(
            rotationRadians = 0.0,
            translateXcm = 10.0,
            translateYcm = 4.0
        )
        val localPin = PatternPointCm(2.0, 3.0)
        val fixedPin = PatternPointCm(12.0, 7.0)
        val before = transform.transformPoint(localPin)
        assertEquals(fixedPin.x, before.x, 1e-9)
        assertEquals(fixedPin.y, before.y, 1e-9)

        val advanced = transform.rotatedAroundLocalPin(
            localPin, fixedPin, Math.PI / 2.0
        )
        val after = advanced.transformPoint(localPin)
        assertEquals(fixedPin.x, after.x, 1e-9)
        assertEquals(fixedPin.y, after.y, 1e-9)

        val otherLocalPoint = PatternPointCm(5.0, 3.0)
        val beforeOther = transform.transformPoint(otherLocalPoint)
        val afterOther = advanced.transformPoint(otherLocalPoint)
        assertEquals(beforeOther.distanceTo(fixedPin), afterOther.distanceTo(fixedPin), 1e-9)
        assertEquals(12.0, afterOther.x, 1e-9)
        assertEquals(10.0, afterOther.y, 1e-9)
    }

    @Test
    fun rigidTransformRejectsLocalPinThatIsNotAtFixedAssemblyPin() {
        val transform = PatternRigidTransform2D(translateXcm = 5.0, translateYcm = 0.0)
        val failure = runCatching {
            transform.rotatedAroundLocalPin(
                localPin = PatternPointCm(0.0, 0.0),
                fixedPinInAssembly = PatternPointCm(6.0, 0.0),
                deltaRadians = 0.1
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("روی پین ثابت"))
    }

    @Test
    fun rigidTransformRejectsNonFiniteParameters() {
        val invalid = runCatching {
            PatternRigidTransform2D(rotationRadians = Double.NaN)
        }
        assertTrue(invalid.isFailure)
    }

    @Test
    fun seamPathSamplingUsesCumulativeDistanceAndReversedTangent() {
        val piece = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(
                PatternEdge(
                    "horizontal",
                    listOf(PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0)))
                ),
                PatternEdge(
                    "vertical",
                    listOf(PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(10.0, 0.0)))
                )
            ),
            label = PatternLabel("جلو", 1)
        )
        val document = TailorPatternDocument(
            id = "path-sampling",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece)
        )
        val path = PatternSeamPath(
            listOf(
                PatternSeamEdgeRef("front", "horizontal"),
                PatternSeamEdgeRef("front", "vertical", reversed = true)
            )
        )

        val sample = PatternGeometryMetrics.sampleSeamPathAtDistance(
            document, path, distanceCm = 15.0
        )

        assertEquals("vertical", sample.edgeId)
        assertEquals(10.0, sample.point.x, 1e-9)
        assertEquals(5.0, sample.point.y, 1e-9)
        assertEquals(0.0, sample.tangentX, 1e-9)
        assertEquals(1.0, sample.tangentY, 1e-9)
        assertEquals(5.0, sample.distanceFromEdgeStartCm, 1e-9)
    }

    @Test
    fun adaptiveSeamJoinRejectsUnconvergedCurveMeasurement() {
        val curved = PatternPieceGeometry(
            id = "sleeve",
            title = "آستین",
            edges = listOf(
                PatternEdge(
                    "cap",
                    listOf(
                        PatternSegment.CubicBezier(
                            PatternPointCm(0.0, 0.0),
                            PatternPointCm(0.0, 100.0),
                            PatternPointCm(100.0, 100.0),
                            PatternPointCm(100.0, 0.0)
                        )
                    )
                )
            ),
            label = PatternLabel("آستین", 1)
        )
        val straight = rectanglePiece("body", 100.0, 60.0)
        val document = TailorPatternDocument(
            id = "unconverged-join",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(curved, straight),
            seamJoins = listOf(
                PatternSeamJoin(
                    "cap-to-body",
                    PatternSeamPath(listOf(PatternSeamEdgeRef("body", "e1"))),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "cap"))),
                    expectedEaseCm = 0.0
                )
            )
        )

        val failure = runCatching {
            PatternGeometryMetrics.checkSeamJoinArcLengths(
                document,
                absoluteToleranceCm = 1e-30,
                maxDepth = 0
            )
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("همگرا نشد"))
    }

    @Test
    fun adaptiveSeamJoinRejectsEmptyPath() {
        val piece = rectanglePiece("piece", 100.0, 60.0)
        val document = TailorPatternDocument(
            id = "empty-join-path",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(piece),
            seamJoins = listOf(
                PatternSeamJoin(
                    "empty",
                    PatternSeamPath(emptyList()),
                    PatternSeamPath(listOf(PatternSeamEdgeRef("piece", "e1")))
                )
            )
        )

        val failure = runCatching {
            PatternGeometryMetrics.checkSeamJoinArcLengths(document)
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("خالی است"))
    }

    @Test
    fun sleeveCapJoinChecksExplicitEaseAgainstFrontAndBackArmholes() {
        val front = rectanglePiece("front", 50.0, 60.0)
        val back = rectanglePiece("back", 50.0, 60.0)
        val sleeve = rectanglePiece("sleeve", 102.0, 60.0)
        val document = TailorPatternDocument(
            id = "sleeve-join",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(front, back, sleeve),
            seamJoins = listOf(
                PatternSeamJoin(
                    id = "sleeve-cap-to-armhole",
                    firstPath = PatternSeamPath(listOf(
                        PatternSeamEdgeRef("front", "e1"),
                        PatternSeamEdgeRef("back", "e1")
                    )),
                    secondPath = PatternSeamPath(listOf(
                        PatternSeamEdgeRef("sleeve", "e1")
                    )),
                    expectedEaseCm = 2.0
                )
            )
        )
        val check = PatternGeometryMetrics.checkSeamJoins(document).single()
        assertEquals(100.0, check.firstPathLengthCm, 0.001)
        assertEquals(102.0, check.secondPathLengthCm, 0.001)
        assertEquals(2.0, check.actualEaseCm, 0.001)
        assertTrue(check.withinTolerance)
    }

    @Test
    fun seamJoinCheckRejectsMissingPieceOrEdgeReferencesInsteadOfCountingZeroLength() {
        val front = rectanglePiece("front", 50.0, 60.0)
        val sleeve = rectanglePiece("sleeve", 52.0, 60.0)
        val missingEdgeDocument = TailorPatternDocument(
            id = "missing-seam-edge", garmentId = "test", designVersion = "1", revision = 1,
            pieces = listOf(front, sleeve),
            seamJoins = listOf(PatternSeamJoin(
                id = "invalid-join",
                firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "does-not-exist"))),
                secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "e1"))),
                expectedEaseCm = 2.0
            ))
        )
        val edgeFailure = runCatching { PatternGeometryMetrics.checkSeamJoins(missingEdgeDocument) }.exceptionOrNull()
        assertTrue(edgeFailure is IllegalArgumentException)
        assertTrue(edgeFailure!!.message!!.contains("لبه مرجع"))

        val missingPieceDocument = missingEdgeDocument.copy(
            seamJoins = listOf(PatternSeamJoin(
                id = "invalid-piece-join",
                firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("unknown-piece", "e1"))),
                secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("sleeve", "e1"))),
                expectedEaseCm = 2.0
            ))
        )
        val pieceFailure = runCatching { PatternGeometryMetrics.checkSeamJoins(missingPieceDocument) }.exceptionOrNull()
        assertTrue(pieceFailure is IllegalArgumentException)
        assertTrue(pieceFailure!!.message!!.contains("قطعه مرجع"))
    }
    @Test
    fun emptyAndDegenerateEdgesKeepZeroLengthMetric() {
        assertEquals(0.0, PatternGeometryMetrics.edgeLengthCm(PatternEdge("empty", emptyList())), 0.0)
        val point = PatternPointCm(2.0, 3.0)
        val degenerate = PatternEdge(
            "point",
            listOf(PatternSegment.CubicBezier(point, point, point, point))
        )
        assertEquals(0.0, PatternGeometryMetrics.edgeLengthCm(degenerate), 0.0)
    }

    @Test
    fun emptyPieceHasNoBoundsAndZeroArea() {
        val empty = PatternPieceGeometry("empty", "empty", emptyList(), label = PatternLabel("empty"))
        assertEquals(null, PatternGeometryMetrics.pieceBoundsCm(empty))
        assertEquals(0.0, PatternGeometryMetrics.pieceSignedAreaCm2(empty), 0.0)
    }

    @Test
    fun assembledSeamSamplingIsInvariantUnderGlobalRigidFrameChange() {
        val front = PatternPieceGeometry(
            id = "front",
            title = "جلو",
            edges = listOf(PatternEdge("armhole", listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(10.0, 0.0))
            ))),
            label = PatternLabel("جلو")
        )
        val sleeve = PatternPieceGeometry(
            id = "sleeve",
            title = "آستین",
            edges = listOf(PatternEdge("cap", listOf(
                PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(0.0, 10.0))
            ))),
            label = PatternLabel("آستین")
        )
        val document = TailorPatternDocument(
            id = "assembly-frame-invariance",
            garmentId = "test",
            designVersion = "1",
            revision = 1,
            pieces = listOf(front, sleeve)
        )
        val path = PatternSeamPath(listOf(
            PatternSeamEdgeRef("front", "armhole"),
            PatternSeamEdgeRef("sleeve", "cap")
        ))
        val placements = mapOf(
            "front" to PatternRigidTransform2D(),
            "sleeve" to PatternRigidTransform2D(
                rotationRadians = Math.PI / 2.0,
                translateXcm = 10.0,
                translateYcm = 0.0
            )
        )
        val baseline = PatternGeometryMetrics.sampleSeamPathInAssembly(
            document, path, placements, distanceCm = 15.0
        )

        // با تغییر دستگاه مونتاژ، جایگاه تمام قطعات باید با همان تبدیل سراسری ترکیب شود.
        val global = PatternRigidTransform2D(
            rotationRadians = 0.371,
            translateXcm = 123.4,
            translateYcm = -45.6
        )
        val globallyMovedPlacements = placements.mapValues { (_, placement) ->
            val movedOrigin = global.transformPoint(
                PatternPointCm(placement.translateXcm, placement.translateYcm)
            )
            PatternRigidTransform2D(
                rotationRadians = global.rotationRadians + placement.rotationRadians,
                translateXcm = movedOrigin.x,
                translateYcm = movedOrigin.y
            )
        }
        val moved = PatternGeometryMetrics.sampleSeamPathInAssembly(
            document, path, globallyMovedPlacements, distanceCm = 15.0
        )
        val expectedPoint = global.transformPoint(baseline.point)
        val expectedTangent = global.transformVector(baseline.tangentX, baseline.tangentY)

        assertEquals(expectedPoint.x, moved.point.x, 1e-8)
        assertEquals(expectedPoint.y, moved.point.y, 1e-8)
        assertEquals(expectedTangent.first, moved.tangentX, 1e-8)
        assertEquals(expectedTangent.second, moved.tangentY, 1e-8)
        assertEquals(baseline.localSample.distanceFromPathStartCm,
            moved.localSample.distanceFromPathStartCm, 1e-10)
    }

}
