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
                id = "edge-${index + 1}",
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
        assertTrue(svg.contains("width=\"120.000cm\" height=\"80.000cm\""))
        assertTrue(svg.contains("viewBox=\"-10.000 -10.000 120.000 80.000\""))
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

    @Test(expected = IllegalArgumentException::class)
    fun invalidPatternCannotBeRendered() {
        PatternSvgRenderer.render(sampleDocument().copy(revision = 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeMarginIsRejected() {
        PatternSvgRenderer.render(sampleDocument(), marginCm = -1.0)
    }
}
