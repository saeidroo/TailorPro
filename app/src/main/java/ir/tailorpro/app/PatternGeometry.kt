package ir.tailorpro.app

import kotlin.math.hypot

/**
 * TailorPro-owned pattern intermediate representation.
 *
 * Geometry is stored in millimetres. Customer/body measurements remain centimetres
 * and must be converted by an explicit adapter before a pattern module creates geometry.
 * This model deliberately contains no garment drafting formulas or customer data.
 */
data class PatternPointMm(val x: Double, val y: Double) {
    fun isFinite(): Boolean = x.isFinite() && y.isFinite()
    fun distanceTo(other: PatternPointMm): Double = hypot(x - other.x, y - other.y)
}

sealed interface PatternSegment {
    val start: PatternPointMm
    val end: PatternPointMm

    data class Line(
        override val start: PatternPointMm,
        override val end: PatternPointMm
    ) : PatternSegment

    data class CubicBezier(
        override val start: PatternPointMm,
        val control1: PatternPointMm,
        val control2: PatternPointMm,
        override val end: PatternPointMm
    ) : PatternSegment
}

data class PatternEdge(
    val id: String,
    val segments: List<PatternSegment>,
    val seamAllowanceMm: Double = 0.0
)

data class PatternInternalLine(val id: String, val points: List<PatternPointMm>)

data class PatternDart(
    val id: String,
    val apex: PatternPointMm,
    val legStart: PatternPointMm,
    val legEnd: PatternPointMm
)

data class PatternNotch(
    val id: String,
    val edgeId: String,
    /** Distance from the beginning of the edge, in millimetres. */
    val offsetMm: Double
)

data class PatternGrainline(
    val start: PatternPointMm,
    val end: PatternPointMm
)

data class PatternLabel(
    val text: String,
    val cutQuantity: Int = 1,
    val cutOnFold: Boolean = false
)

data class PatternPieceGeometry(
    val id: String,
    val title: String,
    val edges: List<PatternEdge>,
    val darts: List<PatternDart> = emptyList(),
    val internalLines: List<PatternInternalLine> = emptyList(),
    val notches: List<PatternNotch> = emptyList(),
    val grainline: PatternGrainline? = null,
    val label: PatternLabel
)

data class PatternSeamPair(
    val id: String,
    val firstPieceId: String,
    val firstEdgeId: String,
    val secondPieceId: String,
    val secondEdgeId: String
)

data class TailorPatternDocument(
    val id: String,
    val garmentId: String,
    val designVersion: String,
    val revision: Int,
    val pieces: List<PatternPieceGeometry>,
    val seamPairs: List<PatternSeamPair> = emptyList()
) {
    fun validate(toleranceMm: Double = DEFAULT_GEOMETRY_TOLERANCE_MM): List<String> = buildList {
        if (id.isBlank()) add("شناسه سند الگو الزامی است.")
        if (garmentId.isBlank()) add("شناسه مدل لباس در سند الگو الزامی است.")
        if (designVersion.isBlank()) add("نسخه طراحی الگو مشخص نشده است.")
        if (revision <= 0) add("شماره بازبینی الگو باید بزرگ‌تر از صفر باشد.")
        if (!toleranceMm.isFinite() || toleranceMm < 0.0) {
            add("تلرانس هندسی معتبر نیست.")
            return@buildList
        }
        if (pieces.isEmpty()) add("سند الگو هیچ قطعه‌ای ندارد.")
        if (pieces.map { it.id }.distinct().size != pieces.size) {
            add("شناسه قطعات الگو باید یکتا باشد.")
        }

        val edgeIdsByPiece = mutableMapOf<String, Set<String>>()
        pieces.forEach { piece ->
            if (piece.id.isBlank() || piece.title.isBlank()) add("شناسه و نام هر قطعه الزامی است.")
            if (piece.label.text.isBlank() || piece.label.cutQuantity <= 0) {
                add("برچسب و تعداد برش قطعه معتبر نیست.")
            }
            if (piece.edges.isEmpty()) {
                add("قطعه ${piece.id} هیچ لبه‌ای ندارد.")
            }
            if (piece.edges.map { it.id }.distinct().size != piece.edges.size) {
                add("شناسه لبه‌ها در قطعه ${piece.id} باید یکتا باشد.")
            }
            edgeIdsByPiece[piece.id] = piece.edges.map { it.id }.toSet()

            piece.edges.forEach { edge ->
                if (edge.id.isBlank()) add("شناسه لبه در قطعه ${piece.id} خالی است.")
                if (!edge.seamAllowanceMm.isFinite() || edge.seamAllowanceMm < 0.0) {
                    add("زاپاس دوخت لبه ${edge.id} معتبر نیست.")
                }
                if (edge.segments.isEmpty()) {
                    add("لبه ${edge.id} در قطعه ${piece.id} مسیر هندسی ندارد.")
                }
                edge.segments.forEachIndexed { index, segment ->
                    if (!segment.start.isFinite() || !segment.end.isFinite()) {
                        add("مختصات لبه ${edge.id} باید محدود و عددی باشد.")
                    }
                    if (segment is PatternSegment.CubicBezier &&
                        (!segment.control1.isFinite() || !segment.control2.isFinite())) {
                        add("نقاط کنترل منحنی لبه ${edge.id} معتبر نیستند.")
                    }
                    if (index > 0 && edge.segments[index - 1].end.distanceTo(segment.start) > toleranceMm) {
                        add("قطعات مسیر لبه ${edge.id} به یکدیگر متصل نیستند.")
                    }
                }
            }

            if (piece.edges.isNotEmpty() && piece.edges.all { it.segments.isNotEmpty() }) {
                piece.edges.zipWithNext().forEach { (first, second) ->
                    if (first.segments.last().end.distanceTo(second.segments.first().start) > toleranceMm) {
                        add("لبه‌های مرزی قطعه ${piece.id} به هم متصل نیستند.")
                    }
                }
                val firstPoint = piece.edges.first().segments.first().start
                val lastPoint = piece.edges.last().segments.last().end
                if (firstPoint.distanceTo(lastPoint) > toleranceMm) {
                    add("مسیر مرزی قطعه ${piece.id} بسته نیست.")
                }
            }

            piece.internalLines.forEach { line ->
                if (line.id.isBlank() || line.points.size < 2 || line.points.any { !it.isFinite() }) {
                    add("خط داخلی قطعه ${piece.id} معتبر نیست.")
                }
            }
            piece.darts.forEach { dart ->
                if (dart.id.isBlank() || !dart.apex.isFinite() ||
                    !dart.legStart.isFinite() || !dart.legEnd.isFinite()) {
                    add("تعریف پنس در قطعه ${piece.id} معتبر نیست.")
                }
            }
            piece.notches.forEach { notch ->
                if (notch.id.isBlank() || !notch.offsetMm.isFinite() || notch.offsetMm < 0.0) {
                    add("علامت تطبیق در قطعه ${piece.id} معتبر نیست.")
                }
                if (notch.edgeId !in edgeIdsByPiece.getValue(piece.id)) {
                    add("علامت تطبیق ${notch.id} به لبه‌ای ناموجود اشاره می‌کند.")
                }
            }
            piece.grainline?.let { grain ->
                if (!grain.start.isFinite() || !grain.end.isFinite() ||
                    grain.start.distanceTo(grain.end) <= toleranceMm) {
                    add("خط راه پارچه در قطعه ${piece.id} معتبر نیست.")
                }
            }
        }

        if (seamPairs.map { it.id }.distinct().size != seamPairs.size) {
            add("شناسه اتصال درزها باید یکتا باشد.")
        }
        seamPairs.forEach { pair ->
            if (pair.id.isBlank()) add("شناسه اتصال درز الزامی است.")
            if (pair.firstPieceId == pair.secondPieceId) {
                add("دو طرف اتصال درز باید متعلق به دو قطعه متفاوت باشند.")
            }
            if (pair.firstEdgeId !in edgeIdsByPiece[pair.firstPieceId].orEmpty() ||
                pair.secondEdgeId !in edgeIdsByPiece[pair.secondPieceId].orEmpty()) {
                add("اتصال درز ${pair.id} به قطعه یا لبه ناموجود اشاره می‌کند.")
            }
        }
    }

    companion object {
        const val DEFAULT_GEOMETRY_TOLERANCE_MM = 0.1
    }
}
