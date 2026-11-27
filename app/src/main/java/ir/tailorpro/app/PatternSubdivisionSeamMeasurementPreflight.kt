package ir.tailorpro.app

/** خروجی یکپارچهٔ اثبات منبع، نگاشت مسیر و اندازه‌گیری طول درزها. */
data class PatternSubdivisionSeamMeasurementPreflight(
    val pieceId: String,
    val dartId: String,
    val sourceGeometry: PatternSubdivisionSourceGeometryPreflight,
    val measurements: List<PatternSubdivisionSeamLengthMeasurement>,
    val seamJoinComparisons: List<PatternSubdivisionSeamJoinLengthComparison>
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
            measurements = measurements,
            seamJoinComparisons = PatternSubdivisionSeamJoinLengthComparator.compareLocalJoins(
                document, piece.id, measurements
            )
        )
    }
}

/** مقایسهٔ طول دو مسیر یک SeamJoin؛ Ease به‌صورت اختلاف علامت‌دار second-first تعریف می‌شود. */
data class PatternSubdivisionSeamJoinLengthComparison(
    val seamJoinId: String,
    val firstLengthCm: Double,
    val secondLengthCm: Double,
    val actualEaseCm: Double,
    val expectedEaseCm: Double,
    val easeDeviationCm: Double,
    val isWithinTolerance: Boolean
)

/**
 * فقط SeamJoinهایی را مقایسه می‌کند که هر دو مسیرشان کاملاً داخل قطعهٔ جاری است.
 * مسیر چندقطعه‌ای تا زمان وجود تبدیل مختصات assembly در این مقایسه وارد نمی‌شود.
 */
object PatternSubdivisionSeamJoinLengthComparator {
    fun compareLocalJoins(
        document: TailorPatternDocument,
        pieceId: String,
        measurements: List<PatternSubdivisionSeamLengthMeasurement>,
        toleranceCm: Double = 0.1
    ): List<PatternSubdivisionSeamJoinLengthComparison> {
        require(pieceId.isNotBlank())
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "تلرانس اختلاف Ease باید محدود و نامنفی باشد."
        }
        val byKey = measurements.associateBy { it.referenceKey }
        require(byKey.size == measurements.size) {
            "کلید اندازه‌گیری مسیر درز باید یکتا باشد."
        }
        return document.seamJoins.mapNotNull { join ->
            val refs = join.firstPath.edges + join.secondPath.edges
            if (refs.isEmpty() || refs.any { it.pieceId != pieceId }) return@mapNotNull null
            val first = join.firstPath.edges.mapIndexed { index, _ ->
                byKey["seam-join:${join.id}:first:$index"]
                    ?: throw IllegalArgumentException("اندازه‌گیری مسیر اول SeamJoin ${join.id} ناقص است.")
            }.sumOf { it.lengthCm }
            val second = join.secondPath.edges.mapIndexed { index, _ ->
                byKey["seam-join:${join.id}:second:$index"]
                    ?: throw IllegalArgumentException("اندازه‌گیری مسیر دوم SeamJoin ${join.id} ناقص است.")
            }.sumOf { it.lengthCm }
            val actualEase = second - first
            val deviation = actualEase - join.expectedEaseCm
            PatternSubdivisionSeamJoinLengthComparison(
                seamJoinId = join.id,
                firstLengthCm = first,
                secondLengthCm = second,
                actualEaseCm = actualEase,
                expectedEaseCm = join.expectedEaseCm,
                easeDeviationCm = deviation,
                isWithinTolerance = kotlin.math.abs(deviation) <= toleranceCm
            )
        }
    }
}
