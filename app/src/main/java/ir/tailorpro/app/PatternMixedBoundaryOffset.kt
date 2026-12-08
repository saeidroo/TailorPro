package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Deterministic, budgeted candidate evaluation shared by geometric join search.
 * A null evaluation rejects only that candidate; the next candidate is tried.
 */
internal object PatternOffsetCandidateSearch {
    data class Outcome<T : Any>(
        val value: T?,
        val evaluations: Int,
        val budgetExhausted: Boolean
    )

    fun <C, T : Any> firstValid(
        candidates: List<C>,
        evaluationLimit: Int,
        currentEvaluations: () -> Int,
        onEvaluation: () -> Unit,
        evaluate: (C) -> T?
    ): Outcome<T> {
        require(evaluationLimit >= 0) { "بودجه ارزیابی کاندید باید نامنفی باشد." }
        var evaluations = 0
        for (candidate in candidates) {
            // The shared counter is checked for every candidate because a
            // nested cubic-join search may consume the same global budget.
            if (currentEvaluations() >= evaluationLimit) {
                return Outcome(null, evaluations, budgetExhausted = true)
            }
            onEvaluation()
            evaluations++
            evaluate(candidate)?.let {
                return Outcome(it, evaluations, budgetExhausted = false)
            }
        }
        return Outcome(null, evaluations, budgetExhausted = false)
    }
}

/**
 * Keeps adaptive samples paired with their original curve parameters while
 * trimming opposite ends at successive cubic-cubic joins.
 */
internal object PatternOffsetPathTrimming {
    fun before(
        points: List<PatternPointCm>,
        parameters: List<Double>,
        joinT: Double,
        joinPoint: PatternPointCm
    ): Pair<List<PatternPointCm>, List<Double>> {
        require(points.size == parameters.size && parameters.zipWithNext().all {
            it.first < it.second
        }) { "نقاط نمونه‌برداری و پارامترهای منحنی هم‌تراز نیستند." }
        require(joinT.isFinite() && joinT in 0.0..1.0 && joinPoint.isFinite())
        val retained = points.zip(parameters).filter { it.second < joinT }
        require(retained.isNotEmpty()) { "برش انتهایی هیچ نمونه‌ای باقی نگذاشت." }
        return (retained.map { it.first } + joinPoint) to
            (retained.map { it.second } + joinT)
    }

    fun after(
        points: List<PatternPointCm>,
        parameters: List<Double>,
        joinT: Double,
        joinPoint: PatternPointCm
    ): Pair<List<PatternPointCm>, List<Double>> {
        require(points.size == parameters.size && parameters.zipWithNext().all {
            it.first < it.second
        }) { "نقاط نمونه‌برداری و پارامترهای منحنی هم‌تراز نیستند." }
        require(joinT.isFinite() && joinT in 0.0..1.0 && joinPoint.isFinite())
        val retained = points.zip(parameters).filter { it.second > joinT }
        require(retained.isNotEmpty()) { "برش ابتدایی هیچ نمونه‌ای باقی نگذاشت." }
        return (listOf(joinPoint) + retained.map { it.first }) to
            (listOf(joinT) + retained.map { it.second })
    }
}

/**
 * Shared polygon simplicity check used by the mixed-boundary offsetter and
 * directly testable by geometric candidate-search tests.
 */
internal object PatternBoundaryValidation {
    fun validateSimple(points: List<PatternPointCm>, tolerance: Double) {
        require(tolerance.isFinite() && tolerance > 0.0)
        require(points.size >= 3 && points.all(PatternPointCm::isFinite))
        fun on(a: PatternPointCm, b: PatternPointCm, p: PatternPointCm) =
            p.x >= minOf(a.x, b.x) - tolerance && p.x <= maxOf(a.x, b.x) + tolerance &&
                p.y >= minOf(a.y, b.y) - tolerance && p.y <= maxOf(a.y, b.y) + tolerance
        // Reject zero-length edges and adjacent edges that reverse over one
        // another. Adjacent pairs are intentionally skipped by the general
        // intersection loop below, so this local test is required for a
        // genuinely simple polygon.
        for (i in points.indices) {
            val previous = points[(i - 1 + points.size) % points.size]
            val vertex = points[i]
            val next = points[(i + 1) % points.size]
            val incomingX = previous.x - vertex.x
            val incomingY = previous.y - vertex.y
            val outgoingX = next.x - vertex.x
            val outgoingY = next.y - vertex.y
            val incomingLength = hypot(incomingX, incomingY)
            val outgoingLength = hypot(outgoingX, outgoingY)
            require(incomingLength.isFinite() && outgoingLength.isFinite() &&
                incomingLength > tolerance && outgoingLength > tolerance) {
                "مرز Offset شده ضلع با طول صفر یا نامعتبر دارد."
            }
            // Work with dimensionless vectors. Raw cross/dot products have
            // squared-length units and overflow/underflow long before the
            // individual edge lengths become unrepresentable.
            val localScale = maxOf(tolerance, incomingLength, outgoingLength)
            val toleranceRatio = tolerance / localScale
            val inX = incomingX / localScale
            val inY = incomingY / localScale
            val outX = outgoingX / localScale
            val outY = outgoingY / localScale
            val cross = inX * outY - inY * outX
            val dot = inX * outX + inY * outY
            val localEpsilon = toleranceRatio * maxOf(
                toleranceRatio, incomingLength / localScale, outgoingLength / localScale
            )
            val collinear = abs(cross) <= localEpsilon
            val overlaps = dot > toleranceRatio * toleranceRatio
            require(!(collinear && overlaps)) {
                "دو ضلع مجاور مرز روی یکدیگر برگشته و هم‌پوشانی دارند."
            }
        }
        for (i in points.indices) for (j in i + 1 until points.size) {
            if (j == i + 1 || (i == 0 && j == points.lastIndex)) continue
            val a = points[i]; val b = points[(i + 1) % points.size]
            val c = points[j]; val d = points[(j + 1) % points.size]
            // Normalize all pairwise differences by a shared local scale
            // before orientation tests. This preserves the sign while avoiding
            // squared-coordinate overflow for large patterns and underflow for
            // tiny ones.
            val edgeAB = a.distanceTo(b)
            val edgeCD = c.distanceTo(d)
            val localScale = maxOf(
                tolerance, edgeAB, edgeCD,
                a.distanceTo(c), a.distanceTo(d), b.distanceTo(c), b.distanceTo(d)
            )
            require(localScale.isFinite() && localScale > 0.0) {
                "مقیاس محلی بررسی تقاطع مرز معتبر نیست."
            }
            val toleranceRatio = tolerance / localScale
            fun orientScaled(p: PatternPointCm, q: PatternPointCm, r: PatternPointCm): Double {
                val qx = (q.x - p.x) / localScale
                val qy = (q.y - p.y) / localScale
                val rx = (r.x - p.x) / localScale
                val ry = (r.y - p.y) / localScale
                require(listOf(qx, qy, rx, ry).all { it.isFinite() }) {
                    "اختلاف مختصات مرز از محدوده محاسبات پایدار خارج است."
                }
                return qx * ry - qy * rx
            }
            val eps = toleranceRatio * maxOf(
                toleranceRatio, edgeAB / localScale, edgeCD / localScale
            )
            val o1 = orientScaled(a, b, c); val o2 = orientScaled(a, b, d)
            val o3 = orientScaled(c, d, a); val o4 = orientScaled(c, d, b)
            val crosses = ((o1 > eps && o2 < -eps) || (o1 < -eps && o2 > eps)) &&
                ((o3 > eps && o4 < -eps) || (o3 < -eps && o4 > eps))
            val touches = (abs(o1) <= eps && on(a, b, c)) ||
                (abs(o2) <= eps && on(a, b, d)) ||
                (abs(o3) <= eps && on(c, d, a)) ||
                (abs(o4) <= eps && on(c, d, b))
            require(!crosses && !touches) { "مرز Offset شده خودتقاطع دارد." }
        }
    }
}

/**
 * Offset مرز ترکیبی با یک یا چند منحنی مکعبی و حداقل سه قطعه خطی.
 *
 * منحنی مستقیماً با sampler هندسی Offset می‌شود؛ نقاط آن هرگز دوباره
 * به Offset چندضلعی داده نمی‌شوند. اتصال منحنی به خط با مماس‌های مسیر Offset
 * حل می‌شود؛ اتصال منحنی-منحنی با حل‌گر Offset و trim پارامتری مسیرها
 * مدیریت می‌شود. زاپاس ثبت‌شده هر لبه باید با مقدار یکنواخت درخواستی برابر باشد؛
 * زاپاس متغیر در این API پشتیبانی نمی‌شود.
 */
object PatternMixedBoundaryOffset {
    data class Result(
        val boundary: List<PatternPointCm>,
        val signedAreaCm2: Double,
        val maxSampledOffsetDeviationCm: Double
    )

    private data class V(val x: Double, val y: Double) {
        operator fun plus(other: V) = V(x + other.x, y + other.y)
        operator fun minus(other: V) = V(x - other.x, y - other.y)
        operator fun times(scale: Double) = V(x * scale, y * scale)
        fun length() = hypot(x, y)
        fun dot(other: V) = x * other.x + y * other.y
        fun cross(other: V) = x * other.y - y * other.x
    }

    private fun vector(a: PatternPointCm, b: PatternPointCm) = V(b.x - a.x, b.y - a.y)
    private fun point(origin: PatternPointCm, v: V) = PatternPointCm(origin.x + v.x, origin.y + v.y)

    fun offset(
        piece: PatternPieceGeometry,
        allowanceCm: Double,
        toleranceCm: Double = 0.01,
        miterLimit: Double = 8.0,
        curveToleranceCm: Double = 0.005,
        maxSubdivisionDepth: Int = 20,
        maxSegments: Int = 65536,
        joinStyle: PatternLineBoundaryOffset.JoinStyle = PatternLineBoundaryOffset.JoinStyle.MITER,
        maxRoundStepDegrees: Double = 15.0
    ): Result {
        require(allowanceCm.isFinite() && allowanceCm > 0.0)
        require(toleranceCm.isFinite() && toleranceCm > 0.0)
        require(miterLimit.isFinite() && miterLimit >= 1.0)
        require(curveToleranceCm.isFinite() && curveToleranceCm > 0.0) {
            "تلرانس تقریب منحنی باید محدود و مثبت باشد."
        }
        require(maxSubdivisionDepth in 1..30) {
            "عمق تقسیم منحنی باید بین ۱ و ۳۰ باشد."
        }
        require(maxSegments >= 2) {
            "سقف قطعات نمونه‌برداری باید حداقل دو باشد."
        }
        require(maxRoundStepDegrees.isFinite() &&
            maxRoundStepDegrees > 0.0 && maxRoundStepDegrees <= 90.0
        ) {
            "گام زاویه‌ای اتصال گرد باید بیشتر از صفر و حداکثر ۹۰ درجه باشد."
        }
        require(piece.edges.isNotEmpty() && piece.edges.all {
            it.segments.isNotEmpty() && it.seamAllowanceCm.isFinite() &&
                abs(it.seamAllowanceCm - allowanceCm) <= toleranceCm
        }) {
            "زاپاس ثبت‌شده تمام لبه‌ها باید با زاپاس یکنواخت درخواستی برابر باشد."
        }
        val segments = piece.edges.flatMap { it.segments }
        require(segments.count { it is PatternSegment.CubicBezier } >= 1 &&
            segments.count { it is PatternSegment.Line } >= 3) {
            "مرز باید حداقل یک منحنی مکعبی و سه قطعه خطی داشته باشد."
        }
        require(segments.all { segment ->
            segment.start.isFinite() && segment.end.isFinite() &&
                (segment !is PatternSegment.CubicBezier ||
                    (segment.control1.isFinite() && segment.control2.isFinite()))
        }) {
            "مختصات نقاط انتهایی و کنترلی مرز باید محدود باشند."
        }
        segments.zipWithNext().forEach { (a, b) ->
            require(a.end.distanceTo(b.start) <= toleranceCm) { "مرز پیوسته نیست." }
        }
        require(segments.last().end.distanceTo(segments.first().start) <= toleranceCm) {
            "مرز بسته نیست."
        }

        // جهت مرز از نمونه‌های خود منحنی و خطوط محاسبه می‌شود.
        val raw = mutableListOf<PatternPointCm>()
        segments.forEach { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    require(raw.size < maxSegments) {
                        "تعداد کل نقاط نمونه‌برداری مرز از سقف مجاز بیشتر است."
                    }
                    raw += segment.start
                }
                is PatternSegment.CubicBezier -> {
                    // سقف باقی‌مانده پیش از تخصیص حافظه به sampler داده می‌شود؛
                    // کنترل پس از تولید به‌تنهایی جلوی نمونه‌برداری بیش‌ازحد را نمی‌گیرد.
                    val remainingRawPoints = maxSegments - raw.size
                    require(remainingRawPoints >= 1) {
                        "بودجه نمونه‌برداری مرز پیش از پردازش منحنی تمام شده است."
                    }
                    val samples = PatternCubicOffsetSampler.flatten(
                        segment, 0.0, side = 1.0, toleranceCm = curveToleranceCm,
                        maxDepth = maxSubdivisionDepth, maxSegments = remainingRawPoints + 1
                    )
                    raw += samples.points.dropLast(1)
                }
            }
        }
        require(raw.size >= 4 && raw.size <= maxSegments) {
            "تعداد کل نقاط نمونه‌برداری مرز خارج از محدوده مجاز است."
        }
        validateSimple(raw, toleranceCm)
        val area = area(raw)
        require(area.isFinite() && abs(area) > toleranceCm * toleranceCm) {
            "مساحت علامت‌دار مرز برای تعیین بیرون معتبر نیست."
        }
        val side = if (area > 0.0) 1.0 else -1.0

        var maxDeviation = 0.0
        var totalOffsetSamples = 0
        val offsetSampleBudget = maxSegments + segments.count {
            it is PatternSegment.CubicBezier
        }
        val offsetParameters = ArrayList<List<Double>>(segments.size)
        val offsetPaths = segments.map { segment ->
            when (segment) {
                is PatternSegment.Line -> {
                    offsetParameters += listOf(0.0, 1.0)
                    val d = vector(segment.start, segment.end)
                    val length = d.length()
                    require(length.isFinite() && length > toleranceCm) { "قطعه خطی طول معتبر ندارد." }
                    val n = V(side * d.y / length, -side * d.x / length) * allowanceCm
                    listOf(point(segment.start, n), point(segment.end, n))
                }
                is PatternSegment.CubicBezier -> {
                    val remainingOffsetSamples = offsetSampleBudget - totalOffsetSamples
                    require(remainingOffsetSamples >= 2) {
                        "بودجه نمونه‌برداری Offset پیش از پردازش منحنی تمام شده است."
                    }
                    val sampled = PatternLineBoundaryOffset.offsetCubicBoundaryEdge(
                        segment, allowanceCm, area, curveToleranceCm,
                        maxSubdivisionDepth, remainingOffsetSamples
                    )
                    require(sampled.points.size in 2..remainingOffsetSamples)
                    maxDeviation = maxOf(maxDeviation, sampled.maxSampledOffsetDeviationCm)
                    offsetParameters += sampled.parameters
                    sampled.points.also {
                        totalOffsetSamples += it.size
                        require(totalOffsetSamples <= offsetSampleBudget) {
                            "تعداد کل نقاط Offset شده از سقف نمونه‌برداری مرز بیشتر است."
                        }
                        require(it.all(PatternPointCm::isFinite))
                    }
                }
            }
        }.toMutableList()

        // مشتق تحلیلی Offset منحنی در ابتدا و انتها؛ جهت اتصال دیگر از وتر
        // نمونه‌برداری‌شده تخمین زده نمی‌شود. Offset یک منحنی r(t) برابر
        // r(t) + allowance * side * (dy, -dx) / |r'(t)| است.
        fun endpointDirection(segment: PatternSegment, atEnd: Boolean): V {
            if (segment is PatternSegment.Line) {
                val direction = vector(segment.start, segment.end)
                require(direction.length().isFinite() && direction.length() > toleranceCm) {
                    "جهت قطعه خطی در گوشه معتبر نیست."
                }
                return direction
            }
            require(segment is PatternSegment.CubicBezier)
            val offsetDerivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                segment, allowanceCm, side, if (atEnd) 1.0 else 0.0
            )
            val direction = V(offsetDerivative.first, offsetDerivative.second)
            require(direction.length().isFinite() && direction.length() > toleranceCm) {
                "مشتق مسیر Offset منحنی در نقطه اتصال صفر یا نامعتبر است."
            }
            return direction
        }

        // Cubic-cubic joins are explored transactionally. Each branch owns
        // immutable snapshots of paths, parameters and joins; a locally valid
        // intersection is accepted only if the complete boundary validates.
        val candidateEvaluationBudget = 64
        var candidateEvaluations = 0
        var lastCandidateRejection: String? = null

        fun lineOrMixedJoin(
            index: Int,
            paths: List<List<PatternPointCm>>
        ): List<PatternPointCm> {
            val next = (index + 1) % segments.size
            val a = segments[index]
            val b = segments[next]
            val end = paths[index].last()
            val start = paths[next].first()
            val originalVertex = a.end
            val da = endpointDirection(a, atEnd = true)
            val db = endpointDirection(b, atEnd = false)
            val lengthA = da.length()
            val lengthB = db.length()
            require(lengthA.isFinite() && lengthB.isFinite() &&
                lengthA > 0.0 && lengthB > 0.0
            ) { "طول مماس‌های Offset برای اتصال معتبر نیست." }
            // Normalize tangent directions before cross/dot products. Their
            // magnitudes are irrelevant to the intersection angle, and the
            // raw product can overflow or underflow at extreme pattern scales.
            val unitA = V(da.x / lengthA, da.y / lengthA)
            val unitB = V(db.x / lengthB, db.y / lengthB)
            val denominator = unitA.cross(unitB)
            return if (abs(denominator) <= 1e-12) {
                require(unitA.dot(unitB) > 0.0 && end.distanceTo(start) <= toleranceCm) {
                    "مماس‌های موازی در اتصال به هم نمی‌رسند؛ اتصال ایمن ممکن نیست."
                }
                listOf(PatternPointCm(
                    end.x + (start.x - end.x) / 2.0,
                    end.y + (start.y - end.y) / 2.0
                ))
            } else {
                val displacement = vector(end, start)
                require(displacement.x.isFinite() && displacement.y.isFinite()) {
                    "اختلاف مختصات دو سر اتصال از محدوده محاسبات پایدار خارج است."
                }
                val distanceAlongA = displacement.cross(unitB) / denominator
                val intersection = point(end, unitA * distanceAlongA)
                require(intersection.isFinite()) { "تقاطع گوشه Offset معتبر نیست." }
                val turn = denominator
                val convex = turn * side > 0.0
                val exceedsMiterLimit =
                    intersection.distanceTo(originalVertex) > allowanceCm * miterLimit + toleranceCm
                if (!convex) {
                    require(!exceedsMiterLimit) {
                        "گوشه مقعر با miter بیش از حد قابل Offset ایمن نیست."
                    }
                    listOf(intersection)
                } else when (joinStyle) {
                    PatternLineBoundaryOffset.JoinStyle.MITER -> {
                        require(!exceedsMiterLimit) { "اتصال miter از حد مجاز عبور می‌کند." }
                        listOf(intersection)
                    }
                    PatternLineBoundaryOffset.JoinStyle.BEVEL -> listOf(end, start)
                    PatternLineBoundaryOffset.JoinStyle.ROUND ->
                        roundJoin(originalVertex, allowanceCm, side,
                            maxRoundStepDegrees, end, start)
                }
            }
        }

        fun finishBoundary(
            paths: List<List<PatternPointCm>>,
            joins: List<List<PatternPointCm>?>
        ): Result? {
            if (joins.any { it == null }) return null
            val output = ArrayList<PatternPointCm>()
            paths.forEachIndexed { index, path ->
                val join = joins[index]!!
                // A bevel/round join starts at the prior offset endpoint, which
                // is already emitted by this path. A miter join is a replacement
                // vertex: remove the path endpoint and let the intersection
                // connect directly to the next path's interior.
                val beginsAtOffsetEndpoint =
                    join.first().distanceTo(path.last()) <= toleranceCm
                if (beginsAtOffsetEndpoint) {
                    output.addAll(path.drop(1))
                    output.addAll(join.drop(1))
                } else {
                    output.addAll(path.drop(1).dropLast(1))
                    output.addAll(join)
                }
            }
            val compact = output.fold(mutableListOf<PatternPointCm>()) { acc, p ->
                // PatternBoundaryValidation rejects every boundary edge whose
                // length is <= toleranceCm. Use the same threshold here so
                // near-duplicate join vertices are removed before validation.
                if (acc.isEmpty() || acc.last().distanceTo(p) > toleranceCm) acc += p
                acc
            }
            // The first/last join is also a cyclic adjacency. Remove its duplicate
            // representation before checking the closed polygon.
            if (compact.size > 1 &&
                compact.first().distanceTo(compact.last()) <= toleranceCm
            ) {
                compact.removeAt(compact.lastIndex)
            }
            return try {
                require(compact.size >= 3 && compact.all(PatternPointCm::isFinite))
                validateSimple(compact, toleranceCm)
                val resultArea = area(compact)
                require(resultArea.isFinite() && abs(resultArea) > toleranceCm * toleranceCm &&
                    resultArea * area > 0.0) {
                    "مرز Offset شده مساحت معتبر یا جهت اولیه را حفظ نکرده است."
                }
                Result(compact + compact.first(), resultArea, maxDeviation)
            } catch (error: IllegalArgumentException) {
                // A candidate can be locally sound but invalidate the complete
                // polygon. Preserve the rejection cause for a useful final diagnostic.
                lastCandidateRejection = error.message ?: error::class.java.simpleName
                null
            }
        }

        val cubicCubicJoinCount = segments.indices.count { index ->
            segments[index] is PatternSegment.CubicBezier &&
                segments[(index + 1) % segments.size] is PatternSegment.CubicBezier
        }
        require(cubicCubicJoinCount <= candidateEvaluationBudget) {
            "تعداد اتصال‌های منحنی-منحنی از بودجه جست‌وجوی محدود بیشتر است."
        }

        fun searchJoins(
            joinOrder: List<Int>,
            orderPosition: Int,
            initialPaths: List<List<PatternPointCm>>,
            initialParameters: List<List<Double>>,
            initialJoins: List<List<PatternPointCm>?>
        ): Result? {
            // Process joins in cyclic order. Starting at a cubic-cubic join
            // prevents the closing join (last edge -> first edge) from
            // trimming a curve after its other endpoint join was already fixed.
            var position = orderPosition
            var paths = initialPaths
            var parameters = initialParameters
            var joins = initialJoins

            while (position < joinOrder.size) {
                val index = joinOrder[position]
                val next = (index + 1) % segments.size
                val firstSegment = segments[index]
                val secondSegment = segments[next]

                if (firstSegment !is PatternSegment.CubicBezier ||
                    secondSegment !is PatternSegment.CubicBezier
                ) {
                    val nextJoins = joins.toMutableList()
                    nextJoins[index] = try {
                        lineOrMixedJoin(index, paths)
                    } catch (error: IllegalArgumentException) {
                        lastCandidateRejection =
                            "اتصال ${index} به ${next}: ${error.message ?: error::class.java.simpleName}"
                        return null
                    }
                    joins = nextJoins
                    position++
                    continue
                }

                val candidates = try {
                    PatternCubicOffsetJoinSolver.solveCandidates(
                        firstSegment, secondSegment,
                        allowanceCm = allowanceCm,
                        firstSide = side,
                        secondSide = side,
                        initialFirstT = 1.0,
                        initialSecondT = 0.0,
                        toleranceCm = minOf(toleranceCm, 1e-7)
                    )
                } catch (error: IllegalArgumentException) {
                    lastCandidateRejection =
                        "حل کاندید اتصال ${index} به ${next}: ${error.message ?: error::class.java.simpleName}"
                    emptyList()
                }

                val outcome = PatternOffsetCandidateSearch.firstValid(
                    candidates,
                    candidateEvaluationBudget,
                    currentEvaluations = { candidateEvaluations },
                    onEvaluation = { candidateEvaluations++ }
                ) { candidate ->
                    try {
                        require(paths[index].size == parameters[index].size &&
                            paths[next].size == parameters[next].size
                        ) { "هم‌ترازی نقاط نمونه‌برداری‌شده و پارامترهای منحنی از بین رفته است." }
                        val retainedFirst = parameters[index].count { it < candidate.firstT }
                        val retainedSecond = parameters[next].count { it > candidate.secondT }
                        if (retainedFirst < 1 || retainedSecond < 1) return@firstValid null

                        val firstExact = PatternCubicOffsetSampler.offsetPointAt(
                            firstSegment, allowanceCm, side, candidate.firstT
                        )
                        val secondExact = PatternCubicOffsetSampler.offsetPointAt(
                            secondSegment, allowanceCm, side, candidate.secondT
                        )
                        require(firstExact.isFinite() && secondExact.isFinite()) {
                            "نقطه دقیق برش منحنی Offset معتبر نیست."
                        }
                        if (firstExact.distanceTo(secondExact) > toleranceCm) return@firstValid null
                        val sharedJoin = firstExact
                        val firstTrimmed = PatternOffsetPathTrimming.before(
                            paths[index], parameters[index], candidate.firstT, sharedJoin
                        )
                        val secondTrimmed = PatternOffsetPathTrimming.after(
                            paths[next], parameters[next], candidate.secondT, sharedJoin
                        )
                        if (firstTrimmed.first.size < 2 || secondTrimmed.first.size < 2) {
                            return@firstValid null
                        }

                        val nextPaths = paths.toMutableList()
                        val nextParameters = parameters.toMutableList()
                        val nextJoins = joins.toMutableList()
                        nextPaths[index] = firstTrimmed.first
                        nextParameters[index] = firstTrimmed.second
                        nextPaths[next] = secondTrimmed.first
                        nextParameters[next] = secondTrimmed.second
                        nextJoins[index] = listOf(sharedJoin)

                        searchJoins(
                            joinOrder, position + 1,
                            nextPaths, nextParameters, nextJoins
                        )
                    } catch (error: IllegalArgumentException) {
                        // Reject only this candidate branch; continue deterministically.
                        lastCandidateRejection =
                            "کاندید (${candidate.firstT}, ${candidate.secondT}): ${error.message ?: error::class.java.simpleName}"
                        null
                    }
                }
                outcome.value?.let { return it }
                if (outcome.budgetExhausted) return null
                position++
            }
            return finishBoundary(paths, joins)
        }

        val initialJoins = MutableList<List<PatternPointCm>?>(segments.size) { null }
        val firstCubicJoin = segments.indices.firstOrNull { index ->
            segments[index] is PatternSegment.CubicBezier &&
                segments[(index + 1) % segments.size] is PatternSegment.CubicBezier
        } ?: 0
        val joinOrder = segments.indices.map { offset ->
            (firstCubicJoin + offset) % segments.size
        }
        val result = searchJoins(
            joinOrder, 0, offsetPaths.toList(), offsetParameters.toList(), initialJoins
        ) ?: throw IllegalArgumentException(
            if (candidateEvaluations >= candidateEvaluationBudget)
                "اتصال مرز در بودجه جست‌وجوی محدود به $candidateEvaluationBudget کاندید معتبر نشد."
            else "هیچ ترکیب اتصال Offset، مرز ساده و با جهت معتبر تولید نکرد." +
                (lastCandidateRejection?.let { " آخرین علت رد: $it" } ?: "")
        )
        return result
    }

    /** قوس گرد با شعاع واقعی زاپاس و شعاع‌های استخراج‌شده از نقاط انتهایی Offset. */
    private fun roundJoin(
        vertex: PatternPointCm,
        radius: Double,
        orientationSign: Double,
        maxStepDegrees: Double,
        exactStart: PatternPointCm,
        exactEnd: PatternPointCm
    ): List<PatternPointCm> {
        val startVector = vector(vertex, exactStart)
        val endVector = vector(vertex, exactEnd)
        val startRadius = startVector.length()
        val endRadius = endVector.length()
        val radialTolerance = maxOf(1e-8, radius * 1e-6)
        require(abs(startRadius - radius) <= radialTolerance &&
            abs(endRadius - radius) <= radialTolerance) {
            "نقاط اتصال برای قوس گرد روی شعاع زاپاس قرار ندارند."
        }
        val start = kotlin.math.atan2(startVector.y, startVector.x)
        val end = kotlin.math.atan2(endVector.y, endVector.x)
        var sweep = end - start
        if (orientationSign > 0.0) {
            while (sweep <= 0.0) sweep += 2.0 * Math.PI
        } else {
            while (sweep >= 0.0) sweep -= 2.0 * Math.PI
        }
        val steps = maxOf(1, kotlin.math.ceil(
            abs(sweep) / Math.toRadians(maxStepDegrees)
        ).toInt())
        return (0..steps).map { step ->
            when (step) {
                0 -> exactStart
                steps -> exactEnd
                else -> {
                    val angle = start + sweep * step / steps
                    PatternPointCm(
                        vertex.x + radius * kotlin.math.cos(angle),
                        vertex.y + radius * kotlin.math.sin(angle)
                    )
                }
            }
        }
    }

    private fun area(points: List<PatternPointCm>): Double {
        // Translate to a local origin before the shoelace sum. Using absolute
        // coordinates causes catastrophic cancellation for small pieces placed
        // far from (0, 0), even though their geometry is otherwise well-scaled.
        val origin = points.first()
        var twice = 0.0
        var compensation = 0.0
        points.indices.forEach { i ->
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val ax = a.x - origin.x
            val ay = a.y - origin.y
            val bx = b.x - origin.x
            val by = b.y - origin.y
            val term = ax * by - bx * ay
            // Kahan compensated summation limits loss of small edge
            // contributions when a flattened curve contains many samples.
            val corrected = term - compensation
            val next = twice + corrected
            compensation = (next - twice) - corrected
            twice = next
        }
        return twice / 2.0
    }

    private fun validateSimple(points: List<PatternPointCm>, tolerance: Double) =
        PatternBoundaryValidation.validateSimple(points, tolerance)
}
