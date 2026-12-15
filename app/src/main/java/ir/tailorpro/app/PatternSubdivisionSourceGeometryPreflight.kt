package ir.tailorpro.app

/**
 * اثبات می‌کند هندسهٔ هر fragment از گراف دقیقاً زیرمنحنیِ بازهٔ پارامتری
 * ثبت‌شده از segment منبع است. هیچ projection یا مقایسهٔ نمونه‌ای انجام نمی‌شود.
 */
data class PatternSubdivisionSourceGeometryPreflight(
    val pieceId: String,
    val validatedFragmentCount: Int,
    val maximumControlPointDeviationCm: Double
)

object PatternSubdivisionSourceGeometryPreflightResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        graph: PatternSubdivisionGraph,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionSourceGeometryPreflight {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس تطابق هندسهٔ منبع باید مثبت و محدود باشد."
        }
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف subdivision معتبر نیست: ${validation.errors.joinToString()}"
        }
        val sourceEdges = piece.edges.associateBy { it.id }
        require(sourceEdges.size == piece.edges.size) {
            "شناسهٔ لبه‌های منبع باید یکتا باشد."
        }
        var checked = 0
        var maximumDeviation = 0.0

        fun deviation(a: PatternPointCm, b: PatternPointCm): Double =
            a.distanceTo(b)

        fun compare(actual: PatternSegment, expected: PatternSegment, edgeId: String) {
            require((actual is PatternSegment.Line) == (expected is PatternSegment.Line)) {
                "نوع هندسهٔ fragment لبهٔ منبع $edgeId با segment اصلی یکسان نیست."
            }
            val pointsActual: List<PatternPointCm>
            val pointsExpected: List<PatternPointCm>
            when {
                actual is PatternSegment.Line && expected is PatternSegment.Line -> {
                    pointsActual = listOf(actual.start, actual.end)
                    pointsExpected = listOf(expected.start, expected.end)
                }
                actual is PatternSegment.CubicBezier && expected is PatternSegment.CubicBezier -> {
                    pointsActual = listOf(actual.start, actual.control1, actual.control2, actual.end)
                    pointsExpected = listOf(expected.start, expected.control1, expected.control2, expected.end)
                }
                else -> error("نوع segment پشتیبانی نمی‌شود.")
            }
            pointsActual.zip(pointsExpected).forEachIndexed { index, (a, e) ->
                val delta = deviation(a, e)
                maximumDeviation = maxOf(maximumDeviation, delta)
                require(delta <= toleranceCm) {
                    "هندسهٔ fragment لبهٔ منبع $edgeId در نقطهٔ کنترلی $index با زیرمنحنی منبع تطابق ندارد."
                }
            }
        }

        graph.edges.forEach { graphEdge ->
            val source = graphEdge.source
            if (source.kind != PatternSubdivisionSourceKind.CONTOUR_EDGE) return@forEach
            val sourceEdge = sourceEdges[source.sourceId]
                ?: throw IllegalArgumentException("لبهٔ منبع ${source.sourceId} در قطعه وجود ندارد.")
            require(source.segmentIndex in sourceEdge.segments.indices) {
                "شمارهٔ segment منبع برای fragment ${graphEdge.id} نامعتبر است."
            }
            val low = minOf(source.startT, source.endT)
            val high = maxOf(source.startT, source.endT)
            require(high > low) { "بازهٔ پارامتری fragment ${graphEdge.id} تهی است." }
            val original = sourceEdge.segments[source.segmentIndex]
            val expectedForward = when {
                low == 0.0 && high == 1.0 -> original
                low == 0.0 -> PatternSegmentOperations.splitAt(original, high).first
                high == 1.0 -> PatternSegmentOperations.splitAt(original, low).second
                else -> {
                    val first = PatternSegmentOperations.splitAt(original, low).second
                    val relativeEnd = (high - low) / (1.0 - low)
                    PatternSegmentOperations.splitAt(first, relativeEnd).first
                }
            }
            val expected = if (source.endT > source.startT) expectedForward
                else PatternSegmentOperations.reversed(listOf(expectedForward)).single()
            compare(graphEdge.geometry, expected, source.sourceId)
            checked++
        }

        require(checked > 0) {
            "گراف هیچ fragment مرزی با منشأ contour برای تطبیق هندسی ندارد."
        }
        return PatternSubdivisionSourceGeometryPreflight(
            pieceId = piece.id,
            validatedFragmentCount = checked,
            maximumControlPointDeviationCm = maximumDeviation
        )
    }
}
