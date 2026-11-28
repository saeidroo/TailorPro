package ir.tailorpro.app

import kotlin.math.abs

/**
 * یک قطعه از نگاشت ارجاع درز به یال‌های subdivision.
 * forward جهت پیمایش یال گراف در مسیر درز را مشخص می‌کند.
 */
data class PatternSubdivisionSeamMappedEdge(
    val graphEdgeId: String,
    val forward: Boolean,
    val sourceSegmentIndex: Int,
    val sourceStartT: Double,
    val sourceEndT: Double
)

data class PatternSubdivisionSeamReferenceMapping(
    val referenceKey: String,
    val pieceId: String,
    val sourceEdgeId: String,
    val reversed: Boolean,
    val mappedEdges: List<PatternSubdivisionSeamMappedEdge>
)

data class PatternSubdivisionSeamReferencePreflight(
    val pieceId: String,
    val dartId: String,
    val mappings: List<PatternSubdivisionSeamReferenceMapping>
)

/**
 * ارجاع‌های SeamPair و SeamJoin را به یال‌های subdivision نگاشت می‌کند.
 *
 * این مرحله فقط نگاشت منبع را اثبات می‌کند؛ طول درز، ease، trueing،
 * جابه‌جایی هندسه و مالکیت Face را تغییر نمی‌دهد و درباره آن‌ها ادعایی ندارد.
 */
object PatternSubdivisionSeamReferencePreflightResolver {
    fun resolve(
        document: TailorPatternDocument,
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        graph: PatternSubdivisionGraph,
        tolerance: Double = 1e-9
    ): PatternSubdivisionSeamReferencePreflight {
        require(tolerance.isFinite() && tolerance > 0.0)
        require(piece.id == foldPlan.pieceId) {
            "طرح تا و ارجاع‌های درز باید متعلق به یک قطعه باشند."
        }
        require(piece.darts.count { it.id == foldPlan.dartId } == 1) {
            "پنس طرح تا باید دقیقاً در قطعه وجود داشته باشد."
        }
        val documentPiece = document.pieces.singleOrNull { it.id == piece.id }
            ?: throw IllegalArgumentException("قطعه باید دقیقاً یک‌بار در سند وجود داشته باشد.")
        require(documentPiece == piece) {
            "نسخه قطعه با سند الگو یکسان نیست؛ پیش‌بررسی درز از snapshot متفاوت انجام نمی‌شود."
        }
        val graphValidation = PatternSubdivisionGraphValidator.validate(graph)
        require(graphValidation.isValid) {
            "گراف subdivision معتبر نیست: ${graphValidation.errors.joinToString()}"
        }

        val pieceEdges = piece.edges.associateBy { it.id }
        val mappings = mutableListOf<PatternSubdivisionSeamReferenceMapping>()

        fun mapReference(
            key: String,
            referencedPieceId: String,
            edgeId: String,
            reversed: Boolean
        ) {
            require(referencedPieceId == piece.id) {
                "ارجاع خارج از قطعهٔ جاری نباید در این پیش‌بررسی محلی مصرف شود."
            }
            val sourceEdge = pieceEdges[edgeId]
                ?: throw IllegalArgumentException("لبهٔ مرجع درز $edgeId در قطعه پیدا نشد.")
            val sourceFragments = graph.edges.filter {
                it.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE &&
                    it.source.sourceId == edgeId
            }
            require(sourceFragments.isNotEmpty()) {
                "برای لبهٔ مرجع درز $edgeId نگاشت contour در subdivision وجود ندارد."
            }

            val ordered = sourceFragments.sortedWith(
                compareBy<PatternSubdivisionEdge> { it.source.segmentIndex }
                    .thenBy { minOf(it.source.startT, it.source.endT) }
            )
            val bySegment = ordered.groupBy { it.source.segmentIndex }
            require(bySegment.keys == sourceEdge.segments.indices.toSet()) {
                "نگاشت لبهٔ درز $edgeId همه segmentهای منبع را پوشش نمی‌دهد."
            }

            val graphVerticesById = graph.vertices.associateBy { it.id }
            val forwardFragments = mutableListOf<PatternSubdivisionSeamMappedEdge>()
            var previousSourceEndVertexId: String? = null
            sourceEdge.segments.indices.forEach { segmentIndex ->
                val fragments = bySegment[segmentIndex].orEmpty()
                    .sortedBy { minOf(it.source.startT, it.source.endT) }
                require(fragments.isNotEmpty()) {
                    "segment $segmentIndex از لبهٔ درز $edgeId نگاشت نشده است."
                }
                var cursor = 0.0
                fragments.forEach { fragment ->
                    val low = minOf(fragment.source.startT, fragment.source.endT)
                    val high = maxOf(fragment.source.startT, fragment.source.endT)
                    require(abs(low - cursor) <= tolerance) {
                        "نگاشت segment $segmentIndex از لبهٔ درز $edgeId دارای شکاف یا هم‌پوشانی است."
                    }
                    require(high > low + tolerance) {
                        "قطعهٔ نگاشت‌شدهٔ لبهٔ درز $edgeId بازهٔ پارامتری ناچیز دارد."
                    }
                    cursor = high
                    val sourceForward = fragment.source.endT > fragment.source.startT
                    val sourceStartVertexId = if (sourceForward) fragment.startVertexId else fragment.endVertexId
                    val sourceEndVertexId = if (sourceForward) fragment.endVertexId else fragment.startVertexId
                    require(graphVerticesById.containsKey(sourceStartVertexId) &&
                        graphVerticesById.containsKey(sourceEndVertexId)) {
                        "رأس ابتدا یا انتهای قطعهٔ نگاشت‌شدهٔ $edgeId وجود ندارد."
                    }
                    if (previousSourceEndVertexId != null) {
                        require(previousSourceEndVertexId == sourceStartVertexId) {
                            "قطعات نگاشت‌شدهٔ لبهٔ درز $edgeId از نظر توپولوژی پیوسته نیستند."
                        }
                    }
                    previousSourceEndVertexId = sourceEndVertexId
                    forwardFragments += PatternSubdivisionSeamMappedEdge(
                        graphEdgeId = fragment.id,
                        forward = sourceForward,
                        sourceSegmentIndex = segmentIndex,
                        sourceStartT = fragment.source.startT,
                        sourceEndT = fragment.source.endT
                    )
                }
                require(abs(cursor - 1.0) <= tolerance) {
                    "نگاشت segment $segmentIndex از لبهٔ درز $edgeId تا انتهای منبع را پوشش نمی‌دهد."
                }
            }

            require(forwardFragments.map { it.graphEdgeId }.distinct().size == forwardFragments.size) {
                "یک یال subdivision نمی‌تواند چند بار برای یک ارجاع درز مصرف شود."
            }
            val pathOrdered = if (reversed) {
                forwardFragments.asReversed().map { it.copy(forward = !it.forward) }
            } else {
                forwardFragments
            }
            mappings += PatternSubdivisionSeamReferenceMapping(
                referenceKey = key,
                pieceId = piece.id,
                sourceEdgeId = edgeId,
                reversed = reversed,
                mappedEdges = pathOrdered
            )
        }

        document.seamPairs.forEach { pair ->
            listOf("first" to pair.resolvedFirstPath(), "second" to pair.resolvedSecondPath())
                .forEach { (side, path) ->
                    path.edges.forEachIndexed { index, ref ->
                        if (ref.pieceId == piece.id) mapReference(
                            "seam-pair:${pair.id}:$side:$index", ref.pieceId, ref.edgeId, ref.reversed
                        )
                    }
                }
        }
        document.seamJoins.forEach { join ->
            fun inspectPath(side: String, path: PatternSeamPath) {
                path.edges.forEachIndexed { index, ref ->
                    if (ref.pieceId == piece.id) {
                        mapReference(
                            "seam-join:${join.id}:$side:$index",
                            ref.pieceId,
                            ref.edgeId,
                            ref.reversed
                        )
                    }
                }
            }
            inspectPath("first", join.firstPath)
            inspectPath("second", join.secondPath)
        }

        return PatternSubdivisionSeamReferencePreflight(
            pieceId = piece.id,
            dartId = foldPlan.dartId,
            mappings = mappings
        )
    }
}
