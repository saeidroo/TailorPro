package ir.tailorpro.app

/**
 * وضعیت حل تماس هندسی دو مسیر در دستگاه مونتاژ.
 * تقاطع خط‌-خط، خط‌-بزیه و بزیه-بزیه را با تفکیک محافظه‌کارانه ابهام حل می‌کند.
 */
enum class PatternWalkingContactStatus {
    NO_CONTACT,
    CROSSING,
    TOUCHING,
    OVERLAPPING,
    MULTIPLE_CONTACTS,
    AMBIGUOUS
}

data class PatternWalkingContact(
    val point: PatternPointCm,
    val firstSegmentIndex: Int,
    val secondSegmentIndex: Int,
    val firstParameter: Double,
    val secondParameter: Double,
    val status: PatternWalkingContactStatus
)

data class PatternWalkingContactResult(
    val status: PatternWalkingContactStatus,
    val contacts: List<PatternWalkingContact>,
    val unsupportedSegmentPairs: Int
)

/**
 * حل‌گر محافظه‌کار تماس مسیر تاج آستین و حلقه بالاتنه.
 *
 * ابتدا هر دو مسیر به دستگاه مونتاژ تبدیل می‌شوند. برخورد خطی با
 * پارامترهای محدود [0,1] محاسبه می‌شود. هم‌پوشانی هم‌خط جداگانه گزارش
 * می‌شود و هیچ‌گاه به یک نقطه تماس ساختگی تقلیل پیدا نمی‌کند.
 * ریشه‌های خط-بزیه با جداسازی بازه‌ها در نقاط بحرانی چندجمله‌ای درجه سه
 * و پالایش دو‌بخشی محاسبه می‌شوند. جفت بزیه-بزیه با تقسیم تطبیقی و پالایش
 * نیوتن حل می‌شود؛ مماس یا ناحیه حل‌نشده محافظه‌کارانه AMBIGUOUS می‌ماند.
 */
object PatternWalkingContactSolver {
    fun solve(
        movingPath: List<PatternSegment>,
        movingTransform: PatternRigidTransform2D,
        fixedPath: List<PatternSegment>,
        fixedTransform: PatternRigidTransform2D,
        toleranceCm: Double = 1e-7
    ): PatternWalkingContactResult {
        require(movingPath.isNotEmpty() && fixedPath.isNotEmpty()) {
            "هر دو مسیر تماس باید حداقل یک قطعه داشته باشند."
        }
        require(toleranceCm.isFinite() && toleranceCm > 0.0) {
            "تلرانس تماس باید محدود و مثبت باشد."
        }
        val contacts = mutableListOf<PatternWalkingContact>()
        var unsupported = 0

        movingPath.forEachIndexed { movingIndex, moving ->
            fixedPath.forEachIndexed { fixedIndex, fixed ->
                val first = transformSegment(moving, movingTransform)
                val second = transformSegment(fixed, fixedTransform)
                when {
                    first is PatternSegment.Line && second is PatternSegment.Line ->
                        contacts += intersectLines(first, second, movingIndex, fixedIndex, toleranceCm)
                    first is PatternSegment.Line && second is PatternSegment.CubicBezier ->
                        contacts += intersectLineCubic(first, second, movingIndex, fixedIndex, toleranceCm)
                    first is PatternSegment.CubicBezier && second is PatternSegment.Line ->
                        contacts += intersectLineCubic(second, first, fixedIndex, movingIndex, toleranceCm)
                            .map { it.copy(
                                firstSegmentIndex = movingIndex,
                                secondSegmentIndex = fixedIndex,
                                firstParameter = it.secondParameter,
                                secondParameter = it.firstParameter
                            ) }
                    first is PatternSegment.CubicBezier && second is PatternSegment.CubicBezier -> {
                        val curveResult = intersectCubics(
                            first, second, movingIndex, fixedIndex, toleranceCm
                        )
                        contacts += curveResult.contacts
                        if (curveResult.ambiguous) unsupported++
                    }
                    else -> unsupported++
                }
            }
        }

        // نزدیکی هندسی به‌تنهایی برای ادغام کافی نیست: دو تماس مجزا
        // ممکن است از تلرانس به هم نزدیک‌تر باشند. هر دو پارامتر مسیر باید
        // نیز یک موقعیت واحد را نشان دهند (همان قطعه یا دو سرِ قطعات مجاور).
        val distinct = mutableListOf<PatternWalkingContact>()
        contacts.sortedWith(compareBy<PatternWalkingContact> { it.point.x }.thenBy { it.point.y })
            .forEach { candidate ->
                val existingIndex = distinct.indexOfFirst { existing ->
                    existing.point.distanceTo(candidate.point) <= toleranceCm &&
                        samePathLocation(
                            existing.firstSegmentIndex, existing.firstParameter,
                            candidate.firstSegmentIndex, candidate.firstParameter
                        ) &&
                        samePathLocation(
                            existing.secondSegmentIndex, existing.secondParameter,
                            candidate.secondSegmentIndex, candidate.secondParameter
                        )
                }
                if (existingIndex < 0) {
                    distinct += candidate
                } else {
                    val existing = distinct[existingIndex]
                    val conservativeStatus = when {
                        existing.status == PatternWalkingContactStatus.AMBIGUOUS ||
                            candidate.status == PatternWalkingContactStatus.AMBIGUOUS ->
                            PatternWalkingContactStatus.AMBIGUOUS
                        existing.status == PatternWalkingContactStatus.OVERLAPPING ||
                            candidate.status == PatternWalkingContactStatus.OVERLAPPING ->
                            PatternWalkingContactStatus.OVERLAPPING
                        existing.status == PatternWalkingContactStatus.TOUCHING ||
                            candidate.status == PatternWalkingContactStatus.TOUCHING ->
                            PatternWalkingContactStatus.TOUCHING
                        else -> PatternWalkingContactStatus.CROSSING
                    }
                    distinct[existingIndex] = existing.copy(status = conservativeStatus)
                }
            }
        val status = when {
            unsupported > 0 || distinct.any { it.status == PatternWalkingContactStatus.AMBIGUOUS } ->
                PatternWalkingContactStatus.AMBIGUOUS
            distinct.any { it.status == PatternWalkingContactStatus.OVERLAPPING } ->
                PatternWalkingContactStatus.OVERLAPPING
            distinct.size > 1 -> PatternWalkingContactStatus.MULTIPLE_CONTACTS
            distinct.singleOrNull()?.status == PatternWalkingContactStatus.CROSSING ->
                PatternWalkingContactStatus.CROSSING
            distinct.isNotEmpty() -> PatternWalkingContactStatus.TOUCHING
            else -> PatternWalkingContactStatus.NO_CONTACT
        }
        return PatternWalkingContactResult(status, distinct, unsupported)
    }

    private fun samePathLocation(
        firstSegmentIndex: Int,
        firstParameter: Double,
        secondSegmentIndex: Int,
        secondParameter: Double
    ): Boolean {
        val parameterTolerance = 1e-8
        if (firstSegmentIndex == secondSegmentIndex) {
            return kotlin.math.abs(firstParameter - secondParameter) <= parameterTolerance
        }
        return when {
            secondSegmentIndex == firstSegmentIndex + 1 ->
                firstParameter >= 1.0 - parameterTolerance &&
                    secondParameter <= parameterTolerance
            firstSegmentIndex == secondSegmentIndex + 1 ->
                secondParameter >= 1.0 - parameterTolerance &&
                    firstParameter <= parameterTolerance
            else -> false
        }
    }

    private data class CubicContactSearchResult(
        val contacts: List<PatternWalkingContact>,
        val ambiguous: Boolean
    )

    private data class CubicSearchNode(
        val curve: PatternSegment.CubicBezier,
        val startParameter: Double,
        val endParameter: Double
    )

    /**
     * تقاطع دو بزیه با تقسیم تطبیقی جعبه‌های محدب کنترل.
     * جعبه‌های جدا نبود تماس را اثبات می‌کنند؛ ناحیه حل‌نشده هرگز
     * به‌عنوان نبود تماس یا یک نقطه قطعی گزارش نمی‌شود.
     */
    private fun intersectCubics(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        firstIndex: Int,
        secondIndex: Int,
        tolerance: Double
    ): CubicContactSearchResult {
        intersectCubicsWithSharedMonotoneX(first, second, firstIndex, secondIndex, tolerance)
            ?.let { return it }

        // بزیه‌ای که کنترل‌هایش دقیقاً در یک‌سوم و دوسوم وتر باشند،
        // همان خط با پارامتردهی یکنواخت است. در این حالت حل خط-بزیه
        // ریشه مماسی را با نقاط بحرانی چندجمله‌ای درجه سه دقیق‌تر می‌یابد.
        val firstLine = asLinearlyParameterizedLine(first, tolerance)
        if (firstLine != null) {
            val found = intersectLineCubic(
                firstLine, second, firstIndex, secondIndex, tolerance
            )
            return CubicContactSearchResult(
                found,
                found.any { it.status == PatternWalkingContactStatus.AMBIGUOUS }
            )
        }
        val secondLine = asLinearlyParameterizedLine(second, tolerance)
        if (secondLine != null) {
            val found = intersectLineCubic(
                secondLine, first, secondIndex, firstIndex, tolerance
            ).map { contact ->
                contact.copy(
                    firstSegmentIndex = firstIndex,
                    secondSegmentIndex = secondIndex,
                    firstParameter = contact.secondParameter,
                    secondParameter = contact.firstParameter
                )
            }
            return CubicContactSearchResult(
                found,
                found.any { it.status == PatternWalkingContactStatus.AMBIGUOUS }
            )
        }

        val contacts = mutableListOf<PatternWalkingContact>()
        val spatialLimit = maxOf(tolerance * 4.0, 1e-9)
        var visited = 0
        var ambiguous = false
        var searchBudgetExceeded = false

        fun search(a: CubicSearchNode, b: CubicSearchNode, depth: Int) {
            // ابهام یک برگ فقط نتیجه همان جفت منحنی را نامطمئن می‌کند؛
            // شاخه‌های مستقل باید بررسی شوند تا تماس‌های قطعی دیگر از دست نروند.
            // فقط عبور از سقف محاسبات اجازه توقف زودهنگام کل جست‌وجو را می‌دهد.
            if (searchBudgetExceeded) return
            visited++
            if (visited > MAX_CUBIC_PAIR_SEARCH_NODES) {
                ambiguous = true
                searchBudgetExceeded = true
                return
            }
            if (!cubicBoundsOverlap(a.curve, b.curve, tolerance)) return

            val aSize = cubicBoundsDiagonal(a.curve)
            val bSize = cubicBoundsDiagonal(b.curve)
            if (aSize <= spatialLimit && bSize <= spatialLimit) {
                // اگر دو سرِ اصلی منحنی در همین برگ به هم رسیده باشند،
                // تماس را مستقیم ثبت می‌کنیم؛ ژاکوبین نیوتن در مماس‌های
                // هم‌جهتِ endpoint ممکن است تکین باشد، با وجود تماس قطعی.
                val endpointPairs = listOf(
                    a.startParameter to b.startParameter,
                    a.startParameter to b.endParameter,
                    a.endParameter to b.startParameter,
                    a.endParameter to b.endParameter
                )
                val exactEndpoint = endpointPairs.firstNotNullOfOrNull { (t, u) ->
                    val isOriginalEndpoint =
                        (t == 0.0 || t == 1.0) && (u == 0.0 || u == 1.0)
                    if (!isOriginalEndpoint) null else {
                        val p = cubicPoint(first, t)
                        val q = cubicPoint(second, u)
                        if (p.distanceTo(q) <= tolerance) {
                            Triple(t, u, PatternPointCm((p.x + q.x) / 2.0, (p.y + q.y) / 2.0))
                        } else null
                    }
                }
                val refined = exactEndpoint ?: (
                    refineCubicContact(
                        first, second,
                        (a.startParameter + a.endParameter) / 2.0,
                        (b.startParameter + b.endParameter) / 2.0,
                        a.startParameter, a.endParameter,
                        b.startParameter, b.endParameter,
                        tolerance
                    ) ?: refineCubicTangency(
                        first, second,
                        a.startParameter, a.endParameter,
                        b.startParameter, b.endParameter,
                        tolerance
                    )
                )
                if (refined == null) {
                    ambiguous = true
                } else {
                    val (t, u, point) = refined
                    val endpoint = t <= 1e-8 || t >= 1.0 - 1e-8 ||
                        u <= 1e-8 || u >= 1.0 - 1e-8
                    val tangentA = cubicDerivative(first, t)
                    val tangentB = cubicDerivative(second, u)
                    val speedProduct = kotlin.math.hypot(tangentA.x, tangentA.y) *
                        kotlin.math.hypot(tangentB.x, tangentB.y)
                    val transverse = speedProduct > 0.0 &&
                        kotlin.math.abs(cross(
                            tangentA.x, tangentA.y, tangentB.x, tangentB.y
                        )) > speedProduct * 1e-8
                    contacts += PatternWalkingContact(
                        point, firstIndex, secondIndex, t, u,
                        if (endpoint || !transverse) PatternWalkingContactStatus.TOUCHING
                        else PatternWalkingContactStatus.CROSSING
                    )
                }
                return
            }
            if (depth >= MAX_CUBIC_PAIR_SUBDIVISION_DEPTH) {
                ambiguous = true
                return
            }

            if (aSize >= bSize) {
                val halves = splitCubic(a.curve)
                val middle = (a.startParameter + a.endParameter) / 2.0
                search(
                    CubicSearchNode(halves.first, a.startParameter, middle), b, depth + 1
                )
                search(
                    CubicSearchNode(halves.second, middle, a.endParameter), b, depth + 1
                )
            } else {
                val halves = splitCubic(b.curve)
                val middle = (b.startParameter + b.endParameter) / 2.0
                search(
                    a, CubicSearchNode(halves.first, b.startParameter, middle), depth + 1
                )
                search(
                    a, CubicSearchNode(halves.second, middle, b.endParameter), depth + 1
                )
            }
        }

        search(CubicSearchNode(first, 0.0, 1.0), CubicSearchNode(second, 0.0, 1.0), 0)
        return CubicContactSearchResult(contacts, ambiguous)
    }

    /**
     * When both curves share the same strictly-monotone x parameterization,
     * their intersections are exactly the roots of the cubic difference in y.
     * Isolating roots at derivative extrema finds multiple crossings and
     * tangencies without a Cartesian subdivision tree. A near-zero but
     * non-exact stationary value remains AMBIGUOUS rather than being promoted
     * to a fabricated contact.
     */
    private fun intersectCubicsWithSharedMonotoneX(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        firstIndex: Int,
        secondIndex: Int,
        tolerance: Double
    ): CubicContactSearchResult? {
        val firstXs = listOf(first.start.x, first.control1.x, first.control2.x, first.end.x)
        val secondXs = listOf(second.start.x, second.control1.x, second.control2.x, second.end.x)
        val coordinateScale = (firstXs + secondXs).maxOf { kotlin.math.abs(it) }
            .coerceAtLeast(Double.MIN_VALUE)
        val xTolerance = 64.0 * Math.ulp(coordinateScale)
        if (firstXs.zip(secondXs).any { (a, b) -> kotlin.math.abs(a - b) > xTolerance }) {
            return null
        }
        if (firstXs.zipWithNext().any { (a, b) -> b <= a } ||
            secondXs.zipWithNext().any { (a, b) -> b <= a }) return null

        val differences = listOf(
            first.start.y - second.start.y,
            first.control1.y - second.control1.y,
            first.control2.y - second.control2.y,
            first.end.y - second.end.y
        )
        if (differences.any { !it.isFinite() }) {
            return CubicContactSearchResult(emptyList(), ambiguous = true)
        }
        val coefficientScale = differences.maxOf { kotlin.math.abs(it) }
        if (coefficientScale == 0.0) {
            // The two parameterized curves coincide over an interval.
            return CubicContactSearchResult(emptyList(), ambiguous = true)
        }
        val d = differences[0] / coefficientScale
        val c = 3.0 * (differences[1] - differences[0]) / coefficientScale
        val b = 3.0 * (differences[2] - 2.0 * differences[1] + differences[0]) /
            coefficientScale
        val a = (differences[3] - 3.0 * differences[2] +
            3.0 * differences[1] - differences[0]) / coefficientScale
        if (listOf(a, b, c, d).any { !it.isFinite() }) {
            return CubicContactSearchResult(emptyList(), ambiguous = true)
        }
        fun value(t: Double) = ((a * t + b) * t + c) * t + d
        fun slope(t: Double) = (3.0 * a * t + 2.0 * b) * t + c

        val critical = mutableListOf<Double>()
        val qa = 3.0 * a
        val qb = 2.0 * b
        val qc = c
        val quadraticScale = maxOf(kotlin.math.abs(qa), kotlin.math.abs(qb), kotlin.math.abs(qc))
        if (quadraticScale > 0.0) {
            val A = qa / quadraticScale
            val B = qb / quadraticScale
            val C = qc / quadraticScale
            if (kotlin.math.abs(A) <= 64.0 * Math.ulp(1.0)) {
                if (kotlin.math.abs(B) > 64.0 * Math.ulp(1.0)) {
                    val root = -C / B
                    if (root > 0.0 && root < 1.0) critical += root
                }
            } else {
                val discriminant = B * B - 4.0 * A * C
                if (!discriminant.isFinite()) {
                    return CubicContactSearchResult(emptyList(), ambiguous = true)
                }
                if (discriminant >= 0.0) {
                    val sqrt = kotlin.math.sqrt(discriminant)
                    val q = -0.5 * (B + Math.copySign(sqrt, B))
                    val roots = if (q == 0.0) listOf(-B / (2.0 * A))
                        else listOf(q / A, C / q)
                    roots.filter { it.isFinite() && it > 0.0 && it < 1.0 }
                        .forEach(critical::add)
                } else if (-discriminant <= 64.0 * Math.ulp(1.0)) {
                    return CubicContactSearchResult(emptyList(), ambiguous = true)
                }
            }
        }
        val divisions = (listOf(0.0) + critical.distinct().sorted() + 1.0)
        val rootValues = mutableListOf<Pair<Double, Boolean>>()
        var ambiguous = false
        val geometryScale = (firstXs + secondXs +
            listOf(first.start.y, first.control1.y, first.control2.y, first.end.y,
                second.start.y, second.control1.y, second.control2.y, second.end.y)
        ).maxOf { kotlin.math.abs(it) }.coerceAtLeast(Double.MIN_VALUE)
        val arithmeticDistanceBound = 64.0 * Math.ulp(geometryScale)
        val normalizedResidualTolerance = maxOf(
            128.0 * Math.ulp(1.0),
            tolerance / coefficientScale
        )
        divisions.forEach { t ->
            val residual = value(t)
            if (!residual.isFinite()) {
                ambiguous = true
            } else if (kotlin.math.abs(residual) <= normalizedResidualTolerance) {
                val isStationary = critical.any {
                    kotlin.math.abs(it - t) <= 64.0 * Math.ulp(1.0)
                }
                if (isStationary) {
                    // Coefficient expansion may leave a one-ULP residual even
                    // for an exactly symmetric tangent. Certify the geometric
                    // point directly at the stationary parameter; a merely
                    // tolerance-close near miss remains ambiguous.
                    val firstPoint = cubicPoint(first, t)
                    val secondPoint = cubicPoint(second, t)
                    if (firstPoint.isFinite() && secondPoint.isFinite() &&
                        firstPoint.distanceTo(secondPoint) <= arithmeticDistanceBound
                    ) {
                        rootValues += t to true
                    } else {
                        ambiguous = true
                    }
                } else if (residual == 0.0) {
                    rootValues += t to (t <= 0.0 || t >= 1.0)
                } else if (t > 0.0 && t < 1.0) {
                    // A nonzero non-stationary near-root is not isolated by
                    // this interval test; preserve uncertainty.
                    ambiguous = true
                } else {
                    val endpointDistance = kotlin.math.abs(residual) * coefficientScale
                    if (endpointDistance <= tolerance) ambiguous = true
                }
            }
        }
        divisions.zipWithNext().forEach { (lo, hi) ->
            var left = lo
            var right = hi
            var fLeft = value(left)
            val fRight = value(right)
            if (!fLeft.isFinite() || !fRight.isFinite()) {
                ambiguous = true
            } else if ((fLeft < 0.0 && fRight > 0.0) ||
                (fLeft > 0.0 && fRight < 0.0)
            ) {
                repeat(96) {
                    val middle = left * 0.5 + right * 0.5
                    val fMiddle = value(middle)
                    if (!fMiddle.isFinite()) {
                        ambiguous = true
                    } else if (fMiddle == 0.0) {
                        left = middle
                        right = middle
                    } else if ((fLeft < 0.0 && fMiddle > 0.0) ||
                        (fLeft > 0.0 && fMiddle < 0.0)
                    ) {
                        right = middle
                    } else {
                        left = middle
                        fLeft = fMiddle
                    }
                }
                rootValues += ((left + right) * 0.5) to false
            }
        }
        val sortedRoots = rootValues.sortedBy { it.first }
        val uniqueRoots = mutableListOf<Pair<Double, Boolean>>()
        sortedRoots.forEach { candidate ->
            val previous = uniqueRoots.lastOrNull()
            if (previous == null ||
                kotlin.math.abs(candidate.first - previous.first) >
                    64.0 * maxOf(Math.ulp(candidate.first), Math.ulp(previous.first))
            ) uniqueRoots += candidate
            else if (candidate.second) {
                uniqueRoots[uniqueRoots.lastIndex] = previous.first to true
            }
        }
        val contacts = uniqueRoots.mapNotNull { (t, tangent) ->
            val p = cubicPoint(first, t)
            val q = cubicPoint(second, t)
            if (!p.isFinite() || !q.isFinite() || p.distanceTo(q) > tolerance) {
                ambiguous = true
                return@mapNotNull null
            }
            PatternWalkingContact(
                PatternPointCm((p.x + q.x) / 2.0, (p.y + q.y) / 2.0),
                firstIndex, secondIndex, t, t,
                if (tangent || t <= 1e-8 || t >= 1.0 - 1e-8)
                    PatternWalkingContactStatus.TOUCHING
                else PatternWalkingContactStatus.CROSSING
            )
        }
        // A mixed tangential/transverse pair is reported conservatively as
        // ambiguous while preserving every isolated transverse contact.
        if (contacts.any { it.status == PatternWalkingContactStatus.TOUCHING } &&
            contacts.any { it.status == PatternWalkingContactStatus.CROSSING }
        ) ambiguous = true
        return CubicContactSearchResult(contacts, ambiguous)
    }

    private fun asLinearlyParameterizedLine(
        curve: PatternSegment.CubicBezier,
        tolerance: Double
    ): PatternSegment.Line? {
        val dx = curve.end.x - curve.start.x
        val dy = curve.end.y - curve.start.y
        val length = kotlin.math.hypot(dx, dy)
        if (length <= tolerance) return null
        val oneThird = PatternPointCm(
            curve.start.x + dx / 3.0,
            curve.start.y + dy / 3.0
        )
        val twoThirds = PatternPointCm(
            curve.start.x + 2.0 * dx / 3.0,
            curve.start.y + 2.0 * dy / 3.0
        )
        val coordinateScale = maxOf(
            1.0,
            kotlin.math.abs(curve.start.x), kotlin.math.abs(curve.start.y),
            kotlin.math.abs(curve.control1.x), kotlin.math.abs(curve.control1.y),
            kotlin.math.abs(curve.control2.x), kotlin.math.abs(curve.control2.y),
            kotlin.math.abs(curve.end.x), kotlin.math.abs(curve.end.y)
        )
        val controlTolerance = maxOf(length * 1e-12, 64.0 * Math.ulp(coordinateScale))
        if (curve.control1.distanceTo(oneThird) > controlTolerance ||
            curve.control2.distanceTo(twoThirds) > controlTolerance
        ) return null
        return PatternSegment.Line(curve.start, curve.end)
    }

    private fun refineCubicContact(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        initialT: Double,
        initialU: Double,
        minT: Double,
        maxT: Double,
        minU: Double,
        maxU: Double,
        tolerance: Double
    ): Triple<Double, Double, PatternPointCm>? {
        var t = initialT
        var u = initialU
        repeat(20) {
            val p = cubicPoint(first, t)
            val q = cubicPoint(second, u)
            val dx = p.x - q.x
            val dy = p.y - q.y
            if (kotlin.math.hypot(dx, dy) <= tolerance) {
                return Triple(
                    t, u,
                    PatternPointCm((p.x + q.x) / 2.0, (p.y + q.y) / 2.0)
                )
            }
            val a = cubicDerivative(first, t)
            val b = cubicDerivative(second, u)
            val determinant = cross(a.x, a.y, b.x, b.y)
            val scale = kotlin.math.hypot(a.x, a.y) * kotlin.math.hypot(b.x, b.y)
            if (scale == 0.0 || kotlin.math.abs(determinant) <= scale * 1e-12) {
                return null
            }
            // حل دستگاه ژاکوبین برای F(t,u)=P(t)-Q(u)=0:
            // A*dt - B*du = -F؛ هر دو صورت کسر علامت منفی دارند.
            val deltaT = -cross(dx, dy, b.x, b.y) / determinant
            val deltaU = -cross(dx, dy, a.x, a.y) / determinant
            val nextT = t + deltaT
            val nextU = u + deltaU
            // ریشه‌ای که دقیقاً روی مرز دو زیر‌بازه است ممکن است به‌علت
            // گردکردن IEEE-754 چند ULP بیرون بازه دیده شود. فقط همین
            // خطای بسیار کوچک مجاز به اصلاح است؛ گام واقعیِ خارج از بازه
            // همچنان رد می‌شود تا نیوتن از شاخه‌ای دیگر ریشه نگیرد.
            val boundedT = clampWithinParameterRoundoff(nextT, minT, maxT) ?: return null
            val boundedU = clampWithinParameterRoundoff(nextU, minU, maxU) ?: return null
            t = boundedT
            u = boundedU
        }
        val p = cubicPoint(first, t)
        val q = cubicPoint(second, u)
        if (p.distanceTo(q) > tolerance) return null
        return Triple(t, u, PatternPointCm((p.x + q.x) / 2.0, (p.y + q.y) / 2.0))
    }

    /**
     * پالایش جایگزین برای تماس مماسی که ژاکوبین تقاطع در آن تکین است.
     * در برگ کوچک، کمینه فاصله روی مستطیل پارامترها با جست‌وجوی
     * یک‌بعدی متناوب پیدا می‌شود؛ سپس فاصله و موازی‌بودن مماس‌ها
     * مستقل از خود کمینه بررسی می‌شود.
     */
    private fun refineCubicTangency(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        minT: Double,
        maxT: Double,
        minU: Double,
        maxU: Double,
        tolerance: Double
    ): Triple<Double, Double, PatternPointCm>? {
        if (maxT <= minT || maxU <= minU) return null
        var t = (minT + maxT) / 2.0
        var u = (minU + maxU) / 2.0

        repeat(12) {
            u = minimizeParameter(minU, maxU) { candidate ->
                cubicPoint(first, t).distanceTo(cubicPoint(second, candidate))
            }
            t = minimizeParameter(minT, maxT) { candidate ->
                cubicPoint(first, candidate).distanceTo(cubicPoint(second, u))
            }
        }

        val p = cubicPoint(first, t)
        val q = cubicPoint(second, u)
        val distance = p.distanceTo(q)
        if (!distance.isFinite() || distance > tolerance) return null

        val tangentA = cubicDerivative(first, t)
        val tangentB = cubicDerivative(second, u)
        val speedA = kotlin.math.hypot(tangentA.x, tangentA.y)
        val speedB = kotlin.math.hypot(tangentB.x, tangentB.y)
        if (speedA <= 1e-14 || speedB <= 1e-14) return null

        val parallelError = kotlin.math.abs(
            cross(tangentA.x, tangentA.y, tangentB.x, tangentB.y)
        ) / (speedA * speedB)
        if (!parallelError.isFinite() || parallelError > 1e-6) return null

        // کمینه می‌تواند دقیقاً روی مرز زیرتقسیم قرار گیرد؛
        // ادغام نهایی بر اساس هر دو پارامتر مسیر، تکرار برگ همسایه را حذف می‌کند.
        return Triple(
            t, u,
            PatternPointCm((p.x + q.x) / 2.0, (p.y + q.y) / 2.0)
        )
    }

    private fun minimizeParameter(
        minimum: Double,
        maximum: Double,
        objective: (Double) -> Double
    ): Double {
        val ratio = (kotlin.math.sqrt(5.0) - 1.0) / 2.0
        var low = minimum
        var high = maximum
        var left = high - ratio * (high - low)
        var right = low + ratio * (high - low)
        var leftValue = objective(left)
        var rightValue = objective(right)
        repeat(48) {
            if (leftValue <= rightValue) {
                high = right
                right = left
                rightValue = leftValue
                left = high - ratio * (high - low)
                leftValue = objective(left)
            } else {
                low = left
                left = right
                leftValue = rightValue
                right = low + ratio * (high - low)
                rightValue = objective(right)
            }
        }
        return (low + high) / 2.0
    }

    private fun clampWithinParameterRoundoff(
        value: Double,
        minimum: Double,
        maximum: Double
    ): Double? {
        if (!value.isFinite()) return null
        val roundoffWindow = 64.0 * Math.ulp(1.0)
        if (value < minimum - roundoffWindow || value > maximum + roundoffWindow) {
            return null
        }
        return value.coerceIn(minimum, maximum)
    }

    private fun cubicDerivative(
        curve: PatternSegment.CubicBezier,
        t: Double
    ): PatternPointCm {
        val oneMinus = 1.0 - t
        return PatternPointCm(
            3.0 * oneMinus * oneMinus * (curve.control1.x - curve.start.x) +
                6.0 * oneMinus * t * (curve.control2.x - curve.control1.x) +
                3.0 * t * t * (curve.end.x - curve.control2.x),
            3.0 * oneMinus * oneMinus * (curve.control1.y - curve.start.y) +
                6.0 * oneMinus * t * (curve.control2.y - curve.control1.y) +
                3.0 * t * t * (curve.end.y - curve.control2.y)
        )
    }

    private fun splitCubic(
        curve: PatternSegment.CubicBezier
    ): Pair<PatternSegment.CubicBezier, PatternSegment.CubicBezier> {
        fun midpoint(a: PatternPointCm, b: PatternPointCm) =
            PatternPointCm((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
        val p01 = midpoint(curve.start, curve.control1)
        val p12 = midpoint(curve.control1, curve.control2)
        val p23 = midpoint(curve.control2, curve.end)
        val p012 = midpoint(p01, p12)
        val p123 = midpoint(p12, p23)
        val center = midpoint(p012, p123)
        return PatternSegment.CubicBezier(curve.start, p01, p012, center) to
            PatternSegment.CubicBezier(center, p123, p23, curve.end)
    }

    private fun cubicBoundsDiagonal(curve: PatternSegment.CubicBezier): Double {
        val points = listOf(curve.start, curve.control1, curve.control2, curve.end)
        val width = points.maxOf { it.x } - points.minOf { it.x }
        val height = points.maxOf { it.y } - points.minOf { it.y }
        return kotlin.math.hypot(width, height)
    }

    private const val MAX_CUBIC_PAIR_SEARCH_NODES = 50_000
    private const val MAX_CUBIC_PAIR_SUBDIVISION_DEPTH = 64

    private fun cubicBoundsOverlap(
        first: PatternSegment.CubicBezier,
        second: PatternSegment.CubicBezier,
        tolerance: Double
    ): Boolean {
        fun bounds(curve: PatternSegment.CubicBezier): DoubleArray {
            val points = listOf(curve.start, curve.control1, curve.control2, curve.end)
            return doubleArrayOf(
                points.minOf { it.x }, points.maxOf { it.x },
                points.minOf { it.y }, points.maxOf { it.y }
            )
        }
        val a = bounds(first)
        val b = bounds(second)
        return a[1] + tolerance >= b[0] && b[1] + tolerance >= a[0] &&
            a[3] + tolerance >= b[2] && b[3] + tolerance >= a[2]
    }

    private fun transformSegment(
        segment: PatternSegment,
        transform: PatternRigidTransform2D
    ): PatternSegment = when (segment) {
        is PatternSegment.Line -> PatternSegment.Line(
            transform.transformPoint(segment.start),
            transform.transformPoint(segment.end)
        )
        is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
            transform.transformPoint(segment.start),
            transform.transformPoint(segment.control1),
            transform.transformPoint(segment.control2),
            transform.transformPoint(segment.end)
        )
    }

    /**
     * تقاطع خط محدود با بزیه مکعبی. معادله فاصله علامت‌دار منحنی از خط
     * یک چندجمله‌ای درجه سه است. نقاط بحرانی آن بازه را به بازه‌های
     * یکنواخت تقسیم می‌کنند؛ ریشه‌های مماسی در خود نقاط بحرانی نیز بررسی می‌شوند.
     */
    private fun intersectLineCubic(
        line: PatternSegment.Line,
        cubic: PatternSegment.CubicBezier,
        lineIndex: Int,
        cubicIndex: Int,
        tolerance: Double
    ): List<PatternWalkingContact> {
        val dx = line.end.x - line.start.x
        val dy = line.end.y - line.start.y
        val lineLength = kotlin.math.hypot(dx, dy)
        require(lineLength > tolerance) { "قطعه خطی با طول صفر برای حل تماس معتبر نیست." }

        fun signedDistance(point: PatternPointCm): Double =
            dx * (point.y - line.start.y) - dy * (point.x - line.start.x)

        val values = listOf(
            signedDistance(cubic.start),
            signedDistance(cubic.control1),
            signedDistance(cubic.control2),
            signedDistance(cubic.end)
        )
        val valueTolerance = tolerance * lineLength
        if (values.all { kotlin.math.abs(it) <= valueTolerance }) {
            // منحنی روی خط قرار دارد یا در تلرانس عددی از آن قابل تفکیک نیست.
            val representative = cubicPoint(cubic, 0.5)
            val lineParameter = (
                (representative.x - line.start.x) * dx +
                    (representative.y - line.start.y) * dy
                ) / (lineLength * lineLength)
            return listOf(PatternWalkingContact(
                representative, lineIndex, cubicIndex, lineParameter.coerceIn(0.0, 1.0),
                0.5, PatternWalkingContactStatus.AMBIGUOUS
            ))
        }

        val d = values[0]
        val c = 3.0 * (values[1] - values[0])
        val b = 3.0 * (values[2] - 2.0 * values[1] + values[0])
        val a = values[3] - 3.0 * values[2] + 3.0 * values[1] - values[0]
        fun polynomial(t: Double) = ((a * t + b) * t + c) * t + d
        fun derivative(t: Double) = (3.0 * a * t + 2.0 * b) * t + c

        val breaks = mutableListOf(0.0, 1.0)
        val qa = 3.0 * a
        val qb = 2.0 * b
        val qc = c
        if (kotlin.math.abs(qa) <= 1e-15 * maxOf(1.0, kotlin.math.abs(qb), kotlin.math.abs(qc))) {
            if (kotlin.math.abs(qb) > 1e-15 * maxOf(1.0, kotlin.math.abs(qc))) {
                val root = -qc / qb
                if (root > 0.0 && root < 1.0) breaks += root
            }
        } else {
            val discriminant = qb * qb - 4.0 * qa * qc
            if (discriminant >= 0.0) {
                val sqrt = kotlin.math.sqrt(discriminant)
                val q = -0.5 * (qb + kotlin.math.sign(qb).let { if (it == 0.0) 1.0 else it } * sqrt)
                val r1 = q / qa
                val r2 = if (q == 0.0) -qb / (2.0 * qa) else qc / q
                if (r1 > 0.0 && r1 < 1.0) breaks += r1
                if (r2 > 0.0 && r2 < 1.0) breaks += r2
            }
        }
        val ordered = breaks.distinct().sorted()
        val roots = mutableListOf<Double>()
        ordered.forEach { t ->
            if (kotlin.math.abs(polynomial(t)) <= valueTolerance) roots += t
        }
        ordered.zipWithNext().forEach { (start, end) ->
            var low = start
            var high = end
            var fLow = polynomial(low)
            val fHigh = polynomial(high)
            if (fLow == 0.0 || fHigh == 0.0 || fLow * fHigh > 0.0) return@forEach
            repeat(80) {
                val middle = (low + high) / 2.0
                val fMiddle = polynomial(middle)
                if (kotlin.math.abs(fMiddle) <= valueTolerance * 0.01) {
                    low = middle
                    high = middle
                } else if ((fLow < 0.0) == (fMiddle < 0.0)) {
                    low = middle
                    fLow = fMiddle
                } else {
                    high = middle
                }
            }
            roots += (low + high) / 2.0
        }

        val uniqueRoots = roots.sorted().fold(mutableListOf<Double>()) { acc, root ->
            val previous = acc.lastOrNull()
            val ulpWindow = if (previous == null) 0.0 else
                64.0 * maxOf(Math.ulp(previous), Math.ulp(root))
            if (previous == null || kotlin.math.abs(root - previous) > ulpWindow) acc += root
            acc
        }
        return uniqueRoots.mapNotNull { t ->
            val boundedT = t.coerceIn(0.0, 1.0)
            val point = cubicPoint(cubic, boundedT)
            val u = ((point.x - line.start.x) * dx + (point.y - line.start.y) * dy) /
                (lineLength * lineLength)
            val parameterTolerance = tolerance / lineLength
            if (u < -parameterTolerance || u > 1.0 + parameterTolerance) return@mapNotNull null
            val boundedU = u.coerceIn(0.0, 1.0)
            val endpoint = boundedT <= 1e-8 || boundedT >= 1.0 - 1e-8 ||
                boundedU <= parameterTolerance || boundedU >= 1.0 - parameterTolerance
            val tangent = kotlin.math.abs(derivative(boundedT)) <= valueTolerance * 1e-5
            PatternWalkingContact(
                point, lineIndex, cubicIndex, boundedU, boundedT,
                if (endpoint || tangent) PatternWalkingContactStatus.TOUCHING
                else PatternWalkingContactStatus.CROSSING
            )
        }
    }

    private fun cubicPoint(cubic: PatternSegment.CubicBezier, t: Double): PatternPointCm {
        val oneMinus = 1.0 - t
        val a = oneMinus * oneMinus * oneMinus
        val b = 3.0 * oneMinus * oneMinus * t
        val c = 3.0 * oneMinus * t * t
        val d = t * t * t
        return PatternPointCm(
            a * cubic.start.x + b * cubic.control1.x + c * cubic.control2.x + d * cubic.end.x,
            a * cubic.start.y + b * cubic.control1.y + c * cubic.control2.y + d * cubic.end.y
        )
    }

    private fun intersectLines(
        first: PatternSegment.Line,
        second: PatternSegment.Line,
        firstIndex: Int,
        secondIndex: Int,
        tolerance: Double
    ): List<PatternWalkingContact> {
        val px = first.start.x
        val py = first.start.y
        val rx = first.end.x - px
        val ry = first.end.y - py
        val qx = second.start.x
        val qy = second.start.y
        val sx = second.end.x - qx
        val sy = second.end.y - qy
        val rLength = kotlin.math.hypot(rx, ry)
        val sLength = kotlin.math.hypot(sx, sy)
        require(rLength > tolerance && sLength > tolerance) {
            "قطعه خطی با طول صفر برای حل تماس معتبر نیست."
        }
        val qpx = qx - px
        val qpy = qy - py
        val crossRS = cross(rx, ry, sx, sy)
        val crossQPR = cross(qpx, qpy, rx, ry)
        val parallelLimit = tolerance * (rLength + sLength)

        if (kotlin.math.abs(crossRS) <= parallelLimit) {
            if (kotlin.math.abs(crossQPR) > tolerance * rLength) return emptyList()
            val rr = rx * rx + ry * ry
            val t0 = (qpx * rx + qpy * ry) / rr
            val t1 = t0 + (sx * rx + sy * ry) / rr
            val low = maxOf(0.0, minOf(t0, t1))
            val high = minOf(1.0, maxOf(t0, t1))
            val parameterTolerance = tolerance / rLength
            if (high < low - parameterTolerance) return emptyList()
            if (high - low <= parameterTolerance) {
                val t = ((low + high) / 2.0).coerceIn(0.0, 1.0)
                val point = PatternPointCm(px + t * rx, py + t * ry)
                val u = parameterOnLine(point, second)
                return listOf(PatternWalkingContact(
                    point, firstIndex, secondIndex, t, u,
                    PatternWalkingContactStatus.TOUCHING
                ))
            }
            val midpoint = (low + high) / 2.0
            val point = PatternPointCm(px + midpoint * rx, py + midpoint * ry)
            return listOf(PatternWalkingContact(
                point, firstIndex, secondIndex, midpoint, parameterOnLine(point, second),
                PatternWalkingContactStatus.OVERLAPPING
            ))
        }

        val t = cross(qpx, qpy, sx, sy) / crossRS
        val u = cross(qpx, qpy, rx, ry) / crossRS
        val tTolerance = tolerance / rLength
        val uTolerance = tolerance / sLength
        if (t < -tTolerance || t > 1.0 + tTolerance ||
            u < -uTolerance || u > 1.0 + uTolerance
        ) return emptyList()

        val boundedT = t.coerceIn(0.0, 1.0)
        val boundedU = u.coerceIn(0.0, 1.0)
        val point = PatternPointCm(px + boundedT * rx, py + boundedT * ry)
        val endpoint = boundedT <= tTolerance || boundedT >= 1.0 - tTolerance ||
            boundedU <= uTolerance || boundedU >= 1.0 - uTolerance
        return listOf(PatternWalkingContact(
            point, firstIndex, secondIndex, boundedT, boundedU,
            if (endpoint) PatternWalkingContactStatus.TOUCHING
            else PatternWalkingContactStatus.CROSSING
        ))
    }

    private fun parameterOnLine(point: PatternPointCm, line: PatternSegment.Line): Double {
        val dx = line.end.x - line.start.x
        val dy = line.end.y - line.start.y
        val denominator = dx * dx + dy * dy
        return ((point.x - line.start.x) * dx + (point.y - line.start.y) * dy) /
            denominator
    }

    private fun cross(ax: Double, ay: Double, bx: Double, by: Double): Double =
        ax * by - ay * bx
}
