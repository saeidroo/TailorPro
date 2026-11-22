package ir.tailorpro.app

import org.junit.Assert.assertTrue
import org.junit.Test

class PatternSvgRendererTest {
    private fun sampleDocument(): TailorPatternDocument {
        val points = listOf(
            PatternPointMm(0.0, 0.0),
            PatternPointMm(100.0, 0.0),
            PatternPointMm(100.0, 60.0),
            PatternPointMm(0.0, 60.0)
        )
        val edges = points.indices.map { index ->
            PatternEdge(
                id = "edge-${index + 1}",
                segments = listOf(PatternSegment.Line(points[index], points[(index + 1) % points.size])),
                seamAllowanceMm = 10.0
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
                            PatternPointMm(50.0, 20.0),
                            PatternPointMm(45.0, 0.0),
                            PatternPointMm(55.0, 0.0)
                        )
                    ),
                    grainline = PatternGrainline(
                        PatternPointMm(50.0, 10.0),
                        PatternPointMm(50.0, 50.0)
                    ),
                    label = PatternLabel("Front & main")
                )
            )
        )
    }

    @Test
    fun svgUsesMillimetreDimensionsAndIncludesPatternMetadata() {
        val svg = PatternSvgRenderer.render(sampleDocument())
        assertTrue(svg.contains("width=\\"120.000mm\\" height=\\"80.000mm\\""))
        assertTrue(svg.contains("viewBox=\\"-10.000 -10.000 120.000 80.000\\""))
        assertTrue(svg.contains("units=mm"))
    }

    @Test
    fun svgIncludesEdgesDartsGrainlineAndEscapedLabels() {
        val svg = PatternSvgRenderer.render(sampleDocument())
        assertTrue(svg.contains("data-piece=\\"front\\" data-edge=\\"edge-1\\""))
        assertTrue(svg.contains("data-dart=\\"waist-dart\\""))
        assertTrue(svg.contains("data-grainline=\\"front\\""))
        assertTrue(svg.contains("Front &amp; main"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPatternCannotBeRendered() {
        PatternSvgRenderer.render(sampleDocument().copy(revision = 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeMarginIsRejected() {
        PatternSvgRenderer.render(sampleDocument(), marginMm = -1.0)
    }
}
