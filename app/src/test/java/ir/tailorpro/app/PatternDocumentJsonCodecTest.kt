package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test

class PatternDocumentJsonCodecTest {
    @Test
    fun roundTripPreservesCurvesDartAnchorsAndCompleteDocumentMetadata() {
        val original = sampleDocument()

        val encoded = PatternDocumentJsonCodec.toJson(original)
        val decoded = PatternDocumentJsonCodec.fromJson(encoded)

        assertEquals(original, decoded)
        assertTrue(decoded.validate().isEmpty())
        assertTrue(encoded.contains("\"version\":2"))
        assertTrue(encoded.contains("\"type\":\"cubicBezier\""))
        assertTrue(encoded.contains("\"internalPathAnchors\""))
    }

    @Test
    fun roundTripPreservesExplicitDartInternalLineAnchors() {
        val original = sampleDocument()
        val back = original.pieces.single { it.id == "back" }
        val dart = PatternDart(
            id = "back-waist-dart",
            apex = PatternPointCm(12.0, 3.0),
            legStart = PatternPointCm(11.0, 0.0),
            legEnd = PatternPointCm(13.0, 0.0),
            attachmentLineId = "back-waistline",
            internalLineAnchors = PatternDartInternalLineAnchorPair(
                PatternInternalLineAnchor("back-waistline", 0, 0.25),
                PatternInternalLineAnchor("back-waistline", 0, 0.75)
            )
        )
        val anchoredBack = back.copy(
            darts = listOf(dart),
            internalLines = listOf(
                PatternInternalLine("back-waistline", listOf(
                    PatternPointCm(10.0, 0.0), PatternPointCm(14.0, 0.0)
                ))
            )
        )
        val document = original.copy(
            pieces = original.pieces.map { if (it.id == "back") anchoredBack else it }
        )

        val decoded = PatternDocumentJsonCodec.fromJson(PatternDocumentJsonCodec.toJson(document))

        assertEquals(document, decoded)
        assertTrue(decoded.validate().isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedDocumentVersion() {
        PatternDocumentJsonCodec.fromJson(
            PatternDocumentJsonCodec.toJson(sampleDocument()).replace("\"version\":2", "\"version\":99")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFractionalDocumentVersionInsteadOfTruncatingIt() {
        val quote = '"'
        PatternDocumentJsonCodec.fromJson(
            PatternDocumentJsonCodec.toJson(sampleDocument()).replace("${quote}version${quote}:2", "${quote}version${quote}:2.5")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonStringDocumentFormat() {
        val quote = '"'
        PatternDocumentJsonCodec.fromJson(
            PatternDocumentJsonCodec.toJson(sampleDocument()).replace("${quote}format${quote}:${quote}tailorpro-pattern-document${quote}", "${quote}format${quote}:7")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonStringRequiredMetadata() {
        val quote = '"'
        PatternDocumentJsonCodec.fromJson(
            PatternDocumentJsonCodec.toJson(sampleDocument()).replace("${quote}garmentId${quote}:${quote}w_blouse${quote}", "${quote}garmentId${quote}:7")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownSegmentTypeInsteadOfSilentlyDroppingGeometry() {
        PatternDocumentJsonCodec.fromJson(
            PatternDocumentJsonCodec.toJson(sampleDocument()).replace("\"type\":\"line\"", "\"type\":\"arc\"")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteCurveCoordinates() {
        val json = PatternDocumentJsonCodec.toJson(sampleDocument())
        val malformed = Regex("""("x":)1(?:\.0)?""").replace(json) {
            "${it.groupValues[1]}1e309"
        }
        PatternDocumentJsonCodec.fromJson(malformed)
    }


    @Test(expected = IllegalArgumentException::class)
    fun rejectsNumericStringCoordinatesInsteadOfCoercingThem() {
        val root = JSONObject(PatternDocumentJsonCodec.toJson(sampleDocument()))
        val piece = root.getJSONArray("pieces").getJSONObject(0)
        val dart = piece.getJSONArray("darts").getJSONObject(0)
        dart.getJSONObject("apex").put("x", "1.0")
        PatternDocumentJsonCodec.fromJson(root.toString())
    }

    @Test
    fun databaseRecordValidationAcceptsVersionTwoAndChecksRevisionAndGarment() {
        val document = sampleDocument()
        val json = PatternDocumentJsonCodec.toJson(document)

        PatternDocumentJsonCodec.validateForRecord(json, "db-row-1", document.garmentId, document.revision)
    }

    @Test(expected = IllegalArgumentException::class)
    fun databaseRecordValidationRejectsRevisionMismatch() {
        val document = sampleDocument()
        PatternDocumentJsonCodec.validateForRecord(
            PatternDocumentJsonCodec.toJson(document), "db-row-1", document.garmentId, document.revision + 1
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun databaseRecordValidationRejectsGarmentMismatch() {
        val document = sampleDocument()
        PatternDocumentJsonCodec.validateForRecord(
            PatternDocumentJsonCodec.toJson(document), "db-row-1", "w_shirt", document.revision
        )
    }

    @Test
    fun databaseRecordValidationKeepsLossyLegacyImportStorableAsDraft() {
        val legacy = """
            {"format":"tailorpro/1","units":"cm","pieces":[
              {"id":"front","name":"Front","pts":[[0,0],[10,0],[10,20],[0,20]]}
            ]}
        """.trimIndent()
        PatternDocumentJsonCodec.validateForRecord(legacy, "db-row-legacy", "w_blouse", 1)
    }

    @Test
    fun finalizationAcceptsLosslessVersionTwoDocument() {
        val document = sampleDocument()
        PatternDocumentJsonCodec.validateForFinalization(
            PatternDocumentJsonCodec.toJson(document), "db-row-1", document.garmentId, document.revision
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun finalizationRejectsLegacyDocumentWithUnresolvedConversionWarnings() {
        val legacy = """
            {"format":"tailorpro/1","units":"cm","pieces":[
              {"id":"front","name":"Front","pts":[[0,0],[10,0],[10,20],[0,20]]}
            ]}
        """.trimIndent()
        PatternDocumentJsonCodec.validateForFinalization(legacy, "db-row-legacy", "w_blouse", 1)
    }

    private fun sampleDocument(): TailorPatternDocument {
        fun rectangle(id: String, offset: Double): PatternPieceGeometry {
            val a = PatternPointCm(offset, 0.0)
            val b = PatternPointCm(offset + 4.0, 0.0)
            val c = PatternPointCm(offset + 4.0, 4.0)
            val d = PatternPointCm(offset, 4.0)
            return PatternPieceGeometry(
                id = id,
                title = id,
                edges = listOf(
                    PatternEdge("$id-e1", listOf(PatternSegment.Line(a, b)), 1.0),
                    PatternEdge("$id-e2", listOf(PatternSegment.Line(b, c)), 0.8),
                    PatternEdge("$id-e3", listOf(PatternSegment.Line(c, d)), 0.6),
                    PatternEdge("$id-e4", listOf(PatternSegment.Line(d, a)), 0.4)
                ),
                label = PatternLabel("$id label", 2, true)
            )
        }

        val first = rectangle("front", 0.0).copy(
            darts = listOf(
                PatternDart(
                    id = "waist-dart",
                    apex = PatternPointCm(1.0, 1.0),
                    legStart = PatternPointCm(1.0, 0.0),
                    legEnd = PatternPointCm(1.0, 2.0),
                    attachmentLineId = null,
                    foldDirection = PatternDartFoldDirection.DOWNWARD,
                    excessSide = PatternDartExcessSide.BACK_SIDE_OF_PATTERN,
                    foldMethod = PatternDartFoldMethod.UNSPECIFIED,
                    internalPathAnchors = PatternDartInternalPathAnchorPair(
                        PatternInternalPathAnchor("dart-leg-a", 0, 0.5),
                        PatternInternalPathAnchor("dart-leg-b", 0, 0.5)
                    )
                )
            ),
            internalLines = listOf(
                PatternInternalLine("construction", listOf(PatternPointCm(0.5, 0.5), PatternPointCm(2.0, 2.0)))
            ),
            internalPaths = listOf(
                PatternInternalPath(
                    "dart-leg-a",
                    listOf(
                        PatternSegment.CubicBezier(
                            PatternPointCm(0.0, 0.0),
                            PatternPointCm(1.0, 0.0),
                            PatternPointCm(1.0, 0.0),
                            PatternPointCm(2.0, 0.0)
                        )
                    )
                ),
                PatternInternalPath(
                    "dart-leg-b",
                    listOf(
                        PatternSegment.Line(PatternPointCm(0.0, 2.0), PatternPointCm(2.0, 2.0))
                    )
                )
            ),
            notches = listOf(PatternNotch("front-notch", "front-e2", 2.0)),
            grainline = PatternGrainline(PatternPointCm(2.0, 0.5), PatternPointCm(2.0, 3.5))
        )
        val second = rectangle("back", 10.0)
        val firstPath = PatternSeamPath(listOf(PatternSeamEdgeRef("front", "front-e2", false)))
        val secondPath = PatternSeamPath(listOf(PatternSeamEdgeRef("back", "back-e4", true)))
        return TailorPatternDocument(
            id = "document-1",
            garmentId = "w_blouse",
            designVersion = "native-pattern-v2",
            revision = 7,
            pieces = listOf(first, second),
            seamPairs = listOf(PatternSeamPair("side-seam", "front", "front-e2", "back", "back-e4")),
            seamJoins = listOf(PatternSeamJoin("side-join", firstPath, secondPath, 0.35))
        )
    }
}
