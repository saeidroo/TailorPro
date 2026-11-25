package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Deterministic geometry measurements for TailorPro Pattern IR.
 * Returned lengths are centimetres and areas are square centimetres.
 */
object PatternGeometryMetrics {
    data class BoundsCm(
        val minX: Double,
        val minY: Double,
        val maxX: Double,
        val maxY: Double
    ) {
        val widthCm: Double get() = maxX - minX
        val heightCm: Double get() = maxY - minY
    }

    data class SeamLengthCheck(
        val seamPairId: String,
        val firstLengthCm: Double,
        val secondLengthCm: Double,
        val differenceCm: Double,
        val withinTolerance: Boolean
    )

    data class SeamJoinCheck(
        val seamJoinId: String,
        val firstPathLengthCm: Double,
        val secondPathLengthCm: Double,
        val actualEaseCm: Double,
        val expectedEaseCm: Double,
        val easeDifferenceCm: Double,
        val withinTolerance: Boolean
    )

    /** نقطه‌ای روی مسیر درز بر اساس فاصله تجمعی از ابتدای مسیر. */
    data class SeamPathSample(
        val pieceId: String,
        val edgeId: String,
        val point: PatternPointCm,
        val tangentX: Double,
        val tangentY: Double,
        val distanceFromPathStartCm: Double,
        val distanceFromEdgeStartCm: Double,
        val estimatedOffsetErrorCm: Double
    )

    /** نمونه مسیر پس از اعمال جایگاه مونتاژ قطعات در یک دستگاه مختصات مشترک. */
    data class AssembledSeamPathSample(
        val localSample: SeamPathSample,
        val point: PatternPointCm,
        val tangentX: Double,
        val tangentY: Double
    )

    /**
     * نسخه مونتاژشده نمونه‌برداری مسیر. تمام قطعات مسیر باید تبدیل صلب داشته باشند
     * و انتهای هر لبه باید پس از تبدیل با ابتدای لبه بعدی منطبق شود.
     * این کنترل، مسیر هندسی پیوسته می‌سازد؛ هنوز شبیه‌سازی حرکت پین/تماس Walking نیست.
     */
    fun sampleSeamPathInAssembly(
        document: TailorPatternDocument,
        path: PatternSeamPath,
        pieceTransforms: Map<String, PatternRigidTransform2D>,
        distanceCm: Double,
        joinToleranceCm: Double = 0.01,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): AssembledSeamPathSample {
        require(joinToleranceCm.isFinite() && joinToleranceCm >= 0.0) {
            "تلرانس اتصال قطعات معتبر نیست."
        }
        require(path.edges.isNotEmpty()) { "مسیر درز خالی است." }
        val pieces = document.pieces.groupBy { it.id }
        val resolved = path.edges.map { ref ->
            val piece = pieces[ref.pieceId]?.singleOrNull()
                ?: throw IllegalArgumentException("قطعه مرجع مسیر پیدا نشد یا یکتا نیست: ${ref.pieceId}")
            val edge = piece.edges.singleOrNull { it.id == ref.edgeId }
                ?: throw IllegalArgumentException("لبه مرجع مسیر پیدا نشد یا یکتا نیست: ${ref.pieceId}/${ref.edgeId}")
            val transform = pieceTransforms[ref.pieceId]
                ?: throw IllegalArgumentException("تبدیل مونتاژ برای قطعه تعریف نشده است: ${ref.pieceId}")
            require(edge.segments.isNotEmpty()) { "لبه مسیر خالی است: ${ref.pieceId}/${ref.edgeId}" }
            Triple(ref, edge, transform)
        }
        resolved.zipWithNext().forEach { (current, next) ->
            val currentLocalEnd = if (current.first.reversed) {
                current.second.segments.first().start
            } else {
                current.second.segments.last().end
            }
            val nextLocalStart = if (next.first.reversed) {
                next.second.segments.last().end
            } else {
                next.second.segments.first().start
            }
            val currentWorldEnd = current.third.transformPoint(currentLocalEnd)
            val nextWorldStart = next.third.transformPoint(nextLocalStart)
            require(currentWorldEnd.distanceTo(nextWorldStart) <= joinToleranceCm) {
                "اتصال دو لبه در دستگاه مونتاژ پیوسته نیست: ${current.first.pieceId}/${current.first.edgeId} -> ${next.first.pieceId}/${next.first.edgeId}"
            }
        }
        val local = sampleSeamPathAtDistance(
            document, path, distanceCm, absoluteToleranceCm, maxDepth
        )
        val transform = pieceTransforms[local.pieceId]
            ?: throw IllegalArgumentException("تبدیل مونتاژ برای قطعه تعریف نشده است: ${local.pieceId}")
        val point = transform.transformPoint(local.point)
        val tangent = transform.transformVector(local.tangentX, local.tangentY)
        return AssembledSeamPathSample(
            localSample = local,
            point = point,
            tangentX = tangent.first,
            tangentY = tangent.second
        )
    }

    /**
     * نمونه‌برداری روی مسیر چندلبه‌ای با رعایت جهت هر مرجع.
     * مختصات نقطه در دستگاه محلی همان قطعه برگردانده می‌شود؛ این تابع
     * تبدیل مختصات بین قطعات را حدس نمی‌زند و برای پیمایش طولی/استخراج چرت است.
     */
    fun sampleSeamPathAtDistance(
        document: TailorPatternDocument,
        path: PatternSeamPath,
        distanceCm: Double,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): SeamPathSample {
        require(distanceCm.isFinite() && distanceCm >= 0.0) {
            "فاصله روی مسیر باید محدود و نامنفی باشد."
        }
        require(absoluteToleranceCm.isFinite() && absoluteToleranceCm > 0.0) {
            "تلرانس اندازه‌گیری باید محدود و مثبت باشد."
        }
        require(maxDepth in 0..30) { "maxDepth must be between 0 and 30" }
        require(path.edges.isNotEmpty()) { "مسیر درز خالی است." }
        val pieces = document.pieces.groupBy { it.id }
        val resolved = path.edges.map { ref ->
            val piece = pieces[ref.pieceId]?.singleOrNull()
                ?: throw IllegalArgumentException("قطعه مرجع مسیر پیدا نشد یا یکتا نیست: ${ref.pieceId}")
            val edge = piece.edges.singleOrNull { it.id == ref.edgeId }
                ?: throw IllegalArgumentException("لبه مرجع مسیر پیدا نشد یا یکتا نیست: ${ref.pieceId}/${ref.edgeId}")
            val measured = edgeArcLengthMeasurementCm(edge, absoluteToleranceCm, maxDepth)
            require(measured.converged && measured.estimatedAbsoluteErrorCm.isFinite()) {
                "اندازه‌گیری طول لبه مسیر همگرا نشد: ${ref.pieceId}/${ref.edgeId}"
            }
            Triple(ref, edge, measured)
        }
        val totalLength = resolved.sumOf { it.third.lengthCm }
        require(totalLength.isFinite() && totalLength > 0.0) {
            "طول مسیر باید محدود و مثبت باشد."
        }
        val totalError = resolved.sumOf { it.third.estimatedAbsoluteErrorCm }
        require(totalError.isFinite()) { "عدم‌قطعیت طول مسیر معتبر نیست." }
        require(distanceCm <= totalLength + totalError) {
            "فاصله درخواستی از انتهای مسیر بیشتر است."
        }
        val target = distanceCm.coerceIn(0.0, totalLength)
        var traversed = 0.0
        for ((ref, edge, measurement) in resolved) {
            val edgeLength = measurement.lengthCm
            if (target <= traversed + edgeLength || ref == resolved.last().first) {
                val pathOffset = (target - traversed).coerceIn(0.0, edgeLength)
                val edgeOffset = if (ref.reversed) edgeLength - pathOffset else pathOffset
                val sample = PatternCurveSampler.sampleAtArcLengthOffset(
                    edge, edgeOffset, absoluteToleranceCm, maxDepth
                )
                val direction = if (ref.reversed) -1.0 else 1.0
                return SeamPathSample(
                    pieceId = ref.pieceId,
                    edgeId = ref.edgeId,
                    point = sample.point,
                    tangentX = sample.tangentX * direction,
                    tangentY = sample.tangentY * direction,
                    distanceFromPathStartCm = target,
                    distanceFromEdgeStartCm = edgeOffset,
                    estimatedOffsetErrorCm = sample.estimatedOffsetErrorCm +
                        measurement.estimatedAbsoluteErrorCm
                )
            }
            traversed += edgeLength
        }
        error("نمونه‌برداری مسیر به نقطه‌ای معتبر نرسید.")
    }

    /** اندازه‌های خام پنس؛ این گزارش تاخوردن یا اصلاح خط دوخت را شبیه‌سازی نمی‌کند. */
    data class DartGeometryCheck(
        val pieceId: String,
        val dartId: String,
        val firstLegLengthCm: Double,
        val secondLegLengthCm: Double,
        val legLengthDifferenceCm: Double,
        val intakeChordCm: Double,
        val apexToIntakeMidpointCm: Double,
        val openingAngleDegrees: Double?
    )

    data class CurveGeometryCheck(
        val arcLengthCm: Double,
        val chordLengthCm: Double,
        val horizontalSpanCm: Double,
        val verticalSpanCm: Double,
        val arcToChordExcessCm: Double
    )


    data class CubicCurveShapeCheck(
        val inflectionParameters: List<Double>,
        val stationaryParameters: List<Double>
    )

    /**
     * تحلیلی جبری برای منحنی بزیه مکعبی: ریشه‌های صورت انحنا و نقاطی که
     * مشتق هم‌زمان در هر دو محور صفر می‌شود. این تابع جایگزین ارزیابی فیزیکی الگو نیست.
     */
    fun cubicCurveShapeCheck(curve: PatternSegment.CubicBezier): CubicCurveShapeCheck {
        require(listOf(curve.start, curve.control1, curve.control2, curve.end).all { it.isFinite() }) {
            "مختصات منحنی برای تحلیل انحنا باید محدود و معتبر باشند."
        }
        val ax = -curve.start.x + 3.0 * curve.control1.x - 3.0 * curve.control2.x + curve.end.x
        val ay = -curve.start.y + 3.0 * curve.control1.y - 3.0 * curve.control2.y + curve.end.y
        val bx = 3.0 * curve.start.x - 6.0 * curve.control1.x + 3.0 * curve.control2.x
        val by = 3.0 * curve.start.y - 6.0 * curve.control1.y + 3.0 * curve.control2.y
        val cx = 3.0 * (curve.control1.x - curve.start.x)
        val cy = 3.0 * (curve.control1.y - curve.start.y)
        require(listOf(ax, ay, bx, by, cx, cy).all { it.isFinite() }) {
            "ضرایب منحنی خارج از محدوده محاسبات عددی هستند."
        }

        // cross(B'(t), B''(t)) = q2*t² + q1*t + q0
        val crossAB = ax * by - ay * bx
        val crossCA = cx * ay - cy * ax
        val crossCB = cx * by - cy * bx
        val q2 = -6.0 * crossAB
        val q1 = 6.0 * crossCA
        val q0 = 2.0 * crossCB
        val inflections = quadraticRootsInUnitInterval(q2, q1, q0)

        // نقطه ایستا فقط وقتی پذیرفته می‌شود که ریشه مشتق x در مشتق y نیز برقرار باشد.
        val candidates = (
            quadraticRootsInUnitInterval(3.0 * ax, 2.0 * bx, cx) +
                quadraticRootsInUnitInterval(3.0 * ay, 2.0 * by, cy)
            ).distinctBy { (it * 1e10).toLong() }
        val stationary = candidates.filter { t ->
            val dx = (3.0 * ax * t + 2.0 * bx) * t + cx
            val dy = (3.0 * ay * t + 2.0 * by) * t + cy
            val scale = maxOf(1.0, kotlin.math.abs(cx), kotlin.math.abs(cy),
                kotlin.math.abs(3.0 * ax), kotlin.math.abs(3.0 * ay),
                kotlin.math.abs(2.0 * bx), kotlin.math.abs(2.0 * by))
            kotlin.math.hypot(dx, dy) <= 1e-9 * scale
        }.distinctBy { (it * 1e10).toLong() }.sorted()
        return CubicCurveShapeCheck(inflections, stationary)
    }

    private fun quadraticRootsInUnitInterval(a: Double, b: Double, c: Double): List<Double> {
        if (kotlin.math.abs(a) <= 1e-14) {
            if (kotlin.math.abs(b) <= 1e-14) return emptyList()
            val root = -c / b
            return if (root > 0.0 && root < 1.0) listOf(root) else emptyList()
        }
        val discriminant = b * b - 4.0 * a * c
        if (discriminant < 0.0 || !discriminant.isFinite()) return emptyList()
        val root = kotlin.math.sqrt(discriminant)
        return listOf((-b - root) / (2.0 * a), (-b + root) / (2.0 * a))
            .filter { it > 0.0 && it < 1.0 && it.isFinite() }
            .distinctBy { (it * 1e10).toLong() }
            .sorted()
    }

    /**
     * اندازه‌گیری طول قوس با کنترل همگرایی و برآورد خطا، بر حسب سانتی‌متر.
     *
     * برخلاف [edgeLengthCm] که برای سازگاری با گزارش‌های فعلی از چندپاره‌خط
     * استفاده می‌کند، این تابع طول تحلیلی خطوط و انتگرال تطبیقی منحنی‌ها را
     * برمی‌گرداند. مصرف‌کننده باید پیش از استفاده الگوسازی، converged را بررسی کند.
     */
    fun edgeArcLengthMeasurementCm(
        edge: PatternEdge,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): PatternCurveSampler.ArcLengthMeasurement =
        PatternCurveSampler.measureArcLengthCm(edge, absoluteToleranceCm, maxDepth)

    fun edgeLengthCm(edge: PatternEdge, curveSteps: Int = DEFAULT_CURVE_STEPS): Double {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        if (edge.segments.isEmpty()) return 0.0
        val entirelyDegenerate = edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line -> segment.start.distanceTo(segment.end) == 0.0
                is PatternSegment.CubicBezier ->
                    segment.start == segment.control1 &&
                        segment.control1 == segment.control2 &&
                        segment.control2 == segment.end
            }
        }
        if (entirelyDegenerate) return 0.0
        return PatternCurveSampler.sampleAtOffset(edge, 0.0, curveSteps).totalLengthCm
    }

    fun piecePerimeterCm(piece: PatternPieceGeometry, curveSteps: Int = DEFAULT_CURVE_STEPS): Double =
        piece.edges.sumOf { edgeLengthCm(it, curveSteps) }

    /**
     * Signed shoelace area of the closed boundary. Positive means counter-clockwise
     * in the ordinary Cartesian coordinate system. Curves are sampled deterministically.
     */
    fun pieceSignedAreaCm2(piece: PatternPieceGeometry, curveSteps: Int = DEFAULT_CURVE_STEPS): Double {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        val boundary = piece.edges.flatMap { edge ->
            edge.segments.flatMap { segment ->
                when (segment) {
                    is PatternSegment.Line -> listOf(segment.start)
                    is PatternSegment.CubicBezier -> flatten(segment, curveSteps).dropLast(1)
                }
            }
        }
        if (boundary.size < 3) return 0.0
        return boundary.indices.sumOf { index ->
            val current = boundary[index]
            val next = boundary[(index + 1) % boundary.size]
            current.x * next.y - next.x * current.y
        } / 2.0
    }

    /**
     * Bounds of one edge, including sampled cubic control geometry.
     * The vertical span is a geometric diagnostic, not a body measurement.
     */
    fun edgeBoundsCm(edge: PatternEdge, curveSteps: Int = DEFAULT_CURVE_STEPS): BoundsCm? {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        val points = edge.segments.flatMap { segment ->
            when (segment) {
                is PatternSegment.Line -> listOf(segment.start, segment.end)
                is PatternSegment.CubicBezier -> flatten(segment, curveSteps)
            }
        }.filter { it.isFinite() }
        if (points.isEmpty()) return null
        return BoundsCm(
            minX = points.minOf { it.x },
            minY = points.minOf { it.y },
            maxX = points.maxOf { it.x },
            maxY = points.maxOf { it.y }
        )
    }

    /** Vertical extent of a curve in centimetres; useful for sleeve-triangle diagnostics. */
    fun edgeVerticalSpanCm(edge: PatternEdge, curveSteps: Int = DEFAULT_CURVE_STEPS): Double? =
        edgeBoundsCm(edge, curveSteps)?.heightCm

    /**
     * Shape measurements for construction diagnostics. These values describe the drafted
     * edge only; vertical span is not a substitute for a separately defined body measurement.
     */
    fun edgeGeometryCheck(
        edge: PatternEdge,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): CurveGeometryCheck? {
        val first = edge.segments.firstOrNull()?.start ?: return null
        val last = edge.segments.last().end
        val bounds = edgeBoundsCm(edge, curveSteps) ?: return null
        val arcLength = edgeLengthCm(edge, curveSteps)
        val chordLength = first.distanceTo(last)
        return CurveGeometryCheck(
            arcLengthCm = arcLength,
            chordLengthCm = chordLength,
            horizontalSpanCm = bounds.widthCm,
            verticalSpanCm = bounds.heightCm,
            arcToChordExcessCm = arcLength - chordLength
        )
    }

    fun pieceBoundsCm(piece: PatternPieceGeometry, curveSteps: Int = DEFAULT_CURVE_STEPS): BoundsCm? {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        val bounds = piece.edges.mapNotNull { edgeBoundsCm(it, curveSteps) }
        if (bounds.isEmpty()) return null
        return BoundsCm(
            minX = bounds.minOf { it.minX },
            minY = bounds.minOf { it.minY },
            maxX = bounds.maxOf { it.maxX },
            maxY = bounds.maxOf { it.maxY }
        )
    }

    /**
     * ابعاد ثبت‌شده پنس را بدون فرض برابر بودن اولیه دو لبه اندازه می‌گیرد.
     * ممکن است روش الگوسازی به تاخوردن و اصلاح خط دوخت نیاز داشته باشد؛
     * این عملیات عمداً در این گزارش حدس زده یا اجرا نمی‌شوند.
     */
    fun dartGeometryChecks(document: TailorPatternDocument): List<DartGeometryCheck> =
        document.pieces.flatMap { piece ->
            piece.darts.map { dart ->
                require(dart.apex.isFinite() && dart.legStart.isFinite() && dart.legEnd.isFinite()) {
                    "مختصات رأس و پایه‌های پنس باید عددی و محدود باشند."
                }
                val firstLeg = dart.apex.distanceTo(dart.legStart)
                val secondLeg = dart.apex.distanceTo(dart.legEnd)
                val intakeChord = dart.legStart.distanceTo(dart.legEnd)
                require(firstLeg.isFinite() && secondLeg.isFinite() && intakeChord.isFinite()) {
                    "ابعاد پنس خارج از محدوده محاسبات عددی هستند."
                }
                val midpoint = PatternPointCm(
                    dart.legStart.x / 2.0 + dart.legEnd.x / 2.0,
                    dart.legStart.y / 2.0 + dart.legEnd.y / 2.0
                )
                val apexToMidpoint = dart.apex.distanceTo(midpoint)
                require(apexToMidpoint.isFinite()) {
                    "فاصله رأس پنس تا مرکز دهانه خارج از محدوده محاسبات عددی است."
                }
                // زاویه داخلی بین دو ساق؛ در ساق صفرطول تعریف‌نشده باقی می‌ماند.
                val openingAngle = if (firstLeg == 0.0 || secondLeg == 0.0) {
                    null
                } else {
                    val firstX = (dart.legStart.x - dart.apex.x) / firstLeg
                    val firstY = (dart.legStart.y - dart.apex.y) / firstLeg
                    val secondX = (dart.legEnd.x - dart.apex.x) / secondLeg
                    val secondY = (dart.legEnd.y - dart.apex.y) / secondLeg
                    Math.toDegrees(atan2(
                        abs(firstX * secondY - firstY * secondX),
                        firstX * secondX + firstY * secondY
                    ))
                }
                require(openingAngle == null || openingAngle.isFinite()) {
                    "زاویه دهانه پنس خارج از محدوده محاسبات عددی است."
                }
                DartGeometryCheck(
                    pieceId = piece.id,
                    dartId = dart.id,
                    firstLegLengthCm = firstLeg,
                    secondLegLengthCm = secondLeg,
                    legLengthDifferenceCm = abs(firstLeg - secondLeg),
                    intakeChordCm = intakeChord,
                    apexToIntakeMidpointCm = apexToMidpoint,
                    openingAngleDegrees = openingAngle
                )
            }
        }

    /** فاصله کوتاه‌ترین نقطه تا خط چندپاره؛ واحد سانتی‌متر. */
    fun pointToPolylineDistanceCm(point: PatternPointCm, line: PatternInternalLine): Double {
        require(point.isFinite() && line.points.size >= 2 && line.points.all { it.isFinite() }) {
            "نقطه یا خط سازنده برای سنجش فاصله معتبر نیست."
        }
        return line.points.zipWithNext().minOf { (start, end) ->
            val dx = end.x - start.x
            val dy = end.y - start.y
            val length = hypot(dx, dy)
            require(dx.isFinite() && dy.isFinite() && length.isFinite()) {
                "طول خط سازنده خارج از محدوده محاسبات عددی است."
            }
            if (length == 0.0) {
                point.distanceTo(start)
            } else {
                val offsetX = point.x - start.x
                val offsetY = point.y - start.y
                require(offsetX.isFinite() && offsetY.isFinite()) {
                    "مختصات نسبی نقطه خارج از محدوده محاسبات عددی است."
                }
                val along = offsetX * (dx / length) + offsetY * (dy / length)
                require(!along.isNaN()) { "تصویر نقطه روی خط سازنده قابل محاسبه نیست." }
                val projectionDistance = when {
                    along <= 0.0 -> 0.0
                    along >= length -> length
                    else -> along
                }
                val projection = projectionDistance / length
                point.distanceTo(PatternPointCm(
                    start.x + projection * dx,
                    start.y + projection * dy
                ))
            }
        }.also { require(it.isFinite()) { "فاصله تا خط سازنده خارج از محدوده محاسبات عددی است." } }
    }

    data class DartAttachmentCheck(
        val pieceId: String,
        val dartId: String,
        val attachmentLineId: String?,
        val lineFound: Boolean,
        val legStartDistanceCm: Double?,
        val legEndDistanceCm: Double?
    )

    /** بررسی مرجع خط اتصال و فاصله دو پایه؛ بدون تحمیل تلرانس یا تغییر هندسه. */
    fun dartAttachmentChecks(document: TailorPatternDocument): List<DartAttachmentCheck> =
        document.pieces.flatMap { piece ->
            piece.darts.map { dart ->
                val matchingLines = dart.attachmentLineId?.let { id ->
                    piece.internalLines.filter { it.id == id }
                }.orEmpty()
                val line = matchingLines.singleOrNull()
                DartAttachmentCheck(
                    pieceId = piece.id,
                    dartId = dart.id,
                    attachmentLineId = dart.attachmentLineId,
                    lineFound = line != null,
                    legStartDistanceCm = line?.let { pointToPolylineDistanceCm(dart.legStart, it) },
                    legEndDistanceCm = line?.let { pointToPolylineDistanceCm(dart.legEnd, it) }
                )
            }
        }

    /**
     * Reports paired seam-length differences. It does not silently alter geometry:
     * intentional ease must be reviewed and encoded by the design author.
     */
    fun checkPairedSeamLengths(
        document: TailorPatternDocument,
        toleranceCm: Double = DEFAULT_SEAM_LENGTH_TOLERANCE_CM,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): List<SeamLengthCheck> {
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "toleranceCm must be finite and non-negative"
        }
        require(curveSteps >= 2) { "curveSteps must be at least 2" }

        val pieces = document.pieces.groupBy { it.id }
        fun referencedEdge(pieceId: String, edgeId: String): PatternEdge {
            val piece = pieces[pieceId]?.singleOrNull()
                ?: throw IllegalArgumentException("قطعه مرجع در جفت درز پیدا نشد یا یکتا نیست: $pieceId")
            return piece.edges.singleOrNull { it.id == edgeId }
                ?: throw IllegalArgumentException("لبه مرجع در جفت درز پیدا نشد یا یکتا نیست: $pieceId/$edgeId")
        }
        return document.seamPairs.map { pair ->
            val first = referencedEdge(pair.firstPieceId, pair.firstEdgeId)
            val second = referencedEdge(pair.secondPieceId, pair.secondEdgeId)
            val firstLength = edgeLengthCm(first, curveSteps)
            val secondLength = edgeLengthCm(second, curveSteps)
            require(firstLength.isFinite() && secondLength.isFinite()) {
                "طول یکی از لبه‌های جفت درز معتبر نیست: ${pair.id}"
            }
            val difference = abs(firstLength - secondLength)
            SeamLengthCheck(
                seamPairId = pair.id,
                firstLengthCm = firstLength,
                secondLengthCm = secondLength,
                differenceCm = difference,
                withinTolerance = difference <= toleranceCm
            )
        }
    }

    /**
     * جفت‌درزها را با طول قوس تطبیقی می‌سنجد؛ برخلاف گزارش چندپاره‌خطی،
     * برای منحنی‌ها دقت انتگرال‌گیری و وضعیت همگرایی را کنترل می‌کند.
     */
    fun checkPairedSeamArcLengths(
        document: TailorPatternDocument,
        toleranceCm: Double = DEFAULT_SEAM_LENGTH_TOLERANCE_CM,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): List<SeamLengthCheck> {
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "toleranceCm must be finite and non-negative"
        }
        require(absoluteToleranceCm.isFinite() && absoluteToleranceCm > 0.0) {
            "absoluteToleranceCm must be finite and positive"
        }
        require(maxDepth in 0..30) { "maxDepth must be between 0 and 30" }

        val pieces = document.pieces.groupBy { it.id }
        fun referencedEdge(pieceId: String, edgeId: String): PatternEdge {
            val piece = pieces[pieceId]?.singleOrNull()
                ?: throw IllegalArgumentException("قطعه مرجع در جفت درز پیدا نشد یا یکتا نیست: $pieceId")
            return piece.edges.singleOrNull { it.id == edgeId }
                ?: throw IllegalArgumentException("لبه مرجع در جفت درز پیدا نشد یا یکتا نیست: $pieceId/$edgeId")
        }
        fun measuredLength(edge: PatternEdge, pairId: String): Double {
            val measurement = edgeArcLengthMeasurementCm(
                edge, absoluteToleranceCm, maxDepth
            )
            require(measurement.converged && measurement.estimatedAbsoluteErrorCm.isFinite()) {
                "اندازه‌گیری طول قوس در جفت درز $pairId همگرا نشد."
            }
            return measurement.lengthCm
        }

        return document.seamPairs.map { pair ->
            val firstLength = measuredLength(
                referencedEdge(pair.firstPieceId, pair.firstEdgeId), pair.id
            )
            val secondLength = measuredLength(
                referencedEdge(pair.secondPieceId, pair.secondEdgeId), pair.id
            )
            val difference = abs(firstLength - secondLength)
            SeamLengthCheck(
                seamPairId = pair.id,
                firstLengthCm = firstLength,
                secondLengthCm = secondLength,
                differenceCm = difference,
                withinTolerance = difference <= toleranceCm
            )
        }
    }

    /**
     * Measures multi-edge joins, with secondPath expected to exceed firstPath
     * by expectedEaseCm. This supports sleeve-cap versus combined front/back armhole.
     */
    fun checkSeamJoins(
        document: TailorPatternDocument,
        toleranceCm: Double = DEFAULT_SEAM_LENGTH_TOLERANCE_CM,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): List<SeamJoinCheck> {
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "toleranceCm must be finite and non-negative"
        }
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        val pieces = document.pieces.associateBy { it.id }
        fun pathLength(path: PatternSeamPath): Double =
            path.edges.sumOf { ref ->
                val piece = pieces[ref.pieceId]
                    ?: throw IllegalArgumentException("قطعه مرجع در مسیر درز پیدا نشد: ${ref.pieceId}")
                val edge = piece.edges.singleOrNull { it.id == ref.edgeId }
                    ?: throw IllegalArgumentException(
                        "لبه مرجع در مسیر درز پیدا نشد یا یکتا نیست: ${ref.pieceId}/${ref.edgeId}"
                    )
                edgeLengthCm(edge, curveSteps).also { length ->
                    require(length.isFinite()) {
                        "طول مسیر درز معتبر نیست: ${ref.pieceId}/${ref.edgeId}"
                    }
                }
            }
        return document.seamJoins.map { join ->
            val firstLength = pathLength(join.firstPath)
            val secondLength = pathLength(join.secondPath)
            val actualEase = secondLength - firstLength
            val easeDifference = abs(actualEase - join.expectedEaseCm)
            SeamJoinCheck(
                seamJoinId = join.id,
                firstPathLengthCm = firstLength,
                secondPathLengthCm = secondLength,
                actualEaseCm = actualEase,
                expectedEaseCm = join.expectedEaseCm,
                easeDifferenceCm = easeDifference,
                withinTolerance = easeDifference <= toleranceCm
            )
        }
    }

    /**
     * مسیرهای چندلبه‌ای درز را با طول قوس تطبیقی می‌سنجد و آزادی طراحی‌شده را
     * به‌صورت صریح حفظ می‌کند. در صورت عدم همگرایی هر لبه، نتیجه صادر نمی‌شود.
     */
    fun checkSeamJoinArcLengths(
        document: TailorPatternDocument,
        toleranceCm: Double = DEFAULT_SEAM_LENGTH_TOLERANCE_CM,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20,
        pathJoinToleranceCm: Double = 1e-8
    ): List<SeamJoinCheck> {
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "toleranceCm must be finite and non-negative"
        }
        require(absoluteToleranceCm.isFinite() && absoluteToleranceCm > 0.0) {
            "absoluteToleranceCm must be finite and positive"
        }
        require(maxDepth in 0..30) { "maxDepth must be between 0 and 30" }
        require(pathJoinToleranceCm.isFinite() && pathJoinToleranceCm >= 0.0) {
            "pathJoinToleranceCm must be finite and non-negative"
        }

        val pieces = document.pieces.groupBy { it.id }
        fun pathLength(path: PatternSeamPath, joinId: String): Double {
            require(path.edges.isNotEmpty()) { "مسیر درز $joinId خالی است." }
            var previousEnd: PatternPointCm? = null
            var previousPieceId: String? = null
            var totalLength = 0.0
            path.edges.forEach { ref ->
                val piece = pieces[ref.pieceId]?.singleOrNull()
                    ?: throw IllegalArgumentException("قطعه مرجع در مسیر درز پیدا نشد یا یکتا نیست: ${ref.pieceId}")
                val edge = piece.edges.singleOrNull { it.id == ref.edgeId }
                    ?: throw IllegalArgumentException(
                        "لبه مرجع در مسیر درز پیدا نشد یا یکتا نیست: ${ref.pieceId}/${ref.edgeId}"
                    )
                require(edge.segments.isNotEmpty()) {
                    "لبه مسیر درز خالی است: ${ref.pieceId}/${ref.edgeId}"
                }
                val edgeStart = if (ref.reversed) edge.segments.last().end else edge.segments.first().start
                val edgeEnd = if (ref.reversed) edge.segments.first().start else edge.segments.last().end
                // هر قطعه الگو مختصات محلی خودش را دارد؛ اتصال بین قطعات مستقل
                // تا زمان تعریف تبدیل مختصات، قابل بررسی مستقیم نیست.
                if (previousEnd != null && previousPieceId == ref.pieceId) {
                    require(previousEnd!!.distanceTo(edgeStart) <= pathJoinToleranceCm) {
                        "لبه‌های متوالی مسیر درز $joinId در قطعه ${ref.pieceId} متصل نیستند؛ جهت پیمایش را بررسی کنید."
                    }
                }
                val measurement = edgeArcLengthMeasurementCm(
                    edge, absoluteToleranceCm, maxDepth
                )
                require(measurement.converged && measurement.estimatedAbsoluteErrorCm.isFinite()) {
                    "اندازه‌گیری طول قوس در مسیر درز $joinId همگرا نشد: ${ref.pieceId}/${ref.edgeId}"
                }
                totalLength += measurement.lengthCm
                require(totalLength.isFinite()) { "طول مسیر درز $joinId از محدوده عددی خارج شد." }
                previousEnd = edgeEnd
                previousPieceId = ref.pieceId
            }
            return totalLength
        }

        return document.seamJoins.map { join ->
            require(join.expectedEaseCm.isFinite()) {
                "مقدار آزادی درز معتبر نیست: ${join.id}"
            }
            val firstLength = pathLength(join.firstPath, join.id)
            val secondLength = pathLength(join.secondPath, join.id)
            val actualEase = secondLength - firstLength
            val easeDifference = abs(actualEase - join.expectedEaseCm)
            SeamJoinCheck(
                seamJoinId = join.id,
                firstPathLengthCm = firstLength,
                secondPathLengthCm = secondLength,
                actualEaseCm = actualEase,
                expectedEaseCm = join.expectedEaseCm,
                easeDifferenceCm = easeDifference,
                withinTolerance = easeDifference <= toleranceCm
            )
        }
    }

    private fun flatten(curve: PatternSegment.CubicBezier, steps: Int): List<PatternPointCm> =
        (0..steps).map { step ->
            val t = step.toDouble() / steps
            val u = 1.0 - t
            val a = u * u * u
            val b = 3.0 * u * u * t
            val c = 3.0 * u * t * t
            val d = t * t * t
            PatternPointCm(
                x = a * curve.start.x + b * curve.control1.x + c * curve.control2.x + d * curve.end.x,
                y = a * curve.start.y + b * curve.control1.y + c * curve.control2.y + d * curve.end.y
            )
        }

    const val DEFAULT_CURVE_STEPS = 256
    const val DEFAULT_SEAM_LENGTH_TOLERANCE_CM = 0.3
}
