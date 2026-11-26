package ir.tailorpro.app

/**
 * Resolves one independent walking increment for the front and back sleeve-cap
 * halves. The two halves never share a transform, pivot, direction or contact.
 *
 * This coordinator does not invent a total ease policy: callers supply the
 * expected incremental ease for each half from the selected drafting method.
 */
object PatternSleeveWalkingPairResolver {
    enum class Status {
        ACCEPTED,
        INVALID_INPUT,
        FRONT_STEP_FAILED,
        BACK_STEP_FAILED,
        FRONT_EASE_MISMATCH,
        BACK_EASE_MISMATCH
    }

    data class Request(
        val front: PatternSleeveWalkingAngleSearchResolver.Request,
        val back: PatternSleeveWalkingAngleSearchResolver.Request,
        val expectedFrontEaseAdvanceCm: Double?,
        val expectedBackEaseAdvanceCm: Double?,
        val frontEaseToleranceCm: Double = 0.05,
        val backEaseToleranceCm: Double = 0.05
    )

    data class Result(
        val status: Status,
        val frontResult: PatternSleeveWalkingAngleSearchResolver.Result? = null,
        val backResult: PatternSleeveWalkingAngleSearchResolver.Result? = null,
        val frontEaseAdvanceCm: Double? = null,
        val backEaseAdvanceCm: Double? = null
    )

    fun resolve(request: Request): Result {
        if (request.front.state.side != PatternSleeveWalkingSide.FRONT ||
            request.back.state.side != PatternSleeveWalkingSide.BACK ||
            (request.expectedFrontEaseAdvanceCm != null && !request.expectedFrontEaseAdvanceCm.isFinite()) ||
            (request.expectedBackEaseAdvanceCm != null && !request.expectedBackEaseAdvanceCm.isFinite()) ||
            !request.frontEaseToleranceCm.isFinite() || request.frontEaseToleranceCm <= 0.0 ||
            !request.backEaseToleranceCm.isFinite() || request.backEaseToleranceCm <= 0.0
        ) return Result(Status.INVALID_INPUT)

        val front = PatternSleeveWalkingAngleSearchResolver.resolve(request.front)
        if (front.status != PatternSleeveWalkingAngleSearchResolver.Status.FOUND) {
            return Result(Status.FRONT_STEP_FAILED, frontResult = front)
        }
        val back = PatternSleeveWalkingAngleSearchResolver.resolve(request.back)
        if (back.status != PatternSleeveWalkingAngleSearchResolver.Status.FOUND) {
            return Result(Status.BACK_STEP_FAILED, frontResult = front, backResult = back)
        }

        val frontStep = front.stepResult
            ?: return Result(Status.FRONT_STEP_FAILED, frontResult = front)
        val backStep = back.stepResult
            ?: return Result(Status.BACK_STEP_FAILED, frontResult = front, backResult = back)
        val frontSleeveProgress = frontStep.sleeveProgressCm
            ?: return Result(Status.FRONT_STEP_FAILED, frontResult = front)
        val frontArmholeProgress = frontStep.armholeProgressCm
            ?: return Result(Status.FRONT_STEP_FAILED, frontResult = front)
        val backSleeveProgress = backStep.sleeveProgressCm
            ?: return Result(Status.BACK_STEP_FAILED, frontResult = front, backResult = back)
        val backArmholeProgress = backStep.armholeProgressCm
            ?: return Result(Status.BACK_STEP_FAILED, frontResult = front, backResult = back)
        val frontEase = frontSleeveProgress - request.front.state.sleeveProgressCm -
            (frontArmholeProgress - request.front.state.armholeProgressCm)
        val backEase = backSleeveProgress - request.back.state.sleeveProgressCm -
            (backArmholeProgress - request.back.state.armholeProgressCm)

        // A null incremental target means the drafting method has not
        // prescribed how ease is distributed step-by-step. The sequence still
        // records measured ease, and the drafting integrator must validate the
        // aggregate against the declared seam ease before publishing notches.
        if (request.expectedFrontEaseAdvanceCm != null &&
            kotlin.math.abs(frontEase - request.expectedFrontEaseAdvanceCm) >
            request.frontEaseToleranceCm
        ) return Result(
            Status.FRONT_EASE_MISMATCH, front, back, frontEase, backEase
        )
        if (request.expectedBackEaseAdvanceCm != null &&
            kotlin.math.abs(backEase - request.expectedBackEaseAdvanceCm) >
            request.backEaseToleranceCm
        ) return Result(
            Status.BACK_EASE_MISMATCH, front, back, frontEase, backEase
        )

        return Result(Status.ACCEPTED, front, back, frontEase, backEase)
    }
}
