package ir.tailorpro.app

import kotlin.math.abs

/** نوع منشأ یک یال در گراف تقسیم‌بندی صفحهٔ الگو. */
enum class PatternSubdivisionSourceKind {
    CONTOUR_EDGE,
    INTERNAL_LINE,
    INTERNAL_PATH,
    GENERATED_CUT
}

/**
 * نگاشت دقیق یک یال توپولوژیک به قطعه‌ای از segment منبع.
 * پارامترها می‌توانند کاهشی باشند تا جهت معکوس نیز بدون ابهام ثبت شود.
 */
data class PatternSubdivisionSourceRef(
    val kind: PatternSubdivisionSourceKind,
    val sourceId: String,
    val segmentIndex: Int,
    val startT: Double,
    val endT: Double
) {
    init {
        require(sourceId.isNotBlank())
        require(segmentIndex >= 0)
        require(startT.isFinite() && endT.isFinite())
        require(startT in 0.0..1.0 && endT in 0.0..1.0 && startT != endT)
    }
}

/** رأس پایدار در subdivision؛ مختصات بر حسب سانتی‌متر است. */
data class PatternSubdivisionVertex(
    val id: String,
    val point: PatternPointCm
)

/**
 * یال جهت‌دار گراف. leftFaceId/rightFaceId نسبت به جهت startVertexId → endVertexId
 * تعریف می‌شوند. null یعنی آن سمت به face محدودشده‌ای در این subdivision تعلق ندارد.
 */
data class PatternSubdivisionEdge(
    val id: String,
    val startVertexId: String,
    val endVertexId: String,
    val geometry: PatternSegment,
    val source: PatternSubdivisionSourceRef,
    val leftFaceId: String? = null,
    val rightFaceId: String? = null
)

/** استفادهٔ جهت‌دار از یک یال در چرخهٔ مرز face. */
data class PatternSubdivisionBoundaryUse(
    val edgeId: String,
    val forward: Boolean
)

/** قطعه‌ای از خط راهنما که هندسه‌اش حفظ می‌شود اما در تقسیم‌بندی face شرکت نمی‌کند. */
data class PatternSubdivisionGuideSegment(
    val geometry: PatternSegment,
    val source: PatternSubdivisionSourceRef
)

/**
 * خط/مسیر سازندهٔ غیرتوپولوژیک. وجود آن به‌تنهایی به معنی cut edge نیست.
 * برای خطوط داخلی، هر segment نگاشت مستقل به segment منبع خود را دارد.
 */
data class PatternSubdivisionGuide(
    val id: String,
    val segments: List<PatternSubdivisionGuideSegment>
)

/** یک face محدودشده با چرخهٔ مرتب و بستهٔ نیم‌لبه‌ها. */
data class PatternSubdivisionFace(
    val id: String,
    /** چرخهٔ اصلی مرز face؛ برای سازگاری سازنده‌های قبلی حفظ شده است. */
    val boundary: List<PatternSubdivisionBoundaryUse>,
    /** چرخه‌های مرزی دیگر، مانند مرز حفره‌ها؛ هر چرخه مستقل و جهت‌دار است. */
    val additionalBoundaries: List<List<PatternSubdivisionBoundaryUse>> = emptyList()
) {
    val boundaryCycles: List<List<PatternSubdivisionBoundaryUse>>
        get() = listOf(boundary) + additionalBoundaries
}

/**
 * گراف تقسیم‌بندی صفحهٔ یک قطعهٔ الگو.
 *
 * این IR فقط اتصال، منشأ هندسه و مالکیت سمت چپ/راست را ثبت می‌کند؛
 * ساخت خودکار گراف از خطوط ترسیم، تشخیص تقاطع منحنی‌ها و عملیات چرخش در دامنهٔ آن نیستند.
 */
data class PatternSubdivisionGraph(
    val vertices: List<PatternSubdivisionVertex>,
    val edges: List<PatternSubdivisionEdge>,
    val faces: List<PatternSubdivisionFace>,
    /** خطوط و مسیرهای راهنما؛ عمداً از یال‌های توپولوژیک جدا نگه داشته می‌شوند. */
    val guides: List<PatternSubdivisionGuide> = emptyList()
)

data class PatternSubdivisionGraphValidation(
    val errors: List<String>,
    val vertexCount: Int,
    val edgeCount: Int,
    val faceCount: Int
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * انتگرال دقیق مساحت علامت‌دار برای قطعات خطی و بزیه مکعبی.
 * مشتق حاصل‌ضرب چندجمله‌ای تا درجه پنج است؛ گاوس سه‌نقطه‌ای آن را دقیق انتگرال می‌گیرد.
 */
object PatternSubdivisionGeometryMetrics {
    private val nodes = doubleArrayOf(
        0.1127016653792583,
        0.5,
        0.8872983346207417
    )
    private val weights = doubleArrayOf(5.0 / 18.0, 8.0 / 18.0, 5.0 / 18.0)

    private fun signedAreaContribution(
        segment: PatternSegment,
        origin: PatternPointCm
    ): Double {
        fun relative(point: PatternPointCm) =
            PatternPointCm(point.x - origin.x, point.y - origin.y)

        val start = relative(segment.start)
        val end = relative(segment.end)
        val control1 = if (segment is PatternSegment.CubicBezier) relative(segment.control1) else null
        val control2 = if (segment is PatternSegment.CubicBezier) relative(segment.control2) else null

        fun value(t: Double): Double {
            return when (segment) {
                is PatternSegment.Line -> {
                    val dx = end.x - start.x
                    val dy = end.y - start.y
                    val x = start.x + dx * t
                    val y = start.y + dy * t
                    x * dy - y * dx
                }
                is PatternSegment.CubicBezier -> {
                    val c1 = requireNotNull(control1)
                    val c2 = requireNotNull(control2)
                    val u = 1.0 - t
                    val x = u * u * u * start.x +
                        3.0 * u * u * t * c1.x +
                        3.0 * u * t * t * c2.x +
                        t * t * t * end.x
                    val y = u * u * u * start.y +
                        3.0 * u * u * t * c1.y +
                        3.0 * u * t * t * c2.y +
                        t * t * t * end.y
                    val dx = 3.0 * u * u * (c1.x - start.x) +
                        6.0 * u * t * (c2.x - c1.x) +
                        3.0 * t * t * (end.x - c2.x)
                    val dy = 3.0 * u * u * (c1.y - start.y) +
                        6.0 * u * t * (c2.y - c1.y) +
                        3.0 * t * t * (end.y - c2.y)
                    x * dy - y * dx
                }
            }
        }
        return 0.5 * nodes.indices.sumOf { weights[it] * value(nodes[it]) }
    }

    fun signedAreaContribution(segment: PatternSegment): Double =
        signedAreaContribution(segment, segment.start)

    /**
     * انتقال مبدأ به ابتدای چرخه، حذف جمله‌های بزرگ x*dy-y*dx را کم می‌کند؛
     * مساحت بسته تحت انتقال ناورداست، پس همهٔ segmentها باید مبدأ مشترک داشته باشند.
     */
    fun signedArea(segments: List<PatternSegment>): Double {
        val origin = segments.firstOrNull()?.start ?: return 0.0
        return segments.sumOf { signedAreaContribution(it, origin) }
    }
}

/**
 * ساخت گراف پایه از contour موجود قطعه.
 * اتصال رأس‌ها فقط با برابری دقیق مختصات پذیرفته می‌شود؛ هیچ snapping یا projection انجام نمی‌شود.
 * خطوط داخلی عمداً وارد face مرزی نمی‌شوند؛ افزودن برش داخلی مرحلهٔ جداگانه‌ای است.
 */
object PatternSubdivisionGraphFactory {
    fun fromPieceContour(piece: PatternPieceGeometry): PatternSubdivisionGraph {
        require(piece.id.isNotBlank())
        require(piece.edges.isNotEmpty()) { "قطعه برای ساخت subdivision باید حداقل یک edge داشته باشد." }
        require(piece.edges.map { it.id }.distinct().size == piece.edges.size) {
            "شناسهٔ edgeهای قطعه باید یکتا باشد."
        }
        require(piece.internalLines.map { it.id }.distinct().size == piece.internalLines.size) {
            "شناسهٔ خط‌های داخلی قطعه باید یکتا باشد."
        }
        require(piece.internalPaths.map { it.id }.distinct().size == piece.internalPaths.size) {
            "شناسهٔ مسیرهای داخلی قطعه باید یکتا باشد."
        }
        val sourceSegments = piece.edges.flatMap { edge ->
            require(edge.id.isNotBlank() && edge.segments.isNotEmpty()) {
                "هر edge باید شناسه و حداقل یک segment داشته باشد."
            }
            require(edge.seamAllowanceCm.isFinite() && edge.seamAllowanceCm >= 0.0) {
                "زاپاس دوخت edge باید محدود و نامنفی باشد."
            }
            edge.segments.mapIndexed { index, segment ->
                require(segment.start.isFinite() && segment.end.isFinite()) {
                    "مختصات ابتدا و انتهای segment باید محدود باشد."
                }
                if (segment is PatternSegment.CubicBezier) {
                    require(segment.control1.isFinite() && segment.control2.isFinite()) {
                        "کنترل‌پوینت‌های منحنی باید محدود باشند."
                    }
                }
                Triple(edge, index, segment)
            }
        }
        require(sourceSegments.size >= 3) { "Contour برای تشکیل face حداقل به سه segment نیاز دارد." }

        val firstPoint = sourceSegments.first().third.start
        require(firstPoint.isFinite())
        val vertices = mutableListOf<PatternSubdivisionVertex>()
        val edges = mutableListOf<PatternSubdivisionEdge>()
        val boundary = mutableListOf<PatternSubdivisionBoundaryUse>()
        var currentPoint = firstPoint
        var currentVertexId = "${piece.id}:vertex:0"
        vertices += PatternSubdivisionVertex(currentVertexId, firstPoint)

        sourceSegments.forEachIndexed { index, (sourceEdge, segmentIndex, segment) ->
            require(segment.start == currentPoint) {
                "Contour بین segmentهای متوالی اتصال دقیق ندارد؛ اتصال حدسی مجاز نیست."
            }
            val isClosingSegment = index == sourceSegments.lastIndex
            val endVertexId = if (isClosingSegment) {
                require(segment.end == firstPoint) {
                    "Contour قطعه بسته نیست؛ آخرین نقطه باید دقیقاً با اولین نقطه برابر باشد."
                }
                vertices.first().id
            } else {
                "${piece.id}:vertex:${index + 1}".also {
                    vertices += PatternSubdivisionVertex(it, segment.end)
                }
            }
            val graphEdgeId = "${piece.id}:${sourceEdge.id}:segment:$segmentIndex"
            edges += PatternSubdivisionEdge(
                id = graphEdgeId,
                startVertexId = currentVertexId,
                endVertexId = endVertexId,
                geometry = segment,
                source = PatternSubdivisionSourceRef(
                    kind = PatternSubdivisionSourceKind.CONTOUR_EDGE,
                    sourceId = sourceEdge.id,
                    segmentIndex = segmentIndex,
                    startT = 0.0,
                    endT = 1.0
                )
            )
            boundary += PatternSubdivisionBoundaryUse(graphEdgeId, forward = true)
            currentPoint = segment.end
            currentVertexId = endVertexId
        }

        val guides = buildList {
            piece.internalLines.forEach { line ->
                require(line.id.isNotBlank() && line.points.size >= 2) {
                    "هر خط داخلی برای ثبت به‌عنوان guide باید شناسه و حداقل دو نقطه داشته باشد."
                }
                require(line.points.all { it.isFinite() }) {
                    "مختصات خط داخلی guide باید محدود باشند."
                }
                add(
                    PatternSubdivisionGuide(
                        id = "internal-line:${line.id}",
                        segments = line.points.zipWithNext().mapIndexed { index, (start, end) ->
                            PatternSubdivisionGuideSegment(
                                geometry = PatternSegment.Line(start, end),
                                source = PatternSubdivisionSourceRef(
                                    PatternSubdivisionSourceKind.INTERNAL_LINE,
                                    line.id,
                                    index,
                                    0.0,
                                    1.0
                                )
                            )
                        }
                    )
                )
            }
            piece.internalPaths.forEach { path ->
                require(path.id.isNotBlank() && path.segments.isNotEmpty()) {
                    "هر مسیر داخلی برای ثبت به‌عنوان guide باید شناسه و حداقل یک segment داشته باشد."
                }
                path.segments.forEachIndexed { index, segment ->
                    require(segment.start.isFinite() && segment.end.isFinite()) {
                        "مختصات مسیر داخلی guide باید محدود باشند."
                    }
                    if (segment is PatternSegment.CubicBezier) {
                        require(segment.control1.isFinite() && segment.control2.isFinite()) {
                            "کنترل‌پوینت‌های مسیر داخلی guide باید محدود باشند."
                        }
                    }
                    if (index > 0) {
                        require(path.segments[index - 1].end == segment.start) {
                            "segmentهای مسیر داخلی guide باید دقیقاً پیوسته باشند."
                        }
                    }
                }
                add(
                    PatternSubdivisionGuide(
                        id = "internal-path:${path.id}",
                        segments = path.segments.mapIndexed { index, segment ->
                            PatternSubdivisionGuideSegment(
                                geometry = segment,
                                source = PatternSubdivisionSourceRef(
                                    PatternSubdivisionSourceKind.INTERNAL_PATH,
                                    path.id,
                                    index,
                                    0.0,
                                    1.0
                                )
                            )
                        }
                    )
                )
            }
        }

        val faceId = "${piece.id}:fabric-face"
        val signedArea = PatternSubdivisionGeometryMetrics.signedArea(
            sourceSegments.map { it.third }
        )
        require(signedArea.isFinite() && kotlin.math.abs(signedArea) > 1e-10) {
            "Contour قطعه مساحت معتبر و غیرصفر ندارد."
        }
        val edgesWithOwnership = edges.map { edge ->
            if (signedArea > 0.0) edge.copy(leftFaceId = faceId)
            else edge.copy(rightFaceId = faceId)
        }
        // Face cycles are always traversed with their material on the left.
        // A clockwise source contour therefore needs both reversed use order
        // and reversed edge traversal; flipping only edge ownership leaves an
        // invalid face whose boundary uses select the opposite (empty) side.
        val faceBoundary = if (signedArea > 0.0) boundary else {
            boundary.asReversed().map { use -> use.copy(forward = false) }
        }
        return PatternSubdivisionGraph(
            vertices = vertices,
            edges = edgesWithOwnership,
            faces = listOf(PatternSubdivisionFace(faceId, faceBoundary)),
            guides = guides
        )
    }
}

/** اتصال یک anchor پنس به segment مشخص یک guide در subdivision. */
data class PatternSubdivisionGuideAnchor(
    val guideId: String,
    val segmentIndex: Int,
    val t: Double,
    val point: PatternPointCm
)

/** دو ساق پنس پس از resolve شدن روی guideهای نگهداری‌شده در گراف. */
data class PatternSubdivisionDartGuideAnchors(
    val dartId: String,
    val legStart: PatternSubdivisionGuideAnchor,
    val legEnd: PatternSubdivisionGuideAnchor
)

/**
 * Anchorهای پایدار پنس را به guideهای گراف وصل می‌کند؛
 * هیچ projection، snapping یا تبدیل guide به cut edge انجام نمی‌دهد.
 */
object PatternSubdivisionDartGuideAnchorResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        graph: PatternSubdivisionGraph,
        dartId: String,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternSubdivisionDartGuideAnchors {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val graphValidation = PatternSubdivisionGraphValidator.validate(
            graph,
            toleranceCm = toleranceCm
        )
        require(graphValidation.isValid) {
            "Subdivision پیش از resolve کردن anchorهای پنس معتبر نیست: ${graphValidation.errors.joinToString()}"
        }
        val dart = piece.darts.singleOrNull { it.id == dartId }
            ?: throw IllegalArgumentException("پنس یکتا با شناسه $dartId در قطعه پیدا نشد.")
        val lineAnchors = dart.internalLineAnchors
        val pathAnchors = dart.internalPathAnchors
        require((lineAnchors == null) != (pathAnchors == null)) {
            "پنس باید دقیقاً یک نوع اتصال guide داخلی داشته باشد."
        }

        fun resolveAnchor(
            guideId: String,
            sourceKind: PatternSubdivisionSourceKind,
            sourceId: String,
            segmentIndex: Int,
            t: Double,
            expectedPoint: PatternPointCm
        ): PatternSubdivisionGuideAnchor {
            require(t.isFinite() && t > 0.0 && t < 1.0) {
                "پارامتر t اتصال guide پنس باید بین صفر و یک باشد."
            }
            val guide = graph.guides.singleOrNull { it.id == guideId }
                ?: throw IllegalArgumentException("Guide $guideId در subdivision پیدا نشد.")
            val segment = guide.segments.getOrNull(segmentIndex)
                ?: throw IllegalArgumentException("Segment اتصال در guide $guideId معتبر نیست.")
            require(
                segment.source.kind == sourceKind &&
                    segment.source.sourceId == sourceId &&
                    segment.source.segmentIndex == segmentIndex
            ) {
                "منشأ segment اتصال guide با anchor ثبت‌شده منطبق نیست."
            }
            val point = PatternSegmentOperations.splitAt(segment.geometry, t).splitPoint
            require(point.distanceTo(expectedPoint) <= toleranceCm) {
                "نقطهٔ محاسبه‌شدهٔ anchor با ساق پنس منطبق نیست."
            }
            return PatternSubdivisionGuideAnchor(guideId, segmentIndex, t, point)
        }

        if (lineAnchors != null) {
            val resolved = PatternDartInternalLineAnchorResolver.resolve(
                piece, dartId, lineAnchors.legStart, lineAnchors.legEnd, toleranceCm
            )
            val guideId = "internal-line:${resolved.lineId}"
            return PatternSubdivisionDartGuideAnchors(
                dartId = dartId,
                legStart = resolveAnchor(
                    guideId,
                    PatternSubdivisionSourceKind.INTERNAL_LINE,
                    resolved.lineId,
                    resolved.legStart.segmentIndex,
                    resolved.legStart.t,
                    dart.legStart
                ),
                legEnd = resolveAnchor(
                    guideId,
                    PatternSubdivisionSourceKind.INTERNAL_LINE,
                    resolved.lineId,
                    resolved.legEnd.segmentIndex,
                    resolved.legEnd.t,
                    dart.legEnd
                )
            )
        }

        val anchors = requireNotNull(pathAnchors)
        val resolved = PatternDartInternalPathAnchorResolver.resolve(
            piece, dartId, anchors.legStart, anchors.legEnd, toleranceCm
        )
        return PatternSubdivisionDartGuideAnchors(
            dartId = dartId,
            legStart = resolveAnchor(
                "internal-path:${resolved.legStart.pathId}",
                PatternSubdivisionSourceKind.INTERNAL_PATH,
                resolved.legStart.pathId,
                resolved.legStart.segmentIndex,
                resolved.legStart.t,
                dart.legStart
            ),
            legEnd = resolveAnchor(
                "internal-path:${resolved.legEnd.pathId}",
                PatternSubdivisionSourceKind.INTERNAL_PATH,
                resolved.legEnd.pathId,
                resolved.legEnd.segmentIndex,
                resolved.legEnd.t,
                dart.legEnd
            )
        )
    }
}


/**
 * اتصال معنایی یک پنس به subdivision بدون تفسیر ساق‌ها به‌عنوان cut edge.
 * این feature هندسه و دستور تا را یک‌جا ثبت می‌کند؛ هیچ face split، cut،
 * rotation یا seam trueing در این مرحله انجام نمی‌شود.
 */
data class PatternSubdivisionDartFeature(
    val pieceId: String,
    val dartId: String,
    val apex: PatternPointCm,
    val legStart: PatternPointCm,
    val legEnd: PatternPointCm,
    val legStartAnchor: PatternSubdivisionGuideAnchor,
    val legEndAnchor: PatternSubdivisionGuideAnchor,
    val foldDirection: PatternDartFoldDirection,
    val excessSide: PatternDartExcessSide,
    val foldMethod: PatternDartFoldMethod,
    /** تبدیل فقط پس از اثبات برابری شعاع دو ساق ساخته می‌شود؛ هنوز روی قطعه اعمال نمی‌شود. */
    val foldTransform: PatternDartFoldTransform
)

/** گردآوری داده‌های پنس؛ دستور تا باید صریح و anchorها منطبق باشند. */
object PatternSubdivisionDartFeatureResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        graph: PatternSubdivisionGraph,
        dartId: String,
        toleranceCm: Double = PatternDartFoldTransform.DEFAULT_TOLERANCE_CM
    ): PatternSubdivisionDartFeature {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس feature پنس باید مثبت و معتبر باشد."
        }
        val dart = piece.darts.singleOrNull { it.id == dartId }
            ?: throw IllegalArgumentException("پنس یکتا با شناسه $dartId در قطعه پیدا نشد.")
        require(dart.apex.isFinite() && dart.legStart.isFinite() && dart.legEnd.isFinite()) {
            "مختصات رأس و ساق‌های پنس باید معتبر باشند."
        }
        require(dart.foldDirection != PatternDartFoldDirection.UNSPECIFIED) {
            "جهت خواب پنس مشخص نشده است."
        }
        require(dart.excessSide != PatternDartExcessSide.UNSPECIFIED) {
            "سمت اضافه پارچه در پنس مشخص نشده است."
        }
        require(dart.foldMethod != PatternDartFoldMethod.UNSPECIFIED) {
            "روش شکل‌دهی اضافه پنس مشخص نشده است."
        }
        require(dart.legStart.distanceTo(dart.legEnd) > toleranceCm) {
            "دو ساق پنس باید از یکدیگر فاصله داشته باشند."
        }
        // پیش‌شرط هندسی بستن صلب: دو ساق باید از رأس طول برابر داشته باشند.
        // این تبدیل صرفاً در plan ذخیره می‌شود و هنوز هیچ هندسه‌ای را تغییر نمی‌دهد.
        val foldTransform = PatternDartFoldTransform.from(dart, toleranceCm)
        val anchors = PatternSubdivisionDartGuideAnchorResolver.resolve(
            piece = piece, graph = graph, dartId = dartId, toleranceCm = toleranceCm
        )
        require(
            anchors.legStart.point.distanceTo(dart.legStart) <= toleranceCm &&
                anchors.legEnd.point.distanceTo(dart.legEnd) <= toleranceCm
        ) {
            "Anchorهای subdivision با ساق‌های ثبت‌شده در پنس منطبق نیستند."
        }
        return PatternSubdivisionDartFeature(
            pieceId = piece.id,
            dartId = dart.id,
            apex = dart.apex,
            legStart = dart.legStart,
            legEnd = dart.legEnd,
            legStartAnchor = anchors.legStart,
            legEndAnchor = anchors.legEnd,
            foldDirection = dart.foldDirection,
            excessSide = dart.excessSide,
            foldMethod = dart.foldMethod,
            foldTransform = foldTransform
        )
    }
}


/**
 * طرح صریح مرز ناحیه‌ای که قرار است حول رأس پنس بچرخد.
 * این طرح فقط وقتی ساخته می‌شود که دو Face متمایز با زنجیره‌ای از
 * یال‌های برشِ مشترک و جهت‌دار به هم متصل باشند.
 * هیچ هندسه‌ای را تغییر نمی‌دهد و خودش انتخاب movingFace را حدس نمی‌زند.
 */
data class PatternSubdivisionDartFoldRegionPlan(
    val pieceId: String,
    val dartId: String,
    val movingFaceId: String,
    val stationaryFaceId: String,
    val sharedBoundary: List<PatternSubdivisionBoundaryUse>,
    val foldTransform: PatternDartFoldTransform
)

object PatternSubdivisionDartFoldRegionPlanResolver {
    fun resolve(
        feature: PatternSubdivisionDartFeature,
        graph: PatternSubdivisionGraph,
        movingFaceId: String,
        stationaryFaceId: String,
        sharedBoundary: List<PatternSubdivisionBoundaryUse>,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionDartFoldRegionPlan {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس مرز ناحیه باید مثبت و معتبر باشد."
        }
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف subdivision معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        require(movingFaceId.isNotBlank() && stationaryFaceId.isNotBlank() &&
            movingFaceId != stationaryFaceId) {
            "ناحیه متحرک و ثابت باید دو Face متمایز و مشخص باشند."
        }
        require(graph.faces.any { it.id == movingFaceId }) {
            "Face ناحیه متحرک در گراف وجود ندارد."
        }
        require(graph.faces.any { it.id == stationaryFaceId }) {
            "Face ناحیه ثابت در گراف وجود ندارد."
        }
        require(sharedBoundary.isNotEmpty()) {
            "مرز مشترک ناحیه متحرک و ثابت نباید خالی باشد."
        }
        require(sharedBoundary.map { it.edgeId }.distinct().size == sharedBoundary.size) {
            "هر یال مرز مشترک فقط یک بار می‌تواند در زنجیره ظاهر شود."
        }

        val edges = graph.edges.associateBy { it.id }
        val vertices = graph.vertices.associateBy { it.id }
        sharedBoundary.forEachIndexed { index, use ->
            val edge = edges[use.edgeId]
                ?: throw IllegalArgumentException("یال مرز مشترک ${use.edgeId} در گراف وجود ندارد.")
            require(edge.source.kind == PatternSubdivisionSourceKind.GENERATED_CUT) {
                "یال ${edge.id} برش تولیدشده و صریح نیست؛ guide یا contour را نمی‌توان مرز برش فرض کرد."
            }
            val movingSide = if (use.forward) edge.leftFaceId else edge.rightFaceId
            val stationarySide = if (use.forward) edge.rightFaceId else edge.leftFaceId
            require(movingSide == movingFaceId && stationarySide == stationaryFaceId) {
                "جهت یا مالکیت یال ${edge.id} با Face متحرک/ثابت اعلام‌شده سازگار نیست."
            }
            if (index > 0) {
                val previousUse = sharedBoundary[index - 1]
                val previous = edges.getValue(previousUse.edgeId)
                val previousEnd = if (previousUse.forward) previous.endVertexId else previous.startVertexId
                val currentStart = if (use.forward) edge.startVertexId else edge.endVertexId
                require(previousEnd == currentStart) {
                    "زنجیره مرز مشترک در یال ${edge.id} پیوسته نیست."
                }
            }
            require(vertices.containsKey(edge.startVertexId) && vertices.containsKey(edge.endVertexId)) {
                "رأس‌های یال مرز مشترک ${edge.id} در گراف موجود نیستند."
            }
        }

        return PatternSubdivisionDartFoldRegionPlan(
            pieceId = feature.pieceId,
            dartId = feature.dartId,
            movingFaceId = movingFaceId,
            stationaryFaceId = stationaryFaceId,
            sharedBoundary = sharedBoundary.toList(),
            foldTransform = feature.foldTransform
        )
    }
}


/** مالکیت صریح یک metadata item نسبت به دو ناحیه پس از subdivision. */
enum class PatternSubdivisionMetadataDisposition {
    MOVING_FACE,
    STATIONARY_FACE,
    REQUIRES_SPLIT,
    UNRESOLVED
}

data class PatternSubdivisionMetadataAssignment(
    val metadataId: String,
    val disposition: PatternSubdivisionMetadataDisposition
)

/**
 * موجودی metadata که باید پیش از هر تغییر هندسه تعیین تکلیف شود.
 * شناسه‌ها فقط inventory هستند و به‌تنهایی ادعای انتقال یا remapping نمی‌کنند.
 */
data class PatternSubdivisionMetadataInventory(
    val pieceId: String,
    val metadataIds: List<String>
) {
    init {
        require(pieceId.isNotBlank())
        require(metadataIds.none(String::isBlank))
        require(metadataIds.distinct().size == metadataIds.size) {
            "شناسه metadata در inventory باید یکتا باشد."
        }
    }
}

data class PatternSubdivisionMetadataOwnershipPlan(
    val dartId: String,
    val movingFaceId: String,
    val stationaryFaceId: String,
    val inventory: PatternSubdivisionMetadataInventory,
    val assignments: List<PatternSubdivisionMetadataAssignment>
)

object PatternSubdivisionMetadataOwnershipPreflight {
    fun inventory(
        document: TailorPatternDocument,
        piece: PatternPieceGeometry
    ): PatternSubdivisionMetadataInventory {
        val documentPiece = document.pieces.singleOrNull { it.id == piece.id }
            ?: throw IllegalArgumentException("قطعه باید دقیقاً یک‌بار در سند الگو وجود داشته باشد.")
        require(documentPiece == piece) {
            "نسخه قطعه با سند الگو یکسان نیست؛ موجودی metadata از snapshot متفاوت ساخته نمی‌شود."
        }
        val ids = mutableListOf<String>()
        piece.notches.forEach { ids += "notch:${it.id}" }
        if (piece.grainline != null) ids += "grainline:${piece.id}"
        piece.internalLines.forEach { ids += "internal-line:${it.id}" }
        piece.internalPaths.forEach { ids += "internal-path:${it.id}" }
        document.seamPairs.forEach { pair ->
            fun addPairSide(side: String, path: PatternSeamPath) {
                val refs = path.edges.filter { it.pieceId == piece.id }
                if (refs.size == 1) {
                    ids += "seam-pair:${pair.id}:$side"
                } else {
                    refs.forEachIndexed { index, ref ->
                        ids += "seam-pair:${pair.id}:$side:$index:${ref.edgeId}"
                    }
                }
            }
            addPairSide("first", pair.resolvedFirstPath())
            addPairSide("second", pair.resolvedSecondPath())
        }
        document.seamJoins.forEach { join ->
            join.firstPath.edges.forEachIndexed { index, ref ->
                if (ref.pieceId == piece.id) ids += "seam-join:${join.id}:first:$index:${ref.edgeId}"
            }
            join.secondPath.edges.forEachIndexed { index, ref ->
                if (ref.pieceId == piece.id) ids += "seam-join:${join.id}:second:$index:${ref.edgeId}"
            }
        }
        return PatternSubdivisionMetadataInventory(piece.id, ids)
    }

    fun resolve(
        document: TailorPatternDocument,
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        assignments: List<PatternSubdivisionMetadataAssignment>
    ): PatternSubdivisionMetadataOwnershipPlan {
        require(foldPlan.dartId in piece.darts.map { it.id }) {
            "پنس طرح تا در قطعه موردنظر وجود ندارد."
        }
        val inventory = inventory(document, piece)
        val duplicateAssignments = assignments.groupBy { it.metadataId }
            .filterValues { it.size != 1 }.keys
        require(duplicateAssignments.isEmpty()) {
            "هر metadata باید دقیقاً یک تعیین مالکیت داشته باشد: ${duplicateAssignments.joinToString()}"
        }
        val assignedIds = assignments.map { it.metadataId }.toSet()
        val inventoryIds = inventory.metadataIds.toSet()
        val missing = inventoryIds - assignedIds
        val unknown = assignedIds - inventoryIds
        require(missing.isEmpty() && unknown.isEmpty()) {
            "تعیین مالکیت metadata ناقص یا اضافی است؛ نامشخص: ${missing.joinToString()}؛ ناشناخته: ${unknown.joinToString()}"
        }
        assignments.forEach { assignment ->
            when (assignment.disposition) {
                PatternSubdivisionMetadataDisposition.MOVING_FACE,
                PatternSubdivisionMetadataDisposition.STATIONARY_FACE -> Unit
                PatternSubdivisionMetadataDisposition.REQUIRES_SPLIT ->
                    throw IllegalArgumentException(
                        "metadata نیازمند تقسیم صریح است و هنوز قابل انتقال نیست: ${assignment.metadataId}"
                    )
                PatternSubdivisionMetadataDisposition.UNRESOLVED ->
                    throw IllegalArgumentException(
                        "مالکیت metadata هنوز تعیین نشده است: ${assignment.metadataId}"
                    )
            }
        }
        return PatternSubdivisionMetadataOwnershipPlan(
            dartId = foldPlan.dartId,
            movingFaceId = foldPlan.movingFaceId,
            stationaryFaceId = foldPlan.stationaryFaceId,
            inventory = inventory,
            assignments = assignments.toList()
        )
    }
}


/**
 * درخواست صریح تقسیم یک لبه که Notchهای متصل به آن باید remap شوند.
 * first و second باید به ترتیب پیمایش لبه باشند.
 */
data class PatternSubdivisionNotchSplitRequest(
    val sourceEdgeId: String,
    val first: PatternEdgeAnchor,
    val second: PatternEdgeAnchor,
    val split: PatternEdgeIntervalSplit
)

data class PatternSubdivisionNotchRemappingPlan(
    val dartId: String,
    val sourceEdgeId: String,
    val ownership: PatternNotchBatchOwnership
)

/**
 * remapping دقیق Notchها روی یک لبهٔ تقسیم‌شده را با resolver موجود De Casteljau انجام می‌دهد.
 * این طرح فقط موقعیت و مالکیت را گزارش می‌کند؛ PatternPieceGeometry را تغییر نمی‌دهد.
 */
object PatternSubdivisionNotchRemappingPlanResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        request: PatternSubdivisionNotchSplitRequest,
        toleranceCm: Double = 1e-6
    ): PatternSubdivisionNotchRemappingPlan {
        require(foldPlan.pieceId == piece.id) {
            "طرح تا متعلق به قطعهٔ دیگری است؛ remapping بین قطعات مجاز نیست."
        }
        require(piece.darts.count { it.id == foldPlan.dartId } == 1) {
            "پنس طرح تا باید دقیقاً در قطعهٔ موردنظر وجود داشته باشد."
        }
        require(request.sourceEdgeId == request.first.edgeId &&
            request.sourceEdgeId == request.second.edgeId) {
            "هر دو anchor باید به لبهٔ منبع یکسان تعلق داشته باشند."
        }
        val ownership = PatternNotchBatchOwnershipResolver.resolve(
            piece = piece,
            sourceEdgeId = request.sourceEdgeId,
            first = request.first,
            second = request.second,
            split = request.split,
            toleranceCm = toleranceCm
        )
        return PatternSubdivisionNotchRemappingPlan(
            dartId = foldPlan.dartId,
            sourceEdgeId = request.sourceEdgeId,
            ownership = ownership
        )
    }
}


/** نتیجهٔ تعیین مالکیت Grainline؛ هنوز هیچ مختصاتی روی قطعه تغییر نمی‌کند. */
data class PatternSubdivisionGrainlineOwnershipPlan(
    val pieceId: String,
    val dartId: String,
    val grainline: PatternGrainline,
    val ownerFaceId: String
)

/**
 * تعیین مالکیت Grainline فقط برای Faceهایی با مرز کاملاً خطی.
 * کل پاره‌خط باید داخل Face بماند و تماس/تقاطع با مرز ممنوع است.
 * برای مرزهای Bézier عمداً fail-closed می‌کند تا تقریب نمونه‌برداری جایگزین اثبات نشود.
 */
object PatternSubdivisionGrainlineOwnershipResolver {
    private data class Point2(val x: Double, val y: Double)

    private fun cross(a: Point2, b: Point2, c: Point2): Double =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

    private fun aDistance(a: Point2, b: Point2): Double =
        kotlin.math.hypot(a.x - b.x, a.y - b.y)

    private fun onSegment(a: Point2, b: Point2, p: Point2, eps: Double): Boolean {
        val length = aDistance(a, b)
        val crossTolerance = eps * length
        if (!length.isFinite() || !crossTolerance.isFinite()) return false
        if (kotlin.math.abs(cross(a, b, p)) > crossTolerance) return false
        return p.x >= minOf(a.x, b.x) - eps && p.x <= maxOf(a.x, b.x) + eps &&
            p.y >= minOf(a.y, b.y) - eps && p.y <= maxOf(a.y, b.y) + eps
    }

    private fun intersects(a: Point2, b: Point2, c: Point2, d: Point2, eps: Double): Boolean {
        val abC = cross(a, b, c)
        val abD = cross(a, b, d)
        val cdA = cross(c, d, a)
        val cdB = cross(c, d, b)
        val abLength = aDistance(a, b)
        val cdLength = aDistance(c, d)
        val abTolerance = eps * abLength
        val cdTolerance = eps * cdLength
        if (!abLength.isFinite() || !cdLength.isFinite() ||
            !abTolerance.isFinite() || !cdTolerance.isFinite()) return true
        if (((abC > abTolerance && abD < -abTolerance) ||
                (abC < -abTolerance && abD > abTolerance)) &&
            ((cdA > cdTolerance && cdB < -cdTolerance) ||
                (cdA < -cdTolerance && cdB > cdTolerance))) return true
        return onSegment(a, b, c, eps) || onSegment(a, b, d, eps) ||
            onSegment(c, d, a, eps) || onSegment(c, d, b, eps)
    }

    private fun inside(point: Point2, cycles: List<List<Point2>>): Boolean {
        var crossings = 0
        cycles.forEach { polygon ->
            for (i in polygon.indices) {
                val a = polygon[i]
                val b = polygon[(i + 1) % polygon.size]
                if ((a.y > point.y) != (b.y > point.y)) {
                    val xAtY = a.x + (point.y - a.y) * (b.x - a.x) / (b.y - a.y)
                    if (xAtY > point.x) crossings++
                }
            }
        }
        return crossings % 2 == 1
    }

    fun resolve(
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        graph: PatternSubdivisionGraph,
        ownerFaceId: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionGrainlineOwnershipPlan {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(piece.id == foldPlan.pieceId) {
            "طرح تا و Grainline باید متعلق به یک قطعه باشند."
        }
        require(piece.darts.count { it.id == foldPlan.dartId } == 1) {
            "پنس طرح تا در قطعه پیدا نشد."
        }
        require(ownerFaceId == foldPlan.movingFaceId || ownerFaceId == foldPlan.stationaryFaceId) {
            "مالک Grainline باید یکی از دو Face طرح تا باشد."
        }
        val grainline = piece.grainline
            ?: throw IllegalArgumentException("قطعه Grainline ندارد.")
        require(grainline.start.isFinite() && grainline.end.isFinite() &&
            grainline.start.distanceTo(grainline.end) > toleranceCm) {
            "هندسه Grainline نامعتبر یا طول آن ناچیز است."
        }
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف subdivision معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        val face = graph.faces.singleOrNull { it.id == ownerFaceId }
            ?: throw IllegalArgumentException("Face مالک Grainline یکتا نیست.")
        val edges = graph.edges.associateBy { it.id }
        val cycles = face.boundaryCycles.map { cycle ->
            require(cycle.isNotEmpty()) { "چرخه مرزی Face خالی است." }
            cycle.map { use ->
                val edge = edges[use.edgeId]
                    ?: throw IllegalArgumentException("یال مرزی Face پیدا نشد.")
                val line = edge.geometry as? PatternSegment.Line
                    ?: throw IllegalArgumentException(
                        "مرز Bézier برای تعیین مالکیت Grainline هنوز پشتیبانی نمی‌شود."
                    )
                val p = if (use.forward) line.start else line.end
                Point2(p.x, p.y)
            }
        }
        require(cycles.all { it.size >= 3 }) { "هر چرخه Face حداقل سه رأس لازم دارد." }
        val a = Point2(grainline.start.x, grainline.start.y)
        val b = Point2(grainline.end.x, grainline.end.y)
        require(inside(a, cycles) && inside(b, cycles)) {
            "هر دو انتهای Grainline باید داخل Face انتخاب‌شده باشند."
        }
        cycles.forEach { polygon ->
            for (i in polygon.indices) {
                val c = polygon[i]
                val next = polygon[(i + 1) % polygon.size]
                require(!intersects(a, b, c, next, toleranceCm)) {
                    "Grainline با مرز Face تماس یا تقاطع دارد و نمی‌تواند یکپارچه به آن نسبت داده شود."
                }
            }
        }
        val midpoint = Point2((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
        require(inside(midpoint, cycles)) {
            "Grainline در تمام طول داخل Face انتخاب‌شده باقی نمی‌ماند."
        }
        return PatternSubdivisionGrainlineOwnershipPlan(
            pieceId = piece.id,
            dartId = foldPlan.dartId,
            grainline = grainline,
            ownerFaceId = ownerFaceId
        )
    }
}


/** طرح مالکیت یک خط داخلی چندنقطه‌ای روی یک Face مشخص. */
data class PatternSubdivisionInternalLineOwnershipPlan(
    val pieceId: String,
    val dartId: String,
    val internalLineId: String,
    val ownerFaceId: String,
    val segmentCount: Int
)

/**
 * هر قطعهٔ خط داخلی را مستقل با resolver محافظه‌کار Grainline کنترل می‌کند.
 * فقط polyline خطی پذیرفته می‌شود؛ مسیرهای منحنی در resolver جداگانه بررسی خواهند شد.
 */
object PatternSubdivisionInternalLineOwnershipResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        graph: PatternSubdivisionGraph,
        internalLineId: String,
        ownerFaceId: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionInternalLineOwnershipPlan {
        require(piece.id == foldPlan.pieceId) {
            "طرح تا و خط داخلی باید متعلق به یک قطعه باشند."
        }
        val line = piece.internalLines.singleOrNull { it.id == internalLineId }
            ?: throw IllegalArgumentException("خط داخلی یکتا با شناسهٔ موردنظر پیدا نشد.")
        require(line.points.size >= 2) { "خط داخلی باید حداقل دو نقطه داشته باشد." }
        require(line.points.all { it.isFinite() }) { "مختصات خط داخلی باید محدود و معتبر باشند." }
        line.points.zipWithNext().forEachIndexed { index, (start, end) ->
            require(start.distanceTo(end) > toleranceCm) {
                "قطعهٔ شمارهٔ $index از خط داخلی طول معتبر ندارد."
            }
            val temporaryPiece = piece.copy(
                grainline = PatternGrainline(start = start, end = end)
            )
            PatternSubdivisionGrainlineOwnershipResolver.resolve(
                temporaryPiece, foldPlan, graph, ownerFaceId, toleranceCm
            )
        }
        return PatternSubdivisionInternalLineOwnershipPlan(
            pieceId = piece.id,
            dartId = foldPlan.dartId,
            internalLineId = line.id,
            ownerFaceId = ownerFaceId,
            segmentCount = line.points.size - 1
        )
    }
}


/** طرح مالکیت یک مسیر داخلی چندبخشی روی یک Face. */
data class PatternSubdivisionInternalPathOwnershipPlan(
    val pieceId: String,
    val dartId: String,
    val internalPathId: String,
    val ownerFaceId: String,
    val segmentCount: Int
)

/**
 * مسیرهای داخلی خطی را segment به segment بررسی می‌کند.
 * Bézier فعلاً رد می‌شود تا بدون تقاطع‌یابی منحنی، مالکیت آن حدس زده نشود.
 */
object PatternSubdivisionInternalPathOwnershipResolver {
    fun resolve(
        piece: PatternPieceGeometry,
        foldPlan: PatternSubdivisionDartFoldRegionPlan,
        graph: PatternSubdivisionGraph,
        internalPathId: String,
        ownerFaceId: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionInternalPathOwnershipPlan {
        require(piece.id == foldPlan.pieceId) {
            "طرح تا و مسیر داخلی باید متعلق به یک قطعه باشند."
        }
        val path = piece.internalPaths.singleOrNull { it.id == internalPathId }
            ?: throw IllegalArgumentException("مسیر داخلی یکتا با شناسهٔ موردنظر پیدا نشد.")
        require(path.segments.isNotEmpty()) { "مسیر داخلی segment ندارد." }
        path.segments.forEachIndexed { index, segment ->
            val line = segment as? PatternSegment.Line
                ?: throw IllegalArgumentException(
                    "مسیر داخلی Bézier در این مرحله پشتیبانی نمی‌شود."
                )
            require(line.start.isFinite() && line.end.isFinite() &&
                line.start.distanceTo(line.end) > toleranceCm) {
                "segment شمارهٔ $index از مسیر داخلی هندسهٔ معتبر ندارد."
            }
            if (index > 0) {
                require(path.segments[index - 1].end == line.start) {
                    "اتصال segmentهای مسیر داخلی دقیق و پیوسته نیست."
                }
            }
            val temporaryPiece = piece.copy(
                grainline = PatternGrainline(start = line.start, end = line.end)
            )
            PatternSubdivisionGrainlineOwnershipResolver.resolve(
                temporaryPiece, foldPlan, graph, ownerFaceId, toleranceCm
            )
        }
        return PatternSubdivisionInternalPathOwnershipPlan(
            pieceId = piece.id,
            dartId = foldPlan.dartId,
            internalPathId = path.id,
            ownerFaceId = ownerFaceId,
            segmentCount = path.segments.size
        )
    }
}

/**
 * اعتبارسنجی ساختاری subdivision بدون snapping یا حدس مالکیت.
 * صحت تقاطع‌های هندسی و planar embedding باید در مرحلهٔ بعدی بررسی شود.
 */
object PatternSubdivisionGraphValidator {
    fun validate(
        graph: PatternSubdivisionGraph,
        toleranceCm: Double = 1e-7,
        minimumFaceAreaCm2: Double = 1e-8
    ): PatternSubdivisionGraphValidation {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(minimumFaceAreaCm2.isFinite() && minimumFaceAreaCm2 >= 0.0)
        val errors = mutableListOf<String>()

        fun uniqueIds(ids: List<String>, label: String) {
            if (ids.any(String::isBlank)) errors += "$label contains a blank identifier."
            if (ids.distinct().size != ids.size) errors += "$label contains duplicate identifiers."
        }
        uniqueIds(graph.vertices.map { it.id }, "Vertices")
        uniqueIds(graph.edges.map { it.id }, "Edges")
        uniqueIds(graph.faces.map { it.id }, "Faces")
        uniqueIds(graph.guides.map { it.id }, "Guides")

        val vertices = graph.vertices.associateBy { it.id }
        val edges = graph.edges.associateBy { it.id }
        val faces = graph.faces.associateBy { it.id }

        graph.vertices.forEach { vertex ->
            if (!vertex.point.isFinite()) errors += "Vertex ${vertex.id} has non-finite coordinates."
        }

        graph.guides.forEach { guide ->
            if (guide.id.isBlank()) errors += "Guide identifier cannot be blank."
            if (guide.segments.isEmpty()) errors += "Guide ${guide.id} must contain at least one segment."
            val firstSource = guide.segments.firstOrNull()?.source
            guide.segments.forEachIndexed { index, segment ->
                if (segment.source.kind !in setOf(
                        PatternSubdivisionSourceKind.INTERNAL_LINE,
                        PatternSubdivisionSourceKind.INTERNAL_PATH
                    )) {
                    errors += "Guide ${guide.id} has a source kind that is not an internal guide."
                }
                if (firstSource != null &&
                    (segment.source.kind != firstSource.kind ||
                        segment.source.sourceId != firstSource.sourceId ||
                        segment.source.segmentIndex != index)) {
                    errors += "Guide ${guide.id} has inconsistent source mapping at segment $index."
                }
                if (firstSource != null) {
                    val expectedGuideId = when (firstSource.kind) {
                        PatternSubdivisionSourceKind.INTERNAL_LINE -> "internal-line:${firstSource.sourceId}"
                        PatternSubdivisionSourceKind.INTERNAL_PATH -> "internal-path:${firstSource.sourceId}"
                        else -> null
                    }
                    if (expectedGuideId != guide.id) {
                        errors += "Guide ${guide.id} identifier does not match its source mapping."
                    }
                }
                if (!segment.geometry.start.isFinite() || !segment.geometry.end.isFinite()) {
                    errors += "Guide ${guide.id} segment $index has non-finite geometry."
                }
                if (segment.geometry is PatternSegment.CubicBezier &&
                    (!segment.geometry.control1.isFinite() || !segment.geometry.control2.isFinite())) {
                    errors += "Guide ${guide.id} segment $index has non-finite curve control points."
                }
                if (index > 0 &&
                    guide.segments[index - 1].geometry.end.distanceTo(segment.geometry.start) > toleranceCm) {
                    errors += "Guide ${guide.id} is disconnected between segments ${index - 1} and $index."
                }
            }
        }

        graph.edges.forEach { edge ->
            val start = vertices[edge.startVertexId]
            val end = vertices[edge.endVertexId]
            if (start == null || end == null) {
                errors += "Edge ${edge.id} references a missing endpoint vertex."
            } else {
                if (start.point.distanceTo(edge.geometry.start) > toleranceCm ||
                    end.point.distanceTo(edge.geometry.end) > toleranceCm) {
                    errors += "Edge ${edge.id} geometry does not match its directed endpoint vertices."
                }
            }
            if (!edge.geometry.start.isFinite() || !edge.geometry.end.isFinite()) {
                errors += "Edge ${edge.id} has non-finite geometry."
            }
            if (edge.geometry is PatternSegment.CubicBezier &&
                (!edge.geometry.control1.isFinite() || !edge.geometry.control2.isFinite())) {
                errors += "Edge ${edge.id} has non-finite curve control points."
            }
            if (edge.startVertexId == edge.endVertexId) {
                errors += "Edge ${edge.id} cannot start and end at the same vertex."
            }
            if (edge.leftFaceId != null && edge.leftFaceId !in faces) {
                errors += "Edge ${edge.id} references a missing left face."
            }
            if (edge.rightFaceId != null && edge.rightFaceId !in faces) {
                errors += "Edge ${edge.id} references a missing right face."
            }
            if (edge.leftFaceId != null && edge.leftFaceId == edge.rightFaceId) {
                errors += "Edge ${edge.id} cannot bound the same face on both sides."
            }
        }

        val faceUses = mutableMapOf<Pair<String, Boolean>, Int>()
        graph.faces.forEach { face ->
            if (face.id.isBlank()) errors += "Face identifier cannot be blank."
            if (face.boundaryCycles.isEmpty()) {
                errors += "Face ${face.id} must contain at least one boundary cycle."
                return@forEach
            }
            var totalSignedArea = 0.0
            var outerCycleOrientation = 0
            var allCyclesMeasurable = true
            val edgeIdsAcrossCycles = mutableSetOf<String>()
            val vertexIdsAcrossCycles = mutableSetOf<String>()
            face.boundaryCycles.forEachIndexed cycleLoop@{ cycleIndex, cycle ->
                if (cycle.size < 3) {
                    errors += "Face ${face.id} boundary cycle $cycleIndex must have at least three directed uses."
                    allCyclesMeasurable = false
                    return@cycleLoop
                }
                val cycleEdgeIds = cycle.map { it.edgeId }
                if (cycleEdgeIds.distinct().size != cycleEdgeIds.size) {
                    errors += "Face ${face.id} boundary cycle $cycleIndex repeats an edge."
                }
                val cycleVertexIds = cycle.mapNotNull { use ->
                    val edge = edges[use.edgeId] ?: return@mapNotNull null
                    if (use.forward) edge.startVertexId else edge.endVertexId
                }.toSet()
                if (cycleVertexIds.size != cycle.size) {
                    errors += "Face ${face.id} boundary cycle $cycleIndex repeats a boundary vertex."
                }
                if (cycleEdgeIds.any { !edgeIdsAcrossCycles.add(it) }) {
                    errors += "Face ${face.id} reuses an edge across distinct boundary cycles."
                }
                if (cycleVertexIds.any { !vertexIdsAcrossCycles.add(it) }) {
                    errors += "Face ${face.id} boundary cycles share a vertex."
                }
                cycle.forEachIndexed cycleUse@{ index, use ->
                    val edge = edges[use.edgeId]
                    if (edge == null) {
                        errors += "Face ${face.id} references missing edge ${use.edgeId}."
                        allCyclesMeasurable = false
                        return@cycleUse
                    }
                    val expectedFace = if (use.forward) edge.leftFaceId else edge.rightFaceId
                    if (expectedFace != face.id) {
                        errors += "Face ${face.id} does not own the selected side of edge ${edge.id}."
                    }
                    val key = edge.id to use.forward
                    faceUses[key] = (faceUses[key] ?: 0) + 1
                    val to = if (use.forward) edge.endVertexId else edge.startVertexId
                    val next = cycle[(index + 1) % cycle.size]
                    val nextEdge = edges[next.edgeId]
                    if (nextEdge == null) {
                        errors += "Face ${face.id} has a boundary use of a missing edge."
                        allCyclesMeasurable = false
                    } else {
                        val nextFrom = if (next.forward) nextEdge.startVertexId else nextEdge.endVertexId
                        if (to != nextFrom) {
                            errors += "Face ${face.id} boundary cycle $cycleIndex is disconnected between ${edge.id} and ${next.edgeId}."
                        }
                    }
                }
                val directedSegments = cycle.mapNotNull { use ->
                    val edge = edges[use.edgeId] ?: return@mapNotNull null
                    if (use.forward) edge.geometry else when (val segment = edge.geometry) {
                        is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
                        is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                            segment.end, segment.control2, segment.control1, segment.start
                        )
                    }
                }
                if (directedSegments.size == cycle.size) {
                    val cycleArea = PatternSubdivisionGeometryMetrics.signedArea(directedSegments)
                    if (!cycleArea.isFinite()) {
                        errors += "Face ${face.id} boundary cycle $cycleIndex has non-finite area."
                        allCyclesMeasurable = false
                    } else if (abs(cycleArea) <= minimumFaceAreaCm2) {
                        errors += "Face ${face.id} boundary cycle $cycleIndex has zero or negligible area."
                        allCyclesMeasurable = false
                    } else {
                        val orientation = if (cycleArea > 0.0) 1 else -1
                        if (cycleIndex == 0) {
                            outerCycleOrientation = orientation
                        } else if (orientation == outerCycleOrientation) {
                            errors += "Face ${face.id} additional boundary cycle $cycleIndex must have orientation opposite to its outer boundary."
                        }
                        totalSignedArea += cycleArea
                    }
                } else {
                    allCyclesMeasurable = false
                }
            }
            if (allCyclesMeasurable &&
                (!totalSignedArea.isFinite() || abs(totalSignedArea) <= minimumFaceAreaCm2)) {
                errors += "Face ${face.id} has zero or negligible area: net signed area is zero or too small."
            }
        }

        graph.edges.forEach { edge ->
            if (edge.leftFaceId != null && faceUses[edge.id to true] != 1) {
                errors += "Left face ownership of edge ${edge.id} is not represented exactly once."
            }
            if (edge.rightFaceId != null && faceUses[edge.id to false] != 1) {
                errors += "Right face ownership of edge ${edge.id} is not represented exactly once."
            }
        }

        return PatternSubdivisionGraphValidation(
            errors = errors.distinct(),
            vertexCount = graph.vertices.size,
            edgeCount = graph.edges.size,
            faceCount = graph.faces.size
        )
    }
}

/** نتیجهٔ تقسیم یک یال گراف در پارامتر داخلی؛ هندسه و مالکیت Faceها حفظ می‌شوند. */
data class PatternSubdivisionEdgeSplitPlan(
    val sourceEdgeId: String,
    val splitVertex: PatternSubdivisionVertex,
    val firstEdge: PatternSubdivisionEdge,
    val secondEdge: PatternSubdivisionEdge,
    val updatedGraph: PatternSubdivisionGraph,
    val sourceParameterAtSplit: Double
)

/**
 * تقسیم توپولوژیک یک یال موجود بدون snapping و بدون تغییر شکل.
 *
 * این primitive فقط یک یال را در یک t داخلی تقسیم می‌کند؛
 * عملیات انتخاب دهانهٔ پنس، تعیین Face متحرک، چرخش و remap سایر metadata نیست.
 */
object PatternSubdivisionEdgeSplitPlanResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        edgeId: String,
        t: Double,
        firstEdgeId: String,
        secondEdgeId: String,
        splitVertexId: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionEdgeSplitPlan {
        require(t.isFinite() && t > 0.0 && t < 1.0) {
            "پارامتر تقسیم باید داخل بازهٔ باز صفر تا یک باشد."
        }
        require(firstEdgeId.isNotBlank() && secondEdgeId.isNotBlank() &&
            splitVertexId.isNotBlank()) {
            "شناسهٔ دو یال خروجی و رأس تقسیم الزامی است."
        }
        require(setOf(firstEdgeId, secondEdgeId, splitVertexId).size == 3) {
            "شناسه‌های خروجی باید با یکدیگر متفاوت باشند."
        }
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف پیش از تقسیم معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        val source = graph.edges.singleOrNull { it.id == edgeId }
            ?: throw IllegalArgumentException("یال منبع برای تقسیم یکتا نیست.")
        require(graph.edges.none { it.id == firstEdgeId || it.id == secondEdgeId }) {
            "شناسهٔ یال خروجی از قبل در گراف وجود دارد."
        }
        require(graph.vertices.none { it.id == splitVertexId }) {
            "شناسهٔ رأس تقسیم از قبل در گراف وجود دارد."
        }
        val split = PatternSegmentOperations.splitAt(source.geometry, t)
        val vertex = PatternSubdivisionVertex(splitVertexId, split.first.end)
        val sourceT = source.source.startT +
            (source.source.endT - source.source.startT) * t
        require(sourceT.isFinite() && sourceT != source.source.startT &&
            sourceT != source.source.endT) {
            "پارامتر منبع پس از تقسیم معتبر نیست."
        }
        val first = source.copy(
            id = firstEdgeId,
            endVertexId = splitVertexId,
            geometry = split.first,
            source = source.source.copy(endT = sourceT)
        )
        val second = source.copy(
            id = secondEdgeId,
            startVertexId = splitVertexId,
            geometry = split.second,
            source = source.source.copy(startT = sourceT)
        )
        val updatedFaces = graph.faces.map { face ->
            // چرخه‌ها باید از Face اصلی خوانده شوند؛ پاک‌کردن زودهنگام آن‌ها
            // باعث حذف خاموش تمام مرزها می‌شود.
            val cycles = face.boundaryCycles.map { cycle ->
                buildList {
                    cycle.forEach { use ->
                        if (use.edgeId != edgeId) add(use)
                        else if (use.forward) {
                            add(PatternSubdivisionBoundaryUse(firstEdgeId, true))
                            add(PatternSubdivisionBoundaryUse(secondEdgeId, true))
                        } else {
                            add(PatternSubdivisionBoundaryUse(secondEdgeId, false))
                            add(PatternSubdivisionBoundaryUse(firstEdgeId, false))
                        }
                    }
                }
            }
            face.copy(
                boundary = cycles.first(),
                additionalBoundaries = cycles.drop(1)
            )
        }
        val updatedEdges = buildList {
            graph.edges.forEach { edge ->
                if (edge.id != edgeId) add(edge)
                else {
                    add(first)
                    add(second)
                }
            }
        }
        val updated = graph.copy(
            vertices = graph.vertices + vertex,
            edges = updatedEdges,
            faces = updatedFaces
        )
        val updatedValidation = PatternSubdivisionGraphValidator.validate(updated, toleranceCm)
        require(updatedValidation.isValid) {
            "گراف پس از تقسیم معتبر نماند: ${updatedValidation.errors.joinToString(" | ")}"
        }
        return PatternSubdivisionEdgeSplitPlan(
            sourceEdgeId = edgeId,
            splitVertex = vertex,
            firstEdge = first,
            secondEdge = second,
            updatedGraph = updated,
            sourceParameterAtSplit = sourceT
        )
    }
}

/** نقطهٔ اتصال صریح روی یال گراف؛ t نسبت به جهت خود یال است. */
data class PatternSubdivisionBoundaryAnchor(
    val edgeId: String,
    val t: Double
)

/** قطعه‌ای از مسیر مرزی با جهت پیمایش Face و نگاشت دقیق به منبع. */
data class PatternSubdivisionBoundaryIntervalFragment(
    val sourceEdgeId: String,
    val boundaryForward: Boolean,
    val fromTraversalT: Double,
    val toTraversalT: Double,
    val geometry: PatternSegment,
    val source: PatternSubdivisionSourceRef,
    val lengthCm: Double
)

/**
 * استخراج بازهٔ جهت‌دار از یک چرخهٔ Face.
 * این resolver فقط مسیر را اثبات و اندازه‌گیری می‌کند؛ هیچ یال یا Faceای را تغییر نمی‌دهد.
 */
data class PatternSubdivisionBoundaryIntervalPlan(
    val faceId: String,
    val cycleIndex: Int,
    val wrapsCycle: Boolean,
    val startAnchor: PatternSubdivisionBoundaryAnchor,
    val endAnchor: PatternSubdivisionBoundaryAnchor,
    val fragments: List<PatternSubdivisionBoundaryIntervalFragment>,
    val totalLengthCm: Double
)

/**
 * مسیر بین دو Anchor صریح را روی یک چرخهٔ مشخص Face استخراج می‌کند.
 * t همیشه در جهت هندسی startVertexId → endVertexId است؛ جهت Face جداگانه اعمال می‌شود.
 */
object PatternSubdivisionBoundaryIntervalPlanResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        faceId: String,
        start: PatternSubdivisionBoundaryAnchor,
        end: PatternSubdivisionBoundaryAnchor,
        wrapsCycle: Boolean = false,
        lengthToleranceCm: Double = 1e-8,
        topologyToleranceCm: Double = 1e-7
    ): PatternSubdivisionBoundaryIntervalPlan {
        require(start.t.isFinite() && start.t in 0.0..1.0 &&
            end.t.isFinite() && end.t in 0.0..1.0) {
            "پارامتر Anchor باید محدود و در بازهٔ صفر تا یک باشد."
        }
        require(lengthToleranceCm.isFinite() && lengthToleranceCm > 0.0)
        val validation = PatternSubdivisionGraphValidator.validate(graph, topologyToleranceCm)
        require(validation.isValid) {
            "گراف برای استخراج بازه معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        val face = graph.faces.singleOrNull { it.id == faceId }
            ?: throw IllegalArgumentException("Face انتخاب‌شده یکتا نیست.")
        val startMatches = face.boundaryCycles.mapIndexedNotNull { index, cycle ->
            if (cycle.count { it.edgeId == start.edgeId } == 1) index else null
        }
        val endMatches = face.boundaryCycles.mapIndexedNotNull { index, cycle ->
            if (cycle.count { it.edgeId == end.edgeId } == 1) index else null
        }
        require(startMatches.size == 1 && endMatches.size == 1 &&
            startMatches.single() == endMatches.single()) {
            "هر دو Anchor باید روی یک چرخهٔ مرزی یکتای Face باشند."
        }
        val cycleIndex = startMatches.single()
        val cycle = face.boundaryCycles[cycleIndex]
        val startIndex = cycle.indexOfFirst { it.edgeId == start.edgeId }
        val endIndex = cycle.indexOfFirst { it.edgeId == end.edgeId }
        val startUse = cycle[startIndex]
        val endUse = cycle[endIndex]
        val startLocal = if (startUse.forward) start.t else 1.0 - start.t
        val endLocal = if (endUse.forward) end.t else 1.0 - end.t
        require(start.edgeId != end.edgeId || startLocal != endLocal) {
            "دو Anchor نمی‌توانند یک نقطهٔ یکسان باشند."
        }

        val actualWrapsCycle = endIndex < startIndex ||
            (startIndex == endIndex && startLocal > endLocal)
        val indexes = mutableListOf(startIndex)
        if (startIndex == endIndex) {
            if (startLocal >= endLocal) {
                require(wrapsCycle) {
                    "ترتیب Anchorها روی همان یال معکوس است؛ برای عبور از چرخه wrapsCycle لازم است."
                }
                var index = (startIndex + 1) % cycle.size
                while (index != startIndex) {
                    indexes += index
                    index = (index + 1) % cycle.size
                }
                indexes += endIndex
            }
        } else {
            if (endIndex < startIndex) {
                require(wrapsCycle) {
                    "مسیر از انتهای چرخه عبور می‌کند؛ wrapsCycle باید فعال باشد."
                }
            }
            var index = (startIndex + 1) % cycle.size
            var guard = 0
            while (index != endIndex) {
                indexes += index
                index = (index + 1) % cycle.size
                guard++
                require(guard <= cycle.size) { "پیمایش چرخه به پایان نرسید." }
            }
            indexes += endIndex
        }

        val edges = graph.edges.associateBy { it.id }
        val fragments = mutableListOf<PatternSubdivisionBoundaryIntervalFragment>()
        indexes.forEachIndexed { position, index ->
            val use = cycle[index]
            val edge = edges[use.edgeId]
                ?: throw IllegalArgumentException("یال مرزی در گراف وجود ندارد.")
            val from = when (position) {
                0 -> startLocal
                else -> 0.0
            }
            val to = when (position) {
                indexes.lastIndex -> endLocal
                else -> 1.0
            }
            require(to >= from) {
                "ترتیب هندسی بازه روی یال ${edge.id} معتبر نیست."
            }
            if (to == from) return@forEachIndexed
            val oriented = if (use.forward) edge.geometry
                else PatternSegmentOperations.reversed(edge.geometry)
            val fragmentGeometry = when {
                from == 0.0 && to == 1.0 -> oriented
                from == 0.0 -> PatternSegmentOperations.splitAt(oriented, to).first
                to == 1.0 -> PatternSegmentOperations.splitAt(oriented, from).second
                else -> {
                    val firstSplit = PatternSegmentOperations.splitAt(oriented, to).first
                    PatternSegmentOperations.splitAt(firstSplit, from / to).second
                }
            }
            val sourceStart = if (use.forward) edge.source.startT else edge.source.endT
            val sourceEnd = if (use.forward) edge.source.endT else edge.source.startT
            val sourceAtFrom = sourceStart + (sourceEnd - sourceStart) * from
            val sourceAtTo = sourceStart + (sourceEnd - sourceStart) * to
            val sourceRef = edge.source.copy(startT = sourceAtFrom, endT = sourceAtTo)
            val length = PatternSegmentArcLengthOperations.length(
                fragmentGeometry, toleranceCm = lengthToleranceCm
            )
            require(length.isFinite() && length > 0.0) {
                "طول قطعهٔ استخراج‌شده از یال ${edge.id} معتبر نیست."
            }
            fragments += PatternSubdivisionBoundaryIntervalFragment(
                sourceEdgeId = edge.id,
                boundaryForward = use.forward,
                fromTraversalT = from,
                toTraversalT = to,
                geometry = fragmentGeometry,
                source = sourceRef,
                lengthCm = length
            )
        }
        require(fragments.isNotEmpty())
        return PatternSubdivisionBoundaryIntervalPlan(
            faceId = faceId,
            cycleIndex = cycleIndex,
            wrapsCycle = actualWrapsCycle,
            startAnchor = start,
            endAnchor = end,
            fragments = fragments,
            totalLengthCm = fragments.sumOf { it.lengthCm }
        )
    }
}

/** نتیجهٔ تقسیم اتمیک دو Anchor مرزی؛ هنوز هیچ برشی بین آن‌ها ساخته نمی‌شود. */
data class PatternSubdivisionBoundaryIntervalSplitPlan(
    val faceId: String,
    val cycleIndex: Int,
    val startVertexId: String,
    val endVertexId: String,
    val updatedGraph: PatternSubdivisionGraph,
    /** یال‌های حاصل از تقسیم هر یال منبع، به ترتیب هندسی منبع. */
    val splitEdgeIdsBySourceEdge: Map<String, List<String>>
)

/**
 * هر دو Anchor بازه را در یک تراکنش منطقی روی گراف تقسیم می‌کند.
 * در صورت شکست هر مرحله، گراف ورودی دست‌نخورده می‌ماند و هیچ خروجی ناقصی برگردانده نمی‌شود.
 *
 * این مرحله صرفاً رأس‌های دقیق ابتدا/انتها را ایجاد می‌کند؛ ایجاد cut edge یا Face جدید
 * عمداً به مرحلهٔ مستقل بعدی موکول شده است.
 */
object PatternSubdivisionBoundaryIntervalSplitPlanResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        interval: PatternSubdivisionBoundaryIntervalPlan,
        idPrefix: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionBoundaryIntervalSplitPlan {
        require(idPrefix.isNotBlank()) { "پیشوند شناسه الزامی است." }
        require(interval.fragments.isNotEmpty()) { "بازهٔ مرزی خالی است." }
        require(interval.startAnchor.t.isFinite() && interval.startAnchor.t in 0.0..1.0)
        require(interval.endAnchor.t.isFinite() && interval.endAnchor.t in 0.0..1.0)
        val initialValidation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(initialValidation.isValid) {
            "گراف ورودی معتبر نیست: ${initialValidation.errors.joinToString(" | ")}"
        }
        val face = graph.faces.singleOrNull { it.id == interval.faceId }
            ?: throw IllegalArgumentException("Face بازه در گراف ورودی یکتا نیست.")
        require(interval.cycleIndex in face.boundaryCycles.indices) {
            "شماره چرخهٔ بازه در Face معتبر نیست."
        }
        val recomputed = PatternSubdivisionBoundaryIntervalPlanResolver.resolve(
            graph = graph,
            faceId = interval.faceId,
            start = interval.startAnchor,
            end = interval.endAnchor,
            wrapsCycle = interval.wrapsCycle,
            topologyToleranceCm = toleranceCm
        )
        require(recomputed.cycleIndex == interval.cycleIndex &&
            recomputed.fragments == interval.fragments &&
            kotlin.math.abs(recomputed.totalLengthCm - interval.totalLengthCm) <= toleranceCm) {
            "طرح بازه با هندسه یا توپولوژی فعلی گراف یکسان نیست؛ طرح کهنه یا دستکاری‌شده رد شد."
        }
        // بازه باید متعلق به همین گراف باشد؛ هر fragment باید با یال و SourceRef فعلی تطبیق کند.
        val edgeById = graph.edges.associateBy { it.id }
        interval.fragments.forEach { fragment ->
            val edge = edgeById[fragment.sourceEdgeId]
                ?: throw IllegalArgumentException("یال بازه در گراف ورودی وجود ندارد.")
            require(edge.source.kind == fragment.source.kind &&
                edge.source.sourceId == fragment.source.sourceId &&
                edge.source.segmentIndex == fragment.source.segmentIndex) {
                "منشأ یکی از fragmentهای بازه با گراف ورودی تطبیق ندارد."
            }
        }
        val startEdge = edgeById[interval.startAnchor.edgeId]
            ?: throw IllegalArgumentException("یال Anchor ابتدا در گراف وجود ندارد.")
        val endEdge = edgeById[interval.endAnchor.edgeId]
            ?: throw IllegalArgumentException("یال Anchor انتها در گراف وجود ندارد.")
        val anchorRequests = listOf(
            "start" to (startEdge to interval.startAnchor.t),
            "end" to (endEdge to interval.endAnchor.t)
        )
        var working = graph
        val vertexByAnchor = mutableMapOf<String, String>()
        val outputIdsBySource = linkedMapOf<String, List<String>>()
        val requestsByEdge = anchorRequests.groupBy { it.second.first.id }
        requestsByEdge.forEach { (sourceEdgeId, requests) ->
            val original = edgeById.getValue(sourceEdgeId)
            val sorted = requests.sortedBy { it.second.second }
            val pieces = mutableListOf<String>()
            var rightEdgeId = sourceEdgeId
            var previousT = 0.0
            sorted.forEachIndexed { index, request ->
                val label = request.first
                val t = request.second.second
                require(index == 0 || t > sorted[index - 1].second.second) {
                    "دو Anchor روی یک نقطه از یال قرار گرفته‌اند."
                }
                when (t) {
                    0.0 -> vertexByAnchor[label] = original.startVertexId
                    1.0 -> vertexByAnchor[label] = original.endVertexId
                    else -> {
                        val localT = (t - previousT) / (1.0 - previousT)
                        val firstId = "$idPrefix:$sourceEdgeId:$index:left"
                        val secondId = "$idPrefix:$sourceEdgeId:$index:right"
                        val splitVertexId = "$idPrefix:$sourceEdgeId:$index:vertex"
                        val split = PatternSubdivisionEdgeSplitPlanResolver.resolve(
                            graph = working,
                            edgeId = rightEdgeId,
                            t = localT,
                            firstEdgeId = firstId,
                            secondEdgeId = secondId,
                            splitVertexId = splitVertexId,
                            toleranceCm = toleranceCm
                        )
                        working = split.updatedGraph
                        pieces += firstId
                        rightEdgeId = secondId
                        vertexByAnchor[label] = splitVertexId
                        previousT = t
                    }
                }
            }
            pieces += rightEdgeId
            outputIdsBySource[sourceEdgeId] = pieces
        }
        val finalValidation = PatternSubdivisionGraphValidator.validate(working, toleranceCm)
        require(finalValidation.isValid) {
            "گراف پس از تقسیم Anchorها معتبر نماند: ${finalValidation.errors.joinToString(" | ")}"
        }
        return PatternSubdivisionBoundaryIntervalSplitPlan(
            faceId = interval.faceId,
            cycleIndex = interval.cycleIndex,
            startVertexId = vertexByAnchor.getValue("start"),
            endVertexId = vertexByAnchor.getValue("end"),
            updatedGraph = working,
            splitEdgeIdsBySourceEdge = outputIdsBySource
        )
    }
}

/** مسیر مرزی تثبیت‌شده پس از تقسیم Anchorها؛ هنوز هیچ cut edge یا Face جدیدی ساخته نمی‌شود. */
data class PatternSubdivisionBoundaryCutPathPlan(
    val faceId: String,
    val cycleIndex: Int,
    val startVertexId: String,
    val endVertexId: String,
    val boundaryUses: List<PatternSubdivisionBoundaryUse>,
    val directedSegments: List<PatternSegment>,
    val sourceRefs: List<PatternSubdivisionSourceRef>,
    val totalLengthCm: Double
)

/** بازسازی دقیق بازهٔ اثبات‌شده روی چرخهٔ Face پس از تقسیم Anchorها؛ بدون تغییر گراف. */
object PatternSubdivisionBoundaryCutPathPlanResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        interval: PatternSubdivisionBoundaryIntervalPlan,
        splitPlan: PatternSubdivisionBoundaryIntervalSplitPlan,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionBoundaryCutPathPlan {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(interval.faceId == splitPlan.faceId &&
            interval.cycleIndex == splitPlan.cycleIndex)
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف تقسیم‌شده معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        val face = graph.faces.singleOrNull { it.id == interval.faceId }
            ?: throw IllegalArgumentException("Face مسیر برش یکتا نیست.")
        require(interval.cycleIndex in face.boundaryCycles.indices)
        require(splitPlan.startVertexId != splitPlan.endVertexId)
        val edges = graph.edges.associateBy { it.id }
        val vertices = graph.vertices.associateBy { it.id }
        val cycle = face.boundaryCycles[interval.cycleIndex]
        fun startVertex(use: PatternSubdivisionBoundaryUse): String {
            val edge = edges[use.edgeId] ?: error("یال چرخه وجود ندارد.")
            return if (use.forward) edge.startVertexId else edge.endVertexId
        }
        fun endVertex(use: PatternSubdivisionBoundaryUse): String {
            val edge = edges[use.edgeId] ?: error("یال چرخه وجود ندارد.")
            return if (use.forward) edge.endVertexId else edge.startVertexId
        }
        val startIndexes = cycle.indices.filter { startVertex(cycle[it]) == splitPlan.startVertexId }
        require(startIndexes.size == 1) { "رأس شروع باید دقیقاً یک محل ورود در چرخه داشته باشد." }
        val selected = mutableListOf<PatternSubdivisionBoundaryUse>()
        var index = startIndexes.single()
        var reached = false
        var steps = 0
        while (steps < cycle.size && !reached) {
            val use = cycle[index]
            selected += use
            reached = endVertex(use) == splitPlan.endVertexId
            index = (index + 1) % cycle.size
            steps++
        }
        require(reached && selected.isNotEmpty()) {
            "مسیر جهت‌دار چرخه از رأس شروع به رأس پایان نمی‌رسد."
        }
        require(selected.size == interval.fragments.size) {
            "تعداد fragmentهای مسیر تقسیم‌شده با طرح بازه یکسان نیست."
        }
        fun deviation(a: PatternSegment, b: PatternSegment): Double {
            fun distance(p: PatternPointCm, q: PatternPointCm) =
                kotlin.math.hypot(p.x - q.x, p.y - q.y)
            return when {
                a is PatternSegment.Line && b is PatternSegment.Line ->
                    maxOf(distance(a.start, b.start), distance(a.end, b.end))
                a is PatternSegment.CubicBezier && b is PatternSegment.CubicBezier ->
                    maxOf(distance(a.start, b.start), distance(a.control1, b.control1),
                        distance(a.control2, b.control2), distance(a.end, b.end))
                else -> Double.POSITIVE_INFINITY
            }
        }
        val segments = mutableListOf<PatternSegment>()
        val refs = mutableListOf<PatternSubdivisionSourceRef>()
        selected.zip(interval.fragments).forEach { (use, expected) ->
            val edge = edges.getValue(use.edgeId)
            val actualGeometry = if (use.forward) edge.geometry
                else PatternSegmentOperations.reversed(edge.geometry)
            val actualRef = if (use.forward) edge.source else edge.source.copy(
                startT = edge.source.endT, endT = edge.source.startT
            )
            require(edge.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE &&
                actualRef.sourceId == expected.source.sourceId &&
                actualRef.segmentIndex == expected.source.segmentIndex &&
                actualRef.startT == expected.source.startT &&
                actualRef.endT == expected.source.endT) {
                "ترتیب یا نگاشت منبع fragment مسیر برش با طرح اولیه تطبیق ندارد."
            }
            require(deviation(actualGeometry, expected.geometry) <= toleranceCm) {
                "هندسهٔ fragment مسیر برش با بازهٔ اثبات‌شده تطبیق ندارد."
            }
            segments += actualGeometry
            refs += actualRef
        }
        val length = segments.sumOf {
            PatternSegmentArcLengthOperations.length(it, toleranceCm = toleranceCm / 10.0)
        }
        require(length.isFinite() && length > 0.0 &&
            kotlin.math.abs(length - interval.totalLengthCm) <= toleranceCm) {
            "طول مسیر برش با طول بازهٔ اولیه تطبیق ندارد."
        }
        require(vertices.containsKey(splitPlan.startVertexId) &&
            vertices.containsKey(splitPlan.endVertexId))
        return PatternSubdivisionBoundaryCutPathPlan(
            interval.faceId, interval.cycleIndex, splitPlan.startVertexId,
            splitPlan.endVertexId, selected, segments, refs, length
        )
    }
}


/** طرح کاندیدِ وتر مستقیم بین دو Anchor؛ هنوز یال را وارد گراف یا Faceها نمی‌کند. */
data class PatternSubdivisionCutEdgeCandidatePlan(
    val faceId: String,
    val cycleIndex: Int,
    val edge: PatternSubdivisionEdge,
    val boundaryPath: PatternSubdivisionBoundaryCutPathPlan,
    val lengthCm: Double
)

/**
 * ساخت کاندید یال برش به‌صورت وتر مستقیم بین دو رأسِ از قبل تثبیت‌شده.
 * این resolver عمداً planar embedding، تقاطع با مرز/راهنما و داخل‌بودن وتر را ادعا نمی‌کند.
 */
object PatternSubdivisionCutEdgeCandidatePlanResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        path: PatternSubdivisionBoundaryCutPathPlan,
        edgeId: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionCutEdgeCandidatePlan {
        require(edgeId.isNotBlank())
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف مبنا برای ساخت کاندید برش معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        require(graph.faces.singleOrNull { it.id == path.faceId } != null)
        require(path.boundaryUses.isNotEmpty() &&
            path.boundaryUses.size == path.directedSegments.size &&
            path.sourceRefs.size == path.directedSegments.size)
        val face = graph.faces.single { it.id == path.faceId }
        require(path.cycleIndex in face.boundaryCycles.indices)
        val cycle = face.boundaryCycles[path.cycleIndex]
        val edgeMap = graph.edges.associateBy { it.id }
        fun fromVertex(use: PatternSubdivisionBoundaryUse): String {
            val edge = edgeMap[use.edgeId] ?: error("مسیر به یال ناموجود اشاره می‌کند.")
            return if (use.forward) edge.startVertexId else edge.endVertexId
        }
        fun toVertex(use: PatternSubdivisionBoundaryUse): String {
            val edge = edgeMap[use.edgeId] ?: error("مسیر به یال ناموجود اشاره می‌کند.")
            return if (use.forward) edge.endVertexId else edge.startVertexId
        }
        val matches = cycle.indices.filter { startIndex ->
            path.boundaryUses.indices.all { offset ->
                cycle[(startIndex + offset) % cycle.size] == path.boundaryUses[offset]
            }
        }
        require(matches.size == 1) { "مسیر کاندید با یک بازهٔ پیوسته و یکتای چرخهٔ Face تطبیق ندارد." }
        require(fromVertex(path.boundaryUses.first()) == path.startVertexId &&
            toVertex(path.boundaryUses.last()) == path.endVertexId) {
            "دو سر مسیر با رأس‌های ثبت‌شده در طرح یکسان نیستند."
        }
        path.boundaryUses.zip(path.directedSegments).zip(path.sourceRefs).forEach { (useAndSegment, ref) ->
            val (use, segment) = useAndSegment
            val sourceEdge = edgeMap.getValue(use.edgeId)
            val expectedGeometry = if (use.forward) sourceEdge.geometry
                else PatternSegmentOperations.reversed(sourceEdge.geometry)
            val expectedRef = if (use.forward) sourceEdge.source else sourceEdge.source.copy(
                startT = sourceEdge.source.endT, endT = sourceEdge.source.startT
            )
            require(expectedGeometry == segment && expectedRef == ref &&
                sourceEdge.source.kind == PatternSubdivisionSourceKind.CONTOUR_EDGE) {
                "هندسه یا منشأ مسیر کاندید با چرخهٔ مرزی فعلی یکسان نیست."
            }
        }
        require(graph.edges.none { it.id == edgeId }) {
            "شناسهٔ کاندید برش از قبل در گراف وجود دارد."
        }
        val vertices = graph.vertices.associateBy { it.id }
        val start = vertices[path.startVertexId]
            ?: throw IllegalArgumentException("رأس شروع مسیر در گراف وجود ندارد.")
        val end = vertices[path.endVertexId]
            ?: throw IllegalArgumentException("رأس پایان مسیر در گراف وجود ندارد.")
        val chordLength = start.point.distanceTo(end.point)
        require(chordLength.isFinite() && chordLength > toleranceCm) {
            "وتر برش طول معتبر و مثبت ندارد."
        }
        val segment = PatternSegment.Line(start.point, end.point)
        val edge = PatternSubdivisionEdge(
            id = edgeId,
            startVertexId = start.id,
            endVertexId = end.id,
            geometry = segment,
            source = PatternSubdivisionSourceRef(
                kind = PatternSubdivisionSourceKind.GENERATED_CUT,
                sourceId = edgeId,
                segmentIndex = 0,
                startT = 0.0,
                endT = 1.0
            )
        )
        return PatternSubdivisionCutEdgeCandidatePlan(
            faceId = path.faceId,
            cycleIndex = path.cycleIndex,
            edge = edge,
            boundaryPath = path,
            lengthCm = chordLength
        )
    }
}


/** تقاطع عددیِ کنترل‌شدهٔ یک وتر با منحنی مکعبی؛ ریشه‌های مماسی نیز بررسی می‌شوند. */
internal object PatternSubdivisionCubicChordIntersection {
    fun hasForbiddenIntersection(
        chord: PatternSegment.Line,
        curve: PatternSegment.CubicBezier,
        toleranceCm: Double,
        allowedSharedEndpoint: PatternPointCm? = null,
        allowedCurveParameter: Double? = null
    ): Boolean {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val allPoints = listOf(chord.start, chord.end, curve.start, curve.control1, curve.control2, curve.end)
        if (allPoints.any { !it.isFinite() }) return true
        val dx = chord.end.x - chord.start.x
        val dy = chord.end.y - chord.start.y
        val chordLength = kotlin.math.hypot(dx, dy)
        if (!chordLength.isFinite()) return true
        require(chordLength > toleranceCm)
        val lengthSquared = dx * dx + dy * dy
        if (!lengthSquared.isFinite() || lengthSquared == 0.0) return true
        fun crossPoint(point: PatternPointCm): Double =
            dx * (point.y - chord.start.y) - dy * (point.x - chord.start.x)
        val f0 = crossPoint(curve.start)
        val f1 = crossPoint(curve.control1)
        val f2 = crossPoint(curve.control2)
        val f3 = crossPoint(curve.end)
        if (listOf(f0, f1, f2, f3).any { !it.isFinite() }) return true
        val rawA = -f0 + 3.0 * f1 - 3.0 * f2 + f3
        val rawB = 3.0 * f0 - 6.0 * f1 + 3.0 * f2
        val rawC = -3.0 * f0 + 3.0 * f1
        val rawD = f0
        val valueTolerance = toleranceCm * kotlin.math.sqrt(lengthSquared)
        val coefficientScale = maxOf(
            kotlin.math.abs(rawA), kotlin.math.abs(rawB),
            kotlin.math.abs(rawC), kotlin.math.abs(rawD)
        )
        if (!coefficientScale.isFinite() || !valueTolerance.isFinite() || valueTolerance == 0.0) {
            return true
        }
        if (coefficientScale <= valueTolerance) {
            // کل منحنی در محدودهٔ تلورانس خط برش است؛ وضعیت هم‌پوشانی ناامن است.
            return true
        }
        // نرمال‌سازی ضرایب، آستانه‌های مشتق را مستقل از مقیاس مختصات می‌کند.
        val a = rawA / coefficientScale
        val b = rawB / coefficientScale
        val cc = rawC / coefficientScale
        val dd = rawD / coefficientScale
        val normalizedValueTolerance = valueTolerance / coefficientScale
        fun f(t: Double): Double = ((a * t + b) * t + cc) * t + dd
        val critical = mutableListOf<Double>()
        val qa = 3.0 * a
        val qb = 2.0 * b
        val qc = cc
        if (kotlin.math.abs(qa) <= 1e-14) {
            if (kotlin.math.abs(qb) > 1e-14) {
                val root = -qc / qb
                if (root > 0.0 && root < 1.0) critical += root
            }
        } else {
            val qbSquared = qb * qb
            val fourAqC = 4.0 * qa * qc
            val discriminant = qbSquared - fourAqC
            if (!discriminant.isFinite()) return true
            val discriminantScale = kotlin.math.abs(qbSquared) + kotlin.math.abs(fourAqC)
            if (!discriminantScale.isFinite()) return true
            val discriminantUncertainty = 32.0 * Math.ulp(discriminantScale)
            if (discriminant < 0.0 && -discriminant <= discriminantUncertainty) {
                // علامت ممیز در این مقیاس از دقت Double قابل اتکا نیست.
                return true
            }
            if (discriminant >= 0.0) {
                val sqrtD = kotlin.math.sqrt(discriminant)
                // فرمول q از حذف فاجعه‌آمیز در یکی از دو ریشه جلوگیری می‌کند.
                val q = -0.5 * (qb + Math.copySign(sqrtD, qb))
                val candidateRoots = if (q == 0.0) {
                    listOf(-qb / (2.0 * qa))
                } else {
                    listOf(q / qa, qc / q)
                }
                candidateRoots.filter { it.isFinite() && it > 0.0 && it < 1.0 }
                    .forEach(critical::add)
            }
        }
        val divisions = (listOf(0.0) + critical.sorted() + 1.0)
        val roots = mutableListOf<Double>()
        val divisionValues = divisions.map(::f)
        if (divisionValues.any { !it.isFinite() }) return true
        divisions.zip(divisionValues).forEach { (x, value) ->
            if (kotlin.math.abs(value) <= normalizedValueTolerance) roots += x
        }
        divisions.zipWithNext().forEach { (lo, hi) ->
            var left = lo
            var right = hi
            var fl = f(left)
            val fr = f(right)
            if (!fl.isFinite() || !fr.isFinite()) return true
            // مقایسهٔ علامت به‌جای ضرب: حاصل‌ضرب دو مقدار بسیار کوچک ممکن است
            // به صفر underflow کند و براکت ریشه را به‌اشتباه تشخیص دهد.
            val endpointsHaveOppositeSigns =
                (fl < 0.0 && fr > 0.0) || (fl > 0.0 && fr < 0.0)
            if (endpointsHaveOppositeSigns) {
                repeat(80) {
                    val mid = left * 0.5 + right * 0.5
                    val fm = f(mid)
                    if (!fm.isFinite()) return true
                    if (kotlin.math.abs(fm) <= normalizedValueTolerance * 1e-3) {
                        left = mid
                        right = mid
                    } else {
                        val leftAndMidHaveOppositeSigns =
                            (fl < 0.0 && fm > 0.0) || (fl > 0.0 && fm < 0.0)
                        if (leftAndMidHaveOppositeSigns) {
                            right = mid
                        } else {
                            left = mid
                            fl = fm
                        }
                    }
                }
                roots += (left + right) / 2.0
            }
        }
        // ریشه‌های نزدیک را ادغام نکن: ممکن است یکی روی انتهای وتر و دیگری
        // چند نانوواحد پارامتری داخل قطعه باشد؛ حذف دومی برخورد واقعی را پنهان می‌کند.
        val candidateRoots = roots.distinct().sorted()
        fun pointAt(t: Double): PatternPointCm {
            val u = 1.0 - t
            return PatternPointCm(
                u*u*u*curve.start.x + 3.0*u*u*t*curve.control1.x +
                    3.0*u*t*t*curve.control2.x + t*t*t*curve.end.x,
                u*u*u*curve.start.y + 3.0*u*u*t*curve.control1.y +
                    3.0*u*t*t*curve.control2.y + t*t*t*curve.end.y
            )
        }
        if ((allowedSharedEndpoint == null) != (allowedCurveParameter == null)) {
            return true
        }
        if (allowedCurveParameter != null &&
            (!allowedCurveParameter.isFinite() || allowedCurveParameter !in 0.0..1.0)
        ) return true
        return candidateRoots.any { root ->
            val point = pointAt(root)
            if (!point.isFinite()) return@any true
            val projection = ((point.x - chord.start.x) * dx +
                (point.y - chord.start.y) * dy) / lengthSquared
            if (!projection.isFinite()) return@any true
            // projection بی‌بُعد است؛ تلورانس سانتی‌متری باید به نسبت طول وتر نرمال شود.
            val parameterTolerance = toleranceCm / kotlin.math.sqrt(lengthSquared)
            if (projection < -parameterTolerance || projection > 1.0 + parameterTolerance) {
                false
            } else {
                val atChordStart = point.distanceTo(chord.start) <= toleranceCm
                val atChordEnd = point.distanceTo(chord.end) <= toleranceCm
                val isDeclaredSharedContact = allowedSharedEndpoint != null &&
                    allowedCurveParameter != null &&
                    kotlin.math.abs(root - allowedCurveParameter) <= 64.0 *
                        maxOf(Math.ulp(root), Math.ulp(allowedCurveParameter)) &&
                    point.distanceTo(allowedSharedEndpoint) <= toleranceCm &&
                    (atChordStart || atChordEnd)
                if (allowedSharedEndpoint != null) !isDeclaredSharedContact
                else !(atChordStart || atChordEnd)
            }
        }
    }
}


/**
 * Preflight محافظه‌کارانهٔ فاصله/تقاطع دو منحنی Bézier مکعبی.
 * جعبهٔ کنترل هر قطعه پوش محدب منحنی را در بر می‌گیرد. فقط وقتی فاصلهٔ پایین‌کران
 * جعبه‌ها از tolerance بیشتر باشد جدایی اثبات‌شده تلقی می‌شود؛ ناحیهٔ حل‌نشده
 * در عمق/بودجهٔ محدود fail-closed است. این تابع محل تقاطع را حل یا تولید نمی‌کند.
 */
object PatternSubdivisionCubicBezierPairPreflight {
    private data class Bounds(
        val minX: Double, val minY: Double, val maxX: Double, val maxY: Double
    ) {
        val diagonalSquared: Double
            get() {
                val dx = maxX - minX
                val dy = maxY - minY
                return dx * dx + dy * dy
            }

        fun distanceLowerBoundSquared(other: Bounds): Double {
            val dx = maxOf(0.0, other.minX - maxX, minX - other.maxX)
            val dy = maxOf(0.0, other.minY - maxY, minY - other.maxY)
            return dx * dx + dy * dy
        }
    }

    private data class PairNode(
        val first: PatternSegment.CubicBezier,
        val second: PatternSegment.CubicBezier,
        val depth: Int
    )

    private fun bounds(curve: PatternSegment.CubicBezier): Bounds {
        val points = listOf(curve.start, curve.control1, curve.control2, curve.end)
        return Bounds(
            points.minOf { it.x }, points.minOf { it.y },
            points.maxOf { it.x }, points.maxOf { it.y }
        )
    }

    private fun midpoint(a: PatternPointCm, b: PatternPointCm) =
        // نصف‌کردن پیش از جمع، از overflow در a+b برای مختصات هم‌علامت بزرگ جلوگیری می‌کند.
        PatternPointCm(a.x * 0.5 + b.x * 0.5, a.y * 0.5 + b.y * 0.5)

    private fun split(curve: PatternSegment.CubicBezier): Pair<PatternSegment.CubicBezier, PatternSegment.CubicBezier> {
        val p01 = midpoint(curve.start, curve.control1)
        val p12 = midpoint(curve.control1, curve.control2)
        val p23 = midpoint(curve.control2, curve.end)
        val p012 = midpoint(p01, p12)
        val p123 = midpoint(p12, p23)
        val p0123 = midpoint(p012, p123)
        return Pair(
            PatternSegment.CubicBezier(curve.start, p01, p012, p0123),
            PatternSegment.CubicBezier(p0123, p123, p23, curve.end)
        )
    }

    /** true یعنی تماس ممنوع است یا جدایی با دقت خواسته‌شده قابل اثبات نیست. */
    fun hasForbiddenContact(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        toleranceCm: Double,
        maxDepth: Int = 48,
        maxNodes: Int = 100_000
    ): Boolean {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(maxDepth > 0 && maxNodes > 0)
        val allPoints = listOf(
            first.start, first.control1, first.control2, first.end,
            second.start, second.control1, second.control2, second.end
        )
        if (allPoints.any { !it.isFinite() }) return true
        val toleranceSquared = toleranceCm * toleranceCm
        if (!toleranceSquared.isFinite()) return true

        // Exact reversed/forward Bézier translations have a constant pointwise
        // separation. Prove that relation directly instead of exploring the
        // Cartesian product of two subdivision trees whose AABBs overlap along
        // the complete curve (a common case for near-parallel reverse edges).
        fun constantTranslationContactStatus(reverseSecond: Boolean): Boolean? {
            val firstPoints = listOf(first.start, first.control1, first.control2, first.end)
            val secondPoints = listOf(second.start, second.control1, second.control2, second.end)
            val deltas = firstPoints.indices.map { index ->
                val otherIndex = if (reverseSecond) 3 - index else index
                val a = firstPoints[index]
                val b = secondPoints[otherIndex]
                val dx = b.x - a.x
                val dy = b.y - a.y
                if (!dx.isFinite() || !dy.isFinite()) return null
                dx to dy
            }
            val translation = deltas.first()
            val coordinateScale = allPoints.maxOf {
                maxOf(kotlin.math.abs(it.x), kotlin.math.abs(it.y))
            }.coerceAtLeast(Double.MIN_VALUE)
            val arithmeticBound = 64.0 * Math.ulp(coordinateScale)
            if (!arithmeticBound.isFinite()) return null
            if (deltas.any { (dx, dy) ->
                kotlin.math.hypot(dx - translation.first, dy - translation.second) > arithmeticBound
            }) return null

            val distance = kotlin.math.hypot(translation.first, translation.second)
            if (!distance.isFinite()) return null
            return when {
                distance - arithmeticBound > toleranceCm -> false
                distance + arithmeticBound <= toleranceCm -> true
                else -> null
            }
        }
        val provenTranslationRelation =
            constantTranslationContactStatus(reverseSecond = false)
                ?: constantTranslationContactStatus(reverseSecond = true)
        if (provenTranslationRelation != null) return provenTranslationRelation

        val pending = java.util.ArrayDeque<PairNode>()
        pending.addLast(PairNode(first, second, 0))
        var visited = 0
        while (pending.isNotEmpty()) {
            visited += 1
            if (visited > maxNodes) return true
            val node = pending.removeLast()
            val firstBounds = bounds(node.first)
            val secondBounds = bounds(node.second)
            val lowerBoundSquared = firstBounds.distanceLowerBoundSquared(secondBounds)
            if (!lowerBoundSquared.isFinite()) return true
            if (lowerBoundSquared > toleranceSquared) continue

            val firstSize = firstBounds.diagonalSquared
            val secondSize = secondBounds.diagonalSquared
            if (!firstSize.isFinite() || !secondSize.isFinite()) return true
            if (node.depth >= maxDepth) return true

            if (firstSize >= secondSize) {
                val (left, right) = split(node.first)
                pending.addLast(PairNode(left, node.second, node.depth + 1))
                pending.addLast(PairNode(right, node.second, node.depth + 1))
            } else {
                val (left, right) = split(node.second)
                pending.addLast(PairNode(node.first, left, node.depth + 1))
                pending.addLast(PairNode(node.first, right, node.depth + 1))
            }
        }
        return false
    }

    private data class EndpointPairNode(
        val first: PatternSegment.CubicBezier,
        val second: PatternSegment.CubicBezier,
        val firstHasSharedEndpoint: Boolean,
        val secondHasSharedEndpoint: Boolean,
        val depth: Int
    )

    /**
     * بررسی دو منحنی مجاور با یک رأس مشترک شناخته‌شده.
     * فقط جفت زیرقطعه‌هایی که هر دو هنوز رأس مشترک را دربر دارند و تمام
     * نقاط کنترلشان در شعاع یک tolerance آن رأس‌اند مستثنا می‌شوند.
     * بیرون این ناحیه جدایی بیش از tolerance باید اثبات شود؛ ابهام fail-closed است.
     */
    fun hasForbiddenContactAtSharedEndpoint(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        toleranceCm: Double,
        firstSharedAtStart: Boolean,
        secondSharedAtStart: Boolean,
        maxDepth: Int = 48,
        maxNodes: Int = 100_000
    ): Boolean {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(maxDepth > 0 && maxNodes > 0)
        val shared = if (firstSharedAtStart) first.start else first.end
        val secondShared = if (secondSharedAtStart) second.start else second.end
        val points = listOf(
            first.start, first.control1, first.control2, first.end,
            second.start, second.control1, second.control2, second.end
        )
        if (points.any { !it.isFinite() } || !shared.isFinite() ||
            shared.distanceTo(secondShared) > toleranceCm) return true
        val toleranceSquared = toleranceCm * toleranceCm
        val endpointNeighborhoodRadiusCm = toleranceCm
        // فقط ناحیهٔ یک تلورانس پیرامون رأس مشترک مستثناست؛ دو برابر آن می‌تواند
        // یک تقاطع ثانویهٔ واقعی را دورتر از تلورانس پنهان کند.
        val endpointNeighborhoodRadiusSquared =
            endpointNeighborhoodRadiusCm * endpointNeighborhoodRadiusCm
        if (!toleranceSquared.isFinite() ||
            !endpointNeighborhoodRadiusSquared.isFinite()) return true

        // Exact monotone straight Béziers have no interior curvature or secondary
        // roots: their only possible contact is determined by the two rays that
        // leave the known shared endpoint. Classify this case directly to avoid
        // a large Cartesian subdivision tree for ordinary straight boundary runs.
        fun monotoneStraightRay(
            curve: PatternSegment.CubicBezier,
            sharedAtStart: Boolean
        ): PatternPointCm? {
            val ordered = if (sharedAtStart) {
                listOf(curve.start, curve.control1, curve.control2, curve.end)
            } else {
                listOf(curve.end, curve.control2, curve.control1, curve.start)
            }
            val origin = ordered.first()
            val destination = ordered.last()
            val dx = destination.x - origin.x
            val dy = destination.y - origin.y
            val length = kotlin.math.hypot(dx, dy)
            if (!length.isFinite() || length <= toleranceCm) return null
            val coordinateScale = points.maxOf {
                maxOf(kotlin.math.abs(it.x), kotlin.math.abs(it.y))
            }.coerceAtLeast(Double.MIN_VALUE)
            val arithmeticBound = 64.0 * Math.ulp(coordinateScale)
            if (!arithmeticBound.isFinite()) return null
            val lengthSquared = dx * dx + dy * dy
            if (!lengthSquared.isFinite() || lengthSquared <= 0.0) return null
            val fractions = ordered.map { point ->
                val crossDistance = kotlin.math.abs(
                    dx * (point.y - origin.y) - dy * (point.x - origin.x)
                ) / length
                if (!crossDistance.isFinite() || crossDistance > arithmeticBound) return null
                ((point.x - origin.x) * dx + (point.y - origin.y) * dy) / lengthSquared
            }
            if (fractions.any { !it.isFinite() } ||
                fractions.first() != 0.0 || fractions.last() != 1.0 ||
                fractions.zipWithNext().any { (a, b) -> b + 64.0 * Math.ulp(1.0) < a }
            ) return null
            return destination
        }
        if (shared.distanceTo(secondShared) <= 64.0 * Math.ulp(
                points.maxOf { maxOf(kotlin.math.abs(it.x), kotlin.math.abs(it.y)) }
                    .coerceAtLeast(Double.MIN_VALUE)
            )
        ) {
            val firstDestination = monotoneStraightRay(first, firstSharedAtStart)
            val secondDestination = monotoneStraightRay(second, secondSharedAtStart)
            if (firstDestination != null && secondDestination != null) {
                val firstDx = firstDestination.x - shared.x
                val firstDy = firstDestination.y - shared.y
                val secondDx = secondDestination.x - shared.x
                val secondDy = secondDestination.y - shared.y
                val firstLength = kotlin.math.hypot(firstDx, firstDy)
                val secondLength = kotlin.math.hypot(secondDx, secondDy)
                val normalizedCross =
                    (firstDx / firstLength) * (secondDy / secondLength) -
                        (firstDy / firstLength) * (secondDx / secondLength)
                val normalizedDot =
                    (firstDx / firstLength) * (secondDx / secondLength) +
                        (firstDy / firstLength) * (secondDy / secondLength)
                if (normalizedCross.isFinite() && normalizedDot.isFinite()) {
                    if (kotlin.math.abs(normalizedCross) > 64.0 * Math.ulp(1.0)) {
                        return false
                    }
                    // Same ray means a positive-length overlap; opposite rays
                    // have only the declared common endpoint.
                    return normalizedDot > 0.0
                }
            }
            // If only one curve is a straight monotone chord, solve its contact
            // with the other cubic analytically. Allow exactly the declared
            // shared endpoint parameter; a second contact anywhere else remains
            // forbidden, including a hit at the far chord endpoint.
            if (firstDestination != null) {
                return PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    PatternSegment.Line(shared, firstDestination),
                    second,
                    toleranceCm,
                    allowedSharedEndpoint = shared,
                    allowedCurveParameter = if (secondSharedAtStart) 0.0 else 1.0
                )
            }
            if (secondDestination != null) {
                return PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    PatternSegment.Line(shared, secondDestination),
                    first,
                    toleranceCm,
                    allowedSharedEndpoint = shared,
                    allowedCurveParameter = if (firstSharedAtStart) 0.0 else 1.0
                )
            }
        }

        val pending = java.util.ArrayDeque<EndpointPairNode>()
        pending.addLast(EndpointPairNode(first, second, true, true, 0))
        var visited = 0
        while (pending.isNotEmpty()) {
            visited += 1
            if (visited > maxNodes) return true
            val node = pending.removeLast()
            val firstBounds = bounds(node.first)
            val secondBounds = bounds(node.second)
            val lowerBoundSquared = firstBounds.distanceLowerBoundSquared(secondBounds)
            if (!lowerBoundSquared.isFinite()) return true
            if (lowerBoundSquared > toleranceSquared) continue

            // ناحیهٔ یک تلورانس فقط تماس محلی رأس مشترک را مستثنا می‌کند؛
            // جدایی بیرون این ناحیه همچنان باید بیش از tolerance اثبات شود.
            fun confinedToSharedNeighborhood(curve: PatternSegment.CubicBezier): Boolean =
                listOf(curve.start, curve.control1, curve.control2, curve.end)
                    .all { point ->
                        val dx = point.x - shared.x
                        val dy = point.y - shared.y
                        val distanceSquared = dx * dx + dy * dy
                        distanceSquared.isFinite() &&
                            distanceSquared <= endpointNeighborhoodRadiusSquared
                    }

            // The non-shared child produced by subdivision can still lie
            // entirely inside the same endpoint neighborhood. It must also be
            // exempted: otherwise a pair of naturally adjacent curves is
            // rejected while the away-from-vertex child is repeatedly refined.
            // The geometric radius remains the guard; a secondary contact
            // outside the shared neighborhood cannot be hidden by this rule.
            if (confinedToSharedNeighborhood(node.first) &&
                confinedToSharedNeighborhood(node.second)) continue

            val firstSize = firstBounds.diagonalSquared
            val secondSize = secondBounds.diagonalSquared
            if (!firstSize.isFinite() || !secondSize.isFinite() || node.depth >= maxDepth) return true
            if (firstSize >= secondSize) {
                val (left, right) = split(node.first)
                pending.addLast(EndpointPairNode(
                    left, node.second,
                    node.firstHasSharedEndpoint && firstSharedAtStart,
                    node.secondHasSharedEndpoint, node.depth + 1
                ))
                pending.addLast(EndpointPairNode(
                    right, node.second,
                    node.firstHasSharedEndpoint && !firstSharedAtStart,
                    node.secondHasSharedEndpoint, node.depth + 1
                ))
            } else {
                val (left, right) = split(node.second)
                pending.addLast(EndpointPairNode(
                    node.first, left,
                    node.firstHasSharedEndpoint,
                    node.secondHasSharedEndpoint && secondSharedAtStart,
                    node.depth + 1
                ))
                pending.addLast(EndpointPairNode(
                    node.first, right,
                    node.firstHasSharedEndpoint,
                    node.secondHasSharedEndpoint && !secondSharedAtStart,
                    node.depth + 1
                ))
            }
        }
        return false
    }

}

/** نتیجهٔ بررسی صفحه‌ای وتر برش؛ مرزهای خطی و Bézier مکعبی پشتیبانی می‌شوند. */
data class PatternSubdivisionCutChordPlanarPreflight(
    val faceId: String,
    val cutEdgeId: String,
    val checkedBoundaryEdgeCount: Int,
    val midpointInsideFace: Boolean
)

/**
 * آزمون فاصلهٔ نقطه تا پاره‌خط با تلورانس بر حسب سانتی‌متر.
 * cross بر حسب cm² است؛ بنابراین حد آن باید toleranceCm * segmentLength باشد.
 */
internal fun patternSubdivisionPointOnSegmentWithinTolerance(
    point: PatternPointCm,
    start: PatternPointCm,
    end: PatternPointCm,
    toleranceCm: Double
): Boolean {
    require(toleranceCm.isFinite() && toleranceCm > 0.0)
    if (!point.isFinite() || !start.isFinite() || !end.isFinite()) return false
    val segmentLength = start.distanceTo(end)
    if (!segmentLength.isFinite() || segmentLength <= toleranceCm) return false
    val crossTolerance = toleranceCm * segmentLength
    if (!crossTolerance.isFinite()) return false
    val cross = (end.x - start.x) * (point.y - start.y) -
        (end.y - start.y) * (point.x - start.x)
    if (!cross.isFinite() || kotlin.math.abs(cross) > crossTolerance) return false
    return point.x >= minOf(start.x, end.x) - toleranceCm &&
        point.x <= maxOf(start.x, end.x) + toleranceCm &&
        point.y >= minOf(start.y, end.y) - toleranceCm &&
        point.y <= maxOf(start.y, end.y) + toleranceCm
}

/**
 * بررسی محافظه‌کارانهٔ وتر برش در Face با مرز خطی یا Bézier مکعبی.
 * تقاطع و تماس داخلی، هم‌پوشانی و عبور از رأس میانی رد می‌شود.
 */
object PatternSubdivisionCutChordPlanarPreflightResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        candidate: PatternSubdivisionCutEdgeCandidatePlan,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionCutChordPlanarPreflight {
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        val validation = PatternSubdivisionGraphValidator.validate(graph, toleranceCm)
        require(validation.isValid) {
            "گراف برای preflight صفحه‌ای معتبر نیست: ${validation.errors.joinToString(" | ")}"
        }
        val face = graph.faces.singleOrNull { it.id == candidate.faceId }
            ?: throw IllegalArgumentException("Face کاندید برش یکتا نیست.")
        require(candidate.edge.source.kind == PatternSubdivisionSourceKind.GENERATED_CUT)
        require(candidate.edge.leftFaceId == null && candidate.edge.rightFaceId == null) {
            "کاندید پیش از تعیین Faceهای جدید نباید مالکیت داشته باشد."
        }
        require(graph.edges.none { it.id == candidate.edge.id }) {
            "شناسهٔ کاندید برش از قبل وارد گراف شده است."
        }
        require(candidate.edge.source.sourceId == candidate.edge.id &&
            candidate.edge.source.segmentIndex == 0 &&
            candidate.edge.source.startT == 0.0 &&
            candidate.edge.source.endT == 1.0) {
            "نگاشت منبع کاندید برش معتبر نیست."
        }
        require(candidate.boundaryPath.faceId == face.id &&
            candidate.boundaryPath.cycleIndex in face.boundaryCycles.indices &&
            candidate.boundaryPath.boundaryUses.isNotEmpty() &&
            candidate.boundaryPath.boundaryUses.size == candidate.boundaryPath.directedSegments.size &&
            candidate.boundaryPath.sourceRefs.size == candidate.boundaryPath.directedSegments.size) {
            "مسیر مرزی متصل به کاندید برش با Face فعلی سازگار نیست."
        }
        val pathCycle = face.boundaryCycles[candidate.boundaryPath.cycleIndex]
        val pathStarts = pathCycle.indices.filter { startIndex ->
            candidate.boundaryPath.boundaryUses.indices.all { offset ->
                pathCycle[(startIndex + offset) % pathCycle.size] ==
                    candidate.boundaryPath.boundaryUses[offset]
            }
        }
        require(pathStarts.size == 1) {
            "مسیر مرزی کاندید در چرخهٔ Face یکتا نیست یا دیگر معتبر نیست."
        }
        val vertices = graph.vertices.associateBy { it.id }
        val edges = graph.edges.associateBy { it.id }
        val start = vertices[candidate.edge.startVertexId]
            ?: throw IllegalArgumentException("رأس شروع کاندید وجود ندارد.")
        val end = vertices[candidate.edge.endVertexId]
            ?: throw IllegalArgumentException("رأس پایان کاندید وجود ندارد.")
        require(candidate.edge.geometry is PatternSegment.Line)
        val chord = candidate.edge.geometry
        require(chord.start.distanceTo(start.point) <= toleranceCm &&
            chord.end.distanceTo(end.point) <= toleranceCm)
        require(candidate.boundaryPath.startVertexId == start.id &&
            candidate.boundaryPath.endVertexId == end.id &&
            candidate.lengthCm.isFinite() &&
            kotlin.math.abs(candidate.lengthCm - start.point.distanceTo(end.point)) <= toleranceCm) {
            "هندسه یا طول کاندید با Anchorهای مسیر مرزی تطبیق ندارد."
        }
        val cycles = face.boundaryCycles
        require(cycles.isNotEmpty())
        require(cycles.all { it.size >= 3 }) {
            "تمام چرخه‌های مرزی Face باید حداقل سه یال داشته باشند."
        }
        val boundarySegments = cycles.flatMap { cycle ->
            cycle.map { use ->
                val edge = edges[use.edgeId] ?: error("Face به یال ناموجود اشاره می‌کند.")
                if (use.forward) edge.geometry else PatternSegmentOperations.reversed(edge.geometry)
            }
        }
        fun asCubicForAdjacentContact(segment: PatternSegment): PatternSegment.CubicBezier =
            when (segment) {
                is PatternSegment.CubicBezier -> segment
                is PatternSegment.Line -> {
                    val dx = segment.end.x - segment.start.x
                    val dy = segment.end.y - segment.start.y
                    PatternSegment.CubicBezier(
                        segment.start,
                        PatternPointCm(segment.start.x + dx / 3.0, segment.start.y + dy / 3.0),
                        PatternPointCm(segment.start.x + 2.0 * dx / 3.0, segment.start.y + 2.0 * dy / 3.0),
                        segment.end
                    )
                }
            }
        fun cross(a: PatternPointCm, b: PatternPointCm, c: PatternPointCm): Double =
            (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        fun onSegment(p: PatternPointCm, a: PatternPointCm, b: PatternPointCm): Boolean =
            patternSubdivisionPointOnSegmentWithinTolerance(p, a, b, toleranceCm)
        fun properIntersection(a: PatternPointCm, b: PatternPointCm,
                               c: PatternPointCm, d: PatternPointCm): Boolean {
            val abC = cross(a, b, c)
            val abD = cross(a, b, d)
            val cdA = cross(c, d, a)
            val cdB = cross(c, d, b)
            // فقط تغییر علامتِ strict تقاطع داخلی را ثابت می‌کند؛ تماس نزدیک جداگانه سنجیده می‌شود.
            return ((abC > 0.0 && abD < 0.0) || (abC < 0.0 && abD > 0.0)) &&
                ((cdA > 0.0 && cdB < 0.0) || (cdA < 0.0 && cdB > 0.0))
        }
        fun pointOnChordInterior(p: PatternPointCm): Boolean =
            onSegment(p, chord.start, chord.end) &&
                p.distanceTo(chord.start) > toleranceCm &&
                p.distanceTo(chord.end) > toleranceCm
        // برخورد منحنی‌های مرزی غیرمجاور را نیز بررسی می‌کنیم. یال‌های مجاور در
        // یک چرخه تماس انتهاییِ طراحی‌شده دارند؛ این جفت‌ها تا پیاده‌سازی endpoint-aware
        // جداگانه از این بررسی عمومی کنار گذاشته می‌شوند.
        val cycleOffsets = IntArray(cycles.size)
        var boundaryOffset = 0
        cycles.forEachIndexed { cycleIndex, cycle ->
            cycleOffsets[cycleIndex] = boundaryOffset
            boundaryOffset += cycle.size
        }
        for (firstCycleIndex in cycles.indices) {
            val firstCycle = cycles[firstCycleIndex]
            for (secondCycleIndex in firstCycleIndex until cycles.size) {
                val secondCycle = cycles[secondCycleIndex]
                for (firstLocalIndex in firstCycle.indices) {
                    val firstIndex = cycleOffsets[firstCycleIndex] + firstLocalIndex
                    val secondStart = if (firstCycleIndex == secondCycleIndex) {
                        firstLocalIndex + 1
                    } else 0
                    for (secondLocalIndex in secondStart until secondCycle.size) {
                        val secondIndex = cycleOffsets[secondCycleIndex] + secondLocalIndex
                        val firstBoundary = boundarySegments[firstIndex]
                        val secondBoundary = boundarySegments[secondIndex]
                        if (firstCycleIndex == secondCycleIndex) {
                            val consecutive = secondLocalIndex == firstLocalIndex + 1
                            val wrapAround = firstLocalIndex == 0 &&
                                secondLocalIndex == firstCycle.lastIndex
                            if (consecutive || wrapAround) {
                                // یال‌های Bézier مجاور فقط در رأس طراحی‌شده حق تماس دارند؛
                                // استفاده از preflight عمومی در اینجا رأس مشترک را هم خطا می‌گیرد.
                                if (firstBoundary is PatternSegment.CubicBezier ||
                                    secondBoundary is PatternSegment.CubicBezier) {
                                    require(!PatternSubdivisionCubicBezierPairPreflight
                                        .hasForbiddenContactAtSharedEndpoint(
                                            asCubicForAdjacentContact(firstBoundary),
                                            asCubicForAdjacentContact(secondBoundary),
                                            toleranceCm,
                                            firstSharedAtStart = wrapAround,
                                            secondSharedAtStart = consecutive
                                        )) {
                                        "دو منحنی Bézier مجاور علاوه بر رأس مشترک تماس یا تقاطع دیگری دارند."
                                    }
                                }
                                continue
                            }
                        }
                        when {
                            firstBoundary is PatternSegment.CubicBezier &&
                                secondBoundary is PatternSegment.CubicBezier -> {
                                require(!PatternSubdivisionCubicBezierPairPreflight.hasForbiddenContact(
                                    firstBoundary, secondBoundary, toleranceCm
                                )) { "دو منحنی Bézier غیرمجاور مرز Face تقاطع یا تماس نزدیک دارند." }
                            }
                            firstBoundary is PatternSegment.CubicBezier &&
                                secondBoundary is PatternSegment.Line -> {
                                require(!PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                                    secondBoundary, firstBoundary, toleranceCm
                                )) { "منحنی Bézier با segment خطی غیرمجاور مرز Face تماس دارد." }
                            }
                            firstBoundary is PatternSegment.Line &&
                                secondBoundary is PatternSegment.CubicBezier -> {
                                require(!PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                                    firstBoundary, secondBoundary, toleranceCm
                                )) { "segment خطی با منحنی Bézier غیرمجاور مرز Face تماس دارد." }
                            }
                        }
                    }
                }
            }
        }
        boundarySegments.forEach { boundary ->
            if (boundary is PatternSegment.CubicBezier) {
                require(!PatternSubdivisionCubicChordIntersection.hasForbiddenIntersection(
                    chord, boundary, toleranceCm
                )) { "وتر برش با منحنی Bézier مرز تقاطع یا تماس داخلی دارد." }
                return@forEach
            }
            boundary as PatternSegment.Line
            require(!properIntersection(chord.start, chord.end, boundary.start, boundary.end)) {
                "وتر برش با مرز Face تقاطع داخلی دارد."
            }
            val collinear = kotlin.math.abs(cross(chord.start, chord.end, boundary.start)) <= toleranceCm &&
                kotlin.math.abs(cross(chord.start, chord.end, boundary.end)) <= toleranceCm
            require(!collinear || !(pointOnChordInterior(boundary.start) ||
                pointOnChordInterior(boundary.end) ||
                onSegment(chord.start, boundary.start, boundary.end) &&
                    chord.start.distanceTo(boundary.start) > toleranceCm &&
                    chord.start.distanceTo(boundary.end) > toleranceCm ||
                onSegment(chord.end, boundary.start, boundary.end) &&
                    chord.end.distanceTo(boundary.start) > toleranceCm &&
                    chord.end.distanceTo(boundary.end) > toleranceCm)) {
                "وتر برش با بخشی از مرز هم‌خط و هم‌پوشان است."
            }
            val touches = listOf(chord.start, chord.end).count {
                onSegment(it, boundary.start, boundary.end)
            }
            require(touches <= 1 || chord.start.distanceTo(chord.end) <= toleranceCm) {
                "وتر برش بیش از یک تماس روی یک segment مرزی دارد."
            }
            if (onSegment(boundary.start, chord.start, chord.end) &&
                boundary.start.distanceTo(chord.start) > toleranceCm &&
                boundary.start.distanceTo(chord.end) > toleranceCm) {
                throw IllegalArgumentException("وتر برش از یک رأس میانی مرز عبور می‌کند.")
            }
            if (onSegment(boundary.end, chord.start, chord.end) &&
                boundary.end.distanceTo(chord.start) > toleranceCm &&
                boundary.end.distanceTo(chord.end) > toleranceCm) {
                throw IllegalArgumentException("وتر برش از یک رأس میانی مرز عبور می‌کند.")
            }
        }
        fun insidePolygon(point: PatternPointCm, cycleIndex: Int): Boolean {
            val polygon = cycles[cycleIndex].map { use ->
                val edge = edges.getValue(use.edgeId)
                val fromId = if (use.forward) edge.startVertexId else edge.endVertexId
                vertices.getValue(fromId).point
            }
            var inside = false
            for (i in polygon.indices) {
                val a = polygon[i]
                val b = polygon[(i + 1) % polygon.size]
                if ((a.y > point.y) != (b.y > point.y)) {
                    val xAtY = a.x + (point.y - a.y) * (b.x - a.x) / (b.y - a.y)
                    if (point.x < xAtY) inside = !inside
                }
            }
            return inside
        }
        val midpoint = PatternPointCm(
            (chord.start.x + chord.end.x) / 2.0,
            (chord.start.y + chord.end.y) / 2.0
        )
        require(insidePolygon(midpoint, 0)) { "نقطهٔ میانی وتر بیرون Face قرار دارد." }
        require(cycles.drop(1).indices.none { insidePolygon(midpoint, it + 1) }) {
            "نقطهٔ میانی وتر داخل یک حفرهٔ Face قرار دارد."
        }
        return PatternSubdivisionCutChordPlanarPreflight(
            face.id, candidate.edge.id, boundarySegments.size, true
        )
    }
}


/** طرح تقسیم یک Face بدون حفره با مرز خطی یا Bézier مکعبی. */
data class PatternSubdivisionFaceSplitPlan(
    val sourceFaceId: String,
    val firstFaceId: String,
    val secondFaceId: String,
    val cutEdgeId: String,
    val firstFaceAreaCm2: Double,
    val secondFaceAreaCm2: Double,
    val sourceFaceAreaCm2: Double,
    val updatedGraph: PatternSubdivisionGraph
)

/**
 * تقسیم fail-closed یک Face سادهٔ بدون حفره با مرزهای خطی یا Bézier مکعبی.
 * Face اصلی فقط پس از اثبات پیوستگی، مالکیت نیم‌لبه‌ها، داخلی‌بودن وتر و بقای مساحت جایگزین می‌شود.
 * چرخه‌های داخلی فقط پس از اثبات سادگی، containment و تخصیص یکتا پذیرفته می‌شوند.
 */
object PatternSubdivisionFaceSplitPlanResolver {
    fun resolve(
        graph: PatternSubdivisionGraph,
        candidate: PatternSubdivisionCutEdgeCandidatePlan,
        firstFaceId: String,
        secondFaceId: String,
        toleranceCm: Double = 1e-7
    ): PatternSubdivisionFaceSplitPlan {
        require(firstFaceId.isNotBlank() && secondFaceId.isNotBlank() &&
            firstFaceId != secondFaceId)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(graph.faces.none { it.id == firstFaceId || it.id == secondFaceId }) {
            "شناسهٔ Face خروجی از قبل وجود دارد."
        }
        PatternSubdivisionCutChordPlanarPreflightResolver.resolve(graph, candidate, toleranceCm)
        val sourceFace = graph.faces.single { it.id == candidate.faceId }
        require(candidate.boundaryPath.cycleIndex == 0) {
            "مسیر برش باید روی چرخهٔ بیرونی Face قرار داشته باشد."
        }
        val cycle = sourceFace.boundary
        val path = candidate.boundaryPath.boundaryUses
        require(path.size in 1 until cycle.size) {
            "مسیر برش باید بخشی غیرتهی و کوچک‌تر از کل مرز Face باشد."
        }
        val startPositions = cycle.indices.filter { start ->
            path.indices.all { offset -> cycle[(start + offset) % cycle.size] == path[offset] }
        }
        require(startPositions.size == 1) {
            "مسیر برش باید دقیقاً یک بازهٔ پیوسته در چرخهٔ Face باشد."
        }
        val startIndex = startPositions.single()
        val complement = (path.size until cycle.size).map { offset ->
            cycle[(startIndex + offset) % cycle.size]
        }
        require(complement.isNotEmpty())
        // The two child cycles already reference the proposed cut edge. Include
        // that candidate in the local lookup before computing their geometry;
        // it is appended to the persisted graph after face ownership is resolved.
        val edgesById = (graph.edges + candidate.edge).associateBy { it.id }
        val verticesById = graph.vertices.associateBy { it.id }
        fun directedSegments(uses: List<PatternSubdivisionBoundaryUse>): List<PatternSegment> =
            uses.map { use ->
                val edge = edgesById[use.edgeId] ?: error("چرخه به یال ناموجود اشاره می‌کند.")
                if (use.forward) edge.geometry else PatternSegmentOperations.reversed(edge.geometry)
            }
        fun cycleArea(uses: List<PatternSubdivisionBoundaryUse>): Double =
            PatternSubdivisionGeometryMetrics.signedArea(directedSegments(uses))
        fun polygon(uses: List<PatternSubdivisionBoundaryUse>): List<PatternPointCm> =
            uses.map { use ->
                val edge = edgesById.getValue(use.edgeId)
                val vertexId = if (use.forward) edge.startVertexId else edge.endVertexId
                verticesById.getValue(vertexId).point
            }
        fun contains(point: PatternPointCm, ring: List<PatternPointCm>): Boolean {
            var inside = false
            for (index in ring.indices) {
                val a = ring[index]
                val b = ring[(index + 1) % ring.size]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val lengthSquared = dx * dx + dy * dy
                val projection = if (lengthSquared <= toleranceCm * toleranceCm) {
                    0.0
                } else {
                    (((point.x - a.x) * dx + (point.y - a.y) * dy) /
                        lengthSquared).coerceIn(0.0, 1.0)
                }
                val nearest = PatternPointCm(a.x + projection * dx, a.y + projection * dy)
                // فاصلهٔ نقطه تا پاره‌خط بر حسب سانتی‌متر است؛ cross بر حسب سانتی‌متر مربع است.
                if (point.distanceTo(nearest) <= toleranceCm) return false
                if ((a.y > point.y) != (b.y > point.y)) {
                    val xAtY = a.x + (point.y - a.y) * dx / dy
                    if (point.x < xAtY) inside = !inside
                }
            }
            return inside
        }
        val sourceOuterArea = cycleArea(cycle)
        require(sourceOuterArea.isFinite() && sourceOuterArea > 1e-8) {
            "جهت مرز بیرونی Face باید با مالکیت سمت چپ و مساحت مثبت سازگار باشد."
        }
        val cut = candidate.edge.geometry as? PatternSegment.Line
            ?: throw IllegalArgumentException("یال برش باید خطی باشد.")
        val firstUses = path + PatternSubdivisionBoundaryUse(candidate.edge.id, false)
        val secondUses = complement + PatternSubdivisionBoundaryUse(candidate.edge.id, true)
        val firstOuterArea = cycleArea(firstUses)
        val secondOuterArea = cycleArea(secondUses)
        require(firstOuterArea > 1e-8 && secondOuterArea > 1e-8) {
            "تقسیم پیشنهادی یکی از Faceهای خروجی را با مساحت نامعتبر ایجاد می‌کند."
        }
        val firstPolygon = polygon(firstUses)
        val secondPolygon = polygon(secondUses)
        if (sourceFace.additionalBoundaries.isNotEmpty()) {
            val outerUses = firstUses + complement
            val outerHasCurves = outerUses.any { edgesById.getValue(it.edgeId).geometry !is PatternSegment.Line }
            val holesHaveCurves = sourceFace.additionalBoundaries.flatten().any {
                edgesById.getValue(it.edgeId).geometry !is PatternSegment.Line
            }
            require(!outerHasCurves && !holesHaveCurves) {
                "تخصیص حفره فقط برای چرخه‌های خطی قابل اثبات است؛ چرخهٔ منحنی‌دار فعلاً رد می‌شود."
            }
        }
        fun ringHasSelfIntersection(ring: List<PatternPointCm>): Boolean {
            if (ring.size < 3) return true
            fun cross(a: PatternPointCm, b: PatternPointCm, p: PatternPointCm) =
                (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
            fun pointSegmentDistance(point: PatternPointCm, a: PatternPointCm, b: PatternPointCm): Double {
                val dx = b.x - a.x
                val dy = b.y - a.y
                val lengthSquared = dx * dx + dy * dy
                if (lengthSquared <= toleranceCm * toleranceCm) return point.distanceTo(a)
                val projection = (((point.x - a.x) * dx + (point.y - a.y) * dy) / lengthSquared)
                    .coerceIn(0.0, 1.0)
                return point.distanceTo(PatternPointCm(a.x + projection * dx, a.y + projection * dy))
            }
            fun intersects(a: PatternPointCm, b: PatternPointCm,
                           p: PatternPointCm, q: PatternPointCm): Boolean {
                // تقاطع واقعی با علامت خام cross سنجیده می‌شود؛ تماس نزدیک با فاصلهٔ اقلیدسی.
                val abP = cross(a, b, p)
                val abQ = cross(a, b, q)
                val pqA = cross(p, q, a)
                val pqB = cross(p, q, b)
                val properCrossing = ((abP > 0.0 && abQ < 0.0) || (abP < 0.0 && abQ > 0.0)) &&
                    ((pqA > 0.0 && pqB < 0.0) || (pqA < 0.0 && pqB > 0.0))
                if (properCrossing) return true
                return minOf(
                    pointSegmentDistance(a, p, q), pointSegmentDistance(b, p, q),
                    pointSegmentDistance(p, a, b), pointSegmentDistance(q, a, b)
                ) <= toleranceCm
            }
            for (i in ring.indices) {
                val previous = ring[(i - 1 + ring.size) % ring.size]
                val current = ring[i]
                val next = ring[(i + 1) % ring.size]
                val incomingLength = previous.distanceTo(current)
                val outgoingLength = current.distanceTo(next)
                if (incomingLength <= toleranceCm || outgoingLength <= toleranceCm) return true
                val incomingX = current.x - previous.x
                val incomingY = current.y - previous.y
                val outgoingX = next.x - current.x
                val outgoingY = next.y - current.y
                val turnCross = incomingX * outgoingY - incomingY * outgoingX
                val turnCrossTolerance = toleranceCm * maxOf(1.0, incomingLength, outgoingLength)
                val directionDot = incomingX * outgoingX + incomingY * outgoingY
                // cross با طول یال مقیاس می‌شود؛ dot فقط برگشت واقعیِ بزرگ‌تر از تلورانس را می‌سنجد.
                // مقایسهٔ قبلیِ هر دو با tolerance * (طول‌ضرب) از نظر بُعدی ناسازگار بود.
                if (kotlin.math.abs(turnCross) <= turnCrossTolerance &&
                    directionDot < -toleranceCm * toleranceCm) return true
            }
            for (i in ring.indices) {
                val iNext = (i + 1) % ring.size
                for (j in i + 1 until ring.size) {
                    val jNext = (j + 1) % ring.size
                    if (i == j || iNext == j || jNext == i) continue
                    if (intersects(ring[i], ring[iNext], ring[j], ring[jNext])) return true
                }
            }
            return false
        }
        fun ringsIntersect(a: List<PatternPointCm>, b: List<PatternPointCm>): Boolean {
            fun pointSegmentDistance(point: PatternPointCm, start: PatternPointCm, end: PatternPointCm): Double {
                val dx = end.x - start.x
                val dy = end.y - start.y
                val lengthSquared = dx * dx + dy * dy
                if (lengthSquared <= toleranceCm * toleranceCm) return point.distanceTo(start)
                val projection = (((point.x - start.x) * dx + (point.y - start.y) * dy) /
                    lengthSquared).coerceIn(0.0, 1.0)
                return point.distanceTo(PatternPointCm(start.x + projection * dx, start.y + projection * dy))
            }
            for (i in a.indices) for (j in b.indices) {
                val p = a[i]; val q = a[(i + 1) % a.size]
                val r = b[j]; val z = b[(j + 1) % b.size]
                val abR = (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)
                val abZ = (q.x - p.x) * (z.y - p.y) - (q.y - p.y) * (z.x - p.x)
                val rzP = (z.x - r.x) * (p.y - r.y) - (z.y - r.y) * (p.x - r.x)
                val rzQ = (z.x - r.x) * (q.y - r.y) - (z.y - r.y) * (q.x - r.x)
                val properCrossing = ((abR > 0.0 && abZ < 0.0) || (abR < 0.0 && abZ > 0.0)) &&
                    ((rzP > 0.0 && rzQ < 0.0) || (rzP < 0.0 && rzQ > 0.0))
                if (properCrossing) return true
                val minimumDistance = minOf(
                    pointSegmentDistance(p, r, z), pointSegmentDistance(q, r, z),
                    pointSegmentDistance(r, p, q), pointSegmentDistance(z, p, q)
                )
                if (minimumDistance <= toleranceCm) return true
            }
            return false
        }
        val outerRing = polygon(cycle)
        require(!ringHasSelfIntersection(outerRing)) {
            "مرز بیرونی خودتقاطع دارد؛ تقسیم Face حفره‌دار رد شد."
        }
        val validatedHoleRings = sourceFace.additionalBoundaries.mapIndexed { index, hole ->
            val ring = polygon(hole)
            require(!ringHasSelfIntersection(ring)) {
                "چرخهٔ داخلی $index خودتقاطع دارد."
            }
            require(ring.all { contains(it, outerRing) } && !ringsIntersect(ring, outerRing)) {
                "چرخهٔ داخلی $index کاملاً داخل مرز بیرونی نیست."
            }
            ring
        }
        for (i in validatedHoleRings.indices) {
            for (j in i + 1 until validatedHoleRings.size) {
                val a = validatedHoleRings[i]
                val b = validatedHoleRings[j]
                require(!ringsIntersect(a, b) && !contains(a.first(), b) &&
                    !contains(b.first(), a)) {
                    "چرخه‌های داخلی $i و $j با هم تقاطع یا محصورشدگی تو‌در‌تو دارند."
                }
            }
        }
        val firstHoles = mutableListOf<List<PatternSubdivisionBoundaryUse>>()
        val secondHoles = mutableListOf<List<PatternSubdivisionBoundaryUse>>()
        sourceFace.additionalBoundaries.forEachIndexed { index, hole ->
            require(hole.size >= 3) { "چرخهٔ داخلی $index کمتر از سه یال دارد." }
            val holeArea = cycleArea(hole)
            require(holeArea.isFinite() && holeArea < -1e-8) {
                "چرخهٔ داخلی $index باید جهت مخالف مرز بیرونی داشته باشد."
            }
            val holePoints = polygon(hole)
            val firstFlags = holePoints.map { contains(it, firstPolygon) }
            val secondFlags = holePoints.map { contains(it, secondPolygon) }
            val allFirst = firstFlags.all { it } && secondFlags.none { it }
            val allSecond = secondFlags.all { it } && firstFlags.none { it }
            require(allFirst xor allSecond) {
                "چرخهٔ داخلی $index به‌طور یکتا در یک Face خروجی جای نمی‌گیرد؛ تقسیم مبهم رد شد."
            }
            if (allFirst) firstHoles += hole else secondHoles += hole
        }
        val firstArea = firstOuterArea + firstHoles.sumOf(::cycleArea)
        val secondArea = secondOuterArea + secondHoles.sumOf(::cycleArea)
        val sourceArea = sourceOuterArea + sourceFace.additionalBoundaries.sumOf(::cycleArea)
        require(sourceArea.isFinite() && sourceArea > 1e-8 &&
            firstArea > 1e-8 && secondArea > 1e-8) {
            "مساحت خالص Face اصلی یا Faceهای خروجی نامعتبر است."
        }
        val areaTolerance = toleranceCm * maxOf(1.0, kotlin.math.sqrt(sourceArea))
        require(kotlin.math.abs((firstArea + secondArea) - sourceArea) <= areaTolerance) {
            "مجموع مساحت خالص Faceهای خروجی با مساحت خالص Face اصلی سازگار نیست."
        }
        val firstEdgeIds = path.map { it.edgeId }.toSet()
        val secondEdgeIds = complement.map { it.edgeId }.toSet()
        require(firstEdgeIds.intersect(secondEdgeIds).isEmpty())
        val holeOwners = buildMap<String, String> {
            firstHoles.flatten().forEach { put(it.edgeId, firstFaceId) }
            secondHoles.flatten().forEach { put(it.edgeId, secondFaceId) }
        }
        val updatedEdges = graph.edges.map { edge ->
            when {
                edge.id in firstEdgeIds -> {
                    val use = path.single { it.edgeId == edge.id }
                    if (use.forward) edge.copy(leftFaceId = firstFaceId)
                    else edge.copy(rightFaceId = firstFaceId)
                }
                edge.id in secondEdgeIds -> {
                    val use = complement.single { it.edgeId == edge.id }
                    if (use.forward) edge.copy(leftFaceId = secondFaceId)
                    else edge.copy(rightFaceId = secondFaceId)
                }
                edge.id in holeOwners -> {
                    val use = sourceFace.additionalBoundaries.flatten().single {
                        it.edgeId == edge.id
                    }
                    if (use.forward) edge.copy(leftFaceId = holeOwners.getValue(edge.id))
                    else edge.copy(rightFaceId = holeOwners.getValue(edge.id))
                }
                else -> edge
            }
        } + candidate.edge.copy(leftFaceId = secondFaceId, rightFaceId = firstFaceId)
        val firstFace = PatternSubdivisionFace(firstFaceId, firstUses, firstHoles)
        val secondFace = PatternSubdivisionFace(secondFaceId, secondUses, secondHoles)
        val updatedGraph = graph.copy(
            edges = updatedEdges,
            faces = graph.faces.filterNot { it.id == sourceFace.id } + listOf(firstFace, secondFace)
        )
        val validation = PatternSubdivisionGraphValidator.validate(updatedGraph, toleranceCm)
        require(validation.isValid) {
            "گراف پس از تقسیم Face معتبر نماند: ${validation.errors.joinToString(" | ")}"
        }
        return PatternSubdivisionFaceSplitPlan(
            sourceFace.id, firstFaceId, secondFaceId, candidate.edge.id,
            firstArea, secondArea, sourceArea, updatedGraph
        )
    }
}
