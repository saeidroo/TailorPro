package ir.tailorpro.app

import kotlin.math.abs
import kotlin.math.max

/**
 * Bounded, deterministic angle search for one sleeve-walking advance.
 *
 * The caller supplies the intended incremental seam travel on BOTH seams.
 * Candidates are accepted only when the normal contact resolver finds one
 * unambiguous contact and both measured arc advances meet their targets.
 * This avoids choosing an arbitrary first intersection or hiding ambiguity.
 *
 * This is a bounded sampling search, not a claim of continuous global
 * optimization: callers can tighten angularStepRadians within the evaluation
 * budget when a narrower feasible angular interval is expected.
 */
object PatternSleeveWalkingAngleSearchResolver {
    enum class Status {
        FOUND,
        NO_FEASIBLE_STEP,
        INVALID_INPUT
    }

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
        val maximumEvaluations: Int = 64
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
        if (request.sleeveCapPath.isEmpty() || request.armholePath.isEmpty() ||
            !request.minimumDeltaRadians.isFinite() ||
            !request.maximumDeltaRadians.isFinite() ||
            !span.isFinite() || span < 0.0 ||
            !request.angularStepRadians.isFinite() || request.angularStepRadians <= 0.0 ||
            !request.targetSleeveAdvanceCm.isFinite() || request.targetSleeveAdvanceCm <= 0.0 ||
            !request.targetArmholeAdvanceCm.isFinite() || request.targetArmholeAdvanceCm <= 0.0 ||
            !request.sleeveAdvanceToleranceCm.isFinite() ||
            request.sleeveAdvanceToleranceCm <= 0.0 ||
            !request.armholeAdvanceToleranceCm.isFinite() ||
            request.armholeAdvanceToleranceCm <= 0.0 ||
            !request.contactToleranceCm.isFinite() || request.contactToleranceCm <= 0.0 ||
            !request.minimumProgressCm.isFinite() || request.minimumProgressCm <= 0.0 ||
            !request.arcLengthToleranceCm.isFinite() || request.arcLengthToleranceCm <= 0.0 ||
            request.maximumEvaluations !in 2..256
        ) return Result(Status.INVALID_INPUT)

        val intervalCount = kotlin.math.ceil(span / request.angularStepRadians)
            .toInt().coerceAtLeast(1)
        if (intervalCount + 1 > request.maximumEvaluations) {
            return Result(Status.INVALID_INPUT)
        }
        val evaluationCount = intervalCount + 1
        val actualStep = if (intervalCount == 0) 0.0 else span / intervalCount
        var best: Result? = null
        var bestScore = Double.POSITIVE_INFINITY

        repeat(evaluationCount) { index ->
            val delta = if (index == evaluationCount - 1) {
                request.maximumDeltaRadians
            } else request.minimumDeltaRadians + actualStep * index
            val step = PatternSleeveWalkingStepResolver.resolve(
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
            if (step.status != PatternSleeveWalkingStepResolver.Status.ACCEPTED) {
                return@repeat
            }
            val sleeveAdvance = step.sleeveProgressCm!! - request.state.sleeveProgressCm
            val armholeAdvance = step.armholeProgressCm!! - request.state.armholeProgressCm
            val sleeveError = abs(sleeveAdvance - request.targetSleeveAdvanceCm)
            val armholeError = abs(armholeAdvance - request.targetArmholeAdvanceCm)
            if (sleeveError > request.sleeveAdvanceToleranceCm ||
                armholeError > request.armholeAdvanceToleranceCm
            ) return@repeat

            // Minimax normalized error prevents one seam from compensating
            // for an unacceptable mismatch on the other.
            val score = max(
                sleeveError / request.sleeveAdvanceToleranceCm,
                armholeError / request.armholeAdvanceToleranceCm
            )
            if (score < bestScore) {
                bestScore = score
                best = Result(
                    status = Status.FOUND,
                    selectedDeltaRadians = delta,
                    stepResult = step,
                    sleeveAdvanceErrorCm = sleeveError,
                    armholeAdvanceErrorCm = armholeError,
                    evaluations = index + 1
                )
            }
        }

        return best?.copy(evaluations = evaluationCount) ?: Result(
            status = Status.NO_FEASIBLE_STEP,
            evaluations = evaluationCount
        )
    }
}
