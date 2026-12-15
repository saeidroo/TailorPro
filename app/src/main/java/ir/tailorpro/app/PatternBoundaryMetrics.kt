package ir.tailorpro.app

import kotlin.math.sqrt

/**
 * محاسبه مساحت علامت‌دار مرز قطعه با قضیه گرین.
 *
 * قرارداد: مختصات دکارتی با محور y رو به بالا؛ مساحت مثبت یعنی پادساعت‌گرد.
 * انتگرال سه‌نقطه‌ای گاوس برای خطوط و منحنی مکعبی دقیق است، چون تابع
 * x dy - y dx برای Bézier مکعبی چندجمله‌ای با درجه حداکثر پنج است.
 *
 * این مقدار زیربنای تعیین سمت بیرونی مرز در موتور زاپاس دوخت است؛
 * این کلاس خودش هیچ Offset یا تغییری در هندسه ایجاد نمی‌کند.
 */
object PatternBoundaryMetrics {
    const val DEFAULT_TOLERANCE_CM = 1e-6

    fun signedAreaCm2(
        piece: PatternPieceGeometry,
        toleranceCm: Double = DEFAULT_TOLERANCE_CM
    ): Double {
        require(toleranceCm.isFinite() && toleranceCm >= 0.0) {
            "تلرانس بسته‌بودن مرز معتبر نیست."
        }
        require(piece.edges.isNotEmpty() && piece.edges.all { it.segments.isNotEmpty() }) {
            "مرز قطعه برای محاسبه مساحت نباید خالی باشد."
        }

        val segments = piece.edges.flatMap { it.segments }
        segments.forEach { segment ->
            val points = when (segment) {
                is PatternSegment.Line -> listOf(segment.start, segment.end)
                is PatternSegment.CubicBezier -> listOf(
                    segment.start, segment.control1, segment.control2, segment.end
                )
            }
            require(points.all { it.isFinite() }) {
                "مختصات مرز برای محاسبه مساحت باید محدود و عددی باشد."
            }
        }
        segments.zipWithNext().forEach { (first, second) ->
            require(first.end.distanceTo(second.start) <= toleranceCm) {
                "مرز قطعه برای محاسبه مساحت پیوسته نیست."
            }
        }
        require(segments.last().end.distanceTo(segments.first().start) <= toleranceCm) {
            "مرز قطعه برای محاسبه مساحت بسته نیست."
        }

        // گره‌ها و وزن‌های گاوس-لژاندر سه‌نقطه‌ای روی بازه [0, 1].
        val root = sqrt(3.0 / 5.0)
        val nodes = doubleArrayOf((1.0 - root) / 2.0, 0.5, (1.0 + root) / 2.0)
        val weights = doubleArrayOf(5.0 / 18.0, 4.0 / 9.0, 5.0 / 18.0)

        var twiceArea = 0.0
        segments.forEach { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    twiceArea += segment.start.x * segment.end.y -
                        segment.end.x * segment.start.y
                }
                is PatternSegment.CubicBezier -> {
                    for (index in nodes.indices) {
                        val t = nodes[index]
                        val u = 1.0 - t
                        val x = u * u * u * segment.start.x +
                            3.0 * u * u * t * segment.control1.x +
                            3.0 * u * t * t * segment.control2.x +
                            t * t * t * segment.end.x
                        val y = u * u * u * segment.start.y +
                            3.0 * u * u * t * segment.control1.y +
                            3.0 * u * t * t * segment.control2.y +
                            t * t * t * segment.end.y
                        val dx = 3.0 * u * u * (segment.control1.x - segment.start.x) +
                            6.0 * u * t * (segment.control2.x - segment.control1.x) +
                            3.0 * t * t * (segment.end.x - segment.control2.x)
                        val dy = 3.0 * u * u * (segment.control1.y - segment.start.y) +
                            6.0 * u * t * (segment.control2.y - segment.control1.y) +
                            3.0 * t * t * (segment.end.y - segment.control2.y)
                        twiceArea += weights[index] * (x * dy - y * dx)
                    }
                }
            }
        }
        val area = twiceArea / 2.0
        require(area.isFinite()) { "مساحت مرز از محدوده عددی معتبر خارج است." }
        return area
    }
}
