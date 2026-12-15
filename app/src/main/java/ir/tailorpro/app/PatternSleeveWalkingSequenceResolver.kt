package ir.tailorpro.app

/**
 * Executes bounded, atomic front/back sleeve-walking steps.
 *
 * Geometry and target increments are supplied per step by the caller so the
 * next request can be rebuilt from the newly accepted pivots and transforms.
 * Neither half advances unless BOTH halves pass contact, arc-progress and ease
 * validation in PatternSleeveWalkingPairResolver.
 */
object PatternSleeveWalkingSequenceResolver {
    enum class Status {
        COMPLETED,
        INVALID_INPUT,
        STEP_FAILED,
        STEP_LIMIT_REACHED
    }

    data class StepRecord(
        val index: Int,
        val front: PatternSleeveWalkingAngleSearchResolver.Result,
        val back: PatternSleeveWalkingAngleSearchResolver.Result,
        val frontEaseAdvanceCm: Double,
        val backEaseAdvanceCm: Double
    )

    data class Request(
        val initialFrontState: PatternSleeveWalkingState,
        val initialBackState: PatternSleeveWalkingState,
        val maximumSteps: Int = 128,
        /**
         * Return the next pair request using the current accepted states.
         * Return null only when the seam traversal is complete.
         */
        val buildStep: (
            frontState: PatternSleeveWalkingState,
            backState: PatternSleeveWalkingState,
            stepIndex: Int
        ) -> PatternSleeveWalkingPairResolver.Request?
    )

    data class Result(
        val status: Status,
        val frontState: PatternSleeveWalkingState,
        val backState: PatternSleeveWalkingState,
        val completedSteps: List<StepRecord> = emptyList(),
        val failedStep: PatternSleeveWalkingPairResolver.Result? = null
    )

    fun resolve(request: Request): Result {
        var front = request.initialFrontState
        var back = request.initialBackState
        val records = mutableListOf<StepRecord>()

        if (front.side != PatternSleeveWalkingSide.FRONT ||
            back.side != PatternSleeveWalkingSide.BACK ||
            request.maximumSteps !in 1..256
        ) return Result(Status.INVALID_INPUT, front, back)

        for (index in 0 until request.maximumSteps) {
            val pairRequest = try {
                request.buildStep(front, back, index)
            } catch (_: IllegalArgumentException) {
                return Result(Status.INVALID_INPUT, front, back, records)
            } catch (_: IllegalStateException) {
                return Result(Status.INVALID_INPUT, front, back, records)
            } ?: return Result(Status.COMPLETED, front, back, records)

            // Prevent a stale builder from replaying an earlier pose or
            // accidentally crossing the independently tracked front/back state.
            if (pairRequest.front.state != front || pairRequest.back.state != back) {
                return Result(Status.INVALID_INPUT, front, back, records)
            }

            val pair = PatternSleeveWalkingPairResolver.resolve(pairRequest)
            if (pair.status != PatternSleeveWalkingPairResolver.Status.ACCEPTED) {
                return Result(Status.STEP_FAILED, front, back, records, pair)
            }

            val frontResult = pair.frontResult
                ?: return Result(Status.STEP_FAILED, front, back, records, pair)
            val backResult = pair.backResult
                ?: return Result(Status.STEP_FAILED, front, back, records, pair)
            val nextFront = frontResult.stepResult?.nextState
                ?: return Result(Status.STEP_FAILED, front, back, records, pair)
            val nextBack = backResult.stepResult?.nextState
                ?: return Result(Status.STEP_FAILED, front, back, records, pair)

            if (nextFront.side != PatternSleeveWalkingSide.FRONT ||
                nextBack.side != PatternSleeveWalkingSide.BACK ||
                nextFront.stepIndex <= front.stepIndex ||
                nextBack.stepIndex <= back.stepIndex ||
                nextFront.sleeveProgressCm <= front.sleeveProgressCm ||
                nextFront.armholeProgressCm <= front.armholeProgressCm ||
                nextBack.sleeveProgressCm <= back.sleeveProgressCm ||
                nextBack.armholeProgressCm <= back.armholeProgressCm
            ) return Result(Status.STEP_FAILED, front, back, records, pair)

            records += StepRecord(
                index = index,
                front = frontResult,
                back = backResult,
                frontEaseAdvanceCm = pair.frontEaseAdvanceCm
                    ?: return Result(Status.STEP_FAILED, front, back, records, pair),
                backEaseAdvanceCm = pair.backEaseAdvanceCm
                    ?: return Result(Status.STEP_FAILED, front, back, records, pair)
            )
            // Commit both states together only after the full pair is validated.
            front = nextFront
            back = nextBack
        }

        val hasMore = try {
            request.buildStep(front, back, records.size) != null
        } catch (_: IllegalArgumentException) {
            return Result(Status.INVALID_INPUT, front, back, records)
        } catch (_: IllegalStateException) {
            return Result(Status.INVALID_INPUT, front, back, records)
        }
        return if (hasMore) {
            Result(Status.STEP_LIMIT_REACHED, front, back, records)
        } else {
            Result(Status.COMPLETED, front, back, records)
        }
    }
}
