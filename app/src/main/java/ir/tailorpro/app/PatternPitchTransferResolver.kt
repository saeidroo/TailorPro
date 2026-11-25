package ir.tailorpro.app

/**
 * انتقال فاصله قوسیِ یک نقطه تعادل از یک مسیر به مسیر متناظر دیگر.
 *
 * این resolver فقط فاصله قوسی را منتقل می‌کند؛ حرکت صلب/تماس مرحله‌ای آستین
 * را شبیه‌سازی نمی‌کند و بدون landmark معتبر نباید به‌عنوان Walking معرفی شود.
 */
object PatternPitchTransferResolver {
    enum class TraversalDirection { FORWARD, REVERSE }

    enum class Status {
        TRANSFERRED,
        INVALID_INPUT,
        SOURCE_MEASUREMENT_FAILED,
        TARGET_MEASUREMENT_FAILED,
        TARGET_DISTANCE_OUT_OF_RANGE
    }

    data class Request(
        val sourceEdge: PatternEdge,
        val sourceDistanceFromStartCm: Double,
        val sourceDirection: TraversalDirection,
        val targetEdge: PatternEdge,
        val targetStartOffsetFromBeginningCm: Double,
        val targetDirection: TraversalDirection,
        val absoluteToleranceCm: Double = 1e-6,
        val maxDepth: Int = 20
    )

    data class Result(
        val status: Status,
        /** فاصله قوسی نقطه روی لبه مقصد، در ترتیب ذخیره‌شده لبه. */
        val targetOffsetFromBeginningCm: Double? = null,
        val point: PatternPointCm? = null,
        /** مماس در جهت پیمایش انتخاب‌شده روی مقصد. */
        val tangentX: Double? = null,
        val tangentY: Double? = null,
        val transferredDistanceCm: Double? = null,
        val sourceTotalLengthCm: Double? = null,
        val targetTotalLengthCm: Double? = null,
        val estimatedOffsetErrorCm: Double? = null,
        val estimatedTotalLengthErrorCm: Double? = null
    )

    fun resolve(request: Request): Result {
        if (!request.sourceDistanceFromStartCm.isFinite() ||
            request.sourceDistanceFromStartCm < 0.0 ||
            !request.targetStartOffsetFromBeginningCm.isFinite() ||
            request.targetStartOffsetFromBeginningCm < 0.0 ||
            !request.absoluteToleranceCm.isFinite() ||
            request.absoluteToleranceCm <= 0.0 ||
            request.maxDepth !in 0..30 ||
            request.sourceEdge.segments.isEmpty() ||
            request.targetEdge.segments.isEmpty()
        ) return Result(Status.INVALID_INPUT)

        val source = try {
            sample(
                request.sourceEdge,
                request.sourceDistanceFromStartCm,
                request.sourceDirection,
                request.absoluteToleranceCm,
                request.maxDepth
            )
        } catch (_: IllegalArgumentException) {
            return Result(Status.SOURCE_MEASUREMENT_FAILED)
        } catch (_: IllegalStateException) {
            return Result(Status.SOURCE_MEASUREMENT_FAILED)
        }

        val targetStart = try {
            sample(
                request.targetEdge,
                request.targetStartOffsetFromBeginningCm,
                request.targetDirection,
                request.absoluteToleranceCm,
                request.maxDepth
            )
        } catch (_: IllegalArgumentException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.totalLengthCm
            )
        } catch (_: IllegalStateException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.totalLengthCm
            )
        }

        val targetDistance = request.sourceDistanceFromStartCm
        val remaining = targetStart.totalLengthCm - request.targetStartOffsetFromBeginningCm
        if (targetDistance > remaining + request.absoluteToleranceCm) {
            return Result(
                status = Status.TARGET_DISTANCE_OUT_OF_RANGE,
                transferredDistanceCm = targetDistance,
                sourceTotalLengthCm = source.totalLengthCm,
                targetTotalLengthCm = targetStart.totalLengthCm
            )
        }

        val targetTraversalOffset = request.targetStartOffsetFromBeginningCm + targetDistance
        val targetSample = try {
            sample(
                request.targetEdge,
                targetTraversalOffset,
                request.targetDirection,
                request.absoluteToleranceCm,
                request.maxDepth
            )
        } catch (_: IllegalArgumentException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.totalLengthCm,
                targetTotalLengthCm = targetStart.totalLengthCm
            )
        } catch (_: IllegalStateException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.totalLengthCm,
                targetTotalLengthCm = targetStart.totalLengthCm
            )
        }

        val canonicalOffset = when (request.targetDirection) {
            TraversalDirection.FORWARD -> targetTraversalOffset
            TraversalDirection.REVERSE -> targetSample.totalLengthCm - targetTraversalOffset
        }
        return Result(
            status = Status.TRANSFERRED,
            targetOffsetFromBeginningCm = canonicalOffset,
            point = targetSample.point,
            tangentX = targetSample.tangentX,
            tangentY = targetSample.tangentY,
            transferredDistanceCm = targetDistance,
            sourceTotalLengthCm = source.totalLengthCm,
            targetTotalLengthCm = targetSample.totalLengthCm,
            estimatedOffsetErrorCm = targetSample.estimatedOffsetErrorCm,
            estimatedTotalLengthErrorCm = targetSample.estimatedTotalLengthErrorCm
        )
    }

    private fun sample(
        edge: PatternEdge,
        traversalOffsetCm: Double,
        direction: TraversalDirection,
        toleranceCm: Double,
        maxDepth: Int
    ): PatternCurveSampler.ArcLengthSample = when (direction) {
        TraversalDirection.FORWARD -> PatternCurveSampler.sampleAtArcLengthOffset(
            edge, traversalOffsetCm, toleranceCm, maxDepth
        )
        TraversalDirection.REVERSE -> PatternCurveSampler.sampleAtArcLengthOffsetFromEnd(
            edge, traversalOffsetCm, toleranceCm, maxDepth
        )
    }
}
