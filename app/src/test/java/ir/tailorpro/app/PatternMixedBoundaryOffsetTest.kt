package ir.tailorpro.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternMixedBoundaryOffsetTest {
    private fun roundedCornerPiece(reverse: Boolean = false): PatternPieceGeometry {
        val segments = listOf<PatternSegment>(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(8.0, 0.0),
                PatternPointCm(9.0, 0.0),
                PatternPointCm(10.0, 1.0),
                PatternPointCm(10.0, 2.0)
            ),
            PatternSegment.Line(PatternPointCm(10.0, 2.0), PatternPointCm(10.0, 10.0)),
            PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)),
            PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
        )
        val ordered = if (reverse) segments.reversed().map { segment ->
            when (segment) {
                is PatternSegment.Line -> PatternSegment.Line(segment.end, segment.start)
                is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                    segment.end, segment.control2, segment.control1, segment.start
                )
            }
        } else segments
        return PatternPieceGeometry(
            id = "mixed-offset",
            title = "آزمون مرز ترکیبی",
            edges = ordered.mapIndexed { index, segment ->
                PatternEdge("edge-$index", listOf(segment), 0.5)
            },
            label = PatternLabel("آزمون")
        )
    }

    @Test
    fun offsetsMixedCubicAndLinesAsClosedFiniteBoundary() {
        val result = PatternMixedBoundaryOffset.offset(
            roundedCornerPiece(), allowanceCm = 0.5, curveToleranceCm = 0.001
        )
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.size > 8)
        assertTrue(result.boundary.all { it.isFinite() })
        assertTrue(result.signedAreaCm2 > 0.0)
        assertTrue(result.maxSampledOffsetDeviationCm <= 0.001)
    }

    @Test
    fun mixedBoundarySelfIntersectionToleranceScalesWithGeometry() {
        val base = roundedCornerPiece()
        val referenceArea = PatternMixedBoundaryOffset.offset(
            base, allowanceCm = 0.5, toleranceCm = 1e-8, curveToleranceCm = 1e-3
        ).signedAreaCm2
        listOf(1e-3, 1.0, 1e3).forEach { scale ->
            fun scaled(point: PatternPointCm) =
                PatternPointCm(point.x * scale, point.y * scale)
            val piece = PatternPieceGeometry(
                id = "scaled-mixed-$scale",
                title = "آزمون مقیاس مرز ترکیبی",
                edges = base.edges.map { edge ->
                    val segment = edge.segments.single()
                    val transformed = when (segment) {
                        is PatternSegment.Line ->
                            PatternSegment.Line(scaled(segment.start), scaled(segment.end))
                        is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                            scaled(segment.start), scaled(segment.control1),
                            scaled(segment.control2), scaled(segment.end)
                        )
                    }
                    PatternEdge(edge.id, listOf(transformed), edge.seamAllowanceCm * scale)
                },
                label = base.label
            )
            val result = PatternMixedBoundaryOffset.offset(
                piece,
                allowanceCm = 0.5 * scale,
                toleranceCm = 1e-8 * scale,
                curveToleranceCm = 1e-3 * scale
            )
            assertTrue("مرز در مقیاس $scale باید ساده و معتبر بماند.", result.signedAreaCm2 > 0.0)
            assertEquals(result.boundary.first(), result.boundary.last())
            assertTrue(result.boundary.all(PatternPointCm::isFinite))
            assertTrue(
                kotlin.math.abs(result.signedAreaCm2 / (scale * scale) - referenceArea) < 0.05
            )
        }
    }

    @Test
    fun mixedBoundaryAreaIsStableWhenPieceIsFarFromCoordinateOrigin() {
        val base = roundedCornerPiece()
        val reference = PatternMixedBoundaryOffset.offset(
            base, allowanceCm = 0.5, toleranceCm = 1e-5, curveToleranceCm = 1e-3
        )
        val shift = 1_000_000.0
        fun shifted(point: PatternPointCm) =
            PatternPointCm(point.x + shift, point.y - shift)
        val translated = PatternPieceGeometry(
            id = "translated-mixed",
            title = "آزمون انتقال مختصات",
            edges = base.edges.map { edge ->
                val segment = edge.segments.single()
                val moved = when (segment) {
                    is PatternSegment.Line ->
                        PatternSegment.Line(shifted(segment.start), shifted(segment.end))
                    is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                        shifted(segment.start), shifted(segment.control1),
                        shifted(segment.control2), shifted(segment.end)
                    )
                }
                PatternEdge(edge.id, listOf(moved), edge.seamAllowanceCm)
            },
            label = base.label
        )
        val result = PatternMixedBoundaryOffset.offset(
            translated, allowanceCm = 0.5,
            toleranceCm = 1e-5, curveToleranceCm = 1e-3
        )
        assertTrue(
            "انتقال قطعه دور از مبدأ نباید مساحت را تغییر دهد.",
            kotlin.math.abs(result.signedAreaCm2 - reference.signedAreaCm2) < 1e-4
        )
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all(PatternPointCm::isFinite))
    }

    @Test
    fun sequentialCubicTrimsKeepSamplesAlignedWithTheirOriginalParameters() {
        val points = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 0.0),
            PatternPointCm(3.0, 0.0),
            PatternPointCm(4.0, 0.0)
        )
        val parameters = listOf(0.0, 0.25, 0.5, 0.75, 1.0)
        val firstJoin = PatternPointCm(1.5, 0.1)
        val secondJoin = PatternPointCm(2.5, 0.2)

        // Simulate an incoming cubic-cubic join trimming the start, followed
        // by an outgoing join trimming the end of the same cubic path.
        val afterIncoming = PatternOffsetPathTrimming.after(
            points, parameters, joinT = 0.25, joinPoint = firstJoin
        )
        assertEquals(listOf(0.25, 0.5, 0.75, 1.0), afterIncoming.second)
        assertEquals(firstJoin, afterIncoming.first.first())

        val afterOutgoing = PatternOffsetPathTrimming.before(
            afterIncoming.first, afterIncoming.second,
            joinT = 0.75, joinPoint = secondJoin
        )
        assertEquals(listOf(0.25, 0.5, 0.75), afterOutgoing.second)
        assertEquals(firstJoin, afterOutgoing.first.first())
        assertEquals(secondJoin, afterOutgoing.first.last())
        assertEquals(afterOutgoing.first.size, afterOutgoing.second.size)
        assertTrue(afterOutgoing.second.zipWithNext().all { it.first < it.second })
    }

    @Test
    fun tangentCubicLineJoinsRemainConnectedWithoutArtificialMiter() {
        val result = PatternMixedBoundaryOffset.offset(
            roundedCornerPiece(), allowanceCm = 0.5,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.MITER
        )
        assertTrue(result.boundary.all { it.isFinite() })
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun analyticCubicLineOffsetIsOrientationInvariant() {
        val counterClockwise = PatternMixedBoundaryOffset.offset(
            roundedCornerPiece(), allowanceCm = 0.5
        )
        val clockwise = PatternMixedBoundaryOffset.offset(
            roundedCornerPiece(reverse = true), allowanceCm = 0.5
        )

        fun bounds(points: List<PatternPointCm>): List<Double> = listOf(
            points.minOf { it.x }, points.minOf { it.y },
            points.maxOf { it.x }, points.maxOf { it.y }
        )
        val ccwBounds = bounds(counterClockwise.boundary)
        val cwBounds = bounds(clockwise.boundary)
        ccwBounds.zip(cwBounds).forEach { (a, b) ->
            assertTrue("حدود Offset با معکوس‌کردن جهت مرز تغییر نکند.", kotlin.math.abs(a - b) <= 0.01)
        }
        assertTrue(counterClockwise.signedAreaCm2 > 0.0)
        assertTrue(clockwise.signedAreaCm2 < 0.0)
    }

    @Test
    fun analyticOffsetDerivativeMatchesOneSidedFiniteDifferenceAtBothEndpoints() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.5),
            PatternPointCm(2.0, 2.0),
            PatternPointCm(4.0, 3.0)
        )
        val allowance = 0.7
        val step = 1e-6

        fun offsetPoint(t: Double, side: Double): PatternPointCm {
            val u = 1.0 - t
            val x = u*u*u*curve.start.x + 3*u*u*t*curve.control1.x +
                3*u*t*t*curve.control2.x + t*t*t*curve.end.x
            val y = u*u*u*curve.start.y + 3*u*u*t*curve.control1.y +
                3*u*t*t*curve.control2.y + t*t*t*curve.end.y
            val dx = 3*u*u*(curve.control1.x-curve.start.x) +
                6*u*t*(curve.control2.x-curve.control1.x) +
                3*t*t*(curve.end.x-curve.control2.x)
            val dy = 3*u*u*(curve.control1.y-curve.start.y) +
                6*u*t*(curve.control2.y-curve.control1.y) +
                3*t*t*(curve.end.y-curve.control2.y)
            val speed = kotlin.math.hypot(dx, dy)
            return PatternPointCm(
                x + allowance*side*dy/speed,
                y - allowance*side*dx/speed
            )
        }

        listOf(-1.0, 1.0).forEach { side ->
            listOf(0.0, 1.0).forEach { endpoint ->
                val before = if (endpoint == 0.0) offsetPoint(0.0, side)
                    else offsetPoint(1.0-step, side)
                val after = if (endpoint == 0.0) offsetPoint(step, side)
                    else offsetPoint(1.0, side)
                val numerical = Pair(
                    (after.x-before.x)/step,
                    (after.y-before.y)/step
                )
                val analytic = PatternCubicOffsetSampler.offsetDerivativeAt(
                    curve, allowance, side, endpoint
                )
                assertTrue(
                    "مشتق تحلیلی Offset باید با تفاضل محدود در دو انتها و هر دو سمت سازگار باشد.",
                    kotlin.math.hypot(
                        analytic.first-numerical.first,
                        analytic.second-numerical.second
                    ) < 1e-4
                )
            }
        }
    }

    @Test
    fun mixedBoundaryPreservesClockwiseWinding() {
        val result = PatternMixedBoundaryOffset.offset(
            roundedCornerPiece(reverse = true), allowanceCm = 0.5
        )
        assertTrue(result.signedAreaCm2 < 0.0)
        assertEquals(result.boundary.first(), result.boundary.last())
    }


    @Test
    fun supportsBevelJoinsAtConvexLineCorners() {
        val piece = roundedCornerPiece()
        val miter = PatternMixedBoundaryOffset.offset(
            piece, 0.5, joinStyle = PatternLineBoundaryOffset.JoinStyle.MITER
        )
        val bevel = PatternMixedBoundaryOffset.offset(
            piece, 0.5, joinStyle = PatternLineBoundaryOffset.JoinStyle.BEVEL
        )
        assertTrue(bevel.boundary.size > miter.boundary.size)
        assertEquals(bevel.boundary.first(), bevel.boundary.last())
        assertTrue(bevel.boundary.all { it.isFinite() })
        assertTrue(bevel.signedAreaCm2 > 0.0)
    }

    @Test
    fun supportsRoundJoinsAtConvexLineCorners() {
        val piece = roundedCornerPiece()
        val bevel = PatternMixedBoundaryOffset.offset(
            piece, 0.5, joinStyle = PatternLineBoundaryOffset.JoinStyle.BEVEL
        )
        val round = PatternMixedBoundaryOffset.offset(
            piece, 0.5, joinStyle = PatternLineBoundaryOffset.JoinStyle.ROUND,
            maxRoundStepDegrees = 10.0
        )
        assertTrue(round.boundary.size > bevel.boundary.size)
        assertEquals(round.boundary.first(), round.boundary.last())
        assertTrue(round.boundary.all { it.isFinite() })
        assertTrue(round.signedAreaCm2 > 0.0)
    }

    @Test
    fun rejectsInvalidRoundJoinStep() {
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(
                roundedCornerPiece(), 0.5,
                joinStyle = PatternLineBoundaryOffset.JoinStyle.ROUND,
                maxRoundStepDegrees = 0.0
            )
        }.isFailure)
    }

    private fun nonTangentCubicLinePiece(): PatternPieceGeometry {
        val segments = listOf<PatternSegment>(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(8.0, 0.0),
                PatternPointCm(9.0, 0.0),
                PatternPointCm(9.0, 2.0),
                PatternPointCm(10.0, 2.0)
            ),
            PatternSegment.Line(PatternPointCm(10.0, 2.0), PatternPointCm(10.0, 10.0)),
            PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)),
            PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
        )
        return PatternPieceGeometry(
            id = "non-tangent-mixed",
            title = "آزمون گوشه غیرمماس",
            edges = segments.mapIndexed { index, segment ->
                PatternEdge("non-tangent-$index", listOf(segment), 0.5)
            },
            label = PatternLabel("آزمون")
        )
    }

    @Test
    fun bevelJoinAcceptsNonTangentCubicToLineCorner() {
        val result = PatternMixedBoundaryOffset.offset(
            nonTangentCubicLinePiece(), 0.5,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.BEVEL
        )
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun roundJoinAcceptsNonTangentCubicToLineCorner() {
        val result = PatternMixedBoundaryOffset.offset(
            nonTangentCubicLinePiece(), 0.5,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.ROUND,
            maxRoundStepDegrees = 10.0
        )
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
        assertTrue(result.signedAreaCm2 > 0.0)
        val pointsOnCornerArc = result.boundary.filter {
            kotlin.math.abs(it.distanceTo(PatternPointCm(10.0, 2.0)) - 0.5) < 1e-5
        }
        assertTrue("قوس اتصال باید روی شعاع دقیق زاپاس بماند.", pointsOnCornerArc.size >= 3)
    }

    @Test
    fun miterJoinAcceptsNonTangentCubicToLineCornerWithinLimit() {
        val result = PatternMixedBoundaryOffset.offset(
            nonTangentCubicLinePiece(), 0.5,
            miterLimit = 8.0,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.MITER
        )
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun mixedTangentJoinIsScaleInvariantAcrossPracticalPatternMagnitudes() {
        val source = nonTangentCubicLinePiece()

        fun scaledPiece(scale: Double): PatternPieceGeometry {
            fun point(value: PatternPointCm) =
                PatternPointCm(value.x * scale, value.y * scale)
            val edges = source.edges.map { edge ->
                edge.copy(
                    segments = edge.segments.map { segment ->
                        when (segment) {
                            is PatternSegment.Line -> PatternSegment.Line(
                                point(segment.start), point(segment.end)
                            )
                            is PatternSegment.CubicBezier -> PatternSegment.CubicBezier(
                                point(segment.start), point(segment.control1),
                                point(segment.control2), point(segment.end)
                            )
                        }
                    },
                    seamAllowanceCm = edge.seamAllowanceCm * scale
                )
            }
            return source.copy(edges = edges)
        }

        val reference = PatternMixedBoundaryOffset.offset(
            scaledPiece(1.0),
            allowanceCm = 0.5,
            toleranceCm = 1e-8,
            curveToleranceCm = 0.005,
            joinStyle = PatternLineBoundaryOffset.JoinStyle.MITER
        )
        listOf(1e-6, 1.0, 1e6).forEach { scale ->
            val result = PatternMixedBoundaryOffset.offset(
                scaledPiece(scale),
                allowanceCm = 0.5 * scale,
                toleranceCm = 1e-8 * scale,
                curveToleranceCm = 0.005 * scale,
                joinStyle = PatternLineBoundaryOffset.JoinStyle.MITER
            )
            assertEquals(reference.boundary.size, result.boundary.size)
            assertEquals(
                reference.signedAreaCm2,
                result.signedAreaCm2 / (scale * scale),
                1e-5
            )
            result.boundary.zip(reference.boundary).forEach { (actual, expected) ->
                assertEquals(expected.x, actual.x / scale, 1e-7)
                assertEquals(expected.y, actual.y / scale, 1e-7)
            }
        }
    }

    private fun nonTangentCubicPairPiece(): PatternPieceGeometry {
        val segments = listOf<PatternSegment>(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(8.0, 0.0),
                PatternPointCm(8.0, 1.0),
                PatternPointCm(9.0, 2.0),
                PatternPointCm(10.0, 2.0)
            ),
            PatternSegment.CubicBezier(
                PatternPointCm(10.0, 2.0),
                PatternPointCm(10.0, 3.0),
                PatternPointCm(10.0, 3.5),
                PatternPointCm(10.0, 4.0)
            ),
            PatternSegment.Line(PatternPointCm(10.0, 4.0), PatternPointCm(10.0, 10.0)),
            PatternSegment.Line(PatternPointCm(10.0, 10.0), PatternPointCm(0.0, 10.0)),
            PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
        )
        return PatternPieceGeometry(
            id = "non-tangent-cubic-pair",
            title = "آزمون اتصال دو منحنی",
            edges = segments.mapIndexed { index, segment ->
                PatternEdge("cubic-pair-$index", listOf(segment), 0.5)
            },
            label = PatternLabel("آزمون")
        )
    }

    @Test
    fun rejectsCubicOffsetJoinWhenIntersectionFallsOutsideBothSegments() {
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(nonTangentCubicPairPiece(), 0.5)
        }.isFailure)
    }

    @Test
    fun mixedBoundaryAcceptsTangentCubicOffsetsAtSharedEndpoint() {
        val piece = nonTangentCubicPairPiece().let { original ->
            val changed = original.edges.toMutableList()
            changed[2] = PatternEdge(
                "cubic-pair-2",
                listOf(PatternSegment.CubicBezier(
                    PatternPointCm(10.0, 2.0),
                    PatternPointCm(11.0, 2.0),
                    PatternPointCm(10.0, 3.0),
                    PatternPointCm(10.0, 4.0)
                )),
                0.5
            )
            original.copy(edges = changed)
        }
        val result = PatternMixedBoundaryOffset.offset(piece, 0.5)
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all(PatternPointCm::isFinite))
        assertTrue(result.signedAreaCm2 > 0.0)

        val first = piece.edges[1].segments.single() as PatternSegment.CubicBezier
        val second = piece.edges[2].segments.single() as PatternSegment.CubicBezier
        val join = PatternCubicOffsetJoinSolver.solve(
            first, second, allowanceCm = 0.5,
            firstSide = 1.0, secondSide = 1.0,
            initialFirstT = 1.0, initialSecondT = 0.0,
            toleranceCm = 1e-7
        )
        val exactTrimPoint = PatternCubicOffsetSampler.offsetPointAt(
            first, 0.5, 1.0, join.firstT
        )
        assertTrue(
            "نقطه برش تحلیلی باید در مرز نهایی حفظ شود.",
            result.boundary.any { it.distanceTo(exactTrimPoint) < 1e-7 }
        )
    }

    private fun positiveAllowanceInteriorCubicJoinPiece(): PatternPieceGeometry {
        // گوشه فرورفته با دو منحنی مکعبی خطی‌شکل؛ Offsetهای سمت راست
        // در tA=0.875 و tB=0.125 به تقاطع داخلی می‌رسند.
        fun cubicLine(start: PatternPointCm, end: PatternPointCm): PatternSegment.CubicBezier {
            val dx = end.x - start.x
            val dy = end.y - start.y
            return PatternSegment.CubicBezier(
                start,
                PatternPointCm(start.x + dx / 3.0, start.y + dy / 3.0),
                PatternPointCm(start.x + 2.0 * dx / 3.0, start.y + 2.0 * dy / 3.0),
                end
            )
        }
        val segments = listOf<PatternSegment>(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0)),
            PatternSegment.Line(PatternPointCm(8.0, 0.0), PatternPointCm(8.0, 8.0)),
            PatternSegment.Line(PatternPointCm(8.0, 8.0), PatternPointCm(4.0, 8.0)),
            cubicLine(PatternPointCm(4.0, 8.0), PatternPointCm(4.0, 4.0)),
            cubicLine(PatternPointCm(4.0, 4.0), PatternPointCm(0.0, 4.0)),
            PatternSegment.Line(PatternPointCm(0.0, 4.0), PatternPointCm(0.0, 0.0))
        )
        return PatternPieceGeometry(
            id = "positive-allowance-interior-cubic-join",
            title = "اتصال داخلی دو منحنی با زاپاس مثبت",
            edges = segments.mapIndexed { index, segment ->
                PatternEdge("interior-cubic-$index", listOf(segment), 0.5)
            },
            label = PatternLabel("آزمون اتصال داخلی")
        )
    }

    @Test
    fun joinsTwoCubicOffsetsAtInteriorIntersectionWithPositiveAllowance() {
        val piece = positiveAllowanceInteriorCubicJoinPiece()
        val first = piece.edges[3].segments.single() as PatternSegment.CubicBezier
        val second = piece.edges[4].segments.single() as PatternSegment.CubicBezier
        val intersection = PatternCubicOffsetJoinSolver.solve(
            first, second,
            allowanceCm = 0.5,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 1.0,
            initialSecondT = 0.0,
            toleranceCm = 1e-7
        )
        assertEquals(0.875, intersection.firstT, 1e-7)
        assertEquals(0.125, intersection.secondT, 1e-7)
        assertTrue(intersection.residualCm <= 1e-7)

        val result = PatternMixedBoundaryOffset.offset(piece, 0.5)
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all(PatternPointCm::isFinite))
        assertTrue(result.signedAreaCm2 > 0.0)
        val exactJoin = PatternCubicOffsetSampler.offsetPointAt(
            first, 0.5, 1.0, intersection.firstT
        )
        assertTrue(
            "اتصال داخلی دقیق باید در مرز نهایی حضور داشته باشد.",
            result.boundary.any { it.distanceTo(exactJoin) < 1e-7 }
        )
    }

    @Test
    fun closingCubicJoinIsResolvedBeforeTheAdjacentStartJoin() {
        val original = positiveAllowanceInteriorCubicJoinPiece()
        // Rotate the edge list so the cubic-cubic join crosses the list boundary.
        // Its trim must be applied before the neighboring cubic-line join is fixed.
        val rotatedEdges = original.edges.drop(4) + original.edges.take(4)
        val rotated = original.copy(
            id = "positive-allowance-closing-cubic-join",
            title = "اتصال منحنی در مرز بسته",
            edges = rotatedEdges
        )

        val baseline = PatternMixedBoundaryOffset.offset(original, allowanceCm = 0.5)
        val result = PatternMixedBoundaryOffset.offset(rotated, allowanceCm = 0.5)

        assertTrue(result.boundary.first() == result.boundary.last())
        assertTrue(result.boundary.all(PatternPointCm::isFinite))
        assertTrue(result.signedAreaCm2 > 0.0)
        assertEquals(baseline.signedAreaCm2, result.signedAreaCm2, 1e-5)
        PatternBoundaryValidation.validateSimple(
            result.boundary.dropLast(1), tolerance = 0.01
        )
    }

    @Test
    fun offsetsTwoCubicConcaveBoundaryInBothWindings() {
        val forward = positiveAllowanceInteriorCubicJoinPiece()
        val reversed = forward.copy(
            id = "positive-allowance-interior-cubic-join-reversed",
            title = "اتصال داخلی دو منحنی با جهت معکوس",
            edges = forward.edges.asReversed().mapIndexed { index, edge ->
                val segment = edge.segments.single()
                val reversedSegment = when (segment) {
                    is PatternSegment.Line ->
                        PatternSegment.Line(segment.end, segment.start)
                    is PatternSegment.CubicBezier ->
                        PatternSegment.CubicBezier(
                            segment.end, segment.control2, segment.control1, segment.start
                        )
                }
                PatternEdge("reversed-edge-$index", listOf(reversedSegment), edge.seamAllowanceCm)
            }
        )

        val forwardResult = PatternMixedBoundaryOffset.offset(forward, allowanceCm = 0.5)
        val reversedResult = PatternMixedBoundaryOffset.offset(reversed, allowanceCm = 0.5)

        assertTrue("جهت مرز اصلی باید حفظ شود.", forwardResult.signedAreaCm2 > 0.0)
        assertTrue("جهت مرز معکوس باید حفظ شود.", reversedResult.signedAreaCm2 < 0.0)
        listOf(forwardResult, reversedResult).forEach { result ->
            assertEquals(result.boundary.first(), result.boundary.last())
            assertTrue(result.boundary.all(PatternPointCm::isFinite))
            PatternBoundaryValidation.validateSimple(
                result.boundary.dropLast(1), tolerance = 0.01
            )
        }
        assertEquals(
            kotlin.math.abs(forwardResult.signedAreaCm2),
            kotlin.math.abs(reversedResult.signedAreaCm2),
            1e-5
        )
    }

    @Test
    fun offsetsBoundaryWithTwoCubicSegments() {
        val segments = listOf<PatternSegment>(
            PatternSegment.Line(PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(8.0, 0.0), PatternPointCm(9.0, 0.0),
                PatternPointCm(10.0, 1.0), PatternPointCm(10.0, 2.0)
            ),
            PatternSegment.Line(PatternPointCm(10.0, 2.0), PatternPointCm(10.0, 8.0)),
            PatternSegment.CubicBezier(
                PatternPointCm(10.0, 8.0), PatternPointCm(10.0, 9.0),
                PatternPointCm(9.0, 10.0), PatternPointCm(8.0, 10.0)
            ),
            PatternSegment.Line(PatternPointCm(8.0, 10.0), PatternPointCm(0.0, 10.0)),
            PatternSegment.Line(PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0))
        )
        val piece = PatternPieceGeometry(
            id = "two-curves", title = "دو منحنی",
            edges = segments.mapIndexed { index, segment ->
                PatternEdge("edge-$index", listOf(segment), 0.5)
            },
            label = PatternLabel("آزمون")
        )
        val result = PatternMixedBoundaryOffset.offset(piece, 0.5)
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun supportsMixedBoundaryWhenNonTangentCubicJoinHasValidMiter() {
        val piece = roundedCornerPiece().let { original ->
            val changed = original.edges.toMutableList()
            changed[1] = PatternEdge(
                "non-tangent-cubic",
                listOf(PatternSegment.CubicBezier(
                    PatternPointCm(8.0, 0.0),
                    PatternPointCm(9.0, 2.0),
                    PatternPointCm(10.0, 1.0),
                    PatternPointCm(10.0, 2.0)
                )),
                0.5
            )
            original.copy(edges = changed)
        }
        val result = PatternMixedBoundaryOffset.offset(piece, allowanceCm = 0.5)
        assertEquals(result.boundary.first(), result.boundary.last())
        assertTrue(result.boundary.all { it.isFinite() })
        assertTrue(result.signedAreaCm2 > 0.0)
    }

    @Test
    fun rejectsNonFiniteCubicControlPointBeforeSampling() {
        val piece = roundedCornerPiece().let { original ->
            val changed = original.edges.toMutableList()
            changed[1] = PatternEdge(
                "invalid-cubic",
                listOf(PatternSegment.CubicBezier(
                    PatternPointCm(8.0, 0.0),
                    PatternPointCm(Double.NaN, 0.0),
                    PatternPointCm(10.0, 1.0),
                    PatternPointCm(10.0, 2.0)
                )),
                0.5
            )
            original.copy(edges = changed)
        }
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(piece, allowanceCm = 0.5)
        }.isFailure)
    }

    @Test
    fun rejectsInvalidCurveSamplingConfiguration() {
        val piece = roundedCornerPiece()
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(piece, 0.5, curveToleranceCm = Double.NaN)
        }.isFailure)
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(piece, 0.5, maxSubdivisionDepth = 0)
        }.isFailure)
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(piece, 0.5, maxSegments = 1)
        }.isFailure)
    }


    @Test
    fun enforcesOneSamplingBudgetAcrossAllBoundaryCurves() {
        val piece = PatternPieceGeometry(
            id = "two-curves-budget",
            title = "سقف نمونه‌برداری مرز ترکیبی",
            edges = listOf(
                PatternEdge("bottom", listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 0.0), PatternPointCm(8.0, 0.0)
                )), 0.5),
                PatternEdge("curve-a", listOf(PatternSegment.CubicBezier(
                    PatternPointCm(8.0, 0.0), PatternPointCm(9.0, 0.0),
                    PatternPointCm(10.0, 1.0), PatternPointCm(10.0, 2.0)
                )), 0.5),
                PatternEdge("right", listOf(PatternSegment.Line(
                    PatternPointCm(10.0, 2.0), PatternPointCm(10.0, 8.0)
                )), 0.5),
                PatternEdge("curve-b", listOf(PatternSegment.CubicBezier(
                    PatternPointCm(10.0, 8.0), PatternPointCm(10.0, 9.0),
                    PatternPointCm(9.0, 10.0), PatternPointCm(8.0, 10.0)
                )), 0.5),
                PatternEdge("top", listOf(PatternSegment.Line(
                    PatternPointCm(8.0, 10.0), PatternPointCm(0.0, 10.0)
                )), 0.5),
                PatternEdge("left", listOf(PatternSegment.Line(
                    PatternPointCm(0.0, 10.0), PatternPointCm(0.0, 0.0)
                )), 0.5)
            ),
            label = PatternLabel("آزمون")
        )
        assertTrue(runCatching {
            PatternMixedBoundaryOffset.offset(piece, 0.5, maxSegments = 5)
        }.isFailure)
    }


    @Test
    fun rejectsCubicWithZeroEndpointTangent() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 1.0),
            PatternPointCm(2.0, 1.0)
        )
        assertTrue(runCatching {
            PatternCubicOffsetSampler.offsetDerivativeAt(curve, 0.5, -1.0, 0.0)
        }.isFailure)
    }

    @Test
    fun rejectsOffsetCuspAtAnalyticCurvatureSingularity() {
        // منحنی x=t و y=t²؛ در t=0 انحنا 2 cm⁻¹ است.
        // زاپاس 0.5 cm در سمت -1، ضریب 1-a*k را دقیقاً صفر می‌کند.
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 1.0 / 3.0),
            PatternPointCm(1.0, 1.0)
        )
        assertTrue(runCatching {
            PatternCubicOffsetSampler.offsetDerivativeAt(curve, 0.5, -1.0, 0.0)
        }.isFailure)
        assertTrue(runCatching {
            PatternCubicOffsetSampler.flatten(
                curve, allowanceCm = 0.5, side = -1.0
            )
        }.isFailure)
    }


    @Test
    fun offsetDerivativeRemainsStableAcrossPatternScales() {
        listOf(1e-6, 1.0, 1e6).forEach { scale ->
            val curve = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale / 3.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, scale / 3.0),
                PatternPointCm(scale, scale)
            )
            val derivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                curve,
                allowanceCm = scale * 0.1,
                side = 1.0,
                t = 0.0,
                singularityTolerance = scale * 1e-12
            )
            assertTrue(derivative.first.isFinite() && derivative.second.isFinite())
            assertTrue(kotlin.math.hypot(derivative.first, derivative.second) > 0.0)
        }
    }

    @Test
    fun rejectsNearCuspOnlyWhenDerivativeFallsBelowConfiguredTolerance() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 1.0 / 3.0),
            PatternPointCm(1.0, 1.0)
        )
        val justBeforeCusp = PatternCubicOffsetSampler.offsetDerivativeAt(
            curve,
            allowanceCm = 0.5 * (1.0 - 1e-8),
            side = -1.0,
            t = 0.0
        )
        assertTrue(kotlin.math.hypot(justBeforeCusp.first, justBeforeCusp.second) > 1e-10)

        assertTrue(runCatching {
            PatternCubicOffsetSampler.offsetDerivativeAt(
                curve,
                allowanceCm = 0.5 * (1.0 - 1e-12),
                side = -1.0,
                t = 0.0
            )
        }.isFailure)

        val oppositeSide = PatternCubicOffsetSampler.offsetDerivativeAt(
            curve, allowanceCm = 0.5, side = 1.0, t = 0.0
        )
        assertTrue(kotlin.math.hypot(oppositeSide.first, oppositeSide.second) > 0.0)
    }


    @Test
    fun cubicOffsetJoinSolverFindsInteriorIntersection() {
        // منحنی اول یک قوس واقعی (نه خط مکعبی) است:
        // x=2t و y=2t(1-t)، پس در t=0.5 نقطه (1,0.5) است.
        val curved = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0 / 3.0, 2.0 / 3.0),
            PatternPointCm(4.0 / 3.0, 2.0 / 3.0),
            PatternPointCm(2.0, 0.0)
        )
        val vertical = PatternSegment.CubicBezier(
            PatternPointCm(1.0, -1.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(1.0, 1.0),
            PatternPointCm(1.0, 2.0)
        )
        val result = PatternCubicOffsetJoinSolver.solve(
            curved, vertical,
            allowanceCm = 0.0,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 0.4,
            initialSecondT = 0.6
        )
        assertTrue(kotlin.math.abs(result.firstT - 0.5) < 1e-7)
        assertTrue(kotlin.math.abs(result.secondT - 0.5) < 1e-7)
        assertTrue(result.point.distanceTo(PatternPointCm(1.0, 0.5)) < 1e-7)
        assertTrue(result.residualCm <= 1e-7)
        assertTrue(result.firstT in 0.0..1.0 && result.secondT in 0.0..1.0)
        assertTrue(result.iterations in 0..32)
    }

    @Test
    fun cubicOffsetJoinSolverRejectsParallelNonIntersectingCurves() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0),
            PatternPointCm(1.0 / 3.0, 1.0),
            PatternPointCm(2.0 / 3.0, 1.0),
            PatternPointCm(1.0, 1.0)
        )
        assertTrue(runCatching {
            PatternCubicOffsetJoinSolver.solve(
                first, second, 0.0, 1.0, 1.0,
                initialFirstT = 0.5, initialSecondT = 0.5
            )
        }.isFailure)
    }


    @Test
    fun cubicOffsetSamplerReturnsStrictlyIncreasingParametersAlignedWithPoints() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(2.0, 2.0),
            PatternPointCm(3.0, 2.0)
        )
        val sampled = PatternCubicOffsetSampler.flatten(
            curve,
            allowanceCm = 0.2,
            side = 1.0,
            toleranceCm = 0.001
        )
        assertEquals(sampled.points.size, sampled.parameters.size)
        assertEquals(0.0, sampled.parameters.first(), 0.0)
        assertEquals(1.0, sampled.parameters.last(), 0.0)
        assertTrue(sampled.parameters.zipWithNext().all { it.first < it.second })
        assertTrue(sampled.points.all(PatternPointCm::isFinite))
    }


    @Test
    fun exactCubicOffsetPointMatchesAdaptiveSamplerAtKnownParameter() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0, 0.0),
            PatternPointCm(2.0, 2.0),
            PatternPointCm(4.0, 2.0)
        )
        val allowance = 0.75
        val side = 1.0
        val t = 0.375
        val exact = PatternCubicOffsetSampler.offsetPointAt(
            curve, allowance, side, t
        )
        val u = 1.0 - t
        val x = u*u*u*curve.start.x + 3*u*u*t*curve.control1.x +
            3*u*t*t*curve.control2.x + t*t*t*curve.end.x
        val y = u*u*u*curve.start.y + 3*u*u*t*curve.control1.y +
            3*u*t*t*curve.control2.y + t*t*t*curve.end.y
        val dx = 3*u*u*(curve.control1.x-curve.start.x) +
            6*u*t*(curve.control2.x-curve.control1.x) +
            3*t*t*(curve.end.x-curve.control2.x)
        val dy = 3*u*u*(curve.control1.y-curve.start.y) +
            6*u*t*(curve.control2.y-curve.control1.y) +
            3*t*t*(curve.end.y-curve.control2.y)
        val speed = kotlin.math.hypot(dx, dy)
        val expected = PatternPointCm(
            x + allowance * dy / speed,
            y - allowance * dx / speed
        )
        assertEquals(expected.x, exact.x, 1e-12)
        assertEquals(expected.y, exact.y, 1e-12)
    }


    @Test
    fun cubicOffsetJoinSolverIsStableAcrossGeometryScales() {
        listOf(1e-6, 1.0, 1e6).forEach { scale ->
            val first = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, 2.0 * scale / 3.0),
                PatternPointCm(4.0 * scale / 3.0, 2.0 * scale / 3.0),
                PatternPointCm(2.0 * scale, 0.0)
            )
            val second = PatternSegment.CubicBezier(
                PatternPointCm(scale, -scale),
                PatternPointCm(scale, 0.0),
                PatternPointCm(scale, scale),
                PatternPointCm(scale, 2.0 * scale)
            )
            val result = PatternCubicOffsetJoinSolver.solve(
                first, second,
                allowanceCm = 0.0,
                firstSide = 1.0,
                secondSide = 1.0,
                initialFirstT = 0.4,
                initialSecondT = 0.6,
                toleranceCm = scale * 1e-7
            )
            assertEquals(0.5, result.firstT, 1e-7)
            assertEquals(0.5, result.secondT, 1e-7)
            assertTrue(result.residualCm <= scale * 1e-7)
            assertTrue(result.point.distanceTo(PatternPointCm(scale, 0.5 * scale)) <= scale * 1e-7)
        }
    }


    @Test
    fun cubicOffsetJoinSolverConvergesForResolvableNearTangentCurves() {
        val angle = 1e-7
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(4.0 / 3.0, 0.0),
            PatternPointCm(2.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -angle),
            PatternPointCm(2.0 / 3.0, -angle / 3.0),
            PatternPointCm(4.0 / 3.0, angle / 3.0),
            PatternPointCm(2.0, angle)
        )
        val result = PatternCubicOffsetJoinSolver.solve(
            first, second,
            allowanceCm = 0.0,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 0.4,
            initialSecondT = 0.6,
            toleranceCm = 1e-10
        )
        assertEquals(0.5, result.firstT, 1e-7)
        assertEquals(0.5, result.secondT, 1e-7)
        assertTrue(result.residualCm <= 1e-10)
        assertTrue(result.point.distanceTo(PatternPointCm(1.0, 0.0)) <= 1e-10)
    }

    @Test
    fun cubicOffsetJoinSolverRejectsNumericallySingularNearTangentCurves() {
        val angle = 1e-12
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(4.0 / 3.0, 0.0),
            PatternPointCm(2.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -angle),
            PatternPointCm(2.0 / 3.0, -angle / 3.0),
            PatternPointCm(4.0 / 3.0, angle / 3.0),
            PatternPointCm(2.0, angle)
        )
        assertTrue(runCatching {
            PatternCubicOffsetJoinSolver.solve(
                first, second,
                allowanceCm = 0.0,
                firstSide = 1.0,
                secondSide = 1.0,
                initialFirstT = 0.4,
                initialSecondT = 0.6,
                toleranceCm = 1e-15
            )
        }.isFailure)
    }


    @Test
    fun cubicOffsetJoinSolverPrefersLeastTrimAmongMultipleIntersections() {
        // هر دو منحنی در سه پارامتر 0.2، 0.5 و 0.8 همدیگر را قطع می‌کنند.
        // برای اتصال انتهای منحنی اول به ابتدای دومی، ریشه 0.8 کمترین trim
        // را از انتهای منحنی اول می‌خواهد و باید برگزیده شود.
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -0.08),
            PatternPointCm(1.0 / 3.0, 0.14),
            PatternPointCm(2.0 / 3.0, -0.14),
            PatternPointCm(1.0, 0.08)
        )
        val result = PatternCubicOffsetJoinSolver.solve(
            first, second,
            allowanceCm = 0.0,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 1.0,
            initialSecondT = 0.0,
            toleranceCm = 1e-9
        )
        assertEquals(0.8, result.firstT, 1e-7)
        assertEquals(0.8, result.secondT, 1e-7)
        assertTrue(result.residualCm <= 1e-9)
        assertTrue(result.point.distanceTo(PatternPointCm(0.8, 0.0)) <= 1e-7)
    }



    @Test
    fun cubicOffsetJoinSolverExposesAllDiscoveredIntersectionCandidatesInTrimOrder() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -0.08),
            PatternPointCm(1.0 / 3.0, 0.14),
            PatternPointCm(2.0 / 3.0, -0.14),
            PatternPointCm(1.0, 0.08)
        )
        val candidates = PatternCubicOffsetJoinSolver.solveCandidates(
            first, second,
            allowanceCm = 0.0,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 1.0,
            initialSecondT = 0.0,
            toleranceCm = 1e-9
        )
        assertTrue(candidates.isNotEmpty())
        assertEquals(0.8, candidates.first().firstT, 1e-7)
        listOf(0.2, 0.5, 0.8).forEach { expected ->
            assertTrue(
                "ریشه معتبر $expected باید در فهرست کاندیدها حفظ شود.",
                candidates.any {
                    kotlin.math.abs(it.firstT - expected) <= 1e-7 &&
                        kotlin.math.abs(it.secondT - expected) <= 1e-7
                }
            )
        }
        assertTrue(candidates.zipWithNext().all { (a, b) ->
            kotlin.math.abs(a.firstT - 1.0) + kotlin.math.abs(a.secondT) <=
                kotlin.math.abs(b.firstT - 1.0) + kotlin.math.abs(b.secondT) + 1e-12
        })
    }

    @Test
    fun cubicJoinSolverIsScaleInvariantWhenJacobianProductsWouldOverflowOrUnderflow() {
        fun candidates(scale: Double): List<PatternCubicOffsetJoinSolver.Intersection> {
            val first = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale / 3.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, 0.0),
                PatternPointCm(scale, 0.0)
            )
            val second = PatternSegment.CubicBezier(
                PatternPointCm(0.0, -0.08 * scale),
                PatternPointCm(scale / 3.0, 0.14 * scale),
                PatternPointCm(2.0 * scale / 3.0, -0.14 * scale),
                PatternPointCm(scale, 0.08 * scale)
            )
            return PatternCubicOffsetJoinSolver.solveCandidates(
                first, second,
                allowanceCm = 0.0,
                firstSide = 1.0,
                secondSide = 1.0,
                initialFirstT = 1.0,
                initialSecondT = 0.0,
                toleranceCm = scale * 1e-9
            )
        }

        listOf(1e-200, 1.0, 1e200).forEach { scale ->
            val roots = candidates(scale)
            listOf(0.2, 0.5, 0.8).forEach { expected ->
                val root = roots.minBy { kotlin.math.abs(it.firstT - expected) }
                assertEquals(expected, root.firstT, 1e-7)
                assertEquals(expected, root.secondT, 1e-7)
                assertTrue(root.residualCm.isFinite())
                assertTrue(root.residualCm / scale <= 1e-9)
            }
        }
    }

    @Test
    fun cubicOffsetJoinSolverSelectsRootNearestCallerJoinDirection() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -0.08),
            PatternPointCm(1.0 / 3.0, 0.14),
            PatternPointCm(2.0 / 3.0, -0.14),
            PatternPointCm(1.0, 0.08)
        )
        val result = PatternCubicOffsetJoinSolver.solve(
            first, second,
            allowanceCm = 0.0,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 0.0,
            initialSecondT = 0.0,
            toleranceCm = 1e-9
        )
        assertEquals(0.2, result.firstT, 1e-7)
        assertEquals(0.2, result.secondT, 1e-7)
        assertTrue(result.residualCm <= 1e-9)
    }


    @Test
    fun cubicOffsetJoinSolverRejectsInvalidConfigurationBeforeSearchingSeeds() {
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 1.0),
            PatternPointCm(1.0 / 3.0, 1.0),
            PatternPointCm(2.0 / 3.0, 1.0),
            PatternPointCm(1.0, 1.0)
        )
        val failure = runCatching {
            PatternCubicOffsetJoinSolver.solve(
                first, second,
                allowanceCm = -0.1,
                firstSide = 1.0,
                secondSide = 1.0
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals("زاپاس باید محدود و نامنفی باشد.", failure?.message)
    }


    @Test
    fun candidateSearchRejectsInvalidBranchAndReturnsNextValidCandidate() {
        val visited = mutableListOf<Int>()
        val outcome = PatternOffsetCandidateSearch.firstValid(
            candidates = listOf(10, 20, 30),
            evaluationLimit = 3,
            currentEvaluations = { visited.size },
            onEvaluation = { }
        ) { candidate ->
            visited += candidate
            if (candidate == 20) "valid-$candidate" else null
        }
        assertEquals(listOf(10, 20), visited)
        assertEquals("valid-20", outcome.value)
        assertEquals(2, outcome.evaluations)
        assertTrue(!outcome.budgetExhausted)
    }

    @Test
    fun candidateSearchStopsAtBudgetWithoutEvaluatingFurtherBranches() {
        val visited = mutableListOf<Int>()
        val outcome = PatternOffsetCandidateSearch.firstValid(
            candidates = listOf(1, 2, 3, 4),
            evaluationLimit = 2,
            currentEvaluations = { visited.size },
            onEvaluation = { }
        ) { candidate ->
            visited += candidate
            null
        }
        assertEquals(listOf(1, 2), visited)
        assertEquals(2, outcome.evaluations)
        assertTrue(outcome.value == null)
        assertTrue(outcome.budgetExhausted)
    }

    @Test
    fun candidateSearchUsesStableInputOrder() {
        val visited = mutableListOf<String>()
        val outcome = PatternOffsetCandidateSearch.firstValid(
            candidates = listOf("first", "second", "third"),
            evaluationLimit = 3,
            currentEvaluations = { visited.size },
            onEvaluation = { }
        ) { candidate ->
            visited += candidate
            candidate.takeIf { it == "third" }
        }
        assertEquals(listOf("first", "second", "third"), visited)
        assertEquals("third", outcome.value)
        assertEquals(3, outcome.evaluations)
    }


    @Test
    fun nestedCandidateSearchesShareOneGlobalEvaluationBudget() {
        var evaluations = 0
        val visited = mutableListOf<String>()
        val outer = PatternOffsetCandidateSearch.firstValid<String, String>(
            candidates = listOf("outer-1", "outer-2"),
            evaluationLimit = 2,
            currentEvaluations = { evaluations },
            onEvaluation = { evaluations++ }
        ) { candidate ->
            visited += candidate
            if (candidate == "outer-1") {
                PatternOffsetCandidateSearch.firstValid<String, String>(
                    candidates = listOf("nested"),
                    evaluationLimit = 2,
                    currentEvaluations = { evaluations },
                    onEvaluation = { evaluations++ }
                ) {
                    visited += it
                    null
                }
            }
            null
        }
        assertEquals(listOf("outer-1", "nested"), visited)
        assertEquals(2, evaluations)
        assertTrue(outer.budgetExhausted)
    }


    @Test
    fun analyticOffsetDerivativeMatchesFiniteDifferenceOnBothSides() {
        val curve = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0, 2.0),
            PatternPointCm(3.0, 2.0),
            PatternPointCm(4.0, 0.5)
        )
        val allowance = 0.35
        val t = 0.37
        val h = 1e-6
        listOf(-1.0, 1.0).forEach { side ->
            val before = PatternCubicOffsetSampler.offsetPointAt(
                curve, allowance, side, t - h
            )
            val after = PatternCubicOffsetSampler.offsetPointAt(
                curve, allowance, side, t + h
            )
            val numericalX = (after.x - before.x) / (2.0 * h)
            val numericalY = (after.y - before.y) / (2.0 * h)
            val analytic = PatternCubicOffsetSampler.offsetDerivativeAt(
                curve, allowance, side, t
            )
            assertEquals(numericalX, analytic.first, 1e-5)
            assertEquals(numericalY, analytic.second, 1e-5)
        }
    }


    @Test
    fun cuspDetectionIsInvariantAcrossGeometricallyEquivalentScales() {
        val base = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 1.0 / 3.0),
            PatternPointCm(1.0, 1.0)
        )
        listOf(1e-6, 1.0, 1e6).forEach { scale ->
            fun point(p: PatternPointCm) = PatternPointCm(p.x * scale, p.y * scale)
            val curve = PatternSegment.CubicBezier(
                point(base.start), point(base.control1),
                point(base.control2), point(base.end)
            )
            val allowance = 0.5 * scale * (1.0 - 1e-8)
            val derivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                curve, allowance, side = -1.0, t = 0.0,
                singularityTolerance = 1e-10
            )
            assertTrue(kotlin.math.hypot(derivative.first, derivative.second).isFinite())
            assertTrue(runCatching {
                PatternCubicOffsetSampler.offsetDerivativeAt(
                    curve, 0.5 * scale * (1.0 - 1e-12),
                    side = -1.0, t = 0.0, singularityTolerance = 1e-10
                )
            }.isFailure)
        }
    }


    @Test
    fun interiorZeroTangentDetectionIsInvariantAcrossExtremeScales() {
        listOf(1e-100, 1.0, 1e100).forEach { scale ->
            val p0 = PatternPointCm(0.0, 0.0)
            val d0 = PatternPointCm(3.0 / 16.0, 3.0 / 20.0)
            val d1 = PatternPointCm(-5.0 / 16.0, -11.0 / 40.0)
            val d2 = PatternPointCm(3.0 / 16.0, 3.0 / 10.0)
            fun scaled(point: PatternPointCm) =
                PatternPointCm(point.x * scale, point.y * scale)
            val p1 = PatternPointCm(p0.x + d0.x / 3.0, p0.y + d0.y / 3.0)
            val p2 = PatternPointCm(p1.x + d1.x / 3.0, p1.y + d1.y / 3.0)
            val p3 = PatternPointCm(p2.x + d2.x / 3.0, p2.y + d2.y / 3.0)
            val cuspCurve = PatternSegment.CubicBezier(
                scaled(p0), scaled(p1), scaled(p2), scaled(p3)
            )
            assertTrue(
                "مماس صفر داخلی باید در مقیاس $scale تشخیص داده شود.",
                !PatternLineBoundaryOffset.hasRegularTangent(cuspCurve, scale * 1e-14)
            )

            val regularCurve = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale / 3.0, scale / 3.0),
                PatternPointCm(2.0 * scale / 3.0, 2.0 * scale / 3.0),
                PatternPointCm(scale, scale)
            )
            assertTrue(
                "منحنی منظم نباید در مقیاس $scale به‌اشتباه cusp تشخیص داده شود.",
                PatternLineBoundaryOffset.hasRegularTangent(regularCurve, scale * 1e-14)
            )
        }
    }


    @Test
    fun cubicOffsetPointAndDerivativeAreScaleInvariant() {
        fun evaluate(scale: Double): Pair<PatternPointCm, Pair<Double, Double>> {
            val curve = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale / 3.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, scale / 3.0),
                PatternPointCm(scale, scale)
            )
            val point = PatternCubicOffsetSampler.offsetPointAt(
                curve, allowanceCm = scale * 0.05, side = 1.0, t = 0.4
            )
            val derivative = PatternCubicOffsetSampler.offsetDerivativeAt(
                curve, allowanceCm = scale * 0.05, side = 1.0, t = 0.4
            )
            assertTrue(point.isFinite())
            assertTrue(derivative.first.isFinite() && derivative.second.isFinite())
            return point to derivative
        }

        val reference = evaluate(1.0)
        listOf(1e-100, 1.0, 1e100).forEach { scale ->
            val actual = evaluate(scale)
            // Compare dimensionless coordinates and derivatives, not merely
            // finiteness: a scale-dependent geometric error must fail here.
            assertEquals(reference.first.x, actual.first.x / scale, 1e-10)
            assertEquals(reference.first.y, actual.first.y / scale, 1e-10)
            assertEquals(reference.second.first, actual.second.first / scale, 1e-10)
            assertEquals(reference.second.second, actual.second.second / scale, 1e-10)
        }
    }


    @Test
    fun adaptiveCubicFlatteningIsScaleInvariantAcrossExtremeFiniteMagnitudes() {
        fun sample(scale: Double): PatternCubicOffsetSampler.Result {
            val curve = PatternSegment.CubicBezier(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(scale / 3.0, 0.0),
                PatternPointCm(2.0 * scale / 3.0, scale / 3.0),
                PatternPointCm(scale, scale)
            )
            return PatternCubicOffsetSampler.flatten(
                curve,
                allowanceCm = scale * 0.05,
                side = 1.0,
                toleranceCm = scale * 0.001,
                maxDepth = 20,
                maxSegments = 4096
            )
        }

        val reference = sample(1.0)
        listOf(1e-200, 1.0, 1e200).forEach { scale ->
            val actual = sample(scale)
            assertEquals(
                "تعداد نمونه‌ها نباید با تغییر واحد/مقیاس هندسه عوض شود.",
                reference.parameters.size,
                actual.parameters.size
            )
            assertEquals(reference.parameters, actual.parameters)
            actual.points.zip(reference.points).forEach { (point, expected) ->
                assertTrue(point.isFinite())
                assertEquals(expected.x, point.x / scale, 1e-9)
                assertEquals(expected.y, point.y / scale, 1e-9)
            }
            assertEquals(
                reference.maxSampledOffsetDeviationCm,
                actual.maxSampledOffsetDeviationCm / scale,
                1e-9
            )
        }
    }

    @Test
    fun candidateSearchRetriesAfterRejectingNearestOfMultipleCubicIntersections() {
        // The first curve is y=0. The second is the cubic polynomial
        // (s-0.2)(s-0.5)(s-0.8), so the two curves meet at three interior roots.
        val first = PatternSegment.CubicBezier(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(1.0 / 3.0, 0.0),
            PatternPointCm(2.0 / 3.0, 0.0),
            PatternPointCm(1.0, 0.0)
        )
        val second = PatternSegment.CubicBezier(
            PatternPointCm(0.0, -0.08),
            PatternPointCm(1.0 / 3.0, 0.14),
            PatternPointCm(2.0 / 3.0, -0.14),
            PatternPointCm(1.0, 0.08)
        )
        val candidates = PatternCubicOffsetJoinSolver.solveCandidates(
            first, second,
            allowanceCm = 0.0,
            firstSide = 1.0,
            secondSide = 1.0,
            initialFirstT = 1.0,
            initialSecondT = 0.0,
            toleranceCm = 1e-8
        )
        assertTrue("حل‌گر باید بیش از یک تقاطع داخلی را پیدا کند.", candidates.size >= 3)
        assertTrue(candidates.any {
            kotlin.math.abs(it.firstT - 0.8) < 1e-7 &&
                kotlin.math.abs(it.secondT - 0.8) < 1e-7
        })
        assertTrue(candidates.any {
            kotlin.math.abs(it.firstT - 0.5) < 1e-7 &&
                kotlin.math.abs(it.secondT - 0.5) < 1e-7
        })
        assertTrue(candidates.any {
            kotlin.math.abs(it.firstT - 0.2) < 1e-7 &&
                kotlin.math.abs(it.secondT - 0.2) < 1e-7
        })

        val visited = mutableListOf<Double>()
        val outcome = PatternOffsetCandidateSearch.firstValid(
            candidates = candidates,
            evaluationLimit = 10,
            currentEvaluations = { visited.size },
            onEvaluation = { }
        ) { candidate ->
            visited += candidate.firstT
            // Isolate candidate-search behavior with polygon validation fixtures.
            // This helper-level test does not exercise PatternMixedBoundaryOffset.offset.
            candidate.takeIf { it.firstT < 0.7 }
        }
        assertTrue("اولین شاخه باید رد شده باشد.", visited.first() > 0.7)
        assertEquals(0.5, outcome.value?.firstT ?: Double.NaN, 1e-7)
        assertEquals(visited.size, outcome.evaluations)
        assertTrue(!outcome.budgetExhausted)
    }



    @Test
    fun candidateValidationRejectsSelfIntersectingPolygonAndAcceptsSimplePolygon() {
        val selfIntersecting = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0, 2.0),
            PatternPointCm(0.0, 2.0),
            PatternPointCm(2.0, 0.0)
        )
        val simple = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(3.0, 0.0),
            PatternPointCm(3.0, 2.0),
            PatternPointCm(0.0, 2.0)
        )
        val visited = mutableListOf<List<PatternPointCm>>()
        val outcome = PatternOffsetCandidateSearch.firstValid(
            candidates = listOf(selfIntersecting, simple),
            evaluationLimit = 2,
            currentEvaluations = { visited.size },
            onEvaluation = { }
        ) { candidate ->
            visited += candidate
            runCatching {
                PatternBoundaryValidation.validateSimple(candidate, tolerance = 1e-9)
                candidate
            }.getOrNull()
        }

        assertEquals(2, visited.size)
        assertEquals(simple, outcome.value)
        assertEquals(2, outcome.evaluations)
        assertTrue(!outcome.budgetExhausted)
        assertTrue(runCatching {
            PatternBoundaryValidation.validateSimple(simple, tolerance = 1e-9)
        }.isSuccess)
        assertTrue(runCatching {
            PatternBoundaryValidation.validateSimple(selfIntersecting, tolerance = 1e-9)
        }.isFailure)
    }

    @Test
    fun polygonSimplicityValidationIsStableAcrossExtremeCoordinateScales() {
        listOf(1e-200, 1.0, 1e200).forEach { scale ->
            val tolerance = scale * 1e-10
            val simple = listOf(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(3.0 * scale, 0.0),
                PatternPointCm(3.0 * scale, 2.0 * scale),
                PatternPointCm(0.0, 2.0 * scale)
            )
            val crossing = listOf(
                PatternPointCm(0.0, 0.0),
                PatternPointCm(2.0 * scale, 2.0 * scale),
                PatternPointCm(0.0, 2.0 * scale),
                PatternPointCm(2.0 * scale, 0.0)
            )

            assertTrue(
                "چندضلعی ساده باید در مقیاس $scale معتبر بماند.",
                runCatching {
                    PatternBoundaryValidation.validateSimple(simple, tolerance)
                }.isSuccess
            )
            assertTrue(
                "خودتقاطع باید در مقیاس $scale رد شود.",
                runCatching {
                    PatternBoundaryValidation.validateSimple(crossing, tolerance)
                }.isFailure
            )
        }
    }

    @Test
    fun polygonSimplicityValidationRejectsAdjacentBacktrackingOverlap() {
        val overlapping = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(3.0, 0.0),
            PatternPointCm(1.0, 0.0),
            PatternPointCm(1.0, 2.0),
            PatternPointCm(0.0, 2.0)
        )
        assertTrue(runCatching {
            PatternBoundaryValidation.validateSimple(overlapping, tolerance = 1e-9)
        }.isFailure)
    }

    @Test
    fun polygonSimplicityValidationRejectsZeroLengthEdges() {
        val zeroLength = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(2.0, 0.0),
            PatternPointCm(2.0, 0.0),
            PatternPointCm(2.0, 2.0),
            PatternPointCm(0.0, 2.0)
        )
        assertTrue(runCatching {
            PatternBoundaryValidation.validateSimple(zeroLength, tolerance = 1e-9)
        }.isFailure)
    }

    @Test
    fun polygonSimplicityValidationRejectsNonAdjacentTouchingEdges() {
        val touching = listOf(
            PatternPointCm(0.0, 0.0),
            PatternPointCm(3.0, 0.0),
            PatternPointCm(3.0, 2.0),
            PatternPointCm(1.5, 0.0),
            PatternPointCm(0.0, 2.0)
        )
        assertTrue(runCatching {
            PatternBoundaryValidation.validateSimple(touching, tolerance = 1e-9)
        }.isFailure)
    }


}
