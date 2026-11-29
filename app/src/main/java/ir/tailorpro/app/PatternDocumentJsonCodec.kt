package ir.tailorpro.app

import org.json.JSONArray
import org.json.JSONObject

/**
 * نسخه‌بندی ذخیره‌سازی کامل سند هندسی؛ مستقل از واردکننده legacy/1.
 * مختصات همیشه سانتی‌متر هستند و ترتیب segmentها بدون نمونه‌برداری حفظ می‌شود.
 */
object PatternDocumentJsonCodec {
    const val FORMAT = "tailorpro-pattern-document"
    const val VERSION = 2

    fun toJson(document: TailorPatternDocument): String {
        val errors = document.validate()
        require(errors.isEmpty()) { errors.joinToString("؛ ") }
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("units", "cm")
            .put("id", document.id)
            .put("garmentId", document.garmentId)
            .put("designVersion", document.designVersion)
            .put("revision", document.revision)
            .put("pieces", JSONArray().apply { document.pieces.forEach { put(writePiece(it)) } })
            .put("seamPairs", JSONArray().apply { document.seamPairs.forEach { pair ->
                put(JSONObject()
                    .put("id", pair.id)
                    .put("firstPieceId", pair.firstPieceId)
                    .put("firstEdgeId", pair.firstEdgeId)
                    .put("secondPieceId", pair.secondPieceId)
                    .put("secondEdgeId", pair.secondEdgeId)
                    .put("firstPath", pair.firstPath?.let(::writeSeamPath) ?: JSONObject.NULL)
                    .put("secondPath", pair.secondPath?.let(::writeSeamPath) ?: JSONObject.NULL))
            } })
            .put("seamJoins", JSONArray().apply { document.seamJoins.forEach { join ->
                put(JSONObject()
                    .put("id", join.id)
                    .put("firstPath", writeSeamPath(join.firstPath))
                    .put("secondPath", writeSeamPath(join.secondPath))
                    .put("expectedEaseCm", join.expectedEaseCm))
            } })
        return root.toString()
    }

    fun fromJson(source: String): TailorPatternDocument {
        val root = JSONObject(source)
        require(root.requiredString("format") == FORMAT) { "Unsupported pattern document format" }
        require(root.requiredInt("version") == VERSION) { "Unsupported pattern document version" }
        require(root.requiredString("units") == "cm") { "Pattern document units must be cm" }

        val piecesJson = root.optJSONArray("pieces")
            ?: throw IllegalArgumentException("Pattern document has no pieces")
        val pieces = (0 until piecesJson.length()).map { readPiece(piecesJson.getJSONObject(it)) }
        val seamPairsJson = root.optJSONArray("seamPairs") ?: JSONArray()
        val seamPairs = (0 until seamPairsJson.length()).map { index ->
            val item = seamPairsJson.getJSONObject(index)
            val firstPieceId = item.requiredString("firstPieceId")
            val firstEdgeId = item.requiredString("firstEdgeId")
            val secondPieceId = item.requiredString("secondPieceId")
            val secondEdgeId = item.requiredString("secondEdgeId")
            PatternSeamPair(
                id = item.requiredString("id"), firstPieceId = firstPieceId,
                firstEdgeId = firstEdgeId, secondPieceId = secondPieceId, secondEdgeId = secondEdgeId,
                firstPath = item.optionalSeamPath("firstPath"),
                secondPath = item.optionalSeamPath("secondPath")
            )
        }
        val seamJoinsJson = root.optJSONArray("seamJoins") ?: JSONArray()
        val seamJoins = (0 until seamJoinsJson.length()).map { index ->
            val item = seamJoinsJson.getJSONObject(index)
            PatternSeamJoin(
                id = item.requiredString("id"),
                firstPath = readSeamPath(item.getJSONObject("firstPath")),
                secondPath = readSeamPath(item.getJSONObject("secondPath")),
                expectedEaseCm = item.requiredFiniteDouble("expectedEaseCm")
            )
        }
        val document = TailorPatternDocument(
            id = root.requiredString("id"),
            garmentId = root.requiredString("garmentId"),
            designVersion = root.requiredString("designVersion"),
            revision = root.requiredInt("revision"),
            pieces = pieces,
            seamPairs = seamPairs,
            seamJoins = seamJoins
        )
        val errors = document.validate()
        require(errors.isEmpty()) { errors.joinToString("؛ ") }
        return document
    }


    /** اعتبارسنجی مشترک رکورد دیتابیس؛ هم قالب legacy/1 و هم سند کامل نسخه ۲. */
    fun validateForRecord(sourceJson: String, recordId: String, garmentId: String, revision: Int) {
        require(recordId.isNotBlank() && garmentId.isNotBlank() && revision > 0) {
            "Pattern record metadata is invalid"
        }
        val format = JSONObject(sourceJson).optString("format")
        when (format) {
            FORMAT -> {
                val document = fromJson(sourceJson)
                require(document.garmentId == garmentId) {
                    "Pattern document garment does not match its database record"
                }
                require(document.revision == revision) {
                    "Pattern document revision does not match its database record"
                }
            }
            "tailorpro/1" -> PatternEngineJsonAdapter.fromJson(sourceJson, recordId, garmentId, revision)
            else -> throw IllegalArgumentException("Unsupported stored pattern format")
        }
    }

    /**
     * اعتبارسنجی سخت‌گیرانه برای قفل‌کردن سند نهایی.
     * ذخیرهٔ draft می‌تواند منبع legacy را بدون اتلاف نگه دارد، اما تبدیل legacy
     * تا زمان رفع تمام هشدارهای معنایی/هندسی، مجوز FINAL شدن نمی‌دهد.
     */
    fun validateForFinalization(sourceJson: String, recordId: String, garmentId: String, revision: Int) {
        validateForRecord(sourceJson, recordId, garmentId, revision)
        when (JSONObject(sourceJson).optString("format")) {
            FORMAT -> Unit
            "tailorpro/1" -> {
                val imported = PatternEngineJsonAdapter.fromJson(sourceJson, recordId, garmentId, revision)
                require(imported.warnings.isEmpty()) {
                    "الگوی legacy دارای هشدارهای حل‌نشده است و تا زمان تبدیل و بازبینی هندسه نهایی نمی‌شود: " +
                        imported.warnings.joinToString("؛ ")
                }
            }
            else -> throw IllegalArgumentException("Unsupported stored pattern format")
        }
    }

    private fun writePiece(piece: PatternPieceGeometry) = JSONObject()
        .put("id", piece.id)
        .put("title", piece.title)
        .put("edges", JSONArray().apply { piece.edges.forEach { put(writeEdge(it)) } })
        .put("darts", JSONArray().apply { piece.darts.forEach { put(writeDart(it)) } })
        .put("internalLines", JSONArray().apply { piece.internalLines.forEach { line ->
            put(JSONObject().put("id", line.id).put("points", writePoints(line.points)))
        } })
        .put("notches", JSONArray().apply { piece.notches.forEach { notch ->
            put(JSONObject().put("id", notch.id).put("edgeId", notch.edgeId).put("offsetCm", notch.offsetCm))
        } })
        .put("grainline", piece.grainline?.let {
            JSONObject().put("start", writePoint(it.start)).put("end", writePoint(it.end))
        } ?: JSONObject.NULL)
        .put("label", JSONObject()
            .put("text", piece.label.text)
            .put("cutQuantity", piece.label.cutQuantity)
            .put("cutOnFold", piece.label.cutOnFold))
        .put("internalPaths", JSONArray().apply { piece.internalPaths.forEach { path ->
            put(JSONObject().put("id", path.id)
                .put("segments", JSONArray().apply { path.segments.forEach { put(writeSegment(it)) } }))
        } })

    private fun readPiece(item: JSONObject): PatternPieceGeometry {
        val edgesJson = item.optJSONArray("edges") ?: JSONArray()
        val dartsJson = item.optJSONArray("darts") ?: JSONArray()
        val linesJson = item.optJSONArray("internalLines") ?: JSONArray()
        val notchesJson = item.optJSONArray("notches") ?: JSONArray()
        val pathsJson = item.optJSONArray("internalPaths") ?: JSONArray()
        val grain = item.opt("grainline")
        val label = item.getJSONObject("label")
        return PatternPieceGeometry(
            id = item.requiredString("id"),
            title = item.requiredString("title"),
            edges = (0 until edgesJson.length()).map { readEdge(edgesJson.getJSONObject(it)) },
            darts = (0 until dartsJson.length()).map { readDart(dartsJson.getJSONObject(it)) },
            internalLines = (0 until linesJson.length()).map { index ->
                val line = linesJson.getJSONObject(index)
                PatternInternalLine(line.requiredString("id"), readPoints(line.getJSONArray("points")))
            },
            notches = (0 until notchesJson.length()).map { index ->
                val notch = notchesJson.getJSONObject(index)
                PatternNotch(
                    notch.requiredString("id"), notch.requiredString("edgeId"),
                    notch.requiredFiniteDouble("offsetCm")
                )
            },
            grainline = if (grain == null || grain === JSONObject.NULL) null else {
                val value = grain as? JSONObject
                    ?: throw IllegalArgumentException("grainline must be an object or null")
                PatternGrainline(readPoint(value.getJSONObject("start")), readPoint(value.getJSONObject("end")))
            },
            label = PatternLabel(
                label.requiredString("text"),
                label.requiredInt("cutQuantity"),
                label.requiredBoolean("cutOnFold")
            ),
            internalPaths = (0 until pathsJson.length()).map { index ->
                val path = pathsJson.getJSONObject(index)
                val segments = path.optJSONArray("segments") ?: JSONArray()
                PatternInternalPath(
                    path.requiredString("id"),
                    (0 until segments.length()).map { readSegment(segments.getJSONObject(it)) }
                )
            }
        )
    }

    private fun writeEdge(edge: PatternEdge) = JSONObject()
        .put("id", edge.id)
        .put("seamAllowanceCm", edge.seamAllowanceCm)
        .put("segments", JSONArray().apply { edge.segments.forEach { put(writeSegment(it)) } })

    private fun readEdge(item: JSONObject): PatternEdge {
        val segments = item.optJSONArray("segments") ?: JSONArray()
        return PatternEdge(
            item.requiredString("id"),
            (0 until segments.length()).map { readSegment(segments.getJSONObject(it)) },
            item.requiredFiniteDouble("seamAllowanceCm")
        )
    }

    private fun writeDart(dart: PatternDart) = JSONObject()
        .put("id", dart.id)
        .put("apex", writePoint(dart.apex))
        .put("legStart", writePoint(dart.legStart))
        .put("legEnd", writePoint(dart.legEnd))
        .put("attachmentLineId", dart.attachmentLineId ?: JSONObject.NULL)
        .put("foldDirection", dart.foldDirection.name)
        .put("excessSide", dart.excessSide.name)
        .put("foldMethod", dart.foldMethod.name)
        .put("internalPathAnchors", dart.internalPathAnchors?.let { pair ->
            JSONObject().put("legStart", writeAnchor(pair.legStart)).put("legEnd", writeAnchor(pair.legEnd))
        } ?: JSONObject.NULL)
        .put("internalLineAnchors", dart.internalLineAnchors?.let { pair ->
            JSONObject().put("legStart", writeLineAnchor(pair.legStart)).put("legEnd", writeLineAnchor(pair.legEnd))
        } ?: JSONObject.NULL)

    private fun readDart(item: JSONObject): PatternDart {
        val attachment = item.opt("attachmentLineId")
        val anchors = item.opt("internalPathAnchors")
        val pair = if (anchors == null || anchors === JSONObject.NULL) null else {
            val value = anchors as? JSONObject
                ?: throw IllegalArgumentException("internalPathAnchors must be an object or null")
            PatternDartInternalPathAnchorPair(
                readAnchor(value.getJSONObject("legStart")),
                readAnchor(value.getJSONObject("legEnd"))
            )
        }
        val lineAnchorsJson = item.opt("internalLineAnchors")
        val lineAnchorPair = if (lineAnchorsJson == null || lineAnchorsJson === JSONObject.NULL) null else {
            val value = lineAnchorsJson as? JSONObject
                ?: throw IllegalArgumentException("internalLineAnchors must be an object or null")
            PatternDartInternalLineAnchorPair(
                readLineAnchor(value.getJSONObject("legStart")),
                readLineAnchor(value.getJSONObject("legEnd"))
            )
        }
        return PatternDart(
            id = item.requiredString("id"),
            apex = readPoint(item.getJSONObject("apex")),
            legStart = readPoint(item.getJSONObject("legStart")),
            legEnd = readPoint(item.getJSONObject("legEnd")),
            attachmentLineId = if (attachment == null || attachment === JSONObject.NULL) null
                else attachment as? String ?: throw IllegalArgumentException("attachmentLineId must be a string or null"),
            foldDirection = enumValue(item.requiredString("foldDirection"), PatternDartFoldDirection.values()),
            excessSide = enumValue(item.requiredString("excessSide"), PatternDartExcessSide.values()),
            foldMethod = enumValue(item.requiredString("foldMethod"), PatternDartFoldMethod.values()),
            internalPathAnchors = pair,
            internalLineAnchors = lineAnchorPair
        )
    }

    private fun writeLineAnchor(anchor: PatternInternalLineAnchor) = JSONObject()
        .put("lineId", anchor.lineId).put("segmentIndex", anchor.segmentIndex).put("t", anchor.t)

    private fun readLineAnchor(item: JSONObject) = PatternInternalLineAnchor(
        item.requiredString("lineId"), item.requiredInt("segmentIndex"), item.requiredFiniteDouble("t")
    )

    private fun writeAnchor(anchor: PatternInternalPathAnchor) = JSONObject()
        .put("pathId", anchor.pathId).put("segmentIndex", anchor.segmentIndex).put("t", anchor.t)

    private fun readAnchor(item: JSONObject) = PatternInternalPathAnchor(
        item.requiredString("pathId"), item.requiredInt("segmentIndex"), item.requiredFiniteDouble("t")
    )

    private fun writeSegment(segment: PatternSegment): JSONObject = when (segment) {
        is PatternSegment.Line -> JSONObject()
            .put("type", "line").put("start", writePoint(segment.start)).put("end", writePoint(segment.end))
        is PatternSegment.CubicBezier -> JSONObject()
            .put("type", "cubicBezier").put("start", writePoint(segment.start))
            .put("control1", writePoint(segment.control1)).put("control2", writePoint(segment.control2))
            .put("end", writePoint(segment.end))
    }

    private fun readSegment(item: JSONObject): PatternSegment {
        val start = readPoint(item.getJSONObject("start"))
        val end = readPoint(item.getJSONObject("end"))
        return when (item.requiredString("type")) {
            "line" -> PatternSegment.Line(start, end)
            "cubicBezier" -> PatternSegment.CubicBezier(
                start, readPoint(item.getJSONObject("control1")),
                readPoint(item.getJSONObject("control2")), end
            )
            else -> throw IllegalArgumentException("Unknown pattern segment type")
        }
    }

    private fun writeSeamPath(path: PatternSeamPath) = JSONObject().put(
        "edges", JSONArray().apply { path.edges.forEach { edge ->
            put(JSONObject().put("pieceId", edge.pieceId).put("edgeId", edge.edgeId).put("reversed", edge.reversed))
        } }
    )

    private fun JSONObject.optionalSeamPath(key: String): PatternSeamPath? {
        val raw = opt(key)
        if (raw == null || raw === JSONObject.NULL) return null
        val value = raw as? JSONObject
            ?: throw IllegalArgumentException("$key must be an object or null")
        return readSeamPath(value)
    }

    private fun readSeamPath(item: JSONObject): PatternSeamPath {
        val edges = item.optJSONArray("edges") ?: JSONArray()
        return PatternSeamPath((0 until edges.length()).map { index ->
            val edge = edges.getJSONObject(index)
            PatternSeamEdgeRef(
                edge.requiredString("pieceId"), edge.requiredString("edgeId"),
                edge.requiredBoolean("reversed")
            )
        })
    }

    private fun writePoint(point: PatternPointCm) = JSONObject().put("x", point.x).put("y", point.y)

    private fun readPoint(item: JSONObject): PatternPointCm = PatternPointCm(
        item.requiredFiniteDouble("x"), item.requiredFiniteDouble("y")
    )

    private fun writePoints(points: List<PatternPointCm>) =
        JSONArray().apply { points.forEach { put(writePoint(it)) } }

    private fun readPoints(points: JSONArray) =
        (0 until points.length()).map { readPoint(points.getJSONObject(it)) }

    private fun JSONObject.requiredString(key: String): String {
        val value = opt(key)
        require(value is String && value.isNotBlank()) { "Missing, non-string, or blank field: $key" }
        return value
    }

    private fun JSONObject.requiredFiniteDouble(key: String): Double {
        val raw = opt(key)
        require(raw is Number) { "Missing or non-numeric number: $key" }
        val value = raw.toDouble()
        require(value.isFinite()) { "Missing or non-finite number: $key" }
        return value
    }

    private fun JSONObject.requiredInt(key: String): Int {
        val value = opt(key)
        require(value is Number && value.toDouble().isFinite() && value.toDouble() == value.toInt().toDouble()) {
            "Missing or invalid integer: $key"
        }
        return value.toInt()
    }

    private fun JSONObject.requiredBoolean(key: String): Boolean {
        val value = opt(key)
        require(value is Boolean) { "Missing or invalid boolean: $key" }
        return value
    }

    private fun <T : Enum<T>> enumValue(name: String, values: Array<T>): T =
        values.singleOrNull { it.name == name }
            ?: throw IllegalArgumentException("Unknown enum value: $name")
}
