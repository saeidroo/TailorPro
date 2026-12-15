package ir.tailorpro.app

/**
 * Converts a contact's segment/Bezier parameter into cumulative path arc length.
 *
 * The contact solver reports a local parameter on each segment. Walking progress
 * must compare distances along the ordered seam, not Euclidean point distances.
 */
object PatternWalkingArcPositionResolver {
    enum class Direction { FORWARD, REVERSE }

    enum class Status {
        RESOLVED,
        INVALID_INPUT,
        MEASUREMENT_FAILED
    }

    data class Result(
        val status: Status,
        /** Distance from the selected traversal start, in centimeters. */
        val distanceFromTraversalStartCm: Double? = null,
        /** Canonical distance from the stored path beginning, in centimeters. */
        val distanceFromPathStartCm: Double? = null,
        val totalLengthCm: Double? = null,
        val estimatedAbsoluteErrorCm: Double? = null
    )

    fun resolve(
        path: List<PatternSegment>,
        segmentIndex: Int,
        segmentParameter: Double,
        direction: Direction = Direction.FORWARD,
        absoluteToleranceCm: Double = 1e-6,
        maxDepth: Int = 20
    ): Result {
        if (path.isEmpty() || segmentIndex !in path.indices ||
            !segmentParameter.isFinite() || segmentParameter !in 0.0..1.0 ||
            !absoluteToleranceCm.isFinite() || absoluteToleranceCm <= 0.0 ||
            maxDepth !in 0..30
        ) return Result(Status.INVALID_INPUT)

        // Reserve half the error budget for the full path and half for the prefix;
        // the reported progress uncertainty is the sum of both integrations.
        val integrationToleranceCm = absoluteToleranceCm / 2.0
        val total = measure(path, integrationToleranceCm, maxDepth)
            ?: return Result(Status.MEASUREMENT_FAILED)
        if (!total.converged) {
            return Result(Status.MEASUREMENT_FAILED, totalLengthCm = total.lengthCm)
        }
        val prefixSegments = path.take(segmentIndex).toMutableList()
        when {
            segmentParameter <= 0.0 -> Unit
            segmentParameter >= 1.0 -> prefixSegments += path[segmentIndex]
            else -> prefixSegments += PatternSegmentOperations.splitAt(
                path[segmentIndex], segmentParameter
            ).first
        }

        var prefixErrorCm = 0.0
        val prefixLength = if (prefixSegments.isEmpty()) {
            0.0
        } else {
            val prefix = measure(prefixSegments, integrationToleranceCm, maxDepth)
                ?: return Result(Status.MEASUREMENT_FAILED, totalLengthCm = total.lengthCm)
            if (!prefix.converged) {
                return Result(Status.MEASUREMENT_FAILED, totalLengthCm = total.lengthCm)
            }
            prefixErrorCm = prefix.estimatedAbsoluteErrorCm
            prefix.lengthCm
        }
        if (!total.converged || !prefixLength.isFinite() ||
            prefixLength < 0.0 || prefixLength > total.lengthCm + total.estimatedAbsoluteErrorCm
        ) return Result(Status.MEASUREMENT_FAILED, totalLengthCm = total.lengthCm)

        val canonical = prefixLength.coerceIn(0.0, total.lengthCm)
        val traversal = when (direction) {
            Direction.FORWARD -> canonical
            Direction.REVERSE -> total.lengthCm - canonical
        }
        return Result(
            status = Status.RESOLVED,
            distanceFromTraversalStartCm = traversal,
            distanceFromPathStartCm = canonical,
            totalLengthCm = total.lengthCm,
            estimatedAbsoluteErrorCm = total.estimatedAbsoluteErrorCm + prefixErrorCm
        )
    }

    private fun measure(
        segments: List<PatternSegment>,
        toleranceCm: Double,
        maxDepth: Int
    ): PatternCurveSampler.ArcLengthMeasurement? = try {
        PatternCurveSampler.measureArcLengthCm(
            PatternEdge("walking-arc-position", segments),
            toleranceCm,
            maxDepth
        )
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}
