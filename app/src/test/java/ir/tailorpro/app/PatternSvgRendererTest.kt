package ir.tailorpro.app

import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSvgRendererTest {
    private fun sampleDocument(): TailorPatternDocument {
        val points = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(100.0, 0.0),
            PatternPointCm(100.0, 60.0),
            PatternPointCm(0.0, 60.0)
        )
        val edges = points.indices.map { index ->
            PatternEdge(
                id = "edge-" + (index + 1),
                segments = listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size])),
                seamAllowanceCm = 10.0
            )
        }
        return TailorPatternDocument(
            id = "svg-test",
            garmentId = "sample-top",
            designVersion = "1.0",
            revision = 1,
            pieces = listOf(
                PatternPieceGeometry(
                    id = "front",
                    title = "Front",
                    edges = edges,
                    darts = listOf(
                        PatternDart(
                            "waist-dart",
                            PatternPointCm(50.0, 20.0),
                            PatternPointCm(45.0, 0.0),
                            PatternPointCm(55.0, 0.0)
                        )
                    ),
                    notches = listOf(PatternNotch("shoulder-match", "edge-1", 25.0)),
                    grainline = PatternGrainline(
                        PatternPointCm(50.0, 10.0),
                        PatternPointCm(50.0, 50.0)
                    ),
                    label = PatternLabel("Front & main")
                )
            )
        )
    }

    @Test
    fun svgUsesCentimetreDimensionsAndIncludesPatternMetadata() {
        val svg = PatternSvgRenderer.render(sampleDocument())
        assertTrue(svg.contains("width=\"102.000cm\" height=\"62.000cm\""))
        assertTrue(svg.contains("viewBox=\"0 0 102.000 62.000\""))
        assertTrue(svg.contains("units=cm"))
    }

    @Test
    fun svgIncludesEdgesDartsGrainlineAndEscapedLabels() {
        val svg = PatternSvgRenderer.render(sampleDocument())
        assertTrue(svg.contains("data-piece=\"front\" data-edge=\"edge-1\""))
        assertTrue(svg.contains("data-dart=\"waist-dart\""))
        assertTrue(svg.contains("data-grainline=\"front\""))
        assertTrue(svg.contains("Front &amp; main"))
    }

    @Test
    fun svgRendersMatchingNotchesAtTheirEdgeOffset() {
        val svg = PatternSvgRenderer.render(sampleDocument())
        assertTrue(svg.contains("data-notch=" + '"' + "shoulder-match" + '"' + " data-notch-edge=" + '"' + "edge-1" + '"' ))
        assertTrue(svg.contains("M 25.000 -0.300 L 25.000 0.300"))
    }

    @Test
    fun curvedEdgeNotchUsesTrueArcLengthRatherThanPolylineOffset() {
        val source = sampleDocument()
        val piece = source.pieces.single()
        val curved = PatternEdge(
            id = "edge-1",
            segments = listOf(
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, 0.0),
                    PatternPointCm(0.0, 100.0),
                    PatternPointCm(100.0, 100.0),
                    PatternPointCm(100.0, 0.0)
                )
            ),
            seamAllowanceCm = 1.0
        )
        val edges = listOf(
            curved,
            PatternEdge("edge-2", listOf(PatternSegment.Line(
                PatternPointCm(100.0, 0.0), PatternPointCm(100.0, 120.0)
            ))),
            PatternEdge("edge-3", listOf(PatternSegment.Line(
                PatternPointCm(100.0, 120.0), PatternPointCm(0.0, 120.0)
            ))),
            PatternEdge("edge-4", listOf(PatternSegment.Line(
                PatternPointCm(0.0, 120.0), PatternPointCm(0.0, 0.0)
            )))
        )
        val notchOffset = 45.0
        val changedPiece = piece.copy(
            edges = edges,
            notches = listOf(PatternNotch("curve-notch", "edge-1", notchOffset))
        )
        val document = source.copy(pieces = listOf(changedPiece))
        val exact = PatternCurveSampler.sampleAtArcLengthOffset(curved, notchOffset)
        val half = PatternSvgRenderer.NOTCH_LENGTH_CM / 2.0
        val nx = -exact.tangentY * half
        val ny = exact.tangentX * half
        fun fmt(value: Double) = String.format(java.util.Locale.US, "%.3f", value)
        val expected = "M ${fmt(exact.point.x - nx)} ${fmt(exact.point.y - ny)} " +
            "L ${fmt(exact.point.x + nx)} ${fmt(exact.point.y + ny)}"

        val svg = PatternSvgRenderer.render(document)
        assertTrue(svg.contains("data-notch=\"curve-notch\""))
        assertTrue(svg.contains(expected))
    }

    @Test
    fun labelsUseLocalCoordinatesAfterPieceTranslation() {
        val source = sampleDocument()
        val shifted = source.copy(pieces = source.pieces.map { piece ->
            piece.copy(edges = piece.edges.map { edge ->
                edge.copy(segments = edge.segments.map { segment ->
                    when (segment) {
                        is PatternSegment.Line -> PatternSegment.Line(
                            PatternPointCm(segment.start.x + 20.0, segment.start.y + 15.0),
                            PatternPointCm(segment.end.x + 20.0, segment.end.y + 15.0)
                        )
                        is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                            PatternPointCm(segment.start.x + 20.0, segment.start.y + 15.0),
                            PatternPointCm(segment.control1.x + 20.0, segment.control1.y + 15.0),
                            PatternPointCm(segment.control2.x + 20.0, segment.control2.y + 15.0),
                            PatternPointCm(segment.end.x + 20.0, segment.end.y + 15.0)
                        )
                    }
                })
            })
        })
        val svg = PatternSvgRenderer.render(shifted)
        assertTrue(svg.contains("<text x=\"20.200\" y=\"15.500\""))
        assertTrue(svg.contains("translate(-19.000 -14.000)"))
    }

    @Test
    fun multiplePiecesAreSeparatedHorizontallyInsteadOfOverlapping() {
        val single = sampleDocument()
        val secondPiece = single.pieces.single().copy(
            id = "back",
            title = "Back",
            label = PatternLabel("Back")
        )
        val svg = PatternSvgRenderer.render(single.copy(pieces = listOf(single.pieces.single(), secondPiece)))
        assertTrue(svg.contains("data-piece-layout=\"front\" transform=\"translate(1.000 1.000)\""))
        assertTrue(svg.contains("data-piece-layout=\"back\" transform=\"translate(104.000 1.000)\""))
        assertTrue(svg.contains("width=\"205.000cm\" height=\"62.000cm\""))
    }

    @Test
    fun svgRendersInternalCurvedPathsAndIncludesThemInDrawingBounds() {
        val source = sampleDocument()
        val piece = source.pieces.single().copy(
            internalPaths = listOf(
                PatternInternalPath(
                    id = "waist-curve-guide",
                    segments = listOf(
                        PatternSegment.CubicBezier(
                            PatternPointCm(110.0, 10.0),
                            PatternPointCm(115.0, 10.0),
                            PatternPointCm(125.0, 10.0),
                            PatternPointCm(130.0, 20.0)
                        ),
                        PatternSegment.Line(
                            PatternPointCm(130.0, 20.0),
                            PatternPointCm(135.0, 25.0)
                        )
                    )
                )
            )
        )
        val svg = PatternSvgRenderer.render(source.copy(pieces = listOf(piece)))

        assertTrue(svg.contains("width=\\\"137.000cm\\\""))
        assertTrue(svg.contains("data-internal-path=\\\"waist-curve-guide\\\""))
        assertTrue(svg.contains(
            "C 115.000 10.000 125.000 10.000 130.000 20.000 L 135.000 25.000"
        ))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPatternCannotBeRendered() {
        PatternSvgRenderer.render(sampleDocument().copy(revision = 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeMarginIsRejected() {
        PatternSvgRenderer.render(sampleDocument(), marginCm = -1.0)
    }
}
