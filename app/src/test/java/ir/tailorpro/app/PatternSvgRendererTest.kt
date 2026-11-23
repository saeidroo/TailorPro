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

    @Test(expected = IllegalArgumentException::class)
    fun invalidPatternCannotBeRendered() {
        PatternSvgRenderer.render(sampleDocument().copy(revision = 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeMarginIsRejected() {
        PatternSvgRenderer.render(sampleDocument(), marginCm = -1.0)
    }
}
