package ir.tailorpro.app

/**
 * Applies measured walking stations to the native pattern document.
 *
 * The caller must provide a completed, validated walking sequence. This
 * integrator does not invent a walking path, infer seam direction, or estimate
 * notch percentages. Distances are measured from the exact traversal starts
 * used by the walking resolver.
 */
object PatternSleeveWalkingPatternIntegrator {
    enum class Status {
        APPLIED,
        INVALID_NOTCH_RESULT,
        MISSING_SEAM_JOIN,
        MISSING_EDGE,
        INVALID_EDGE_GEOMETRY,
        NOTCH_OUTSIDE_EDGE,
        SEAM_EASE_MISMATCH,
        INVALID_DOCUMENT
    }

    data class Result(
        val status: Status,
        val document: TailorPatternDocument? = null,
        val message: String? = null,
        val seamChecks: List<PatternGeometryMetrics.SeamJoinCheck> = emptyList()
    )

    fun apply(
        document: TailorPatternDocument,
        notches: PatternSleeveWalkingNotchResolver.Result,
        toleranceCm: Double = 1e-5
    ): Result {
        if (notches.status != PatternSleeveWalkingNotchResolver.Status.RESOLVED ||
            notches.front.isEmpty() || notches.back.isEmpty() ||
            !toleranceCm.isFinite() || toleranceCm < 0.0
        ) return Result(Status.INVALID_NOTCH_RESULT)

        val frontJoin = document.seamJoins.singleOrNull { it.id == "front-sleeve-cap-to-armhole" }
            ?: return Result(Status.MISSING_SEAM_JOIN)
        val backJoin = document.seamJoins.singleOrNull { it.id == "back-sleeve-cap-to-armhole" }
            ?: return Result(Status.MISSING_SEAM_JOIN)

        fun edgeRef(join: PatternSeamJoin): Pair<PatternSeamEdgeRef, PatternSeamEdgeRef>? {
            val first = join.firstPath.edges.singleOrNull() ?: return null
            val second = join.secondPath.edges.singleOrNull() ?: return null
            return first to second
        }
        val frontRefs = edgeRef(frontJoin) ?: return Result(Status.MISSING_EDGE)
        val backRefs = edgeRef(backJoin) ?: return Result(Status.MISSING_EDGE)

        val mutablePieces = document.pieces.toMutableList()
        fun addPair(
            side: String,
            stations: List<PatternSleeveWalkingNotchResolver.NotchStation>,
            bodyRef: PatternSeamEdgeRef,
            sleeveRef: PatternSeamEdgeRef
        ): Status {
            val bodyPieceIndex = mutablePieces.indexOfFirst { it.id == bodyRef.pieceId }
            val sleevePieceIndex = mutablePieces.indexOfFirst { it.id == sleeveRef.pieceId }
            if (bodyPieceIndex < 0 || sleevePieceIndex < 0) return Status.MISSING_EDGE
            val bodyPiece = mutablePieces[bodyPieceIndex]
            val sleevePiece = mutablePieces[sleevePieceIndex]
            val bodyEdge = bodyPiece.edges.singleOrNull { it.id == bodyRef.edgeId }
                ?: return Status.MISSING_EDGE
            val sleeveEdge = sleevePiece.edges.singleOrNull { it.id == sleeveRef.edgeId }
                ?: return Status.MISSING_EDGE
            val bodyMeasure = PatternGeometryMetrics.edgeArcLengthMeasurementCm(bodyEdge)
            val sleeveMeasure = PatternGeometryMetrics.edgeArcLengthMeasurementCm(sleeveEdge)
            if (!bodyMeasure.converged || !sleeveMeasure.converged ||
                !bodyMeasure.lengthCm.isFinite() || !sleeveMeasure.lengthCm.isFinite()
            ) return Status.INVALID_EDGE_GEOMETRY

            val bodyNotches = mutableListOf<PatternNotch>()
            val sleeveNotches = mutableListOf<PatternNotch>()
            for (station in stations) {
                val bodyOffset = station.armholeDistanceCm
                val sleeveOffset = station.sleeveCapDistanceCm
                if (!bodyOffset.isFinite() || !sleeveOffset.isFinite() ||
                    bodyOffset <= 0.0 || sleeveOffset <= 0.0 ||
                    bodyOffset > bodyMeasure.lengthCm + toleranceCm ||
                    sleeveOffset > sleeveMeasure.lengthCm + toleranceCm
                ) return Status.NOTCH_OUTSIDE_EDGE
                if (bodyOffset >= bodyMeasure.lengthCm - toleranceCm ||
                    sleeveOffset >= sleeveMeasure.lengthCm - toleranceCm
                ) return Status.NOTCH_OUTSIDE_EDGE

                val suffix = station.stepIndex.toString().padStart(3, '0')
                bodyNotches += PatternNotch(
                    id = "$side-armhole-walk-$suffix",
                    edgeId = bodyEdge.id,
                    offsetCm = if (bodyRef.reversed) bodyMeasure.lengthCm - bodyOffset else bodyOffset
                )
                sleeveNotches += PatternNotch(
                    id = "$side-sleeve-cap-walk-$suffix",
                    edgeId = sleeveEdge.id,
                    offsetCm = if (sleeveRef.reversed) sleeveMeasure.lengthCm - sleeveOffset else sleeveOffset
                )
            }

            // Replace legacy percentage-based notches only on these walking edges.
            mutablePieces[bodyPieceIndex] = bodyPiece.copy(
                notches = bodyPiece.notches.filterNot { it.edgeId == bodyEdge.id } + bodyNotches
            )
            // Re-find the sleeve piece in case both references address one piece.
            val refreshedSleeveIndex = mutablePieces.indexOfFirst { it.id == sleevePiece.id }
            val refreshedSleeve = mutablePieces[refreshedSleeveIndex]
            mutablePieces[refreshedSleeveIndex] = refreshedSleeve.copy(
                notches = refreshedSleeve.notches.filterNot { it.edgeId == sleeveEdge.id } + sleeveNotches
            )
            return Status.APPLIED
        }

        val frontStatus = addPair("front", notches.front, frontRefs.first, frontRefs.second)
        if (frontStatus != Status.APPLIED) return Result(frontStatus)
        val backStatus = addPair("back", notches.back, backRefs.first, backRefs.second)
        if (backStatus != Status.APPLIED) return Result(backStatus)

        val updated = document.copy(pieces = mutablePieces)
        val errors = updated.validate()
        if (errors.isNotEmpty()) {
            return Result(Status.INVALID_DOCUMENT, message = errors.joinToString("؛ "))
        }
        val seamChecks = try {
            PatternGeometryMetrics.checkSeamJoinArcLengths(
                document = updated,
                toleranceCm = toleranceCm
            )
        } catch (error: IllegalArgumentException) {
            return Result(Status.INVALID_DOCUMENT, message = error.message)
        }
        if (seamChecks.any { !it.withinTolerance }) {
            return Result(
                status = Status.SEAM_EASE_MISMATCH,
                message = "طول واقعی درز آستین با آزادی طراحی‌شده مطابقت ندارد.",
                seamChecks = seamChecks
            )
        }
        return Result(Status.APPLIED, updated, seamChecks = seamChecks)
    }
}
