package ir.tailorpro.app

import kotlin.math.hypot

/**
 * نمونه‌برداری تقریبی از لبه الگو با تبدیل منحنی‌های مکعبی به چندپاره‌خط.
 *
 * مقدار curveSteps دقت این تقریب را کنترل می‌کند؛ طول کل و نقطه نمونه‌برداری
 * خروجی، اندازه‌گیری دقیق طول قوس نیستند. این تابع فعلاً برای تشخیص و نمایش
 * مقدماتی مناسب است و نباید مبنای نهایی محل چرت یا Walking قرار بگیرد.
 *
 * [sampleAtOffset] همچنان نمونه‌برداری چندپاره‌خطی قدیمی است؛ برای نمونه‌برداری
 * برحسب فاصله واقعی از [sampleAtArcLengthOffset] استفاده کنید. این ابزار هیچ
 * آزادی یا تغییری در هندسه الگو اعمال نمی‌کند.
 */
object PatternCurveSampler {
    enum class IntersectionStatus { NONE, DISCRETE, OVERLAP, AMBIGUOUS }

    data class CurveIntersection(
        /** پارامتر روی قطعه اول؛ در برخورد خط/منحنی، پارامتر خط است. */
        val firstParameter: Double,
        /** پارامتر روی قطعه دوم؛ در برخورد خط/منحنی، پارامتر منحنی است. */
        val secondParameter: Double,
        val point: PatternPointCm,
        val residualCm: Double
    ) {
        /** نام سازگار با API برخورد خط/منحنی. */
        val lineParameter: Double get() = firstParameter
        /** نام سازگار با API برخورد خط/منحنی. */
        val curveParameter: Double get() = secondParameter
    }

    data class CurveIntersectionResult(
        val status: IntersectionStatus,
        val intersections: List<CurveIntersection>
    )

    data class Sample(
        val point: PatternPointCm,
        /** Unit tangent in the direction in which the edge is traversed. */
        val tangentX: Double,
        val tangentY: Double,
        val offsetCm: Double,
        val totalLengthCm: Double
    )

    private data class MeasuredPoint(val point: PatternPointCm, val distanceCm: Double)

    fun sampleAtOffset(
        edge: PatternEdge,
        offsetCm: Double,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): Sample {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        require(offsetCm.isFinite() && offsetCm >= 0.0) {
            "offsetCm must be finite and non-negative"
        }

        require(edge.segments.isNotEmpty()) {
            "edge must contain at least one measurable segment"
        }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }
        edge.segments.zipWithNext().forEach { (previous, next) ->
            val previousEnd = when (previous) {
                is PatternSegment.Line -> previous.end
                is PatternSegment.CubicBezier -> previous.end
            }
            val nextStart = when (next) {
                is PatternSegment.Line -> next.start
                is PatternSegment.CubicBezier -> next.start
            }
            require(previousEnd.distanceTo(nextStart) <= JOIN_EPSILON_CM) {
                "consecutive edge segments must share a common endpoint"
            }
        }

        val points = mutableListOf<PatternPointCm>()
        edge.segments.forEach { segment ->
            val segmentPoints = when (segment) {
                is PatternSegment.Line -> listOf(segment.start, segment.end)
                is PatternSegment.CubicBezier -> (0..curveSteps).map { index ->
                    val t = index.toDouble() / curveSteps
                    val u = 1.0 - t
                    val a = u * u * u
                    val b = 3.0 * u * u * t
                    val c = 3.0 * u * t * t
                    val d = t * t * t
                    PatternPointCm(
                        a * segment.start.x + b * segment.control1.x +
                            c * segment.control2.x + d * segment.end.x,
                        a * segment.start.y + b * segment.control1.y +
                            c * segment.control2.y + d * segment.end.y
                    )
                }
            }
            if (points.isEmpty()) points.addAll(segmentPoints)
            else points.addAll(segmentPoints.drop(1))
        }
        require(points.size >= 2) { "edge must contain at least one measurable segment" }

        val measured = ArrayList<MeasuredPoint>(points.size)
        var total = 0.0
        measured.add(MeasuredPoint(points.first(), 0.0))
        points.zipWithNext().forEach { (a, b) ->
            val length = a.distanceTo(b)
            if (length > 0.0) {
                total += length
                measured.add(MeasuredPoint(b, total))
            }
        }
        require(total > 0.0) { "edge length must be greater than zero" }
        require(offsetCm <= total + LENGTH_EPSILON_CM) {
            "offsetCm must not exceed the measured edge length"
        }

        val target = offsetCm.coerceIn(0.0, total)
        val upperIndex = measured.indexOfFirst { it.distanceCm > target }
            .let { if (it < 0) measured.lastIndex else it }
        val lowerIndex = (upperIndex - 1).coerceAtLeast(0)
        val lower = measured[lowerIndex]
        val upper = measured[upperIndex]
        val span = upper.distanceCm - lower.distanceCm
        val fraction = if (span <= 0.0) 0.0 else (target - lower.distanceCm) / span
        val dx = upper.point.x - lower.point.x
        val dy = upper.point.y - lower.point.y
        val tangentLength = hypot(dx, dy)
        require(tangentLength > 0.0) { "could not determine edge tangent" }

        return Sample(
            point = PatternPointCm(
                lower.point.x + dx * fraction,
                lower.point.y + dy * fraction
            ),
            tangentX = dx / tangentLength,
            tangentY = dy / tangentLength,
            offsetCm = target,
            totalLengthCm = total
        )
    }


    /** نتیجه نمونه‌برداری دقیق‌تر همراه با تخمین عدم‌قطعیت طولی. */
    data class ArcLengthSample(
        val point: PatternPointCm,
        val tangentX: Double,
        val tangentY: Double,
        val offsetCm: Double,
        val totalLengthCm: Double,
        val estimatedOffsetErrorCm: Double,
        val estimatedTotalLengthErrorCm: Double,
        val converged: Boolean,
        val functionEvaluations: Int
    )

    /**
     * نمونه‌برداری در فاصله واقعیِ طول قوس از ابتدای لبه.
     * تخمین خطا همراه خروجی است و کران ریاضی تضمین‌شده محسوب نمی‌شود.
     */
    fun sampleAtArcLengthOffset(
        edge: PatternEdge,
        offsetCm: Double,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): ArcLengthSample {
        require(offsetCm.isFinite() && offsetCm >= 0.0) {
            "offsetCm must be finite and non-negative"
        }
        require(absoluteToleranceCm.isFinite() && absoluteToleranceCm > 0.0) {
            "absoluteToleranceCm must be finite and positive"
        }
        require(maxDepth in 0..30) { "maxDepth must be between 0 and 30" }
        require(edge.segments.isNotEmpty()) { "edge must contain at least one segment" }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }
        edge.segments.zipWithNext().forEach { (previous, next) ->
            require(previous.end.distanceTo(next.start) <= JOIN_EPSILON_CM) {
                "consecutive edge segments must share a common endpoint"
            }
        }

        var evaluations = 0
        fun measureCurve(curve: PatternSegment.CubicBezier, tolerance: Double): IntegrationResult {
            val remaining = MAX_ARC_LENGTH_EVALUATIONS - evaluations
            val result = integrateCubicSpeed(curve, tolerance, maxDepth, remaining)
            evaluations += result.evaluations
            check(result.converged && result.estimatedError.isFinite()) {
                "arc-length measurement did not converge within its evaluation budget"
            }
            return result
        }

        val segmentLengths = edge.segments.map { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    val length = segment.start.distanceTo(segment.end)
                    require(length.isFinite()) { "line length exceeds numeric range" }
                    length to 0.0
                }
                is PatternSegment.CubicBezier -> {
                    val measured = measureCurve(segment, absoluteToleranceCm / (2.0 * edge.segments.size))
                    measured.value to measured.estimatedError
                }
            }
        }
        val totalLength = segmentLengths.sumOf { it.first }
        val totalLengthError = segmentLengths.sumOf { it.second }
        require(totalLength.isFinite() && totalLengthError.isFinite() && totalLength > 0.0) {
            "edge length must be finite and greater than zero"
        }
        check(totalLengthError <= absoluteToleranceCm) {
            "total edge length uncertainty exceeds the requested tolerance"
        }
        require(offsetCm <= totalLength + totalLengthError) {
            "offsetCm must not exceed the measured edge length"
        }

        val target = offsetCm.coerceIn(0.0, totalLength)
        val endpointClampError = (offsetCm - totalLength).coerceAtLeast(0.0)
        var remainingOffset = target
        var precedingLengthError = 0.0
        var selectedOffsetError = 0.0
        var selectedIndex = edge.segments.lastIndex
        for (index in edge.segments.indices) {
            val length = segmentLengths[index].first
            if (length > 0.0 && remainingOffset <= length + absoluteToleranceCm / 2.0) {
                selectedIndex = index
                break
            }
            remainingOffset -= length
            precedingLengthError += segmentLengths[index].second
        }

        val selected = edge.segments[selectedIndex]
        val parameter: Double
        val point: PatternPointCm
        val tangent: Pair<Double, Double>
        when (selected) {
            is PatternSegment.Line -> {
                val length = segmentLengths[selectedIndex].first
                require(length > 0.0) { "selected line segment has zero length" }
                parameter = (remainingOffset / length).coerceIn(0.0, 1.0)
                // If tolerance-based segment selection clamps a small overshoot to
                // this line's endpoint, retain that residual in the reported error.
                selectedOffsetError = precedingLengthError +
                    kotlin.math.abs(remainingOffset - parameter * length)
                point = PatternPointCm(
                    selected.start.x + (selected.end.x - selected.start.x) * parameter,
                    selected.start.y + (selected.end.y - selected.start.y) * parameter
                )
                tangent = unitTangent(
                    selected.end.x - selected.start.x,
                    selected.end.y - selected.start.y
                )
            }
            is PatternSegment.CubicBezier -> {
                val segmentLength = segmentLengths[selectedIndex].first
                if (remainingOffset <= absoluteToleranceCm / 2.0) {
                    parameter = 0.0
                    selectedOffsetError = precedingLengthError + kotlin.math.abs(remainingOffset)
                } else if (segmentLength - remainingOffset <= absoluteToleranceCm / 2.0) {
                    parameter = 1.0
                    selectedOffsetError = precedingLengthError +
                        segmentLengths[selectedIndex].second + kotlin.math.abs(segmentLength - remainingOffset)
                } else {
                    var low = 0.0
                    var high = 1.0
                    var best = 0.5
                    var found = false
                    for (iteration in 0 until 64) {
                        val middle = (low + high) / 2.0
                        val prefix = PatternSegmentOperations.splitAt(selected, middle).first
                            as PatternSegment.CubicBezier
                        val prefixResult = measureCurve(
                            prefix, absoluteToleranceCm / 4.0
                        )
                        best = middle
                        val difference = prefixResult.value - remainingOffset
                        if (kotlin.math.abs(difference) + prefixResult.estimatedError <= absoluteToleranceCm / 2.0) {
                            found = true
                            selectedOffsetError = precedingLengthError +
                                prefixResult.estimatedError + kotlin.math.abs(difference)
                            break
                        }
                        if (difference < 0.0) low = middle else high = middle
                    }
                    check(found) {
                        "arc-length inversion did not reach the requested distance tolerance"
                    }
                    parameter = best
                }
                point = cubicPoint(selected, parameter)
                tangent = cubicUnitTangent(selected, parameter)
            }
        }

        selectedOffsetError += endpointClampError
        check(selectedOffsetError.isFinite() && selectedOffsetError <= absoluteToleranceCm) {
            "sample offset uncertainty exceeds the requested tolerance"
        }
        return ArcLengthSample(
            point = point,
            tangentX = tangent.first,
            tangentY = tangent.second,
            offsetCm = target,
            totalLengthCm = totalLength,
            estimatedOffsetErrorCm = selectedOffsetError,
            estimatedTotalLengthErrorCm = totalLengthError,
            converged = true,
            functionEvaluations = evaluations
        )
    }

    private fun unitTangent(dx: Double, dy: Double): Pair<Double, Double> {
        val length = hypot(dx, dy)
        require(length.isFinite() && length > 0.0) { "could not determine edge tangent" }
        return dx / length to dy / length
    }

    private fun cubicUnitTangent(
        curve: PatternSegment.CubicBezier,
        t: Double
    ): Pair<Double, Double> {
        fun derivative(at: Double): Pair<Double, Double> {
            val u = 1.0 - at
            val dx = 3.0 * u * u * (curve.control1.x - curve.start.x) +
                6.0 * u * at * (curve.control2.x - curve.control1.x) +
                3.0 * at * at * (curve.end.x - curve.control2.x)
            val dy = 3.0 * u * u * (curve.control1.y - curve.start.y) +
                6.0 * u * at * (curve.control2.y - curve.control1.y) +
                3.0 * at * at * (curve.end.y - curve.control2.y)
            return dx to dy
        }
        // Use a scale-relative threshold: pattern coordinates are in cm,
        // but the same geometry may be represented at very different scales.
        // An absolute epsilon incorrectly classifies every derivative of a
        // sufficiently small (yet valid) curve as stationary.
        val controlPolygonScale = maxOf(
            hypot(curve.control1.x - curve.start.x, curve.control1.y - curve.start.y),
            hypot(curve.control2.x - curve.control1.x, curve.control2.y - curve.control1.y),
            hypot(curve.end.x - curve.control2.x, curve.end.y - curve.control2.y)
        )
        val tangentThreshold = controlPolygonScale * TANGENT_RELATIVE_EPSILON
        val direct = derivative(t)
        if (hypot(direct.first, direct.second) > tangentThreshold) {
            return unitTangent(direct.first, direct.second)
        }
        // At a stationary parameter, use the first non-zero Taylor term
        // in the forward traversal direction instead of probing an arbitrary
        // fixed parameter delta (which can miss higher-order stationary points).
        val secondX = 6.0 * (
            (1.0 - t) * (curve.start.x - 2.0 * curve.control1.x + curve.control2.x) +
                t * (curve.control1.x - 2.0 * curve.control2.x + curve.end.x)
            )
        val secondY = 6.0 * (
            (1.0 - t) * (curve.start.y - 2.0 * curve.control1.y + curve.control2.y) +
                t * (curve.control1.y - 2.0 * curve.control2.y + curve.end.y)
            )
        val thirdX = 6.0 * (
            curve.end.x - 3.0 * curve.control2.x +
                3.0 * curve.control1.x - curve.start.x
            )
        val thirdY = 6.0 * (
            curve.end.y - 3.0 * curve.control2.y +
                3.0 * curve.control1.y - curve.start.y
            )

        if (t < 1.0 && hypot(secondX, secondY) > tangentThreshold) {
            return unitTangent(secondX, secondY)
        }
        // At the final endpoint, the incoming derivative is governed by
        // -B''(1) before the third-order term. Keep this ahead of the
        // third-derivative fallback when both terms are non-zero.
        if (t == 1.0 && hypot(secondX, secondY) > tangentThreshold) {
            return unitTangent(-secondX, -secondY)
        }
        if (hypot(thirdX, thirdY) > tangentThreshold) {
            return unitTangent(thirdX, thirdY)
        }
        throw IllegalArgumentException("could not determine a forward tangent at a stationary point")
    }

    /**
     * نقاط برخورد لبه با خط عمودی x = guideX را به ترتیب پیمایش برمی‌گرداند.
     *
     * برای Bezier، ریشه‌های چندجمله‌ای مختصات x حل می‌شوند؛ بنابراین تماس
     * مماسی نیز برخلاف نمونه‌برداری ساده قابل تشخیص است. اگر قطعه‌ای کاملاً
     * روی خط راهنما باشد، دو سر آن به‌عنوان مرز هم‌پوشانی گزارش می‌شوند.
     */
    /**
     * برخورد یک خط محدود با یک منحنی بزیه مکعبی را در دستگاه سانتی‌متر حل می‌کند.
     *
     * ریشه‌ها با تبدیل فاصله علامت‌دار نقاط کنترل نسبت به خط به یک بزیه
     * یک‌بعدی به دست می‌آیند؛ سپس روی خط محدود فیلتر و با نقطه اصلی منحنی
     * کنترل می‌شوند. هم‌پوشانی هم‌خط به‌صورت وضعیت صریح برمی‌گردد، نه یک
     * مجموعه گمراه‌کننده از نقاط برخورد.
     */
    /**
     * برخورد دو منحنی بزیه مکعبی با تقسیم تطبیقی جعبه‌های محدب.
     *
     * این روش برای برخوردهای نقطه‌ای، تماس مماسی و برخوردهای چندگانه
     * نامزدها را با حفظ بازه پارامترها جدا می‌کند. هم‌پوشانی دقیق یا
     * حل‌نشدن در بودجه محاسباتی، به‌صورت OVERLAP/AMBIGUOUS گزارش می‌شود.
     * تلورانس، فاصله هندسی برحسب سانتی‌متر است.
     */
    fun intersectCubicsCm(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        toleranceCm: Double = 1e-6,
        maxNodes: Int = 100_000
    ): CurveIntersectionResult {
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "toleranceCm must be finite and positive"
        }
        require(maxNodes > 0) { "maxNodes must be positive" }
        val curves = listOf(first, second)
        require(curves.all { curve ->
            curve.start.isFinite() && curve.control1.isFinite() &&
                curve.control2.isFinite() && curve.end.isFinite()
        }) { "curve coordinates must be finite" }

        // Translate both curves to a shared local origin before subdivision and
        // residual evaluation. Evaluating large absolute coordinates directly can
        // make a one-ULP near miss look like a valid intersection.
        val origin = first.start
        fun localize(curve: PatternSegment.CubicBezier) = PatternSegment.CubicBezier(
            PatternPointCm(curve.start.x - origin.x, curve.start.y - origin.y),
            PatternPointCm(curve.control1.x - origin.x, curve.control1.y - origin.y),
            PatternPointCm(curve.control2.x - origin.x, curve.control2.y - origin.y),
            PatternPointCm(curve.end.x - origin.x, curve.end.y - origin.y)
        )
        val localFirst = localize(first)
        val localSecond = localize(second)

        fun samePoint(a: PatternPointCm, b: PatternPointCm) =
            a.x == b.x && a.y == b.y
        val sameForward = samePoint(localFirst.start, localSecond.start) &&
            samePoint(localFirst.control1, localSecond.control1) &&
            samePoint(localFirst.control2, localSecond.control2) &&
            samePoint(localFirst.end, localSecond.end)
        val sameReverse = samePoint(localFirst.start, localSecond.end) &&
            samePoint(localFirst.control1, localSecond.control2) &&
            samePoint(localFirst.control2, localSecond.control1) &&
            samePoint(localFirst.end, localSecond.start)
        if (sameForward || sameReverse) {
            return CurveIntersectionResult(IntersectionStatus.OVERLAP, emptyList())
        }

        // A monotone collinear cubic traces its endpoint chord without
        // backtracking. Route it through the exact line/cubic polynomial solver,
        // while converting the chord fraction back to the cubic's real parameter.
        // This covers degree-elevated lines with non-uniform parameterization too.
        data class MonotoneCollinearChord(
            val line: PatternSegment.Line,
            val parameterAtChordFraction: (Double) -> Double
        )
        fun asMonotoneCollinearChord(
            curve: PatternSegment.CubicBezier
        ): MonotoneCollinearChord? {
            val dx = curve.end.x - curve.start.x
            val dy = curve.end.y - curve.start.y
            val lengthSquared = dx * dx + dy * dy
            if (!lengthSquared.isFinite() || lengthSquared <= 0.0) return null
            val length = hypot(dx, dy)
            val localScale = maxOf(
                1.0, length,
                curve.control1.distanceTo(curve.start),
                curve.control2.distanceTo(curve.start)
            )
            val collinearTolerance = maxOf(
                length * 1e-12,
                toleranceCm * 1e-8,
                64.0 * Math.ulp(localScale)
            )
            fun chordFraction(point: PatternPointCm): Double =
                ((point.x - curve.start.x) * dx +
                    (point.y - curve.start.y) * dy) / lengthSquared
            fun distanceFromChord(point: PatternPointCm): Double =
                kotlin.math.abs(
                    dx * (point.y - curve.start.y) -
                        dy * (point.x - curve.start.x)
                ) / length
            if (distanceFromChord(curve.control1) > collinearTolerance ||
                distanceFromChord(curve.control2) > collinearTolerance
            ) return null

            val control1Fraction = chordFraction(curve.control1)
            val control2Fraction = chordFraction(curve.control2)
            val parameterTolerance = 64.0 * Math.ulp(1.0)
            if (!control1Fraction.isFinite() || !control2Fraction.isFinite() ||
                control1Fraction < -parameterTolerance ||
                control2Fraction + parameterTolerance < control1Fraction ||
                control2Fraction > 1.0 + parameterTolerance
            ) return null
            val c1 = control1Fraction.coerceIn(0.0, 1.0)
            val c2 = control2Fraction.coerceIn(c1, 1.0)
            fun fractionAt(t: Double): Double {
                val u = 1.0 - t
                return 3.0 * u * u * t * c1 +
                    3.0 * u * t * t * c2 + t * t * t
            }
            fun parameterAtFraction(fraction: Double): Double {
                if (fraction <= 0.0) return 0.0
                if (fraction >= 1.0) return 1.0
                var low = 0.0
                var high = 1.0
                repeat(80) {
                    val middle = (low + high) / 2.0
                    if (fractionAt(middle) < fraction) low = middle else high = middle
                }
                return (low + high) / 2.0
            }
            return MonotoneCollinearChord(
                PatternSegment.Line(curve.start, curve.end),
                ::parameterAtFraction
            )
        }
        fun restoreOrigin(
            result: CurveIntersectionResult,
            swapParameters: Boolean = false,
            mapFirstParameter: (Double) -> Double = { it },
            mapSecondParameter: (Double) -> Double = { it }
        ) = CurveIntersectionResult(
            result.status,
            result.intersections.map { hit ->
                CurveIntersection(
                    firstParameter = mapFirstParameter(
                        if (swapParameters) hit.secondParameter else hit.firstParameter
                    ),
                    secondParameter = mapSecondParameter(
                        if (swapParameters) hit.firstParameter else hit.secondParameter
                    ),
                    point = PatternPointCm(
                        origin.x + hit.point.x,
                        origin.y + hit.point.y
                    ),
                    residualCm = hit.residualCm
                )
            }
        )

        asMonotoneCollinearChord(localFirst)?.let { chord ->
            val otherIsSameLine = asMonotoneCollinearChord(localSecond)?.let { other ->
                val lineDx = chord.line.end.x - chord.line.start.x
                val lineDy = chord.line.end.y - chord.line.start.y
                val scale = hypot(lineDx, lineDy)
                kotlin.math.abs(
                    lineDx * (other.line.start.y - chord.line.start.y) -
                        lineDy * (other.line.start.x - chord.line.start.x)
                ) / scale <= toleranceCm * 1e-8
            } ?: false
            if (!otherIsSameLine) {
                return restoreOrigin(
                    intersectLineWithCubicCm(chord.line, localSecond),
                    mapFirstParameter = chord.parameterAtChordFraction
                )
            }
        }
        asMonotoneCollinearChord(localSecond)?.let { chord ->
            val otherIsSameLine = asMonotoneCollinearChord(localFirst)?.let { other ->
                val lineDx = chord.line.end.x - chord.line.start.x
                val lineDy = chord.line.end.y - chord.line.start.y
                val scale = hypot(lineDx, lineDy)
                kotlin.math.abs(
                    lineDx * (other.line.start.y - chord.line.start.y) -
                        lineDy * (other.line.start.x - chord.line.start.x)
                ) / scale <= toleranceCm * 1e-8
            } ?: false
            if (!otherIsSameLine) {
                return restoreOrigin(
                    intersectLineWithCubicCm(chord.line, localFirst),
                    swapParameters = true,
                    mapSecondParameter = chord.parameterAtChordFraction
                )
            }
        }

        // Exact, monotone collinear cubics can be classified without subdivision.
        // This handles partial straight-line overlap while avoiding the unsafe
        // assumption that intersecting control-point boxes imply curve overlap.
        val directionX = localFirst.end.x - localFirst.start.x
        val directionY = localFirst.end.y - localFirst.start.y
        val directionLengthSquared =
            directionX * directionX + directionY * directionY
        if (directionLengthSquared > 0.0 && directionLengthSquared.isFinite()) {
            fun projection(point: PatternPointCm): Double =
                ((point.x - localFirst.start.x) * directionX +
                    (point.y - localFirst.start.y) * directionY) /
                    directionLengthSquared

            fun isCollinear(point: PatternPointCm): Boolean =
                directionX * (point.y - localFirst.start.y) -
                    directionY * (point.x - localFirst.start.x) == 0.0

            val firstPoints = listOf(
                localFirst.start, localFirst.control1,
                localFirst.control2, localFirst.end
            )
            val secondPoints = listOf(
                localSecond.start, localSecond.control1,
                localSecond.control2, localSecond.end
            )
            val allPoints = firstPoints + secondPoints
            if (allPoints.all(::isCollinear)) {
                fun isMonotone(points: List<PatternPointCm>): Boolean {
                    val values = points.map(::projection)
                    val ascending = values.zipWithNext().all { (a, b) -> a <= b }
                    val descending = values.zipWithNext().all { (a, b) -> a >= b }
                    return ascending || descending
                }

                if (isMonotone(firstPoints) && isMonotone(secondPoints)) {
                    val firstStart = projection(localFirst.start)
                    val firstEnd = projection(localFirst.end)
                    val secondStart = projection(localSecond.start)
                    val secondEnd = projection(localSecond.end)
                    val overlapStart = maxOf(
                        minOf(firstStart, firstEnd), minOf(secondStart, secondEnd)
                    )
                    val overlapEnd = minOf(
                        maxOf(firstStart, firstEnd), maxOf(secondStart, secondEnd)
                    )
                    if (overlapEnd > overlapStart) {
                        return CurveIntersectionResult(IntersectionStatus.OVERLAP, emptyList())
                    }
                }
            }
        }

        data class Bounds(
            val minX: Double, val minY: Double,
            val maxX: Double, val maxY: Double
        ) {
            val width get() = maxX - minX
            val height get() = maxY - minY
            val diagonal get() = hypot(width, height)
            fun overlaps(other: Bounds, padding: Double): Boolean =
                minX <= other.maxX + padding && maxX + padding >= other.minX &&
                    minY <= other.maxY + padding && maxY + padding >= other.minY
        }
        data class Node(
            val a: PatternSegment.CubicBezier,
            val b: PatternSegment.CubicBezier,
            val a0: Double, val a1: Double,
            val b0: Double, val b1: Double,
            val depth: Int
        )
        fun bounds(curve: PatternSegment.CubicBezier): Bounds {
            val xs = listOf(curve.start.x, curve.control1.x, curve.control2.x, curve.end.x)
            val ys = listOf(curve.start.y, curve.control1.y, curve.control2.y, curve.end.y)
            return Bounds(xs.minOrNull()!!, ys.minOrNull()!!,
                xs.maxOrNull()!!, ys.maxOrNull()!!)
        }
        fun split(curve: PatternSegment.CubicBezier): Pair<PatternSegment.CubicBezier, PatternSegment.CubicBezier> {
            val parts = PatternSegmentOperations.splitAt(curve, 0.5)
            return parts.first as PatternSegment.CubicBezier to
                (parts.second as PatternSegment.CubicBezier)
        }

        fun derivative(curve: PatternSegment.CubicBezier, t: Double): Pair<Double, Double> {
            val u = 1.0 - t
            return (
                3.0 * u * u * (curve.control1.x - curve.start.x) +
                    6.0 * u * t * (curve.control2.x - curve.control1.x) +
                    3.0 * t * t * (curve.end.x - curve.control2.x)
                ) to (
                3.0 * u * u * (curve.control1.y - curve.start.y) +
                    6.0 * u * t * (curve.control2.y - curve.control1.y) +
                    3.0 * t * t * (curve.end.y - curve.control2.y)
                )
        }
        fun refineCandidate(
            initialA: Double,
            initialB: Double,
            node: Node
        ): Pair<Double, Double> {
            var ta = initialA
            var tb = initialB
            for (iteration in 0 until 16) {
                val pa = cubicPoint(localFirst, ta)
                val pb = cubicPoint(localSecond, tb)
                val fx = pa.x - pb.x
                val fy = pa.y - pb.y
                val da = derivative(localFirst, ta)
                val db = derivative(localSecond, tb)
                val determinant = da.second * db.first - da.first * db.second
                val derivativeProduct = hypot(da.first, da.second) *
                    hypot(db.first, db.second)
                // Near-parallel tangents make the 2x2 Newton system singular.
                // Keep the subdivision estimate rather than amplify round-off.
                if (!determinant.isFinite() ||
                    kotlin.math.abs(determinant) <= derivativeProduct * 1e-12
                ) break
                val deltaA = (fx * db.second - fy * db.first) / determinant
                val deltaB = (da.second * fx - da.first * fy) / determinant
                if (!deltaA.isFinite() || !deltaB.isFinite()) break
                val nextA = (ta + deltaA).coerceIn(node.a0, node.a1)
                val nextB = (tb + deltaB).coerceIn(node.b0, node.b1)
                if (nextA == ta && nextB == tb) break
                val oldResidual = hypot(fx, fy)
                val newResidual = cubicPoint(localFirst, nextA)
                    .distanceTo(cubicPoint(localSecond, nextB))
                if (newResidual > oldResidual) break
                ta = nextA
                tb = nextB
                if (newResidual <= toleranceCm * 1e-3) break
            }
            return ta to tb
        }
        // Deduplication must not use the geometric search tolerance: two
        // distinct roots can be much closer in parameter space than tolerance/scale.
        // Newton refinement normally makes repeated candidates agree to ULP scale.
        val parameterMergeA = 64.0 * Math.ulp(1.0)
        val parameterMergeB = 64.0 * Math.ulp(1.0)

        val pending = ArrayDeque<Node>()
        pending.add(Node(localFirst, localSecond, 0.0, 1.0, 0.0, 1.0, 0))
        val hits = mutableListOf<CurveIntersection>()
        // A bounding-box candidate is not proof of an intersection. In particular,
        // the tolerance-expanded boxes can overlap for two distinct near-miss curves.
        // Only accept a refined point when its residual is near floating-point
        // evaluation error; otherwise preserve the uncertainty in the result status.
        val coordinateScale = listOf(
            kotlin.math.abs(localFirst.start.x), kotlin.math.abs(localFirst.start.y),
            kotlin.math.abs(localFirst.control1.x), kotlin.math.abs(localFirst.control1.y),
            kotlin.math.abs(localFirst.control2.x), kotlin.math.abs(localFirst.control2.y),
            kotlin.math.abs(localFirst.end.x), kotlin.math.abs(localFirst.end.y),
            kotlin.math.abs(localSecond.start.x), kotlin.math.abs(localSecond.start.y),
            kotlin.math.abs(localSecond.control1.x), kotlin.math.abs(localSecond.control1.y),
            kotlin.math.abs(localSecond.control2.x), kotlin.math.abs(localSecond.control2.y),
            kotlin.math.abs(localSecond.end.x), kotlin.math.abs(localSecond.end.y)
        ).maxOrNull() ?: 0.0
        val numericResidualTolerance = maxOf(
            4.0 * Math.ulp(coordinateScale),
            toleranceCm * 1e-6
        )
        var visited = 0
        var unresolved = false
        while (pending.isNotEmpty()) {
            if (++visited > maxNodes) {
                unresolved = true
                break
            }
            val node = pending.removeLast()
            val boxA = bounds(node.a)
            val boxB = bounds(node.b)
            if (!boxA.overlaps(boxB, toleranceCm)) continue

            if (boxA.diagonal <= toleranceCm && boxB.diagonal <= toleranceCm) {
                val initialA = (node.a0 + node.a1) / 2.0
                val initialB = (node.b0 + node.b1) / 2.0
                val (ta, tb) = refineCandidate(initialA, initialB, node)
                val pa = cubicPoint(localFirst, ta)
                val pb = cubicPoint(localSecond, tb)
                val residual = pa.distanceTo(pb)
                if (residual <= numericResidualTolerance) {
                    val point = PatternPointCm(
                        origin.x + (pa.x + pb.x) / 2.0,
                        origin.y + (pa.y + pb.y) / 2.0
                    )
                    if (hits.none {
                        kotlin.math.abs(it.firstParameter - ta) <= parameterMergeA &&
                            kotlin.math.abs(it.secondParameter - tb) <= parameterMergeB
                    }) {
                        hits.add(CurveIntersection(ta, tb, point, residual))
                    }
                } else {
                    // Do not turn proximity within the search tolerance into a
                    // fabricated discrete intersection. More exact predicates or
                    // further subdivision are required to classify this candidate.
                    unresolved = true
                }
                continue
            }
            if (node.depth >= 64) {
                unresolved = true
                continue
            }

            if (boxA.diagonal >= boxB.diagonal) {
                val (left, right) = split(node.a)
                val middle = (node.a0 + node.a1) / 2.0
                pending.add(Node(right, node.b, middle, node.a1,
                    node.b0, node.b1, node.depth + 1))
                pending.add(Node(left, node.b, node.a0, middle,
                    node.b0, node.b1, node.depth + 1))
            } else {
                val (left, right) = split(node.b)
                val middle = (node.b0 + node.b1) / 2.0
                pending.add(Node(node.a, right, node.a0, node.a1,
                    middle, node.b1, node.depth + 1))
                pending.add(Node(node.a, left, node.a0, node.a1,
                    node.b0, middle, node.depth + 1))
            }
        }

        val ordered = hits.sortedBy { it.firstParameter }
        // AMBIGUOUS means the search did not classify the complete parameter
        // domain. Never expose partial hits as if they were a usable answer:
        // callers must retry with a larger budget or a stronger solver.
        return if (unresolved) {
            CurveIntersectionResult(IntersectionStatus.AMBIGUOUS, emptyList())
        } else {
            CurveIntersectionResult(
                if (ordered.isEmpty()) IntersectionStatus.NONE else IntersectionStatus.DISCRETE,
                ordered
            )
        }
    }

    fun intersectLineWithCubicCm(
        line: PatternSegment.Line,
        curve: PatternSegment.CubicBezier
    ): CurveIntersectionResult {
        require(line.start.isFinite() && line.end.isFinite()) {
            "line coordinates must be finite"
        }
        require(curve.start.isFinite() && curve.control1.isFinite() &&
            curve.control2.isFinite() && curve.end.isFinite()) {
            "curve coordinates must be finite"
        }

        // Translate the line and curve to the line's start before all predicates.
        // Absolute-coordinate ULPs at large pattern offsets must not inflate the
        // residual threshold or hide a small but meaningful geometric separation.
        val origin = line.start
        fun local(point: PatternPointCm) = PatternPointCm(
            point.x - origin.x, point.y - origin.y
        )
        val localLineEnd = local(line.end)
        val localCurve = PatternSegment.CubicBezier(
            local(curve.start), local(curve.control1),
            local(curve.control2), local(curve.end)
        )
        val dx = localLineEnd.x
        val dy = localLineEnd.y
        val lineLength = hypot(dx, dy)
        require(lineLength > 0.0 && lineLength.isFinite()) {
            "line must have a finite, non-zero length"
        }
        val unitX = dx / lineLength
        val unitY = dy / lineLength

        fun signedDistance(point: PatternPointCm): Double =
            unitX * point.y - unitY * point.x

        val signed = listOf(
            signedDistance(localCurve.start),
            signedDistance(localCurve.control1),
            signedDistance(localCurve.control2),
            signedDistance(localCurve.end)
        )
        // Normalize the signed-distance polynomial before root isolation.
        val signedScale = signed.maxOf { kotlin.math.abs(it) }
        if (signedScale == 0.0) {
            // The cubic lies on the infinite supporting line, but that alone
            // does not imply overlap with this finite line segment.
            val projected = listOf(
                localCurve.start, localCurve.control1,
                localCurve.control2, localCurve.end
            ).map { point ->
                (point.x * dx + point.y * dy) / (lineLength * lineLength)
            }
            val ascending = projected.zipWithNext().all { (a, b) -> a <= b }
            val descending = projected.zipWithNext().all { (a, b) -> a >= b }
            val curveStart = projected.first()
            val curveEnd = projected.last()
            if (ascending || descending) {
                val overlapStart = maxOf(0.0, minOf(curveStart, curveEnd))
                val overlapEnd = minOf(1.0, maxOf(curveStart, curveEnd))
                return CurveIntersectionResult(
                    when {
                        overlapEnd > overlapStart -> IntersectionStatus.OVERLAP
                        overlapEnd < overlapStart -> IntersectionStatus.NONE
                        else -> IntersectionStatus.AMBIGUOUS
                    },
                    emptyList()
                )
            }
            val controlMin = projected.minOrNull()!!
            val controlMax = projected.maxOrNull()!!
            return CurveIntersectionResult(
                if (controlMax < 0.0 || controlMin > 1.0) {
                    IntersectionStatus.NONE
                } else {
                    IntersectionStatus.AMBIGUOUS
                },
                emptyList()
            )
        }
        val normalized = signed.map { it / signedScale }
        val signedCurve = PatternSegment.CubicBezier(
            PatternPointCm(normalized[0], 0.0),
            PatternPointCm(normalized[1], 0.0),
            PatternPointCm(normalized[2], 0.0),
            PatternPointCm(normalized[3], 0.0)
        )
        val polynomialA = -normalized[0] + 3.0 * normalized[1] -
            3.0 * normalized[2] + normalized[3]
        val polynomialB = 3.0 * normalized[0] - 6.0 * normalized[1] +
            3.0 * normalized[2]
        val polynomialC = -3.0 * normalized[0] + 3.0 * normalized[1]
        val polynomialD = normalized[0]
        fun signedValue(t: Double): Double =
            ((polynomialA * t + polynomialB) * t + polynomialC) * t + polynomialD
        val roots = cubicXRoots(signedCurve, 0.0)
        val stationaryParameters = quadraticRoots(
            3.0 * polynomialA, 2.0 * polynomialB, polynomialC
        )
        val uncertifiedTangency = roots.any { root ->
            stationaryParameters.any { stationary ->
                kotlin.math.abs(root - stationary) <= 64.0 * Math.ulp(1.0)
            } && signedValue(root) != 0.0
        }
        if (uncertifiedTangency) {
            // A non-dyadic stationary near-zero value can be either a true
            // tangency or a floating-point near miss. Without an exact zero or
            // a certified sign change, preserve that distinction as unresolved.
            return CurveIntersectionResult(IntersectionStatus.AMBIGUOUS, emptyList())
        }

        val localScale = listOf(
            kotlin.math.abs(localLineEnd.x), kotlin.math.abs(localLineEnd.y),
            kotlin.math.abs(localCurve.start.x), kotlin.math.abs(localCurve.start.y),
            kotlin.math.abs(localCurve.control1.x), kotlin.math.abs(localCurve.control1.y),
            kotlin.math.abs(localCurve.control2.x), kotlin.math.abs(localCurve.control2.y),
            kotlin.math.abs(localCurve.end.x), kotlin.math.abs(localCurve.end.y)
        ).maxOrNull() ?: 0.0
        val residualTolerance = maxOf(
            4.0 * Math.ulp(localScale),
            1e-10 * lineLength
        )
        val intersections = roots.mapNotNull { curveT ->
            val localPoint = cubicPoint(localCurve, curveT)
            val lineT = (
                localPoint.x * dx + localPoint.y * dy
                ) / (lineLength * lineLength)
            // The segment is finite: even a sub-ULP-sized extension beyond an
            // endpoint is not an intersection. Clamping such a projection and
            // applying a geometric residual tolerance fabricates endpoint hits.
            if (lineT < 0.0 || lineT > 1.0) {
                null
            } else {
                val boundedLineT = lineT
                val projected = PatternPointCm(
                    boundedLineT * dx,
                    boundedLineT * dy
                )
                val residual = localPoint.distanceTo(projected)
                if (residual > residualTolerance) null
                else CurveIntersection(
                    boundedLineT,
                    curveT,
                    PatternPointCm(
                        origin.x + localPoint.x,
                        origin.y + localPoint.y
                    ),
                    residual
                )
            }
        }.sortedBy { it.curveParameter }
            .fold(mutableListOf<CurveIntersection>()) { unique, hit ->
                if (unique.none {
                    val scale = maxOf(
                        kotlin.math.abs(it.curveParameter),
                        kotlin.math.abs(hit.curveParameter)
                    )
                    kotlin.math.abs(it.curveParameter - hit.curveParameter) <=
                        64.0 * Math.ulp(scale)
                }) unique.add(hit)
                unique
            }

        return CurveIntersectionResult(
            if (intersections.isEmpty()) IntersectionStatus.NONE
            else IntersectionStatus.DISCRETE,
            intersections
        )
    }

    fun intersectionsWithVerticalGuideCm(
        edge: PatternEdge,
        guideX: Double
    ): List<PatternPointCm> {
        require(guideX.isFinite()) { "guideX must be finite" }
        require(edge.segments.isNotEmpty()) { "edge must contain at least one segment" }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }

        val intersections = mutableListOf<PatternPointCm>()
        edge.segments.forEach { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    val startDelta = segment.start.x - guideX
                    val endDelta = segment.end.x - guideX
                    // A line endpoint is on the guide only when its stored
                    // coordinate is exactly the guide coordinate. A display-sized
                    // epsilon here fabricates hits for segments wholly beside the guide.
                    val startOnGuide = startDelta == 0.0
                    val endOnGuide = endDelta == 0.0
                    when {
                        startOnGuide && endOnGuide -> {
                            intersections.add(segment.start)
                            intersections.add(segment.end)
                        }
                        startOnGuide -> intersections.add(segment.start)
                        endOnGuide -> intersections.add(segment.end)
                        (startDelta < 0.0 && endDelta > 0.0) ||
                            (startDelta > 0.0 && endDelta < 0.0) -> {
                            val fraction = -startDelta / (endDelta - startDelta)
                            intersections.add(PatternPointCm(
                                guideX,
                                segment.start.y + (segment.end.y - segment.start.y) * fraction
                            ))
                        }
                    }
                }
                is PatternSegment.CubicBezier -> {
                    val roots = cubicXRoots(segment, guideX)
                    roots.forEach { t ->
                        val point = cubicPoint(segment, t)
                        intersections.add(PatternPointCm(guideX, point.y))
                    }
                }
            }
        }

        val unique = mutableListOf<PatternPointCm>()
        intersections.forEach { point ->
            if (unique.none { existing ->
                val xScale = maxOf(kotlin.math.abs(existing.x), kotlin.math.abs(point.x))
                val yScale = maxOf(kotlin.math.abs(existing.y), kotlin.math.abs(point.y))
                kotlin.math.abs(existing.x - point.x) <= 64.0 * Math.ulp(xScale) &&
                    kotlin.math.abs(existing.y - point.y) <= 64.0 * Math.ulp(yScale)
            }) unique.add(point)
        }
        return unique
    }

    private fun cubicXRoots(
        curve: PatternSegment.CubicBezier,
        guideX: Double
    ): List<Double> {
        // Translate the polynomial to the guide before forming power-basis
        // coefficients. This avoids cancellation when pattern coordinates
        // have a large world-space offset but small local dimensions.
        val p0 = curve.start.x - guideX
        val p1 = curve.control1.x - guideX
        val p2 = curve.control2.x - guideX
        val p3 = curve.end.x - guideX
        // Only an exactly guide-coincident cubic has infinitely many roots.
        // A small non-zero curve must still be solved: treating every control
        // point inside the display tolerance as coincident fabricates endpoints.
        if (listOf(p0, p1, p2, p3).all { it == 0.0 }) {
            return listOf(0.0, 1.0)
        }

        val a = -p0 + 3.0 * p1 - 3.0 * p2 + p3
        val b = 3.0 * p0 - 6.0 * p1 + 3.0 * p2
        val c = -3.0 * p0 + 3.0 * p1
        val d = p0
        val valueScale = kotlin.math.abs(a) + kotlin.math.abs(b) +
            kotlin.math.abs(c) + kotlin.math.abs(d)
        val valueTolerance = 8.0 * Math.ulp(valueScale)
        fun value(t: Double): Double = ((a * t + b) * t + c) * t + d

        val boundaries = (listOf(0.0, 1.0) +
            quadraticRoots(3.0 * a, 2.0 * b, c).filter { it > 0.0 && it < 1.0 })
            .distinct().sorted()
        val roots = mutableListOf<Double>()
        boundaries.forEachIndexed { index, t ->
            val isEndpoint = index == 0 || index == boundaries.lastIndex
            val leftValue = if (index > 0) value(boundaries[index - 1]) else Double.NaN
            val rightValue = if (index < boundaries.lastIndex) value(boundaries[index + 1]) else Double.NaN
            val changesAcrossLeft = index > 0 && leftValue * value(t) < 0.0
            val changesAcrossRight = index < boundaries.lastIndex && value(t) * rightValue < 0.0
            // A near-zero stationary value between two sign-changing intervals is
            // the shallow extremum between two close crossings, not a third root.
            // Preserve it as a candidate only when neither adjacent interval crosses.
            if (kotlin.math.abs(value(t)) <= valueTolerance &&
                (isEndpoint || (!changesAcrossLeft && !changesAcrossRight))
            ) roots.add(t)
        }
        boundaries.zipWithNext().forEach { (leftBoundary, rightBoundary) ->
            var left = leftBoundary
            var right = rightBoundary
            var leftValue = value(left)
            val rightValue = value(right)
            if (leftValue * rightValue < 0.0) {
                repeat(80) {
                    val middle = (left + right) / 2.0
                    val middleValue = value(middle)
                    if (leftValue * middleValue <= 0.0) {
                        right = middle
                    } else {
                        left = middle
                        leftValue = middleValue
                    }
                }
                roots.add((left + right) / 2.0)
            }
        }
        return roots.sorted().fold(mutableListOf<Double>()) { result, root ->
            if (result.none {
                val scale = maxOf(kotlin.math.abs(it), kotlin.math.abs(root))
                kotlin.math.abs(it - root) <= 64.0 * Math.ulp(scale)
            }) {
                result.add(root)
            }
            result
        }
    }

    private fun quadraticRoots(a: Double, b: Double, c: Double): List<Double> {
        val coefficientScale = maxOf(kotlin.math.abs(a), kotlin.math.abs(b), kotlin.math.abs(c))
        if (coefficientScale == 0.0) return emptyList()
        val coefficientTolerance = 8.0 * Math.ulp(coefficientScale)
        if (kotlin.math.abs(a) <= coefficientTolerance) {
            return if (kotlin.math.abs(b) <= coefficientTolerance) emptyList()
            else listOf(-c / b)
        }

        val fourAc = 4.0 * a * c
        val discriminant = b * b - fourAc
        val discriminantScale = maxOf(kotlin.math.abs(b * b), kotlin.math.abs(fourAc))
        val discriminantTolerance = 8.0 * Math.ulp(discriminantScale)
        if (discriminant < -discriminantTolerance) return emptyList()
        val root = kotlin.math.sqrt(discriminant.coerceAtLeast(0.0))
        if (root == 0.0) return listOf(-b / (2.0 * a))

        // The q-form avoids catastrophic cancellation for the smaller root.
        val q = -0.5 * (b + if (b >= 0.0) root else -root)
        if (q == 0.0) return listOf(-b / (2.0 * a))
        return listOf(q / a, c / q)
    }

    /**
     * کمترین فاصله تقریبی یک نقطه تا خط یا منحنی لبه، بر حسب سانتی‌متر.
     *
     * منحنی‌های Bezier با تعداد گام مشخص به چندپاره‌خط تبدیل می‌شوند؛
     * این تابع ابزار تشخیصی است و هیچ تغییری در هندسه الگو ایجاد نمی‌کند.
     */
    fun approximateDistanceToPointCm(
        edge: PatternEdge,
        target: PatternPointCm,
        curveSteps: Int = DEFAULT_CURVE_STEPS
    ): Double {
        require(curveSteps >= 2) { "curveSteps must be at least 2" }
        require(target.isFinite()) { "target must contain finite coordinates" }
        require(edge.segments.isNotEmpty()) { "edge must contain at least one segment" }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }

        return edge.segments.minOf { segment ->
            when (segment) {
                is PatternSegment.Line -> distanceToSegmentCm(target, segment.start, segment.end)
                is PatternSegment.CubicBezier -> {
                    val points = (0..curveSteps).map { index ->
                        cubicPoint(segment, index.toDouble() / curveSteps)
                    }
                    points.zipWithNext().minOf { (start, end) ->
                        distanceToSegmentCm(target, start, end)
                    }
                }
            }
        }
    }

    private fun cubicPoint(
        curve: PatternSegment.CubicBezier,
        t: Double
    ): PatternPointCm {
        val u = 1.0 - t
        val a = u * u * u
        val b = 3.0 * u * u * t
        val c = 3.0 * u * t * t
        val d = t * t * t
        return PatternPointCm(
            a * curve.start.x + b * curve.control1.x +
                c * curve.control2.x + d * curve.end.x,
            a * curve.start.y + b * curve.control1.y +
                c * curve.control2.y + d * curve.end.y
        )
    }

    private fun distanceToSegmentCm(
        point: PatternPointCm,
        start: PatternPointCm,
        end: PatternPointCm
    ): Double {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= 0.0) return point.distanceTo(start)
        val projection = (
            ((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared
            ).coerceIn(0.0, 1.0)
        val closest = PatternPointCm(
            start.x + projection * dx,
            start.y + projection * dy
        )
        return point.distanceTo(closest)
    }

    /**
     * برآورد طول قوس با انتگرال‌گیری تطبیقی سرعت منحنی.
     *
     * برای خط، طول تحلیلی است. برای Bezier مکعبی، برآورد سیمپسون تطبیقی
     * همراه با تخمین خطای عددی برگردانده می‌شود. مقدار خطا کران ریاضی تضمین‌شده
     * نیست؛ اگر عمق تقسیم تمام شود و معیار همگرایی برقرار نباشد، converged=false است.
     */
    data class ArcLengthMeasurement(
        val lengthCm: Double,
        val estimatedAbsoluteErrorCm: Double,
        val converged: Boolean,
        val functionEvaluations: Int
    )

    private data class IntegrationResult(
        val value: Double,
        val estimatedError: Double,
        val converged: Boolean,
        val evaluations: Int
    )

    /** سقف قطعی ارزیابی سرعت برای کل یک لبه، نه برای هر قطعه. */
    private const val MAX_ARC_LENGTH_EVALUATIONS = 65_536
    private const val UNKNOWN_ARC_LENGTH_ERROR = Double.MAX_VALUE

    fun measureArcLengthCm(
        edge: PatternEdge,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): ArcLengthMeasurement {
        require(absoluteToleranceCm.isFinite() && absoluteToleranceCm > 0.0) {
            "absoluteToleranceCm must be finite and positive"
        }
        require(maxDepth in 0..30) { "maxDepth must be between 0 and 30" }
        require(edge.segments.isNotEmpty()) { "edge must contain at least one segment" }
        require(edge.segments.all { segment ->
            when (segment) {
                is PatternSegment.Line ->
                    segment.start.isFinite() && segment.end.isFinite()
                is PatternSegment.CubicBezier ->
                    segment.start.isFinite() && segment.control1.isFinite() &&
                        segment.control2.isFinite() && segment.end.isFinite()
            }
        }) { "edge must contain only finite coordinates" }
        edge.segments.zipWithNext().forEach { (previous, next) ->
            val previousEnd = previous.end
            val nextStart = next.start
            require(previousEnd.distanceTo(nextStart) <= JOIN_EPSILON_CM) {
                "consecutive edge segments must share a common endpoint"
            }
        }

        val segmentTolerance = absoluteToleranceCm / edge.segments.size
        var totalLength = 0.0
        var totalError = 0.0
        var allConverged = true
        var evaluations = 0
        edge.segments.forEach { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    val length = segment.start.distanceTo(segment.end)
                    require(length.isFinite()) { "line length exceeds numeric range" }
                    totalLength += length
                }
                is PatternSegment.CubicBezier -> {
                    val remainingBudget = MAX_ARC_LENGTH_EVALUATIONS - evaluations
                    val result = integrateCubicSpeed(
                        segment, segmentTolerance, maxDepth, remainingBudget
                    )
                    totalLength += result.value
                    totalError = if (totalError == UNKNOWN_ARC_LENGTH_ERROR ||
                        result.estimatedError == UNKNOWN_ARC_LENGTH_ERROR ||
                        totalError > Double.MAX_VALUE - result.estimatedError
                    ) UNKNOWN_ARC_LENGTH_ERROR else totalError + result.estimatedError
                    allConverged = allConverged && result.converged
                    evaluations += result.evaluations
                }
            }
        }
        require(totalLength.isFinite() && totalError.isFinite()) {
            "arc length exceeds numeric range"
        }
        return ArcLengthMeasurement(totalLength, totalError, allConverged, evaluations)
    }

    /**
     * نمونه‌برداری طول قوس از انتهای لبه؛ جهت مماس نیز در جهت پیمایش معکوس است.
     * هندسه اصلی تغییر نمی‌کند و عدم همگرایی/خروج از محدوده را همانند API اصلی رد می‌کند.
     */
    fun sampleAtArcLengthOffsetFromEnd(
        edge: PatternEdge,
        offsetCm: Double,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): ArcLengthSample {
        val reversed = edge.copy(
            segments = edge.segments.asReversed().map { segment ->
                when (segment) {
                    is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
                    is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                        segment.end, segment.control2, segment.control1, segment.start
                    )
                }
            }
        )
        return sampleAtArcLengthOffset(
            reversed, offsetCm, absoluteToleranceCm, maxDepth
        )
    }

    private fun integrateCubicSpeed(
        curve: PatternSegment.CubicBezier,
        tolerance: Double,
        maxDepth: Int,
        evaluationBudget: Int
    ): IntegrationResult {
        var evaluations = 0
        fun speed(t: Double): Double {
            check(evaluations < evaluationBudget) { "arc-length evaluation budget exhausted" }
            evaluations++
            val u = 1.0 - t
            val dx = 3.0 * u * u * (curve.control1.x - curve.start.x) +
                6.0 * u * t * (curve.control2.x - curve.control1.x) +
                3.0 * t * t * (curve.end.x - curve.control2.x)
            val dy = 3.0 * u * u * (curve.control1.y - curve.start.y) +
                6.0 * u * t * (curve.control2.y - curve.control1.y) +
                3.0 * t * t * (curve.end.y - curve.control2.y)
            val value = hypot(dx, dy)
            require(value.isFinite()) { "Bezier speed exceeds numeric range" }
            return value
        }

        fun simpson(a: Double, b: Double, fa: Double, fm: Double, fb: Double): Double =
            (b - a) * (fa + 4.0 * fm + fb) / 6.0

        val a = 0.0
        val b = 1.0
        val m = 0.5
        if (evaluationBudget < 3) {
            return IntegrationResult(0.0, UNKNOWN_ARC_LENGTH_ERROR, false, 0)
        }
        val fa = speed(a)
        val fm = speed(m)
        val fb = speed(b)
        val initial = simpson(a, b, fa, fm, fb)

        fun refine(
            left: Double,
            right: Double,
            fLeft: Double,
            fMiddle: Double,
            fRight: Double,
            whole: Double,
            localTolerance: Double,
            depth: Int
        ): IntegrationResult {
            if (evaluationBudget - evaluations < 2) {
                return IntegrationResult(whole, UNKNOWN_ARC_LENGTH_ERROR, false, 0)
            }
            val middle = (left + right) / 2.0
            val leftMiddle = (left + middle) / 2.0
            val rightMiddle = (middle + right) / 2.0
            val fLeftMiddle = speed(leftMiddle)
            val fRightMiddle = speed(rightMiddle)
            val leftArea = simpson(left, middle, fLeft, fLeftMiddle, fMiddle)
            val rightArea = simpson(middle, right, fMiddle, fRightMiddle, fRight)
            val combined = leftArea + rightArea
            val delta = combined - whole
            val error = kotlin.math.abs(delta) / 15.0
            if (error <= localTolerance) {
                return IntegrationResult(
                    combined + delta / 15.0, error, true, 2
                )
            }
            if (depth == 0) {
                return IntegrationResult(combined, error, false, 2)
            }
            val leftResult = refine(
                left, middle, fLeft, fLeftMiddle, fMiddle,
                leftArea, localTolerance / 2.0, depth - 1
            )
            val rightResult = refine(
                middle, right, fMiddle, fRightMiddle, fRight,
                rightArea, localTolerance / 2.0, depth - 1
            )
            return IntegrationResult(
                leftResult.value + rightResult.value,
                if (leftResult.estimatedError == UNKNOWN_ARC_LENGTH_ERROR ||
                    rightResult.estimatedError == UNKNOWN_ARC_LENGTH_ERROR ||
                    leftResult.estimatedError > Double.MAX_VALUE - rightResult.estimatedError
                ) UNKNOWN_ARC_LENGTH_ERROR
                else leftResult.estimatedError + rightResult.estimatedError,
                leftResult.converged && rightResult.converged,
                0
            )
        }

        val result = refine(a, b, fa, fm, fb, initial, tolerance, maxDepth)
        return result.copy(evaluations = evaluations)
    }

    const val DEFAULT_CURVE_STEPS = 256
    private const val LENGTH_EPSILON_CM = 1e-8
    private const val TANGENT_RELATIVE_EPSILON = 1e-12
    private const val JOIN_EPSILON_CM = 1e-8
    private const val ROOT_EPSILON = 1e-12
}
