package ir.tailorpro.app

/**
 * Extracts the four native seam edges required to start front/back sleeve walking.
 * Only explicit seam-join references and reversed flags are trusted.
 */
object PatternSleeveWalkingDraftingInputFactory {
    enum class Status {
        READY, MISSING_OR_DUPLICATE_JOIN, MULTI_EDGE_PATH_UNSUPPORTED,
        MISSING_OR_DUPLICATE_PIECE, MISSING_OR_DUPLICATE_EDGE, INVALID_INITIAL_POSE
    }

    data class Half(
        val state: PatternSleeveWalkingState,
        val sleeveCapPath: List<PatternSegment>,
        val armholePath: List<PatternSegment>,
        val expectedEaseCm: Double
    )

    data class Result(
        val status: Status,
        val front: Half? = null,
        val back: Half? = null,
        val message: String? = null
    )

    fun create(
        document: TailorPatternDocument,
        continuityToleranceCm: Double = 1e-6,
        pinToleranceCm: Double = 1e-6
    ): Result {
        fun fail(status: Status, message: String) = Result(status, message = message)
        fun extract(joinId: String, side: PatternSleeveWalkingSide): Pair<Half?, Result?> {
            val seamJoin = document.seamJoins.filter { it.id == joinId }.singleOrNull()
                ?: return null to fail(Status.MISSING_OR_DUPLICATE_JOIN, "اتصال درز $joinId یکتا نیست.")
            if (!seamJoin.expectedEaseCm.isFinite() || seamJoin.expectedEaseCm < 0.0) {
                return null to fail(Status.INVALID_INITIAL_POSE, "آزادی درز $joinId معتبر نیست.")
            }
            val bodyRef = seamJoin.firstPath.edges.singleOrNull()
                ?: return null to fail(Status.MULTI_EDGE_PATH_UNSUPPORTED, "مسیر حلقه $joinId باید دقیقاً یک لبه داشته باشد.")
            val sleeveRef = seamJoin.secondPath.edges.singleOrNull()
                ?: return null to fail(Status.MULTI_EDGE_PATH_UNSUPPORTED, "مسیر تاج $joinId باید دقیقاً یک لبه داشته باشد.")
            val bodyPiece = document.pieces.filter { it.id == bodyRef.pieceId }.singleOrNull()
                ?: return null to fail(Status.MISSING_OR_DUPLICATE_PIECE, "قطعه ${bodyRef.pieceId} یکتا نیست.")
            val sleevePiece = document.pieces.filter { it.id == sleeveRef.pieceId }.singleOrNull()
                ?: return null to fail(Status.MISSING_OR_DUPLICATE_PIECE, "قطعه ${sleeveRef.pieceId} یکتا نیست.")
            val bodyEdge = bodyPiece.edges.filter { it.id == bodyRef.edgeId }.singleOrNull()
                ?: return null to fail(Status.MISSING_OR_DUPLICATE_EDGE, "لبه ${bodyRef.edgeId} یکتا نیست.")
            val sleeveEdge = sleevePiece.edges.filter { it.id == sleeveRef.edgeId }.singleOrNull()
                ?: return null to fail(Status.MISSING_OR_DUPLICATE_EDGE, "لبه ${sleeveRef.edgeId} یکتا نیست.")

            val pose = PatternSleeveWalkingInitialStateFactory.create(
                side = side,
                sleeveCapPath = sleeveEdge.segments,
                armholePath = bodyEdge.segments,
                sleeveDirection = if (sleeveRef.reversed) PatternWalkingArcPositionResolver.Direction.REVERSE
                    else PatternWalkingArcPositionResolver.Direction.FORWARD,
                armholeDirection = if (bodyRef.reversed) PatternWalkingArcPositionResolver.Direction.REVERSE
                    else PatternWalkingArcPositionResolver.Direction.FORWARD,
                continuityToleranceCm = continuityToleranceCm,
                pinToleranceCm = pinToleranceCm
            )
            if (pose.status != PatternSleeveWalkingInitialStateFactory.Status.READY || pose.state == null) {
                return null to fail(Status.INVALID_INITIAL_POSE,
                    pose.message ?: "وضعیت آغازین پیمایش $joinId ساخته نشد.")
            }
            return Half(pose.state, pose.sleeveCapPath, pose.armholePath, seamJoin.expectedEaseCm) to null
        }

        val (front, frontError) = extract("front-sleeve-cap-to-armhole", PatternSleeveWalkingSide.FRONT)
        if (frontError != null) return frontError
        val (back, backError) = extract("back-sleeve-cap-to-armhole", PatternSleeveWalkingSide.BACK)
        if (backError != null) return backError
        return Result(Status.READY, front = front, back = back)
    }
}
