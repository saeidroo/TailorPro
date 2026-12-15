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
        AMBIGUOUS_CONTACT,
        SLEEVE_NOT_ADVANCED,
        ARMHOLE_NOT_ADVANCED,
        PROGRESS_MEASUREMENT_FAILED
    }

    data class Request(
        val state: PatternSleeveWalkingState,
        val sleeveCapPath: List<PatternSegment>,
        val armholePath: List<PatternSegment>,
        val armholeTransform: PatternRigidTransform2D,
        val proposedDeltaRadians: Double,
        val contactToleranceCm: Double = 1e-7,
        val sleeveDirection: PatternWalkingArcPositionResolver.Direction =
            PatternWalkingArcPositionResolver.Direction.FORWARD,
        val armholeDirection: PatternWalkingArcPositionResolver.Direction =
            PatternWalkingArcPositionResolver.Direction.FORWARD,
        val minimumProgressCm: Double = 1e-5,
        val arcLengthToleranceCm: Double = 1e-6
    )

    data class Result(
        val status: Status,
        val contact: PatternWalkingContact? = null,
        val nextState: PatternSleeveWalkingState? = null,
        val contactLocalPoint: PatternPointCm? = null,
        val contactResult: PatternWalkingContactResult? = null,
        val sleeveProgressCm: Double? = null,
        val armholeProgressCm: Double? = null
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

        // The active pin is invariant under rotation, so it remains an
        // intersection in every subsequent pose. It is the already-consumed
        // contact, not the next walking point; remove that one geometric
        // location before deciding whether the next contact is unique.
        // Never suppress solver ambiguity or overlap: those remain fail-closed.
        if (contacts.status == PatternWalkingContactStatus.AMBIGUOUS ||
            contacts.status == PatternWalkingContactStatus.OVERLAPPING ||
            contacts.unsupportedSegmentPairs != 0
        ) {
            val status = if (contacts.status == PatternWalkingContactStatus.OVERLAPPING) {
                Status.OVERLAPPING_CONTACT
            } else Status.AMBIGUOUS_CONTACT
            return Result(status = status, contactResult = contacts)
        }
        val consumedLocations = PatternWalkingPathLocationResolver.findLocations(
            request.sleeveCapPath,
            request.state.activePivot.localPoint,
            request.contactToleranceCm
        )
        // Some callers may supply an assembly pin that is not represented
        // as a vertex on the trimmed cap path. In that case there is no
        // path location to suppress; keep all solver contacts unchanged.
        val nextContacts = contacts.contacts.filterNot { contact ->
            val contactLocation = PatternWalkingPathLocationResolver.Location(
                contact.firstSegmentIndex,
                contact.firstParameter
            )
            consumedLocations.any { consumed ->
                PatternWalkingPathLocationResolver.samePathLocation(
                    consumed,
                    contactLocation
                )
            }
        }
        val status = when {
            nextContacts.isEmpty() -> Status.NO_CONTACT
            nextContacts.size > 1 -> Status.MULTIPLE_CONTACTS
            nextContacts.single().status == PatternWalkingContactStatus.AMBIGUOUS ->
                Status.AMBIGUOUS_CONTACT
            nextContacts.single().status == PatternWalkingContactStatus.OVERLAPPING ->
                Status.OVERLAPPING_CONTACT
            else -> Status.ACCEPTED
        }
        if (status != Status.ACCEPTED) {
            return Result(status = status, contactResult = contacts)
        }

        val contact = nextContacts.single()
        val progress = PatternWalkingContactProgressResolver.resolve(
            PatternWalkingContactProgressResolver.Request(
                contact = contact,
                sleeveCapPath = request.sleeveCapPath,
                armholePath = request.armholePath,
                sleeveDirection = request.sleeveDirection,
                armholeDirection = request.armholeDirection,
                previousSleeveProgressCm = request.state.sleeveProgressCm,
                previousArmholeProgressCm = request.state.armholeProgressCm,
                minimumProgressCm = request.minimumProgressCm,
                absoluteToleranceCm = request.arcLengthToleranceCm
            )
        )
        val progressStatus = when (progress.status) {
            PatternWalkingContactProgressResolver.Status.ACCEPTED -> null
            PatternWalkingContactProgressResolver.Status.SLEEVE_NOT_ADVANCED ->
                Status.SLEEVE_NOT_ADVANCED
            PatternWalkingContactProgressResolver.Status.ARMHOLE_NOT_ADVANCED ->
                Status.ARMHOLE_NOT_ADVANCED
            PatternWalkingContactProgressResolver.Status.MEASUREMENT_FAILED ->
                Status.PROGRESS_MEASUREMENT_FAILED
            PatternWalkingContactProgressResolver.Status.INVALID_INPUT ->
                Status.AMBIGUOUS_CONTACT
        }
        if (progressStatus != null) {
            return Result(
                status = progressStatus,
                contact = contact,
                contactResult = contacts,
                sleeveProgressCm = progress.sleeveProgressCm,
                armholeProgressCm = progress.armholeProgressCm
            )
        }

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
            pinToleranceCm = request.state.pinToleranceCm,
            sleeveProgressCm = progress.sleeveProgressCm!!,
            armholeProgressCm = progress.armholeProgressCm!!
        )
        return Result(
            status = Status.ACCEPTED,
            contact = contact,
            nextState = nextState,
            contactLocalPoint = localPoint,
            contactResult = contacts,
            sleeveProgressCm = progress.sleeveProgressCm,
            armholeProgressCm = progress.armholeProgressCm
        )
    }
}
