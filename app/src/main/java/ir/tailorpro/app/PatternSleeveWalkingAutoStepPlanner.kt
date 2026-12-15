package ir.tailorpro.app

/**
 * Derives bounded walking targets from the measured remaining seam lengths.
 *
 * The per-step target is a numerical path-traversal target, not a tailoring
 * rule and not an allocation of sleeve ease. Incremental ease is left
 * unspecified; the complete measured ease is validated by the integrator
 * before notches can be published.
 */
object PatternSleeveWalkingAutoStepPlanner {
    data class Policy(
        val minimumDeltaRadians: Double = -Math.PI / 4.0,
        val maximumDeltaRadians: Double = Math.PI / 4.0,
        val angularStepRadians: Double = Math.PI / 36.0,
        val maximumEvaluations: Int = 64,
        val refinementLevels: Int = 3,
        val minimumAdvanceToleranceCm: Double = 0.05,
        val targetToleranceRatio: Double = 0.75
    )

    enum class Status {
        READY,
        TRAVERSAL_COMPLETE,
        INVALID_INPUT,
        PATH_MEASUREMENT_FAILED,
        ONE_OR_MORE_PATHS_EXHAUSTED
    }

    data class PlanResult(
        val status: Status,
        val plan: PatternSleeveWalkingDraftingIntegrator.StepPlan? = null,
        val remainingFrontSleeveCm: Double? = null,
        val remainingFrontArmholeCm: Double? = null,
        val remainingBackSleeveCm: Double? = null,
        val remainingBackArmholeCm: Double? = null
    )

    fun createStepPlan(
        front: PatternSleeveWalkingDraftingIntegrator.HalfContext,
        back: PatternSleeveWalkingDraftingIntegrator.HalfContext,
        stepIndex: Int,
        maximumSteps: Int,
        endpointToleranceCm: Double,
        policy: Policy = Policy()
    ): PatternSleeveWalkingDraftingIntegrator.StepPlan? =
        resolve(front, back, stepIndex, maximumSteps, endpointToleranceCm, policy).plan

    fun resolve(
        front: PatternSleeveWalkingDraftingIntegrator.HalfContext,
        back: PatternSleeveWalkingDraftingIntegrator.HalfContext,
        stepIndex: Int,
        maximumSteps: Int,
        endpointToleranceCm: Double,
        policy: Policy = Policy()
    ): PlanResult {
        if (stepIndex < 0 || maximumSteps !in 1..256 || stepIndex >= maximumSteps ||
            !endpointToleranceCm.isFinite() || endpointToleranceCm <= 0.0 ||
            !policy.minimumDeltaRadians.isFinite() ||
            !policy.maximumDeltaRadians.isFinite() ||
            policy.maximumDeltaRadians < policy.minimumDeltaRadians ||
            !policy.angularStepRadians.isFinite() || policy.angularStepRadians <= 0.0 ||
            !policy.minimumAdvanceToleranceCm.isFinite() ||
            policy.minimumAdvanceToleranceCm <= 0.0 ||
            !policy.targetToleranceRatio.isFinite() || policy.targetToleranceRatio <= 0.0 ||
            policy.maximumEvaluations !in 2..256 ||
            policy.refinementLevels !in 0..8
        ) return PlanResult(Status.INVALID_INPUT)

        fun pathLength(path: List<PatternSegment>, id: String): Double? = try {
            PatternGeometryMetrics.edgeArcLengthMeasurementCm(
                PatternEdge(id, path),
                absoluteToleranceCm = endpointToleranceCm / 4.0
            ).takeIf { it.converged && it.lengthCm.isFinite() }?.lengthCm
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }

        val frontSleeveLength = pathLength(front.sleeveCapPath, "auto-front-sleeve")
        val frontArmholeLength = pathLength(front.armholePath, "auto-front-armhole")
        val backSleeveLength = pathLength(back.sleeveCapPath, "auto-back-sleeve")
        val backArmholeLength = pathLength(back.armholePath, "auto-back-armhole")
        if (frontSleeveLength == null || frontArmholeLength == null ||
            backSleeveLength == null || backArmholeLength == null
        ) return PlanResult(Status.PATH_MEASUREMENT_FAILED)

        val frontSleeveRemaining = frontSleeveLength - front.state.sleeveProgressCm
        val frontArmholeRemaining = frontArmholeLength - front.state.armholeProgressCm
        val backSleeveRemaining = backSleeveLength - back.state.sleeveProgressCm
        val backArmholeRemaining = backArmholeLength - back.state.armholeProgressCm
        val remaining = listOf(
            frontSleeveRemaining, frontArmholeRemaining,
            backSleeveRemaining, backArmholeRemaining
        )
        if (remaining.any { !it.isFinite() || it < -endpointToleranceCm }) {
            return PlanResult(Status.INVALID_INPUT)
        }
        if (remaining.all { it <= endpointToleranceCm }) {
            return PlanResult(
                Status.TRAVERSAL_COMPLETE,
                remainingFrontSleeveCm = frontSleeveRemaining.coerceAtLeast(0.0),
                remainingFrontArmholeCm = frontArmholeRemaining.coerceAtLeast(0.0),
                remainingBackSleeveCm = backSleeveRemaining.coerceAtLeast(0.0),
                remainingBackArmholeCm = backArmholeRemaining.coerceAtLeast(0.0)
            )
        }
        // Both seams on both halves must advance in every atomic pair. If one
        // path has ended early, stop and let the integrator reject incomplete
        // traversal instead of inventing a zero/negative step.
        if (remaining.any { it <= endpointToleranceCm }) {
            return PlanResult(
                Status.ONE_OR_MORE_PATHS_EXHAUSTED,
                remainingFrontSleeveCm = frontSleeveRemaining,
                remainingFrontArmholeCm = frontArmholeRemaining,
                remainingBackSleeveCm = backSleeveRemaining,
                remainingBackArmholeCm = backArmholeRemaining
            )
        }

        val stepsLeft = maximumSteps - stepIndex
        fun half(
            sleeveRemaining: Double,
            armholeRemaining: Double
        ): PatternSleeveWalkingDraftingIntegrator.HalfStepPlan {
            val sleeveTarget = sleeveRemaining / stepsLeft
            val armholeTarget = armholeRemaining / stepsLeft
            return PatternSleeveWalkingDraftingIntegrator.HalfStepPlan(
                minimumDeltaRadians = policy.minimumDeltaRadians,
                maximumDeltaRadians = policy.maximumDeltaRadians,
                angularStepRadians = policy.angularStepRadians,
                targetSleeveAdvanceCm = sleeveTarget,
                targetArmholeAdvanceCm = armholeTarget,
                expectedEaseAdvanceCm = null,
                sleeveAdvanceToleranceCm = maxOf(
                    policy.minimumAdvanceToleranceCm,
                    sleeveTarget * policy.targetToleranceRatio
                ),
                armholeAdvanceToleranceCm = maxOf(
                    policy.minimumAdvanceToleranceCm,
                    armholeTarget * policy.targetToleranceRatio
                ),
                maximumEvaluations = policy.maximumEvaluations,
                refinementLevels = policy.refinementLevels
            )
        }
        return PlanResult(
            status = Status.READY,
            plan = PatternSleeveWalkingDraftingIntegrator.StepPlan(
                front = half(frontSleeveRemaining, frontArmholeRemaining),
                back = half(backSleeveRemaining, backArmholeRemaining)
            ),
            remainingFrontSleeveCm = frontSleeveRemaining,
            remainingFrontArmholeCm = frontArmholeRemaining,
            remainingBackSleeveCm = backSleeveRemaining,
            remainingBackArmholeCm = backArmholeRemaining
        )
    }
}
