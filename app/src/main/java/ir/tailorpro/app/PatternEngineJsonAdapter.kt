package ir.tailorpro.app

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** Loss-aware import of the legacy tailorpro/1 engine export into centimetre geometry. */
data class PatternEngineImport(
    val document: TailorPatternDocument,
    val sourceJson: String,
    val warnings: List<String>
)

object PatternEngineJsonAdapter {
    fun fromJson(sourceJson: String, documentId: String, garmentId: String, revision: Int = 1): PatternEngineImport {
        val root = JSONObject(sourceJson)
        require(root.optString("format") == "tailorpro/1") { "Unsupported pattern engine format" }
        require(root.optString("units") == "cm") { "Pattern engine units must be cm" }
        require(documentId.isNotBlank() && garmentId.isNotBlank() && revision > 0) { "Pattern document metadata is invalid" }
        val sourcePieces = root.optJSONArray("pieces") ?: throw IllegalArgumentException("Pattern export has no pieces")
        require(sourcePieces.length() > 0) { "Pattern export has no pieces" }

        val importWarnings = mutableListOf<String>()
        val pieces = (0 until sourcePieces.length()).map { index ->
            val source = sourcePieces.getJSONObject(index)
            val pieceId = source.optString("id").takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Pattern piece $index has no id")
            val points = readPoints(source.optJSONArray("pts"), "piece $pieceId boundary")
            require(points.size >= 3) { "Pattern piece $pieceId needs at least three boundary points" }
            require(points.zipWithNext().none { (a, b) -> a.distanceTo(b) <= 0.0001 }) {
                "Pattern piece $pieceId contains duplicate consecutive boundary points"
            }
            val edges = points.indices.map { edgeIndex ->
                PatternEdge("$pieceId-edge-${edgeIndex + 1}",
                    listOf(PatternSegment.Line(points[edgeIndex], points[(edgeIndex + 1) % points.size])))
            }

            val darts = mutableListOf<PatternDart>()
            val internalLines = mutableListOf<PatternInternalLine>()
            val inner = source.optJSONArray("inner") ?: JSONArray()
            for (lineIndex in 0 until inner.length()) {
                val line = readPoints(inner.optJSONArray(lineIndex), "piece $pieceId internal path $lineIndex")
                when (line.size) {
                    3 -> darts += PatternDart("$pieceId-dart-${lineIndex + 1}", line[1], line[0], line[2])
                    else -> internalLines += PatternInternalLine("$pieceId-inner-${lineIndex + 1}", line)
                }
            }

            val notches = mutableListOf<PatternNotch>()
            val sourceNotches = source.optJSONArray("notches") ?: JSONArray()
            for (notchIndex in 0 until sourceNotches.length()) {
                val point = readPoint(sourceNotches.optJSONArray(notchIndex), "piece $pieceId notch $notchIndex")
                val nearest = nearestEdge(point, points)
                if (nearest.third > NOTCH_PROJECTION_WARNING_CM) {
                    importWarnings += "علامت تطبیق $pieceId-notch-${notchIndex + 1} به نزدیک‌ترین لبه تصویر شده، اما فاصله تصویر ${nearest.third} سانتی‌متر است؛ محل آن باید بازبینی شود."
                }
                notches += PatternNotch("$pieceId-notch-${notchIndex + 1}", edges[nearest.first].id, nearest.second)
            }
            val grain = source.optJSONArray("grain")?.let {
                if (it.length() >= 2) listOf(
                    readPoint(it.optJSONArray(0), "piece $pieceId grain start"),
                    readPoint(it.optJSONArray(1), "piece $pieceId grain end")
                ) else emptyList()
            }.orEmpty()
            val note = source.optString("note")
            PatternPieceGeometry(
                id = pieceId,
                title = source.optString("name").ifBlank { pieceId },
                edges = edges,
                darts = darts,
                internalLines = internalLines,
                notches = notches,
                grainline = grain.takeIf { it.size == 2 }?.let { PatternGrainline(it[0], it[1]) },
                label = PatternLabel(
                    text = listOf(source.optString("name"), note).filter { it.isNotBlank() }.joinToString(" — "),
                    cutQuantity = if (note.contains("۲ عدد") || note.contains("2 عدد")) 2 else 1,
                    cutOnFold = source.optBoolean("fold", false)
                )
            )
        }
        val document = TailorPatternDocument(documentId, garmentId, "legacy-js-tailorpro/1", revision, pieces)
        val errors = document.validate()
        require(errors.isEmpty()) { errors.joinToString("؛ ") }
        return PatternEngineImport(
            document, sourceJson,
            listOf(
                "مرز دوخت از نقاط نمونه‌برداری‌شدهٔ موتور به قطعات خطی تبدیل شده؛ منحنی اصلی در JSON منبع حفظ شده است.",
                "کانتور برش و زاپاس متفاوت لبه‌ها هنوز نرمال نشده‌اند؛ JSON اصلی برای جلوگیری از اتلاف داده نگهداری شده است.",
                "معنای تا، سمت اضافه و روش بستن پنس در قالب legacy/1 ذخیره نشده است؛ پنس‌های واردشده تا تعیین صریح این اطلاعات برای ردیابی و بستن خودکار آماده نیستند."
            ) + importWarnings
        )
    }

    private fun readPoints(array: JSONArray?, context: String): List<PatternPointCm> {
        require(array != null) { "$context is missing" }
        return (0 until array.length()).map { index -> readPoint(array.optJSONArray(index), "$context point $index") }
    }

    private fun readPoint(array: JSONArray?, context: String): PatternPointCm {
        require(array != null && array.length() >= 2) { "$context is invalid" }
        val x = array.optDouble(0, Double.NaN)
        val y = array.optDouble(1, Double.NaN)
        require(x.isFinite() && y.isFinite()) { "$context contains non-finite coordinates" }
        return PatternPointCm(x, y)
    }

    private const val NOTCH_PROJECTION_WARNING_CM = 0.05

    private fun nearestEdge(point: PatternPointCm, boundary: List<PatternPointCm>): Triple<Int, Double, Double> {
        var bestIndex = -1
        var bestDistance = Double.POSITIVE_INFINITY
        var bestOffset = 0.0
        boundary.indices.forEach { index ->
            val start = boundary[index]
            val end = boundary[(index + 1) % boundary.size]
            val dx = end.x - start.x
            val dy = end.y - start.y
            val lengthSquared = dx * dx + dy * dy
            val t = if (lengthSquared <= 0.0) 0.0 else
                ((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared
            val clamped = max(0.0, min(1.0, t))
            val projected = PatternPointCm(start.x + clamped * dx, start.y + clamped * dy)
            val distance = point.distanceTo(projected)
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
                bestOffset = start.distanceTo(projected)
            }
        }
        require(bestIndex >= 0 && bestDistance.isFinite()) { "Unable to map notch to a boundary edge" }
        return Triple(bestIndex, bestOffset, bestDistance)
    }
}
