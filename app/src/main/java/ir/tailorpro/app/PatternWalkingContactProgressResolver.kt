package ir.tailorpro.app

/**
 * Resolves one geometric contact to cumulative progress on BOTH seams.
 *
 * A valid next walking contact must advance along the sleeve-cap traversal
 * and the armhole traversal. Euclidean displacement is not a substitute for
 * seam progress, especially around curved sections.
 */
object PatternWalkingContactProgressResolver {
    enum class Status {
        ACCEPTED,
        INVALID_INPUT,
        MEASUREMENT_FAILED,
        SLEEVE_NOT_ADVANCED,
        ARMHOLE_NOT_ADVANCED
    }

    data class Request(
        val contact: PatternWalkingContact,
        val sleeveCapPath: List<PatternSegment>,
        val armholePath: List<PatternSegment>,
        val sleeveDirection: PatternWalkingArcPositionResolver.Direction,
        val armholeDirection: PatternWalkingArcPositionResolver.Direction,
        val previousSleeveProgressCm: Double,
        val previousArmholeProgressCm: Double,
        val minimumProgressCm: Double = 1e-5,
        val absoluteToleranceCm: Double = 1e-6,
        val maxDepth: Int = 20
    )

    data class Result(
        val status: Status,
        val sleeveProgressCm: Double? = null,
        val armholeProgressCm: Double? = null,
        val sleeveTotalLengthCm: Double? = null,
        val armholeTotalLengthCm: Double? = null,
        val sleeveProgressErrorCm: Double? = null,
        val armholeProgressErrorCm: Double? = null
    )

    fun resolve(request: Request): Result {
        if (request.sleeveCapPath.isEmpty() || request.armholePath.isEmpty() ||
            !request.previousSleeveProgressCm.isFinite() || request.previousSleeveProgressCm < 0.0 ||
            !request.previousArmholeProgressCm.isFinite() || request.previousArmholeProgressCm < 0.0 ||
            !request.minimumProgressCm.isFinite() || request.minimumProgressCm <= 0.0 ||
            !request.absoluteToleranceCm.isFinite() || request.absoluteToleranceCm <= 0.0 ||
            request.maxDepth !in 0..30 ||
            request.contact.firstSegmentIndex !in request.sleeveCapPath.indices ||
            request.contact.secondSegmentIndex !in request.armholePath.indices ||
            !request.contact.firstParameter.isFinite() ||
            request.contact.firstParameter !in 0.0..1.0 ||
            !request.contact.secondParameter.isFinite() ||
            request.contact.secondParameter !in 0.0..1.0
        ) return Result(Status.INVALID_INPUT)

        if (request.contact.status == PatternWalkingContactStatus.AMBIGUOUS ||
            request.contact.status == PatternWalkingContactStatus.OVERLAPPING
        ) return Result(Status.INVALID_INPUT)

        val sleeve = PatternWalkingArcPositionResolver.resolve(
            request.sleeveCapPath,
            request.contact.firstSegmentIndex,
            request.contact.firstParameter,
            request.sleeveDirection,
            request.absoluteToleranceCm,
            request.maxDepth
        )
        if (sleeve.status != PatternWalkingArcPositionResolver.Status.RESOLVED) {
            return Result(Status.MEASUREMENT_FAILED)
        }
        val armhole = PatternWalkingArcPositionResolver.resolve(
            request.armholePath,
            request.contact.secondSegmentIndex,
            request.contact.secondParameter,
            request.armholeDirection,
            request.absoluteToleranceCm,
            request.maxDepth
        )
        if (armhole.status != PatternWalkingArcPositionResolver.Status.RESOLVED) {
            return Result(Status.MEASUREMENT_FAILED)
        }

        val sleeveProgress = sleeve.distanceFromTraversalStartCm!!
        val armholeProgress = armhole.distanceFromTraversalStartCm!!
        val sleeveError = sleeve.estimatedAbsoluteErrorCm!!
        val armholeError = armhole.estimatedAbsoluteErrorCm!!
        if (sleeveProgress - sleeveError <
            request.previousSleeveProgressCm + request.minimumProgressCm
        ) return Result(
            status = Status.SLEEVE_NOT_ADVANCED,
            sleeveProgressCm = sleeveProgress,
            armholeProgressCm = armholeProgress,
            sleeveTotalLengthCm = sleeve.totalLengthCm,
            armholeTotalLengthCm = armhole.totalLengthCm,
            sleeveProgressErrorCm = sleeveError,
            armholeProgressErrorCm = armholeError
        )
        if (armholeProgress - armholeError <
            request.previousArmholeProgressCm + request.minimumProgressCm
        ) return Result(
            status = Status.ARMHOLE_NOT_ADVANCED,
            sleeveProgressCm = sleeveProgress,
            armholeProgressCm = armholeProgress,
            sleeveTotalLengthCm = sleeve.totalLengthCm,
            armholeTotalLengthCm = armhole.totalLengthCm,
            sleeveProgressErrorCm = sleeveError,
            armholeProgressErrorCm = armholeError
        )
        return Result(
            status = Status.ACCEPTED,
            sleeveProgressCm = sleeveProgress,
            armholeProgressCm = armholeProgress,
            sleeveTotalLengthCm = sleeve.totalLengthCm,
            armholeTotalLengthCm = armhole.totalLengthCm,
            sleeveProgressErrorCm = sleeveError,
            armholeProgressErrorCm = armholeError
        )
    }
}
