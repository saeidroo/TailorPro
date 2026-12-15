package ir.tailorpro.app

import kotlin.math.abs

/**
 * End-to-end, fail-closed sleeve walking pipeline for the native blouse draft.
 *
 * The caller supplies only the per-step geometric search policy (advance targets
 * and bounded angular interval). Seam geometry, orientation, initial rigid pose,
 * cumulative walking, notch stations and final document integration are owned here.
 * No default angle, target advance, or ease distribution is guessed.
 */
object PatternSleeveWalkingDraftingIntegrator {
    enum class Status {
        APPLIED,
        INVALID_INPUT,
        INITIAL_PATH_EXTRACTION_FAILED,
        INITIAL_SEAM_EASE_MISMATCH,
        WALKING_FAILED,
        INCOMPLETE_WALKING,
        PATH_MEASUREMENT_FAILED,
        INCOMPLETE_PATH_TRAVERSAL,
        NOTCH_RESOLUTION_FAILED,
        TOTAL_EASE_MISMATCH,
        PATTERN_INTEGRATION_FAILED
    }

    data class HalfStepPlan(
        val minimumDeltaRadians: Double,
        val maximumDeltaRadians: Double,
        val angularStepRadians: Double,
        val targetSleeveAdvanceCm: Double,
        val targetArmholeAdvanceCm: Double,
        val expectedEaseAdvanceCm: Double?,
        val sleeveAdvanceToleranceCm: Double = 0.05,
        val armholeAdvanceToleranceCm: Double = 0.05,
        val easeToleranceCm: Double = 0.05,
        val maximumEvaluations: Int = 64,
        val refinementLevels: Int = 2
    )

    data class StepPlan(
        val front: HalfStepPlan,
        val back: HalfStepPlan
    )

    data class HalfContext(
        val state: PatternSleeveWalkingState,
        val sleeveCapPath: List<PatternSegment>,
        val armholePath: List<PatternSegment>,
        val expectedTotalEaseCm: Double
    )

    data class Result(
        val status: Status,
        val document: TailorPatternDocument? = null,
        val walking: PatternSleeveWalkingSequenceResolver.Result? = null,
        val notches: PatternSleeveWalkingNotchResolver.Result? = null,
        val integration: PatternSleeveWalkingPatternIntegrator.Result? = null,
        val message: String? = null
    )

    /**
     * Runs the native sleeve-walking pipeline with automatically derived
     * per-step path targets. The caller chooses only the bounded angular search
     * domain and numeric budgets; no incremental ease distribution is assumed.
     */
    fun applyAutomatically(
        document: TailorPatternDocument,
        policy: PatternSleeveWalkingAutoStepPlanner.Policy = PatternSleeveWalkingAutoStepPlanner.Policy(),
        maximumSteps: Int = 128,
        easeToleranceCm: Double = 0.05
    ): Result {
        var terminalPlanResult: PatternSleeveWalkingAutoStepPlanner.PlanResult? = null
        val result = apply(
            document = document,
            maximumSteps = maximumSteps,
            easeToleranceCm = easeToleranceCm
        ) { front, back, stepIndex ->
            val planned = PatternSleeveWalkingAutoStepPlanner.resolve(
                front = front,
                back = back,
                stepIndex = stepIndex,
                maximumSteps = maximumSteps,
                endpointToleranceCm = easeToleranceCm,
                policy = policy
            )
            terminalPlanResult = planned
            planned.plan
        }

        // The sequence API treats a null step request as normal completion.
        // Preserve the planner's typed stop reason so invalid input, failed
        // measurements and an early-ended seam cannot masquerade as completion.
        val stop = terminalPlanResult
        if (stop != null && stop.status != PatternSleeveWalkingAutoStepPlanner.Status.READY &&
            stop.status != PatternSleeveWalkingAutoStepPlanner.Status.TRAVERSAL_COMPLETE
        ) {
            val mappedStatus = when (stop.status) {
                PatternSleeveWalkingAutoStepPlanner.Status.INVALID_INPUT -> Status.INVALID_INPUT
                PatternSleeveWalkingAutoStepPlanner.Status.PATH_MEASUREMENT_FAILED ->
                    Status.PATH_MEASUREMENT_FAILED
                PatternSleeveWalkingAutoStepPlanner.Status.ONE_OR_MORE_PATHS_EXHAUSTED ->
                    Status.INCOMPLETE_PATH_TRAVERSAL
                PatternSleeveWalkingAutoStepPlanner.Status.READY,
                PatternSleeveWalkingAutoStepPlanner.Status.TRAVERSAL_COMPLETE -> result.status
            }
            return Result(
                status = mappedStatus,
                walking = result.walking,
                message = "برنامه‌ریز پیمایش متوقف شد: ${stop.status}؛ " +
                    "باقی‌مانده مسیرها (جلو/پشت، آستین/حلقه): " +
                    "${stop.remainingFrontSleeveCm}/${stop.remainingFrontArmholeCm}، " +
                    "${stop.remainingBackSleeveCm}/${stop.remainingBackArmholeCm} سانتی‌متر."
            )
        }
        return result
    }

    fun apply(
        document: TailorPatternDocument,
        maximumSteps: Int = 128,
        easeToleranceCm: Double = 0.05,
        planStep: (
            front: HalfContext,
            back: HalfContext,
            stepIndex: Int
        ) -> StepPlan?
    ): Result {
        if (maximumSteps !in 1..256 || !easeToleranceCm.isFinite() || easeToleranceCm <= 0.0) {
            return Result(Status.INVALID_INPUT, message = "محدودیت پیمایش یا تلرانس آزادی معتبر نیست.")
        }
        val extracted = PatternSleeveWalkingDraftingInputFactory.create(document)
        if (extracted.status != PatternSleeveWalkingDraftingInputFactory.Status.READY ||
            extracted.front == null || extracted.back == null
        ) return Result(
            Status.INITIAL_PATH_EXTRACTION_FAILED,
            message = extracted.message ?: extracted.status.name
        )

        val front = extracted.front
        val back = extracted.back

        // Verify the source draft's measured seam-length relationship before
        // attempting any rotation search. The declared ease is design data;
        // it must agree with the actual sleeve-cap and armhole geometry.
        fun measuredPathLength(path: List<PatternSegment>, id: String): PatternCurveSampler.ArcLengthMeasurement? =
            try {
                PatternGeometryMetrics.edgeArcLengthMeasurementCm(
                    PatternEdge(id, path),
                    absoluteToleranceCm = easeToleranceCm / 4.0
                ).takeIf { it.converged && it.lengthCm.isFinite() &&
                    it.estimatedAbsoluteErrorCm.isFinite() }
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IllegalStateException) {
                null
            }

        val frontSleeveLength = measuredPathLength(front.sleeveCapPath, "front-sleeve-cap")
        val frontArmholeLength = measuredPathLength(front.armholePath, "front-armhole")
        val backSleeveLength = measuredPathLength(back.sleeveCapPath, "back-sleeve-cap")
        val backArmholeLength = measuredPathLength(back.armholePath, "back-armhole")
        if (frontSleeveLength == null || frontArmholeLength == null ||
            backSleeveLength == null || backArmholeLength == null
        ) return Result(
            Status.PATH_MEASUREMENT_FAILED,
            message = "اندازه‌گیری طول واقعی یکی از مسیرهای پیمایش همگرا نشد."
        )

        fun easeMatches(
            sleeve: PatternCurveSampler.ArcLengthMeasurement,
            armhole: PatternCurveSampler.ArcLengthMeasurement,
            expectedEase: Double
        ): Boolean {
            val actualEase = sleeve.lengthCm - armhole.lengthCm
            val measurementError = sleeve.estimatedAbsoluteErrorCm +
                armhole.estimatedAbsoluteErrorCm
            return actualEase.isFinite() &&
                abs(actualEase - expectedEase) <= easeToleranceCm + measurementError
        }
        if (!easeMatches(frontSleeveLength, frontArmholeLength, front.expectedEaseCm) ||
            !easeMatches(backSleeveLength, backArmholeLength, back.expectedEaseCm)
        ) return Result(
            Status.INITIAL_SEAM_EASE_MISMATCH,
            message = "اختلاف طول واقعی تاج آستین و حلقه با آزادی ثبت‌شده در سند الگو مطابقت ندارد."
        )
        val frontContext = HalfContext(
            front.state, front.sleeveCapPath, front.armholePath, front.expectedEaseCm
        )
        val backContext = HalfContext(
            back.state, back.sleeveCapPath, back.armholePath, back.expectedEaseCm
        )

        val walking = PatternSleeveWalkingSequenceResolver.resolve(
            PatternSleeveWalkingSequenceResolver.Request(
                initialFrontState = front.state,
                initialBackState = back.state,
                maximumSteps = maximumSteps
            ) buildStep@{ frontState, backState, stepIndex ->
                val plan = planStep(
                    frontContext.copy(state = frontState),
                    backContext.copy(state = backState),
                    stepIndex
                ) ?: return@buildStep null

                fun valid(p: HalfStepPlan): Boolean =
                    p.minimumDeltaRadians.isFinite() &&
                        p.maximumDeltaRadians.isFinite() &&
                        p.maximumDeltaRadians >= p.minimumDeltaRadians &&
                        p.angularStepRadians.isFinite() && p.angularStepRadians > 0.0 &&
                        p.targetSleeveAdvanceCm.isFinite() && p.targetSleeveAdvanceCm > 0.0 &&
                        p.targetArmholeAdvanceCm.isFinite() && p.targetArmholeAdvanceCm > 0.0 &&
                        (p.expectedEaseAdvanceCm == null || p.expectedEaseAdvanceCm.isFinite()) &&
                        p.sleeveAdvanceToleranceCm.isFinite() && p.sleeveAdvanceToleranceCm > 0.0 &&
                        p.armholeAdvanceToleranceCm.isFinite() && p.armholeAdvanceToleranceCm > 0.0 &&
                        p.easeToleranceCm.isFinite() && p.easeToleranceCm > 0.0 &&
                        p.maximumEvaluations in 2..256 && p.refinementLevels in 0..8

                if (!valid(plan.front) || !valid(plan.back)) {
                    throw IllegalArgumentException("برنامه گام پیمایش معتبر نیست.")
                }

                fun angleRequest(
                    state: PatternSleeveWalkingState,
                    sleevePath: List<PatternSegment>,
                    armholePath: List<PatternSegment>,
                    p: HalfStepPlan
                ) = PatternSleeveWalkingAngleSearchResolver.Request(
                    state = state,
                    sleeveCapPath = sleevePath,
                    armholePath = armholePath,
                    armholeTransform = PatternRigidTransform2D(),
                    minimumDeltaRadians = p.minimumDeltaRadians,
                    maximumDeltaRadians = p.maximumDeltaRadians,
                    angularStepRadians = p.angularStepRadians,
                    targetSleeveAdvanceCm = p.targetSleeveAdvanceCm,
                    targetArmholeAdvanceCm = p.targetArmholeAdvanceCm,
                    sleeveAdvanceToleranceCm = p.sleeveAdvanceToleranceCm,
                    armholeAdvanceToleranceCm = p.armholeAdvanceToleranceCm,
                    maximumEvaluations = p.maximumEvaluations,
                    refinementLevels = p.refinementLevels
                )

                PatternSleeveWalkingPairResolver.Request(
                    front = angleRequest(frontState, front.sleeveCapPath, front.armholePath, plan.front),
                    back = angleRequest(backState, back.sleeveCapPath, back.armholePath, plan.back),
                    expectedFrontEaseAdvanceCm = plan.front.expectedEaseAdvanceCm,
                    expectedBackEaseAdvanceCm = plan.back.expectedEaseAdvanceCm,
                    frontEaseToleranceCm = plan.front.easeToleranceCm,
                    backEaseToleranceCm = plan.back.easeToleranceCm
                )
            }
        )

        if (walking.status == PatternSleeveWalkingSequenceResolver.Status.STEP_LIMIT_REACHED) {
            return Result(Status.INCOMPLETE_WALKING, walking = walking,
                message = "پیمایش به سقف تعداد گام رسید و هنوز کامل نشده است.")
        }
        if (walking.status != PatternSleeveWalkingSequenceResolver.Status.COMPLETED ||
            walking.completedSteps.isEmpty()
        ) return Result(Status.WALKING_FAILED, walking = walking,
            message = "پیمایش جلو و پشت به‌صورت اتمیک کامل نشد.")

        // A null step plan means the builder stopped; it is NOT proof that both
        // seam paths were traversed. Require measured endpoint completion before
        // accepting the sequence or placing any notches.
        if (!PatternSleeveWalkingPathCompletionValidator.allReachedEnd(
                frontSleeveProgressCm = walking.frontState.sleeveProgressCm,
                frontSleeveLengthCm = frontSleeveLength.lengthCm,
                frontSleeveErrorCm = frontSleeveLength.estimatedAbsoluteErrorCm,
                frontArmholeProgressCm = walking.frontState.armholeProgressCm,
                frontArmholeLengthCm = frontArmholeLength.lengthCm,
                frontArmholeErrorCm = frontArmholeLength.estimatedAbsoluteErrorCm,
                backSleeveProgressCm = walking.backState.sleeveProgressCm,
                backSleeveLengthCm = backSleeveLength.lengthCm,
                backSleeveErrorCm = backSleeveLength.estimatedAbsoluteErrorCm,
                backArmholeProgressCm = walking.backState.armholeProgressCm,
                backArmholeLengthCm = backArmholeLength.lengthCm,
                backArmholeErrorCm = backArmholeLength.estimatedAbsoluteErrorCm,
                toleranceCm = easeToleranceCm
            )
        ) return Result(
            Status.INCOMPLETE_PATH_TRAVERSAL,
            walking = walking,
            message = "پیمایش پیش از رسیدن به انتهای هر چهار مسیر متوقف شده است؛ چرت‌گذاری انجام نشد."
        )

        val totalFrontEase = walking.completedSteps.sumOf { it.frontEaseAdvanceCm }
        val totalBackEase = walking.completedSteps.sumOf { it.backEaseAdvanceCm }
        if (!totalFrontEase.isFinite() || !totalBackEase.isFinite() ||
            abs(totalFrontEase - front.expectedEaseCm) > easeToleranceCm ||
            abs(totalBackEase - back.expectedEaseCm) > easeToleranceCm
        ) return Result(
            Status.TOTAL_EASE_MISMATCH,
            walking = walking,
            message = "مجموع آزادی پیمایش‌شده با آزادی ثبت‌شده در اتصال درز مطابقت ندارد."
        )

        val notches = PatternSleeveWalkingNotchResolver.resolve(walking)
        if (notches.status != PatternSleeveWalkingNotchResolver.Status.RESOLVED) {
            return Result(Status.NOTCH_RESOLUTION_FAILED, walking = walking, notches = notches)
        }
        val integration = PatternSleeveWalkingPatternIntegrator.apply(
            document = document,
            notches = notches,
            toleranceCm = easeToleranceCm
        )
        if (integration.status != PatternSleeveWalkingPatternIntegrator.Status.APPLIED ||
            integration.document == null
        ) return Result(
            Status.PATTERN_INTEGRATION_FAILED,
            walking = walking,
            notches = notches,
            integration = integration,
            message = integration.message ?: integration.status.name
        )
        return Result(
            Status.APPLIED,
            document = integration.document,
            walking = walking,
            notches = notches,
            integration = integration
        )
    }
}
