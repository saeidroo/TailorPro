package ir.tailorpro.app

/**
 * Evaluates one proposed sleeve rotation and, only for a unique supported
 * contact, advances the active walking pin. It deliberately does not guess
 * a rotation angle or choose among multiple contacts.
 */
object PatternSleeveWalkingStepResolver {
    enum class Status {
        ACCEPTED,
        NO_CONTACT,
        MULTIPLE_CONTACTS,
        OVERLAPPING_CONTACT,
        AMBIGUOUS_CONTACT
    }

    data class Request(
        val state: PatternSleeveWalkingState,
        val sleeveCapPath: List<PatternSegment>,
        val armholePath: List<PatternSegment>,
        val armholeTransform: PatternRigidTransform2D,
        val proposedDeltaRadians: Double,
        val contactToleranceCm: Double = 1e-7
    )

    data class Result(
        val status: Status,
        val contact: PatternWalkingContact? = null,
        val nextState: PatternSleeveWalkingState? = null,
        val contactLocalPoint: PatternPointCm? = null,
        val contactResult: PatternWalkingContactResult? = null
    )

    fun resolve(request: Request): Result {
        require(request.sleeveCapPath.isNotEmpty() && request.armholePath.isNotEmpty()) {
            "مسیر تاج آستین و حلقه باید خالی نباشند."
        }
        require(request.proposedDeltaRadians.isFinite()) {
            "زاویه پیشنهادی پیمایش باید محدود باشد."
        }
        require(request.contactToleranceCm.isFinite() && request.contactToleranceCm > 0.0) {
            "تلرانس تماس باید محدود و مثبت باشد."
        }

        val rotated = request.state.rotateAroundActivePivot(request.proposedDeltaRadians)
        val contacts = PatternWalkingContactSolver.solve(
            movingPath = request.sleeveCapPath,
            movingTransform = rotated.transform,
            fixedPath = request.armholePath,
            fixedTransform = request.armholeTransform,
            toleranceCm = request.contactToleranceCm
        )

        val status = when (contacts.status) {
            PatternWalkingContactStatus.NO_CONTACT -> Status.NO_CONTACT
            PatternWalkingContactStatus.MULTIPLE_CONTACTS -> Status.MULTIPLE_CONTACTS
            PatternWalkingContactStatus.OVERLAPPING -> Status.OVERLAPPING_CONTACT
            PatternWalkingContactStatus.AMBIGUOUS -> Status.AMBIGUOUS_CONTACT
            PatternWalkingContactStatus.CROSSING,
            PatternWalkingContactStatus.TOUCHING -> {
                if (contacts.unsupportedSegmentPairs != 0 || contacts.contacts.size != 1) {
                    Status.AMBIGUOUS_CONTACT
                } else Status.ACCEPTED
            }
        }
        if (status != Status.ACCEPTED) {
            return Result(status = status, contactResult = contacts)
        }

        val contact = contacts.contacts.single()
        val localPoint = rotated.transform.inverse().transformPoint(contact.point)
        if (!localPoint.isFinite()) {
            return Result(Status.AMBIGUOUS_CONTACT, contactResult = contacts)
        }

        val nextState = PatternSleeveWalkingState(
            side = request.state.side,
            transform = rotated.transform,
            activePivot = PatternWalkingPivot(localPoint, contact.point),
            stepIndex = request.state.stepIndex + 1,
            accumulatedRotationRadians = rotated.accumulatedRotationRadians,
            pinToleranceCm = request.state.pinToleranceCm
        )
        return Result(
            status = Status.ACCEPTED,
            contact = contact,
            nextState = nextState,
            contactLocalPoint = localPoint,
            contactResult = contacts
        )
    }
}
