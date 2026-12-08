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
        SOURCE_DISTANCE_OUT_OF_RANGE,
        TARGET_MEASUREMENT_FAILED,
        TARGET_START_OUT_OF_RANGE,
        TARGET_DISTANCE_OUT_OF_RANGE
    }

    data class Request(
        val sourceEdge: PatternEdge,
        val sourceDistanceFromTraversalStartCm: Double,
        val sourceDirection: TraversalDirection,
        val targetEdge: PatternEdge,
        val targetStartDistanceFromTraversalStartCm: Double,
        val targetDirection: TraversalDirection,
        val absoluteToleranceCm: Double = 1e-6,
        val maxDepth: Int = 20
    )

    data class Result(
        val status: Status,
        /** فاصله قوسی نقطه روی لبه مقصد، در ترتیب ذخیره‌شده لبه. */
        val sourcePoint: PatternPointCm? = null,
        val sourceTangentX: Double? = null,
        val sourceTangentY: Double? = null,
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
        if (!request.sourceDistanceFromTraversalStartCm.isFinite() ||
            request.sourceDistanceFromTraversalStartCm < 0.0 ||
            !request.targetStartDistanceFromTraversalStartCm.isFinite() ||
            request.targetStartDistanceFromTraversalStartCm < 0.0 ||
            !request.absoluteToleranceCm.isFinite() ||
            request.absoluteToleranceCm <= 0.0 ||
            request.maxDepth !in 0..30 ||
            request.sourceEdge.segments.isEmpty() ||
            request.targetEdge.segments.isEmpty()
        ) return Result(Status.INVALID_INPUT)

        val source = try {
            PatternGeometryMetrics.edgeArcLengthMeasurementCm(
                request.sourceEdge, request.absoluteToleranceCm, request.maxDepth
            )
        } catch (_: IllegalArgumentException) {
            return Result(Status.SOURCE_MEASUREMENT_FAILED)
        } catch (_: IllegalStateException) {
            return Result(Status.SOURCE_MEASUREMENT_FAILED)
        }
        if (!source.converged || !source.lengthCm.isFinite() ||
            !source.estimatedAbsoluteErrorCm.isFinite()
        ) return Result(Status.SOURCE_MEASUREMENT_FAILED)
        if (request.sourceDistanceFromTraversalStartCm >
            source.lengthCm - source.estimatedAbsoluteErrorCm
        ) return Result(
            status = Status.SOURCE_DISTANCE_OUT_OF_RANGE,
            sourceTotalLengthCm = source.lengthCm
        )

        val sourceSample = try {
            sample(
                request.sourceEdge,
                request.sourceDistanceFromTraversalStartCm,
                request.sourceDirection,
                request.absoluteToleranceCm,
                request.maxDepth
            )
        } catch (_: IllegalArgumentException) {
            return Result(
                status = Status.SOURCE_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.lengthCm
            )
        } catch (_: IllegalStateException) {
            return Result(
                status = Status.SOURCE_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.lengthCm
            )
        }

        val targetMeasurement = try {
            PatternGeometryMetrics.edgeArcLengthMeasurementCm(
                request.targetEdge, request.absoluteToleranceCm, request.maxDepth
            )
        } catch (_: IllegalArgumentException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.lengthCm
            )
        } catch (_: IllegalStateException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.lengthCm
            )
        }
        if (!targetMeasurement.converged || !targetMeasurement.lengthCm.isFinite() ||
            !targetMeasurement.estimatedAbsoluteErrorCm.isFinite()
        ) return Result(
            status = Status.TARGET_MEASUREMENT_FAILED,
            sourceTotalLengthCm = source.lengthCm
        )

        val safeTargetLength = targetMeasurement.lengthCm -
            targetMeasurement.estimatedAbsoluteErrorCm
        if (request.targetStartDistanceFromTraversalStartCm > safeTargetLength) {
            return Result(
                status = Status.TARGET_START_OUT_OF_RANGE,
                sourceTotalLengthCm = source.lengthCm,
                targetTotalLengthCm = targetMeasurement.lengthCm
            )
        }
        val targetDistance = request.sourceDistanceFromTraversalStartCm
        val remaining = safeTargetLength - request.targetStartDistanceFromTraversalStartCm
        if (targetDistance > remaining) {
            return Result(
                status = Status.TARGET_DISTANCE_OUT_OF_RANGE,
                transferredDistanceCm = targetDistance,
                sourceTotalLengthCm = source.lengthCm,
                targetTotalLengthCm = targetMeasurement.lengthCm
            )
        }

        val targetTraversalOffset = request.targetStartDistanceFromTraversalStartCm + targetDistance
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
                sourceTotalLengthCm = source.lengthCm,
                targetTotalLengthCm = targetMeasurement.lengthCm
            )
        } catch (_: IllegalStateException) {
            return Result(
                status = Status.TARGET_MEASUREMENT_FAILED,
                sourceTotalLengthCm = source.lengthCm,
                targetTotalLengthCm = targetMeasurement.lengthCm
            )
        }

        val canonicalOffset = when (request.targetDirection) {
            TraversalDirection.FORWARD -> targetTraversalOffset
            TraversalDirection.REVERSE -> targetMeasurement.lengthCm - targetTraversalOffset
        }
        return Result(
            status = Status.TRANSFERRED,
            sourcePoint = sourceSample.point,
            sourceTangentX = sourceSample.tangentX,
            sourceTangentY = sourceSample.tangentY,
            targetOffsetFromBeginningCm = canonicalOffset,
            point = targetSample.point,
            tangentX = targetSample.tangentX,
            tangentY = targetSample.tangentY,
            transferredDistanceCm = targetDistance,
            sourceTotalLengthCm = source.lengthCm,
            targetTotalLengthCm = targetMeasurement.lengthCm,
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
