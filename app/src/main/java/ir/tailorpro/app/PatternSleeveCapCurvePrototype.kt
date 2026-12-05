package ir.tailorpro.app

/**
 * Numerical diagnostic for an Armstrong-style sleeve cap.
 *
 * The exact source construction landmarks are interpolated with an explicitly
 * selected Catmull–Rom tension. This is NOT a digital French curve and is not
 * source-equivalent: the textbook uses a physical French curve and later
 * validates ease by walking the sleeve around the armhole.
 *
 * This prototype is intentionally disconnected from PatternDraftingEngine.
 * It measures the total cap ease and compares it with the grade's published
 * approximate range; it does not allocate front/back ease or approve fit.
 */
object PatternSleeveCapCurvePrototype {
    enum class Status {
        READY,
        INVALID_INPUT,
        LANDMARK_PRECHECK_REJECTED,
        ARC_MEASUREMENT_FAILED
    }

    enum class SourceEaseAssessment {
        BELOW_SOURCE_RANGE,
        WITHIN_SOURCE_RANGE,
        ABOVE_SOURCE_RANGE
    }

    data class Result(
        val status: Status,
        val grade: Int? = null,
        val frontCapEdge: PatternEdge? = null,
        val backCapEdge: PatternEdge? = null,
        val frontCapLengthCm: Double? = null,
        val backCapLengthCm: Double? = null,
        val totalCapLengthCm: Double? = null,
        val totalArmholeLengthCm: Double? = null,
        val totalCapEaseCm: Double? = null,
        val sourceEaseMinimumCm: Double? = null,
        val sourceEaseMaximumCm: Double? = null,
        val easeAssessment: SourceEaseAssessment? = null,
        val interpolationTension: Double? = null,
        val message: String? = null
    )

    /**
     * @param interpolationTension digital spline control, not a tailoring
     * measurement. It must be supplied explicitly and is recorded in Result.
     */
    fun create(
        frontArmholeLengthCm: Double,
        backArmholeLengthCm: Double,
        grade: Int,
        selectedBicepsHalfWidthCm: Double,
        interpolationTension: Double
    ): Result {
        if (!frontArmholeLengthCm.isFinite() || frontArmholeLengthCm <= 0.0 ||
            !backArmholeLengthCm.isFinite() || backArmholeLengthCm <= 0.0 ||
            !selectedBicepsHalfWidthCm.isFinite() || selectedBicepsHalfWidthCm <= 0.0 ||
            !interpolationTension.isFinite() || interpolationTension !in 0.25..1.5
        ) return Result(
            status = Status.INVALID_INPUT,
            message = "Armhole lengths, biceps half-width and spline tension must be finite and within their supported ranges."
        )

        val landmarks = PatternSleeveCapLandmarkBuilder.resolve(
            frontArmholeLengthCm = frontArmholeLengthCm,
            backArmholeLengthCm = backArmholeLengthCm,
            grade = grade,
            selectedBicepsHalfWidthCm = selectedBicepsHalfWidthCm
        )
        if (landmarks.status != PatternSleeveCapLandmarkBuilder.Status.READY) {
            return Result(
                status = Status.LANDMARK_PRECHECK_REJECTED,
                grade = grade,
                interpolationTension = interpolationTension,
                message = landmarks.message ?: landmarks.status.name
            )
        }

        val a = requireNotNull(landmarks.pointA)
        val e = requireNotNull(landmarks.pointE)
        val f = requireNotNull(landmarks.pointF)
        val backPoints = listOf(
            a,
            requireNotNull(landmarks.backK).point,
            requireNotNull(landmarks.backH).point,
            requireNotNull(landmarks.backG).point,
            e
        )
        val frontPoints = listOf(
            a,
            requireNotNull(landmarks.frontL).point,
            requireNotNull(landmarks.frontM).point,
            requireNotNull(landmarks.frontN).point,
            f
        )

        val backEdge = PatternEdge(
            id = "sleeve-cap-back-prototype",
            segments = catmullRom(frontToBack = false, points = backPoints, tension = interpolationTension)
        )
        val frontEdge = PatternEdge(
            id = "sleeve-cap-front-prototype",
            segments = catmullRom(frontToBack = true, points = frontPoints, tension = interpolationTension)
        )

        return try {
            val front = PatternGeometryMetrics.edgeArcLengthMeasurementCm(frontEdge)
            val back = PatternGeometryMetrics.edgeArcLengthMeasurementCm(backEdge)
            if (!front.converged || !back.converged ||
                !front.lengthCm.isFinite() || !back.lengthCm.isFinite()
            ) return Result(
                status = Status.ARC_MEASUREMENT_FAILED,
                grade = grade,
                interpolationTension = interpolationTension,
                message = "Adaptive sleeve-cap arc measurement did not converge."
            )

            val totalCapLength = front.lengthCm + back.lengthCm
            val totalArmholeLength = frontArmholeLengthCm + backArmholeLengthCm
            val totalEase = totalCapLength - totalArmholeLength
            val (minimumEase, maximumEase) = sourceEaseRangeCm(grade)
            val assessment = when {
                totalEase < minimumEase -> SourceEaseAssessment.BELOW_SOURCE_RANGE
                totalEase > maximumEase -> SourceEaseAssessment.ABOVE_SOURCE_RANGE
                else -> SourceEaseAssessment.WITHIN_SOURCE_RANGE
            }
            Result(
                status = Status.READY,
                grade = grade,
                frontCapEdge = frontEdge,
                backCapEdge = backEdge,
                frontCapLengthCm = front.lengthCm,
                backCapLengthCm = back.lengthCm,
                totalCapLengthCm = totalCapLength,
                totalArmholeLengthCm = totalArmholeLength,
                totalCapEaseCm = totalEase,
                sourceEaseMinimumCm = minimumEase,
                sourceEaseMaximumCm = maximumEase,
                easeAssessment = assessment,
                interpolationTension = interpolationTension
            )
        } catch (error: IllegalArgumentException) {
            Result(
                status = Status.ARC_MEASUREMENT_FAILED,
                grade = grade,
                interpolationTension = interpolationTension,
                message = error.message
            )
        } catch (error: IllegalStateException) {
            Result(
                status = Status.ARC_MEASUREMENT_FAILED,
                grade = grade,
                interpolationTension = interpolationTension,
                message = error.message
            )
        }
    }

    /** Source gives 1 1/8–1 1/4 in below size 10, and 1 1/4–1 1/2 in from size 10. */
    fun sourceEaseRangeCm(grade: Int): Pair<Double, Double> {
        require(grade in SUPPORTED_GRADES) { "Unsupported Armstrong sleeve grade: $grade" }
        return if (grade < 10) {
            1.125 * INCH_TO_CM to 1.25 * INCH_TO_CM
        } else {
            1.25 * INCH_TO_CM to 1.5 * INCH_TO_CM
        }
    }

    private fun catmullRom(
        frontToBack: Boolean,
        points: List<PatternPointCm>,
        tension: Double
    ): List<PatternSegment.CubicBezier> {
        require(points.size >= 2 && points.all { it.isFinite() })
        require(tension.isFinite() && tension > 0.0)

        fun at(index: Int): PatternPointCm = when {
            index < 0 -> {
                val first = points.first()
                val second = points[1]
                PatternPointCm(2.0 * first.x - second.x, 2.0 * first.y - second.y)
            }
            index >= points.size -> {
                val last = points.last()
                val previous = points[points.lastIndex - 1]
                PatternPointCm(2.0 * last.x - previous.x, 2.0 * last.y - previous.y)
            }
            else -> points[index]
        }

        return (0 until points.lastIndex).map { index ->
            val start = at(index)
            val end = at(index + 1)
            val previous = at(index - 1)
            val next = at(index + 2)
            val startTangentX = (end.x - previous.x) * (tension / 2.0)
            val startTangentY = (end.y - previous.y) * (tension / 2.0)
            val endTangentX = (next.x - start.x) * (tension / 2.0)
            val endTangentY = (next.y - start.y) * (tension / 2.0)
            PatternSegment.CubicBezier(
                start = start,
                control1 = PatternPointCm(
                    start.x + startTangentX / 3.0,
                    start.y + startTangentY / 3.0
                ),
                control2 = PatternPointCm(
                    end.x - endTangentX / 3.0,
                    end.y - endTangentY / 3.0
                ),
                end = end
            )
        }.let { segments ->
            if (frontToBack) segments else segments
        }
    }

    private val SUPPORTED_GRADES = setOf(6, 8, 10, 12, 14, 16, 18)
    const val INCH_TO_CM = 2.54
}
