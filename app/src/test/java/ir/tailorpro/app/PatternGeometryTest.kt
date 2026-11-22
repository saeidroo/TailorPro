package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternGeometryTest {
    private fun rectangleDocument(): TailorPatternDocument {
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
                        PatternPointMm(50.0, 10.0),
                        PatternPointMm(50.0, 50.0)
                    ),
                    label = PatternLabel("جلو", cutQuantity = 1)
                )
            )
        )
    }

    @Test
    fun closedRectangleWithMillimetreGeometryIsValid() {
        assertTrue(rectangleDocument().validate().toString(), rectangleDocument().validate().isEmpty())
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
                            PatternPointMm(101.0, 0.0),
                            PatternPointMm(100.0, 60.0)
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

        assertTrue(document.validate().any { it.contains("لبه ناموجود") })
    }

    @Test
    fun nonFiniteCurveControlPointIsRejected() {
        val document = rectangleDocument().let { source ->
            val piece = source.pieces.single()
            val changed = piece.edges.toMutableList()
            changed[0] = changed[0].copy(
                segments = listOf(
                    PatternSegment.CubicBezier(
                        start = PatternPointMm(0.0, 0.0),
                        control1 = PatternPointMm(Double.NaN, 10.0),
                        control2 = PatternPointMm(80.0, 10.0),
                        end = PatternPointMm(100.0, 0.0)
                    )
                )
            )
            source.copy(pieces = listOf(piece.copy(edges = changed)))
        }

        assertTrue(document.validate().any { it.contains("نقاط کنترل منحنی") })
    }

    @Test
    fun zeroLengthGrainlineIsRejected() {
        val document = rectangleDocument().copy(
            pieces = rectangleDocument().pieces.map { piece ->
                piece.copy(
                    grainline = PatternGrainline(
                        PatternPointMm(20.0, 20.0),
                        PatternPointMm(20.0, 20.0)
                    )
                )
            }
        )

        assertTrue(document.validate().any { it.contains("خط راه پارچه") })
    }

    @Test
    fun geometryToleranceMustBeFiniteAndNonNegative() {
        val errors = rectangleDocument().validate(Double.NaN)
        assertEquals(1, errors.size)
        assertTrue(errors.single().contains("تلرانس هندسی"))
    }
}
