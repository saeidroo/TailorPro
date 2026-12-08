package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

/**
 * Regression guard for geometry that the sleeve-cap solver patch is not allowed to change.
 *
 * Generate the baseline on the unpatched branch with TAILORPRO_BASELINE_GENERATE=true.
 * Then commit/store those baseline files before testing any solver-only patch.
 *
 * This guard fingerprints front/back bodices, sleeve geometry excluding the two cap edges,
 * sleeve notch offsets, seam joins, and seam pairs. It includes nullable grainline,
 * internal paths, and both kinds of parameterized dart anchors.
 */
class PatternDraftingBaselineGuardTest {

    private val generateBaselines = System.getenv("TAILORPRO_BASELINE_GENERATE") == "true"
    private val baselineDir = File("app/src/test/resources/baselines/tailorpro")

    private data class BaselineSnapshot(
        val garmentId: String,
        val sizeLabel: String,
        val bodice: String,
        val sleeveNonCap: String,
        val sleeveNotches: String,
        val seamJoins: String,
        val seamPairs: String
    )

    @Test
    fun `bodice non-cap sleeve notches and seam topology remain stable`() {
        // Draft and fingerprint EVERY fixture before writing ANY baseline file.
        // If a current fixture fails in the unpatched engine, no partial baseline
        // set is left behind and cannot be mistaken for a complete reference.
        val snapshots = allFixtures().map { (garmentId, sizeLabel, measurements) ->
            val document = PatternDraftingEngine.draftBasicBlouse(garmentId, measurements)
            BaselineSnapshot(
                garmentId = garmentId,
                sizeLabel = sizeLabel,
                bodice = bodiceFingerprint(document),
                sleeveNonCap = sleeveNonCapFingerprint(document),
                sleeveNotches = sleeveNotchFingerprint(document),
                seamJoins = seamJoinsFingerprint(document),
                seamPairs = seamPairsFingerprint(document)
            )
        }

        if (generateBaselines) {
            snapshots.forEach { snapshot ->
                val prefix = "${snapshot.garmentId}-${snapshot.sizeLabel}"
                writeBaseline("$prefix-bodice.sha256", snapshot.bodice)
                writeBaseline("$prefix-sleeve-non-cap.sha256", snapshot.sleeveNonCap)
                writeBaseline("$prefix-sleeve-notches.txt", snapshot.sleeveNotches)
                writeBaseline("$prefix-seam-joins.sha256", snapshot.seamJoins)
                writeBaseline("$prefix-seam-pairs.sha256", snapshot.seamPairs)
            }
            println("Baselines generated locally at: ${baselineDir.absolutePath}")
        } else {
            snapshots.forEach { snapshot ->
                val prefix = "${snapshot.garmentId}-${snapshot.sizeLabel}"
                assertEquals(
                    "${snapshot.garmentId}/${snapshot.sizeLabel} bodice geometry changed unexpectedly",
                    readBaseline("$prefix-bodice.sha256"),
                    snapshot.bodice
                )
                assertEquals(
                    "${snapshot.garmentId}/${snapshot.sizeLabel} non-cap sleeve geometry changed unexpectedly",
                    readBaseline("$prefix-sleeve-non-cap.sha256"),
                    snapshot.sleeveNonCap
                )
                assertEquals(
                    "${snapshot.garmentId}/${snapshot.sizeLabel} seam joins changed unexpectedly",
                    readBaseline("$prefix-seam-joins.sha256"),
                    snapshot.seamJoins
                )
                assertEquals(
                    "${snapshot.garmentId}/${snapshot.sizeLabel} seam pairs changed unexpectedly",
                    readBaseline("$prefix-seam-pairs.sha256"),
                    snapshot.seamPairs
                )
                verifySleeveNotches(
                    expected = readBaseline("$prefix-sleeve-notches.txt"),
                    actual = snapshot.sleeveNotches,
                    toleranceCm = PatternDraftingEngine.SLEEVE_CAP_SOLVER_LENGTH_TOLERANCE_CM
                )
            }
        }
    }

    private fun allFixtures(): List<Triple<String, String, Map<GarmentMeasurementKey, Double>>> = listOf(
        Triple("w_blouse", "small", sizeFixture(78.0, 28.0, 25.0)),
        Triple("w_shirt", "medium", sizeFixture(92.0, 29.0, 30.0)),
        Triple("w_tunic", "large", sizeFixture(105.0, 30.0, 34.0))
    )

    private fun baseFixture(): Map<GarmentMeasurementKey, Double> = mapOf(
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

    private fun sizeFixture(
        bustCm: Double,
        frontCrossCm: Double,
        upperArmCm: Double
    ): Map<GarmentMeasurementKey, Double> = baseFixture().toMutableMap().apply {
        this[GarmentMeasurementKey.BUST] = bustCm
        this[GarmentMeasurementKey.FRONT_CROSS] = frontCrossCm
        this[GarmentMeasurementKey.BACK_CROSS] = frontCrossCm + 4.0
        this[GarmentMeasurementKey.UPPER_ARM] = upperArmCm
    }

    private fun bodiceFingerprint(document: TailorPatternDocument): String {
        val builder = StringBuilder()
        for (piece in document.pieces
            .filter { it.id == "front" || it.id == "back" }
            .sortedBy { it.id }
        ) {
            appendPiece(builder, piece)
        }
        return sha256(builder.toString())
    }

    private fun sleeveNonCapFingerprint(document: TailorPatternDocument): String {
        val sleeve = document.pieces.single { it.id == "sleeve" }
        val nonCap = sleeve.copy(
            edges = sleeve.edges.filter {
                it.id != "sleeve-cap-front" && it.id != "sleeve-cap-back"
            },
            // Sleeve notches are fingerprinted separately with a tolerance.
            notches = emptyList()
        )
        val builder = StringBuilder()
        appendPiece(builder, nonCap)
        return sha256(builder.toString())
    }

    private fun sleeveNotchFingerprint(document: TailorPatternDocument): String {
        val sleeve = document.pieces.single { it.id == "sleeve" }
        return sleeve.notches.sortedBy { it.id }.joinToString("\n") { notch ->
            "${notch.id}|${notch.edgeId}|${formatDouble(notch.offsetCm)}"
        }
    }

    private fun seamJoinsFingerprint(document: TailorPatternDocument): String {
        val builder = StringBuilder()
        for (join in document.seamJoins.sortedBy { it.id }) {
            builder.append("join:").append(join.id).append('\n')
            builder.append("expectedEase:").append(formatDouble(join.expectedEaseCm)).append('\n')
            builder.append("firstPath:").append(pathFingerprint(join.firstPath)).append('\n')
            builder.append("secondPath:").append(pathFingerprint(join.secondPath)).append('\n')
        }
        return sha256(builder.toString())
    }

    private fun seamPairsFingerprint(document: TailorPatternDocument): String {
        val builder = StringBuilder()
        for (pair in document.seamPairs.sortedBy { it.id }) {
            builder.append("pair:").append(pair.id).append('\n')
            builder.append("firstPiece:").append(pair.firstPieceId).append('\n')
            builder.append("firstLegacyEdge:").append(pair.firstEdgeId).append('\n')
            builder.append("secondPiece:").append(pair.secondPieceId).append('\n')
            builder.append("secondLegacyEdge:").append(pair.secondEdgeId).append('\n')
            builder.append("firstPath:").append(pathFingerprint(pair.resolvedFirstPath())).append('\n')
            builder.append("secondPath:").append(pathFingerprint(pair.resolvedSecondPath())).append('\n')
        }
        return sha256(builder.toString())
    }

    /** Path edge order is semantic and must not be sorted. */
    private fun pathFingerprint(path: PatternSeamPath): String =
        path.edges.joinToString(";") { ref ->
            "${ref.pieceId}|${ref.edgeId}|${ref.reversed}"
        }

    private fun appendPiece(builder: StringBuilder, piece: PatternPieceGeometry) {
        builder.append("piece:").append(piece.id).append('\n')
        builder.append("title:").append(piece.title).append('\n')
        builder.append("label:").append(piece.label.text).append('|')
            .append(piece.label.cutQuantity).append('|')
            .append(piece.label.cutOnFold).append('\n')

        val grain = piece.grainline
        if (grain == null) {
            builder.append("grainline:null\n")
        } else {
            builder.append("grainline:")
                .append(formatPoint(grain.start)).append('|')
                .append(formatPoint(grain.end)).append('\n')
        }

        for (edge in piece.edges.sortedBy { it.id }) {
            builder.append("edge:").append(edge.id).append('|')
                .append(formatDouble(edge.seamAllowanceCm)).append('\n')
            for (segment in edge.segments) appendSegment(builder, segment)
        }

        for (dart in piece.darts.sortedBy { it.id }) {
            builder.append("dart:").append(dart.id).append('\n')
            builder.append("apex:").append(formatPoint(dart.apex)).append('\n')
            builder.append("legStart:").append(formatPoint(dart.legStart)).append('\n')
            builder.append("legEnd:").append(formatPoint(dart.legEnd)).append('\n')
            builder.append("attachmentLine:").append(dart.attachmentLineId ?: "null").append('\n')
            builder.append("foldDirection:").append(dart.foldDirection.name).append('\n')
            builder.append("excessSide:").append(dart.excessSide.name).append('\n')
            builder.append("foldMethod:").append(dart.foldMethod.name).append('\n')
            appendInternalLineAnchorPair(builder, dart.internalLineAnchors)
            appendInternalPathAnchorPair(builder, dart.internalPathAnchors)
        }

        for (line in piece.internalLines.sortedBy { it.id }) {
            builder.append("internalLine:").append(line.id).append('\n')
            line.points.forEach { point ->
                builder.append("point:").append(formatPoint(point)).append('\n')
            }
        }

        for (path in piece.internalPaths.sortedBy { it.id }) {
            builder.append("internalPath:").append(path.id).append('\n')
            for (segment in path.segments) appendSegment(builder, segment)
        }

        for (notch in piece.notches.sortedBy { it.id }) {
            builder.append("notch:").append(notch.id).append('|')
                .append(notch.edgeId).append('|')
                .append(formatDouble(notch.offsetCm)).append('\n')
        }
    }

    private fun appendInternalLineAnchorPair(
        builder: StringBuilder,
        pair: PatternDartInternalLineAnchorPair?
    ) {
        if (pair == null) {
            builder.append("internalLineAnchors:null\n")
            return
        }
        builder.append("internalLineAnchors:")
            .append(lineAnchorFingerprint(pair.legStart)).append('|')
            .append(lineAnchorFingerprint(pair.legEnd)).append('\n')
    }

    private fun appendInternalPathAnchorPair(
        builder: StringBuilder,
        pair: PatternDartInternalPathAnchorPair?
    ) {
        if (pair == null) {
            builder.append("internalPathAnchors:null\n")
            return
        }
        builder.append("internalPathAnchors:")
            .append(pathAnchorFingerprint(pair.legStart)).append('|')
            .append(pathAnchorFingerprint(pair.legEnd)).append('\n')
    }

    private fun lineAnchorFingerprint(anchor: PatternInternalLineAnchor): String =
        "${anchor.lineId}|${anchor.segmentIndex}|${formatDouble(anchor.t)}"

    private fun pathAnchorFingerprint(anchor: PatternInternalPathAnchor): String =
        "${anchor.pathId}|${anchor.segmentIndex}|${formatDouble(anchor.t)}"

    private fun appendSegment(builder: StringBuilder, segment: PatternSegment) {
        when (segment) {
            is PatternSegment.Line -> {
                builder.append("line:")
                    .append(formatPoint(segment.start)).append('|')
                    .append(formatPoint(segment.end)).append('\n')
            }
            is PatternSegment.CubicBezier -> {
                builder.append("cubic:")
                    .append(formatPoint(segment.start)).append('|')
                    .append(formatPoint(segment.control1)).append('|')
                    .append(formatPoint(segment.control2)).append('|')
                    .append(formatPoint(segment.end)).append('\n')
            }
        }
    }

    private fun formatPoint(point: PatternPointCm): String =
        "${formatDouble(point.x)},${formatDouble(point.y)}"

    private fun formatDouble(value: Double): String =
        String.format(Locale.ROOT, "%.12f", value)

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(input.toByteArray(Charsets.UTF_8)).joinToString("") { byte ->
            String.format(Locale.ROOT, "%02x", byte.toInt() and 0xff)
        }
    }

    private fun writeBaseline(name: String, content: String) {
        baselineDir.mkdirs()
        File(baselineDir, name).writeText(content, Charsets.UTF_8)
    }

    private fun readBaseline(name: String): String {
        val file = File(baselineDir, name)
        assertTrue(
            "Missing baseline file: ${file.absolutePath}. Generate it on the unpatched baseline first.",
            file.isFile
        )
        return file.readText(Charsets.UTF_8).trim()
    }

    private fun verifySleeveNotches(
        expected: String,
        actual: String,
        toleranceCm: Double
    ) {
        val expectedLines = expected.lines().filter { it.isNotBlank() }
        val actualLines = actual.lines().filter { it.isNotBlank() }

        assertEquals("Sleeve notch count changed", expectedLines.size, actualLines.size)

        for ((expectedLine, actualLine) in expectedLines.zip(actualLines)) {
            val expectedParts = expectedLine.split('|')
            val actualParts = actualLine.split('|')
            assertEquals("Malformed expected notch line: $expectedLine", 3, expectedParts.size)
            assertEquals("Malformed actual notch line: $actualLine", 3, actualParts.size)
            assertEquals("Sleeve notch id changed", expectedParts[0], actualParts[0])
            assertEquals("Sleeve notch edge id changed", expectedParts[1], actualParts[1])

            val expectedOffset = expectedParts[2].toDoubleOrNull()
            val actualOffset = actualParts[2].toDoubleOrNull()
            assertTrue("Expected sleeve notch offset is not numeric", expectedOffset != null)
            assertTrue("Actual sleeve notch offset is not numeric", actualOffset != null)
            assertTrue(
                "Sleeve notch offset changed beyond solver tolerance: expected=$expectedOffset, actual=$actualOffset, tolerance=$toleranceCm",
                abs(requireNotNull(expectedOffset) - requireNotNull(actualOffset)) <= toleranceCm
            )
        }
    }
}