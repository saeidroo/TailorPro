package ir.tailorpro.app

/** خروجی یکپارچهٔ اثبات منبع، نگاشت مسیر و اندازه‌گیری طول درزها. */
data class PatternSubdivisionSeamMeasurementPreflight(
    val pieceId: String,
    val dartId: String,
    val sourceGeometry: PatternSubdivisionSourceGeometryPreflight,
    val measurements: List<PatternSubdivisionSeamLengthMeasurement>
)

/**
 * اتصال سخت‌گیرانهٔ fold plan، گراف واقعی، نگاشت مرجع درز و طول هندسی.
 *
 * این resolver عمداً Ease را تفسیر نمی‌کند و هیچ هندسه‌ای را تغییر نمی‌دهد.
 */
object PatternSubdivisionSeamMeasurementPreflightResolver {
    fun resolve(
        document: TailorPatternDocument,
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        graph: PatternSubdivisionGraph,
        sourceToleranceCm: Double = 1e-7,
        lengthToleranceCm: Double = 1e-8
    ): PatternSubdivisionSeamMeasurementPreflight {
        require(piece.id == foldPlan.pieceId) {
            "قطعه و طرح تا باید یک شناسه داشته باشند."
        }
        val graphValidation = PatternSubdivisionGraphValidator.validate(
            graph, sourceToleranceCm
        )
        require(graphValidation.isValid) {
            "گراف جاری معتبر نیست: ${graphValidation.errors.joinToString()}"
        }
        val edges = graph.edges.associateBy { it.id }
        val vertices = graph.vertices.associateBy { it.id }
        require(graph.faces.any { it.id == foldPlan.movingFaceId } &&
            graph.faces.any { it.id == foldPlan.stationaryFaceId }) {
            "Faceهای طرح تا در گراف جاری وجود ندارند؛ احتمال استفاده از گراف دیگری وجود دارد."
        }
        require(foldPlan.sharedBoundary.isNotEmpty()) {
            "مرز مشترک طرح تا خالی است."
        }
        var previousEnd: String? = null
        foldPlan.sharedBoundary.forEach { use ->
            val edge = edges[use.edgeId]
                ?: throw IllegalArgumentException(
                    "یال مرز مشترک ${use.edgeId} در گراف اندازه‌گیری وجود ندارد؛ fold plan از گراف دیگری آمده است."
                )
            require(edge.source.kind == PatternSubdivisionSourceKind.GENERATED_CUT) {
                "مرز مشترک طرح تا باید از یال برش تولیدشده تشکیل شود."
            }
            val movingSide = if (use.forward) edge.leftFaceId else edge.rightFaceId
            val stationarySide = if (use.forward) edge.rightFaceId else edge.leftFaceId
            require(movingSide == foldPlan.movingFaceId &&
                stationarySide == foldPlan.stationaryFaceId) {
                "مالکیت Face مرز مشترک با طرح تا تطابق ندارد."
            }
            val start = if (use.forward) edge.startVertexId else edge.endVertexId
            val end = if (use.forward) edge.endVertexId else edge.startVertexId
            require(vertices.containsKey(start) && vertices.containsKey(end)) {
                "رأس‌های مرز مشترک در گراف جاری وجود ندارند."
            }
            if (previousEnd != null) {
                require(previousEnd == start) {
                    "زنجیره مرز مشترک در گراف جاری پیوسته نیست."
                }
            }
            previousEnd = end
        }

        val sourceProof = PatternSubdivisionSourceGeometryPreflightResolver.resolve(
            piece, graph, sourceToleranceCm
        )
        val references = PatternSubdivisionSeamReferencePreflightResolver.resolve(
            document, piece, foldPlan, graph, tolerance = sourceToleranceCm
        )
        val measurements = references.mappings.map { mapping ->
            PatternSubdivisionSeamLengthMetrics.measure(
                mapping, graph, toleranceCm = lengthToleranceCm
            )
        }
        return PatternSubdivisionSeamMeasurementPreflight(
            pieceId = piece.id,
            dartId = foldPlan.dartId,
            sourceGeometry = sourceProof,
            measurements = measurements
        )
    }
}
