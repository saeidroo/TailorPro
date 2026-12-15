package ir.tailorpro.app

/**
 * اندازه‌گیری طول هندسی مسیر درزِ نگاشت‌شده روی subdivision.
 *
 * این محاسبه فقط طول هندسهٔ فعلی یال‌های گراف را می‌سنجد؛
 * برابری هندسهٔ fragment با زیرمنحنی منبع، مقدار ease و trueing
 * باید در پیش‌بررسی‌های مستقل اثبات شوند.
 */
data class PatternSubdivisionSeamLengthMeasurement(
    val referenceKey: String,
    val pieceId: String,
    val sourceEdgeId: String,
    val lengthCm: Double,
    val mappedEdgeCount: Int
)

/** اندازه‌گیری طول مسیر مرتب‌شدهٔ درز با انتگرال طول قوس خط و Bézier. */
object PatternSubdivisionSeamLengthMetrics {
    fun measure(
        mapping: PatternSubdivisionSeamReferenceMapping,
        graph: PatternSubdivisionGraph,
        toleranceCm: Double = 1e-8
    ): PatternSubdivisionSeamLengthMeasurement {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس اندازه‌گیری طول درز باید مثبت و محدود باشد."
        }
        require(mapping.referenceKey.isNotBlank() && mapping.pieceId.isNotBlank() &&
            mapping.sourceEdgeId.isNotBlank() && mapping.mappedEdges.isNotEmpty()) {
            "ارجاع درز برای اندازه‌گیری طول معتبر نیست."
        }
        val edgesById = graph.edges.associateBy { it.id }
        val verticesById = graph.vertices.associateBy { it.id }
        require(edgesById.size == graph.edges.size && verticesById.size == graph.vertices.size) {
            "شناسه‌های یال و رأس گراف باید یکتا باشند."
        }
        require(mapping.mappedEdges.map { it.graphEdgeId }.distinct().size ==
            mapping.mappedEdges.size) {
            "یک یال گراف نمی‌تواند دوبار در یک مسیر درز اندازه‌گیری شود."
        }

        var previousEndVertexId: String? = null
        var totalLength = 0.0
        mapping.mappedEdges.forEach { mapped ->
            val edge = edgesById[mapped.graphEdgeId]
                ?: throw IllegalArgumentException("یال نگاشت‌شدهٔ ${mapped.graphEdgeId} در گراف وجود ندارد.")
            require(verticesById.containsKey(edge.startVertexId) &&
                verticesById.containsKey(edge.endVertexId)) {
                "رأس ابتدا یا انتهای یال ${edge.id} در گراف وجود ندارد."
            }
            val pathStart = if (mapped.forward) edge.startVertexId else edge.endVertexId
            val pathEnd = if (mapped.forward) edge.endVertexId else edge.startVertexId
            if (previousEndVertexId != null) {
                require(previousEndVertexId == pathStart) {
                    "ترتیب یال‌های مسیر درز از نظر توپولوژی پیوسته نیست."
                }
            }
            val segmentLength = PatternSegmentArcLengthOperations.length(
                edge.geometry, toleranceCm = toleranceCm
            )
            require(segmentLength.isFinite() && segmentLength > 0.0) {
                "طول هندسی یال ${edge.id} باید مثبت و محدود باشد."
            }
            totalLength += segmentLength
            require(totalLength.isFinite()) { "طول کل مسیر درز خارج از محدوده عددی است." }
            previousEndVertexId = pathEnd
        }
        return PatternSubdivisionSeamLengthMeasurement(
            referenceKey = mapping.referenceKey,
            pieceId = mapping.pieceId,
            sourceEdgeId = mapping.sourceEdgeId,
            lengthCm = totalLength,
            mappedEdgeCount = mapping.mappedEdges.size
        )
    }
}
