package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * Bounded coarse-to-fine search for a sleeve-walking rotation.
 *
 * Every candidate is validated by the geometric contact solver and by measured
 * arc progress on BOTH seams. Ambiguous, overlapping and unsupported contacts
 * remain rejected by PatternSleeveWalkingStepResolver.
 */
object PatternSleeveWalkingAngleSearchResolver {
    enum class Status { FOUND, NO_FEASIBLE_STEP, INVALID_INPUT }

    data class Request(
        val state: PatternSleeveWalkingState,
        val sleeveCapPath: List<PatternSegment>,
        val armholePath: List<PatternSegment>,
        val armholeTransform: PatternRigidTransform2D,
        val minimumDeltaRadians: Double,
        val maximumDeltaRadians: Double,
        val angularStepRadians: Double,
        val targetSleeveAdvanceCm: Double,
        val targetArmholeAdvanceCm: Double,
        val sleeveAdvanceToleranceCm: Double = 0.05,
        val armholeAdvanceToleranceCm: Double = 0.05,
        val contactToleranceCm: Double = 1e-7,
        val sleeveDirection: PatternWalkingArcPositionResolver.Direction =
            PatternWalkingArcPositionResolver.Direction.FORWARD,
        val armholeDirection: PatternWalkingArcPositionResolver.Direction =
            PatternWalkingArcPositionResolver.Direction.FORWARD,
        val minimumProgressCm: Double = 1e-5,
        val arcLengthToleranceCm: Double = 1e-6,
        val maximumEvaluations: Int = 64,
        val refinementLevels: Int = 2
    )

    data class Result(
        val status: Status,
        val selectedDeltaRadians: Double? = null,
        val stepResult: PatternSleeveWalkingStepResolver.Result? = null,
        val sleeveAdvanceErrorCm: Double? = null,
        val armholeAdvanceErrorCm: Double? = null,
        val evaluations: Int = 0
    )

    fun resolve(request: Request): Result {
        val span = request.maximumDeltaRadians - request.minimumDeltaRadians
        val ratio = span / request.angularStepRadians
        if (request.sleeveCapPath.isEmpty() || request.armholePath.isEmpty() ||
            !request.minimumDeltaRadians.isFinite() ||
            !request.maximumDeltaRadians.isFinite() ||
            !span.isFinite() || span < 0.0 ||
            !request.angularStepRadians.isFinite() || request.angularStepRadians <= 0.0 ||
            !ratio.isFinite() || ratio > 255.0 ||
            !request.targetSleeveAdvanceCm.isFinite() || request.targetSleeveAdvanceCm <= 0.0 ||
            !request.targetArmholeAdvanceCm.isFinite() || request.targetArmholeAdvanceCm <= 0.0 ||
            !request.sleeveAdvanceToleranceCm.isFinite() || request.sleeveAdvanceToleranceCm <= 0.0 ||
            !request.armholeAdvanceToleranceCm.isFinite() || request.armholeAdvanceToleranceCm <= 0.0 ||
            !request.contactToleranceCm.isFinite() || request.contactToleranceCm <= 0.0 ||
            !request.minimumProgressCm.isFinite() || request.minimumProgressCm <= 0.0 ||
            !request.arcLengthToleranceCm.isFinite() || request.arcLengthToleranceCm <= 0.0 ||
            request.maximumEvaluations !in 2..256 ||
            request.refinementLevels !in 0..8
        ) return Result(Status.INVALID_INPUT)

        val intervalCount = ceil(ratio).toInt().coerceAtLeast(1)
        val initialCount = intervalCount + 1
        if (initialCount > request.maximumEvaluations) return Result(Status.INVALID_INPUT)

        val testedAngles = mutableListOf<Double>()
        var best: Result? = null
        var bestScore = Double.POSITIVE_INFINITY
        var evaluations = 0

        fun evaluate(delta: Double) {
            if (evaluations >= request.maximumEvaluations ||
                testedAngles.any { abs(it - delta) <= 1e-12 }
            ) return
            testedAngles += delta
            evaluations++
            val step = try {
                PatternSleeveWalkingStepResolver.resolve(
                    PatternSleeveWalkingStepResolver.Request(
                        state = request.state,
                        sleeveCapPath = request.sleeveCapPath,
                        armholePath = request.armholePath,
                        armholeTransform = request.armholeTransform,
                        proposedDeltaRadians = delta,
                        contactToleranceCm = request.contactToleranceCm,
                        sleeveDirection = request.sleeveDirection,
                        armholeDirection = request.armholeDirection,
                        minimumProgressCm = request.minimumProgressCm,
                        arcLengthToleranceCm = request.arcLengthToleranceCm
                    )
                )
            } catch (_: IllegalArgumentException) {
                return
            }
            if (step.status != PatternSleeveWalkingStepResolver.Status.ACCEPTED) return

            val sleeveAdvance = step.sleeveProgressCm!! - request.state.sleeveProgressCm
            val armholeAdvance = step.armholeProgressCm!! - request.state.armholeProgressCm
            val sleeveError = abs(sleeveAdvance - request.targetSleeveAdvanceCm)
            val armholeError = abs(armholeAdvance - request.targetArmholeAdvanceCm)
            // Keep the closest valid geometric candidate even when it is outside
            // the requested tolerance. Refinement must be able to converge
            // toward a narrow feasible interval that coarse samples miss.
            val score = max(
                sleeveError / request.sleeveAdvanceToleranceCm,
                armholeError / request.armholeAdvanceToleranceCm
            )
            if (score < bestScore) {
                bestScore = score
                best = Result(
                    status = Status.NO_FEASIBLE_STEP,
                    selectedDeltaRadians = delta,
                    stepResult = step,
                    sleeveAdvanceErrorCm = sleeveError,
                    armholeAdvanceErrorCm = armholeError,
                    evaluations = evaluations
                )
            }
        }

        val coarseStep = span / intervalCount
        repeat(initialCount) { index ->
            val angle = if (index == intervalCount) request.maximumDeltaRadians
                else request.minimumDeltaRadians + coarseStep * index
            evaluate(angle)
        }

        var localStep = coarseStep
        repeat(request.refinementLevels) {
            localStep /= 2.0
            if (localStep <= 1e-12) return@repeat

            val center = best?.selectedDeltaRadians
            if (center == null) {
                // No coarse sample produced a valid contact. Refine every
                // still-unresolved angular interval instead of stopping:
                // narrow feasible contact windows can lie between samples.
                val ordered = testedAngles.sorted()
                val midpoints = ordered.zipWithNext { left, right ->
                    left + (right - left) / 2.0
                }
                for (midpoint in midpoints) {
                    if (evaluations >= request.maximumEvaluations) break
                    evaluate(midpoint)
                }
                return@repeat
            }

            val low = max(request.minimumDeltaRadians, center - localStep * 2.0)
            val high = minOf(request.maximumDeltaRadians, center + localStep * 2.0)
            val count = ceil((high - low) / localStep).toInt()
            for (index in 0..count) {
                if (evaluations >= request.maximumEvaluations) break
                evaluate(if (index == count) high else minOf(high, low + index * localStep))
            }
        }

        val candidate = best
        val withinTolerance = candidate != null &&
            candidate.sleeveAdvanceErrorCm!! <= request.sleeveAdvanceToleranceCm &&
            candidate.armholeAdvanceErrorCm!! <= request.armholeAdvanceToleranceCm
        return if (withinTolerance) {
            candidate!!.copy(status = Status.FOUND, evaluations = evaluations)
        } else {
            Result(Status.NO_FEASIBLE_STEP, evaluations = evaluations)
        }
    }
}
