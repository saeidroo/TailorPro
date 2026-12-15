package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternEngineJsonAdapterTest {
    private val source = """
        {
          "format":"tailorpro/1",
          "units":"cm",
          "garment":4,
          "seamAllowance":1,
          "hemAllowance":2,
          "pieces":[{
            "id":"front",
            "name":"Front",
            "note":"۲ عدد",
            "fold":true,
            "pts":[[0,0],[10,0],[10,20],[0,20]],
            "inner":[[[2,10],[3,8],[4,10]],[[5,5],[6,6]]],
            "grain":[[5,2],[5,18]],
            "notches":[[10,10]]
          }]
        }
    """.trimIndent()

    @Test
    fun importsCentimetresAsCentimetresAndPreservesConstructionDetails() {
        val imported = PatternEngineJsonAdapter.fromJson(source, "draft-1", "w_skirt_straight")
        val piece = imported.document.pieces.single()

        assertEquals(10.0, piece.edges[0].segments.single().end.x, 0.0001)
        assertEquals(1, piece.darts.size)
        assertEquals(1, piece.internalLines.size)
        assertEquals(1, piece.notches.size)
        assertEquals(piece.edges[1].id, piece.notches.single().edgeId)
        assertEquals(10.0, piece.notches.single().offsetCm, 0.0001)
        assertEquals(2, piece.label.cutQuantity)
        assertTrue(piece.label.cutOnFold)
        assertEquals(5.0, piece.grainline!!.start.x, 0.0001)
        assertTrue(imported.document.validate().isEmpty())
        assertEquals(source, imported.sourceJson)
        assertEquals(3, imported.warnings.size)
        assertTrue(imported.warnings.any { warning ->
            warning.contains("معنای تا") && warning.contains("ردیابی و بستن خودکار آماده نیستند")
        })
    }

    @Test
    fun warnsWhenLegacyNotchMustBeProjectedFarFromBoundary() {
        val offBoundary = source.replace("\"notches\":[[10,10]]", "\"notches\":[[30,30]]")
        val imported = PatternEngineJsonAdapter.fromJson(offBoundary, "draft-notch", "garment")

        assertTrue(imported.warnings.any { warning ->
            warning.contains("draft-notch") || warning.contains("front-notch-1")
        })
        assertTrue(imported.warnings.any { it.contains("فاصله تصویر") && it.contains("بازبینی شود") })
        assertTrue(imported.document.validate().isEmpty())
    }

    @Test
    fun importedLegacyDartsKeepUnspecifiedFoldSemantics() {
        val imported = PatternEngineJsonAdapter.fromJson(source, "draft", "garment")
        val dart = imported.document.pieces.single().darts.single()

        assertEquals(PatternDartFoldDirection.UNSPECIFIED, dart.foldDirection)
        assertEquals(PatternDartExcessSide.UNSPECIFIED, dart.excessSide)
        assertEquals(PatternDartFoldMethod.UNSPECIFIED, dart.foldMethod)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownExportVersion() {
        PatternEngineJsonAdapter.fromJson(source.replace("tailorpro/1", "unknown/9"), "draft", "garment")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteCoordinates() {
        PatternEngineJsonAdapter.fromJson(source.replace("[10,20]", "[\"NaN\",20]"), "draft", "garment")
    }

    @Test
    fun doesNotPretendSeamAllowanceWasNormalized() {
        val imported = PatternEngineJsonAdapter.fromJson(source, "draft", "garment")
        assertTrue(imported.document.pieces.single().edges.all { it.seamAllowanceCm == 0.0 })
        assertFalse(imported.warnings.none { it.contains("زاپاس") })
    }
}
