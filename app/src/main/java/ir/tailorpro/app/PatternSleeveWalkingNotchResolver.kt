package ir.tailorpro.app

/**
 * Converts an accepted complete walking sequence into paired seam-notch
 * stations. Stations are arc distances from each seam's configured traversal
 * start, not straight-line distances or guessed geometric offsets.
 *
 * Coordinates are deliberately not fabricated here: the pattern renderer can
 * map each station back onto its own seam using its arc-length parameterizer.
 */
object PatternSleeveWalkingNotchResolver {
    enum class Status {
        RESOLVED,
        INCOMPLETE_SEQUENCE,
        INVALID_INPUT,
        NON_MONOTONIC_PROGRESS,
        MISSING_CONTACT
    }

    data class NotchStation(
        val side: PatternSleeveWalkingSide,
        val stepIndex: Int,
        val sleeveCapDistanceCm: Double,
        val armholeDistanceCm: Double,
        val incrementalEaseCm: Double
    )

    data class Result(
        val status: Status,
        val front: List<NotchStation> = emptyList(),
        val back: List<NotchStation> = emptyList()
    )

    fun resolve(sequence: PatternSleeveWalkingSequenceResolver.Result): Result {
        if (sequence.status != PatternSleeveWalkingSequenceResolver.Status.COMPLETED) {
            return Result(Status.INCOMPLETE_SEQUENCE)
        }
        if (sequence.frontState.side != PatternSleeveWalkingSide.FRONT ||
            sequence.backState.side != PatternSleeveWalkingSide.BACK ||
            sequence.completedSteps.isEmpty()
        ) return Result(Status.INVALID_INPUT)

        fun stations(side: PatternSleeveWalkingSide): Pair<Status, List<NotchStation>> {
            val output = mutableListOf<NotchStation>()
            var previousSleeve = 0.0
            var previousArmhole = 0.0
            var previousStepIndex = -1
            for (record in sequence.completedSteps) {
                val search = if (side == PatternSleeveWalkingSide.FRONT) {
                    record.front
                } else record.back
                if (search.status != PatternSleeveWalkingAngleSearchResolver.Status.FOUND) {
                    return Status.INVALID_INPUT to emptyList()
                }
                val step = search.stepResult
                    ?: return Status.MISSING_CONTACT to emptyList()
                if (step.status != PatternSleeveWalkingStepResolver.Status.ACCEPTED ||
                    step.contact == null
                ) return Status.MISSING_CONTACT to emptyList()
                val sleeve = step.sleeveProgressCm
                    ?: return Status.INVALID_INPUT to emptyList()
                val armhole = step.armholeProgressCm
                    ?: return Status.INVALID_INPUT to emptyList()
                val ease = if (side == PatternSleeveWalkingSide.FRONT) {
                    record.frontEaseAdvanceCm
                } else record.backEaseAdvanceCm
                val nextState = step.nextState
                if (nextState == null || nextState.side != side ||
                    nextState.sleeveProgressCm != sleeve ||
                    nextState.armholeProgressCm != armhole
                ) return Status.INVALID_INPUT to emptyList()
                if (!sleeve.isFinite() || !armhole.isFinite() || !ease.isFinite() ||
                    sleeve <= previousSleeve || armhole <= previousArmhole ||
                    record.index <= previousStepIndex
                ) return Status.NON_MONOTONIC_PROGRESS to emptyList()

                output += NotchStation(
                    side = side,
                    stepIndex = record.index,
                    sleeveCapDistanceCm = sleeve,
                    armholeDistanceCm = armhole,
                    incrementalEaseCm = ease
                )
                previousSleeve = sleeve
                previousArmhole = armhole
                previousStepIndex = record.index
            }
            return Status.RESOLVED to output
        }

        val (frontStatus, front) = stations(PatternSleeveWalkingSide.FRONT)
        if (frontStatus != Status.RESOLVED) return Result(frontStatus)
        val (backStatus, back) = stations(PatternSleeveWalkingSide.BACK)
        if (backStatus != Status.RESOLVED) return Result(backStatus)
        val lastFront = front.last()
        val lastBack = back.last()
        if (sequence.frontState.sleeveProgressCm != lastFront.sleeveCapDistanceCm ||
            sequence.frontState.armholeProgressCm != lastFront.armholeDistanceCm ||
            sequence.backState.sleeveProgressCm != lastBack.sleeveCapDistanceCm ||
            sequence.backState.armholeProgressCm != lastBack.armholeDistanceCm
        ) return Result(Status.INVALID_INPUT)
        return Result(Status.RESOLVED, front, back)
    }
}
