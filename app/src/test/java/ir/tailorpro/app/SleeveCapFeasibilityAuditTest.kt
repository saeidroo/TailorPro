package ir.tailorpro.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Read-only audit of the actual production sleeve-cap family and the proposed
 * patch families. It does not modify PatternDraftingEngine or replace a solver.
 *
 * For each family, the maximum arc length over its affine parameter box is
 * evaluated at the box vertices. Proof sketch: for fixed Bezier t, the curve
 * derivative is affine in the family parameters; the Euclidean norm is convex;
 * integration preserves convexity. A convex function on a compact polytope has
 * a maximum at at least one extreme point. Thus these are family arc maxima,
 * not merely control-polygon upper bounds. The measured arc lengths still have
 * numerical integration error, which is retained in the report.
 *
 * The test also reports the separate control-polygon upper bounds as an
 * independent necessary-bound cross-check.
 */
class SleeveCapFeasibilityAuditTest {

    private val halfEaseCm = PatternDraftingEngine.SLEEVE_CAP_HALF_EASE_CM
    private val bicepEaseCm = PatternDraftingEngine.SLEEVE_BICEP_EASE_CM

    // Must stay in sync with the private values in PatternDraftingEngine.
    private val vMin = 0.0
    private val vMax = 0.45
    private val hMin = -0.1
    private val hMax = 0.2
    private val epsilonCm = 1e-6

    private data class FamilyMaximum(
        val maximumArcLengthCm: Double,
        val estimatedErrorCm: Double,
        val maximizingParameters: String,
        val controlPolygonUpperBoundCm: Double
    )

    private data class AuditRow(
        val garmentId: String,
        val sizeLabel: String,
        val draftStatus: String,
        val failureSide: String,
        val targetSource: String,
        val targetErrorBasis: String,
        val frontArmholeLengthCm: Double?,
        val frontTargetCm: Double?,
        val frontTargetErrorCm: Double?,
        val backArmholeLengthCm: Double?,
        val backTargetCm: Double?,
        val backTargetErrorCm: Double?,
        val frontChordLowerBoundCm: Double,
        val backChordLowerBoundCm: Double,
        val currentFrontMaxArcCm: Double,
        val currentFrontMaxAt: String,
        val currentBackMaxArcCm: Double,
        val currentBackMaxAt: String,
        val proposedFrontMaxArcCm: Double,
        val proposedFrontMaxAt: String,
        val proposedBackMaxArcCm: Double,
        val proposedBackMaxAt: String,
        val currentFrontControlPolygonUpperCm: Double,
        val currentBackControlPolygonUpperCm: Double,
        val proposedFrontControlPolygonUpperCm: Double,
        val proposedBackControlPolygonUpperCm: Double,
        val frontCurrentStatus: String,
        val frontProposedStatus: String,
        val backCurrentStatus: String,
        val backProposedStatus: String,
        val exceptionLowerBoundCm: Double?,
        val exceptionReportedMaximumCm: Double?,
        val exceptionMaximumDeltaFromAuditedFamilyCm: Double?,
        val frontSleeveCapLengthCm: Double?,
        val frontSleeveCapResidualCm: Double?,
        val backSleeveCapLengthCm: Double?,
        val backSleeveCapResidualCm: Double?,
        val message: String
    )

    @Test
    fun `write source aligned sleeve cap feasibility audit for three regression fixtures`() {
        val fixtures = listOf(
            Triple("w_blouse", "small", sizeFixture(78.0, 28.0, 25.0)),
            Triple("w_shirt", "medium", sizeFixture(92.0, 29.0, 30.0)),
            Triple("w_tunic", "large", sizeFixture(105.0, 30.0, 34.0))
        )

        val rows = fixtures.map { (garmentId, sizeLabel, measurements) ->
            auditOne(garmentId, sizeLabel, measurements)
        }

        // Preserve the report even when a fixture cannot reach a usable state.
        val report = buildReport(rows)
        println(report)
        writeReportIfRequested(report)

        assertTrue("Audit must contain exactly three fixtures", rows.size == 3)
        rows.forEach { row ->
            assertTrue(
                "${row.garmentId}/${row.sizeLabel}: non-solver failure before audit: ${row.message}",
                row.draftStatus != "FAILED_OTHER" && row.draftStatus != "MEASUREMENT_FAILED"
            )
            if (row.draftStatus == "DRAFT_OK") {
                assertTrue(
                    "${row.garmentId}/${row.sizeLabel}: successful draft must expose both targets and cap lengths",
                    row.frontTargetCm != null && row.backTargetCm != null &&
                        row.frontTargetErrorCm != null && row.backTargetErrorCm != null &&
                        row.frontSleeveCapLengthCm != null && row.backSleeveCapLengthCm != null
                )
            }
            if (row.draftStatus == "FAILED_OUT_OF_RANGE") {
                val frontFailure = row.failureSide == "FRONT" &&
                    row.frontTargetCm != null && row.backTargetCm == null
                val backFailure = row.failureSide == "BACK" &&
                    row.backTargetCm != null && row.frontTargetCm == null
                assertTrue(
                    "${row.garmentId}/${row.sizeLabel}: exception side/target mismatch",
                    frontFailure || backFailure
                )
                assertTrue(
                    "${row.garmentId}/${row.sizeLabel}: exception lower bound does not match endpoint chord",
                    row.exceptionLowerBoundCm != null &&
                        abs(row.exceptionLowerBoundCm - if (row.failureSide == "FRONT") {
                            row.frontChordLowerBoundCm
                        } else {
                            row.backChordLowerBoundCm
                        }) <= 1e-6
                )
            }
        }
    }

    @Test
    fun `capture exact production bodice geometry before sleeve solver for all official fixtures`() {
        val fixtures = listOf(
            Triple("w_blouse", "small", sizeFixture(78.0, 28.0, 25.0)),
            Triple("w_shirt", "medium", sizeFixture(92.0, 29.0, 30.0)),
            Triple("w_tunic", "large", sizeFixture(105.0, 30.0, 34.0))
        )
        val snapshots = StringBuilder()
        snapshots.appendLine("TAILORPRO_GEOMETRY_BASELINE_V1")
        snapshots.appendLine("source_commit=42b88b0757a9cac749c9419e2614f349faf337ef")
        snapshots.appendLine("capture=actual PatternPieceGeometry objects; data-class serialization; pre-solver")
        snapshots.appendLine("serialization=Kotlin data-class toString; preserves declared property/list order")
        var capturedFixtures = 0

        fixtures.forEach { (garmentId, sizeLabel, measurements) ->
            var captured = false
            snapshots.appendLine()
            snapshots.appendLine("FIXTURE|$garmentId|$sizeLabel")
            measurements.entries
                .sortedBy { it.key.ordinal }
                .forEach { (key, value) ->
                    snapshots.appendLine(
                        "MEASUREMENT|${key.name}|" + String.format(Locale.ROOT, "%.12f", value)
                    )
                }
            try {
                PatternDraftingEngine.draftBasicBlouse(
                    garmentId = garmentId,
                    measurementsCm = measurements,
                    geometryObserver = { frontBodySnapshot, backBodySnapshot ->
                        check(!captured) { "Observer invoked more than once for $garmentId" }
                        captured = true
                        snapshots.appendLine("PIECE|FRONT")
                        snapshots.appendLine(frontBodySnapshot)
                        snapshots.appendLine("PIECE|BACK")
                        snapshots.appendLine(backBodySnapshot)
                    }
                )
                snapshots.appendLine("solver_outcome=DRAFT_OK")
            } catch (error: PatternSleeveCapFitOutOfRangeException) {
                snapshots.appendLine("solver_outcome=EXPECTED_OUT_OF_RANGE")
                snapshots.appendLine("solver_failure_side=" + if (error.frontHalf) "FRONT" else "BACK")
                snapshots.appendLine("solver_target_cm=" + String.format(Locale.ROOT, "%.12f", error.targetLengthCm))
            }
            assertTrue("$garmentId/$sizeLabel: production geometry observer did not run", captured)
            capturedFixtures++
        }

        assertTrue("All three official fixtures must be captured", capturedFixtures == 3)
        val output = File("build/reports/geometry-baseline/pre-refactor-bodice-snapshot.txt")
        output.parentFile?.mkdirs()
        output.writeText(snapshots.toString(), Charsets.UTF_8)
        println("Production geometry baseline written to: ${output.absolutePath}")
        println("Captured fixtures=$capturedFixtures; pieces=${capturedFixtures * 2}")
    }


    @Test
    fun recordPostSolverDocumentAvailabilityAndActualFinalNotches() {
        val fixtures = listOf(
            Triple("w_blouse", "small", sizeFixture(78.0, 28.0, 25.0)),
            Triple("w_shirt", "medium", sizeFixture(92.0, 29.0, 30.0)),
            Triple("w_tunic", "large", sizeFixture(105.0, 30.0, 34.0))
        )
        val manifest = StringBuilder()
        manifest.appendLine("TAILORPRO_POST_SOLVER_DOCUMENT_OBSERVATION_V1")
        manifest.appendLine("scope=observation-only; not a final refactor baseline")
        manifest.appendLine("capture=actual return value from PatternDraftingEngine.draftBasicBlouse")
        manifest.appendLine("serialization=explicit stage/document manifest; no geometry reconstruction")

        var returnedDocuments = 0
        var notReachedDocuments = 0

        fixtures.forEach { (garmentId, sizeLabel, measurements) ->
            var preSolverObserverReached = false
            manifest.appendLine()
            manifest.appendLine("FIXTURE|\$garmentId|\$sizeLabel")

            try {
                val document = PatternDraftingEngine.draftBasicBlouse(
                    garmentId = garmentId,
                    measurementsCm = measurements,
                    geometryObserver = { _, _ -> preSolverObserverReached = true }
                )
                assertTrue("\$garmentId/\$sizeLabel: pre-solver observer was not reached", preSolverObserverReached)
                returnedDocuments++
                manifest.appendLine("pre_solver_observer=REACHED")
                manifest.appendLine("solver_outcome=SUCCESS")
                manifest.appendLine("document_outcome=RETURNED")
                manifest.appendLine("document_id=\${document.id}")
                manifest.appendLine("garment_id=\${document.garmentId}")
                manifest.appendLine("design_version=\${document.designVersion}")
                manifest.appendLine("revision=\${document.revision}")
                manifest.appendLine("document_validation_errors=\${document.validate().size}")
                manifest.appendLine("piece_order=\${document.pieces.joinToString(",") { it.id }}")

                document.pieces.forEachIndexed { pieceIndex, piece ->
                    manifest.appendLine("PIECE|\$pieceIndex|\${piece.id}")
                    piece.edges.forEachIndexed { edgeIndex, edge ->
                        manifest.appendLine("EDGE|\$pieceIndex|\$edgeIndex|\${edge.id}")
                    }
                    piece.notches.forEachIndexed { notchIndex, notch ->
                        manifest.appendLine(
                            "NOTCH|\$pieceIndex|\$notchIndex|\${notch.id}|\${notch.edgeId}|" +
                                String.format(Locale.ROOT, "%.12f", notch.offsetCm)
                        )
                    }
                }
                document.seamJoins.forEachIndexed { joinIndex, join ->
                    val first = join.firstPath.edges.joinToString(",") {
                        "\${it.pieceId}/\${it.edgeId}/\${it.reversed}"
                    }
                    val second = join.secondPath.edges.joinToString(",") {
                        "\${it.pieceId}/\${it.edgeId}/\${it.reversed}"
                    }
                    manifest.appendLine(
                        "SEAM_JOIN|\$joinIndex|\${join.id}|\$first|\$second|" +
                            String.format(Locale.ROOT, "%.12f", join.expectedEaseCm)
                    )
                }
                document.seamPairs.forEachIndexed { pairIndex, pair ->
                    manifest.appendLine(
                        "SEAM_PAIR|\$pairIndex|\${pair.id}|\${pair.firstPieceId}|\${pair.firstEdgeId}|" +
                            "\${pair.secondPieceId}|\${pair.secondEdgeId}"
                    )
                }

                assertEquals("Only the successful fixture should return a document", "w_tunic", garmentId)
                assertEquals(listOf("front", "back", "sleeve"), document.pieces.map { it.id })
                assertEquals(1, document.pieces.single { it.id == "front" }.notches.size)
                assertEquals(2, document.pieces.single { it.id == "back" }.notches.size)
                assertEquals(4, document.pieces.single { it.id == "sleeve" }.notches.size)
                assertEquals(2, document.seamJoins.size)
                assertTrue(document.validate().isEmpty())
            } catch (error: PatternSleeveCapFitOutOfRangeException) {
                assertTrue("\$garmentId/\$sizeLabel: observer must run before solver failure", preSolverObserverReached)
                notReachedDocuments++
                manifest.appendLine("pre_solver_observer=REACHED")
                manifest.appendLine("solver_outcome=EXPECTED_OUT_OF_RANGE")
                manifest.appendLine("solver_failure_side=\${if (error.frontHalf) "FRONT" else "BACK"}")
                manifest.appendLine(
                    "solver_target_cm=" + String.format(Locale.ROOT, "%.12f", error.targetLengthCm)
                )
                manifest.appendLine("document_outcome=NOT_REACHED")
                assertTrue(
                    "Only known failing fixtures may stop before document creation",
                    garmentId == "w_blouse" || garmentId == "w_shirt"
                )
            }
        }

        assertEquals("Exactly one official fixture should reach the document stage", 1, returnedDocuments)
        assertEquals("Exactly two official fixtures should stop before document creation", 2, notReachedDocuments)

        val output = File("build/reports/geometry-baseline/post-solver-document-observation.txt")
        output.parentFile?.mkdirs()
        output.writeText(manifest.toString(), Charsets.UTF_8)
        println("Post-solver production document observation written to: \${output.absolutePath}")
        println("Returned documents=\$returnedDocuments; not reached=\$notReachedDocuments")
    }

    private fun auditOne(
        garmentId: String,
        sizeLabel: String,
        measurements: Map<GarmentMeasurementKey, Double>
    ): AuditRow {
        val bust = measurements.getValue(GarmentMeasurementKey.BUST)
        val sleeveWidth = measurements.getValue(GarmentMeasurementKey.UPPER_ARM) + bicepEaseCm
        val capDepth = max(18.0, bust / 6.0 + 6.0)
        val underarmY = capDepth * 0.35
        val frontStart = PatternPointCm(0.0, underarmY)
        val backStart = PatternPointCm(sleeveWidth, underarmY)
        val crown = PatternPointCm(sleeveWidth / 2.0, 0.0)
        val frontChord = frontStart.distanceTo(crown)
        val backChord = backStart.distanceTo(crown)

        val currentFront = currentFrontFamilyMaximum(frontStart, crown, sleeveWidth)
        val currentBack = currentBackFamilyMaximum(backStart, crown, sleeveWidth)
        val proposedFront = proposedFrontFamilyMaximum(frontStart, crown)
        val proposedBack = proposedBackFamilyMaximum(backStart, crown)

        // The current production front curve and proposed patch front curve
        // are algebraically identical for the real engine call coordinates.
        require(abs(currentFront.maximumArcLengthCm - proposedFront.maximumArcLengthCm) <=
            currentFront.estimatedErrorCm + proposedFront.estimatedErrorCm + 1e-9) {
            "Current and proposed front family unexpectedly differ for the production call geometry"
        }

        var draftStatus = "DRAFT_OK"
        var failureSide = "NONE"
        var targetSource = "ADAPTIVE_EDGE_MEASUREMENT"
        var targetErrorBasis = "ADAPTIVE_ESTIMATED_ERROR"
        var frontArmhole: Double? = null
        var frontTarget: Double? = null
        var frontError: Double? = null
        var backArmhole: Double? = null
        var backTarget: Double? = null
        var backError: Double? = null
        var exceptionLower: Double? = null
        var exceptionMaximum: Double? = null
        var exceptionMaximumDelta: Double? = null
        var frontCapLength: Double? = null
        var frontCapResidual: Double? = null
        var backCapLength: Double? = null
        var backCapResidual: Double? = null
        var message = ""

        try {
            val document = PatternDraftingEngine.draftBasicBlouse(
                garmentId = garmentId,
                measurementsCm = measurements
            )

            val frontArmholeEdge = document.pieces.single { it.id == "front" }
                .edges.single { it.id == "front-armhole" }
            val backArmholeEdge = document.pieces.single { it.id == "back" }
                .edges.single { it.id == "back-armhole" }
            val frontMeasure = measureEdge(frontArmholeEdge)
            val backMeasure = measureEdge(backArmholeEdge)
            frontArmhole = frontMeasure.lengthCm
            frontTarget = frontMeasure.lengthCm + halfEaseCm
            frontError = frontMeasure.estimatedAbsoluteErrorCm
            backArmhole = backMeasure.lengthCm
            backTarget = backMeasure.lengthCm + halfEaseCm
            backError = backMeasure.estimatedAbsoluteErrorCm

            val sleeve = document.pieces.single { it.id == "sleeve" }
            val frontCapMeasure = measureEdge(sleeve.edges.single { it.id == "sleeve-cap-front" })
            val backCapMeasure = measureEdge(sleeve.edges.single { it.id == "sleeve-cap-back" })
            frontCapLength = frontCapMeasure.lengthCm
            backCapLength = backCapMeasure.lengthCm
            frontCapResidual = abs(frontCapMeasure.lengthCm - requireNotNull(frontTarget))
            backCapResidual = abs(backCapMeasure.lengthCm - requireNotNull(backTarget))
        } catch (error: PatternSleeveCapFitOutOfRangeException) {
            draftStatus = "FAILED_OUT_OF_RANGE"
            failureSide = if (error.frontHalf) "FRONT" else "BACK"
            targetSource = "STRUCTURED_SOLVER_EXCEPTION"
            // The existing exception has no integration-error field; never invent one.
            targetErrorBasis = "POINT_ESTIMATE; EXCEPTION_HAS_NO_INTEGRATION_ERROR_FIELD"
            if (error.frontHalf) {
                frontTarget = error.targetLengthCm
            } else {
                backTarget = error.targetLengthCm
            }
            exceptionLower = error.straightLineLowerBoundCm
            exceptionMaximum = error.maximumSupportedLengthCm
            val auditedMaximum = if (error.frontHalf) {
                currentFront.maximumArcLengthCm
            } else {
                currentBack.maximumArcLengthCm
            }
            exceptionMaximumDelta = abs(error.maximumSupportedLengthCm - auditedMaximum)
            message = singleLine(error.message ?: error.javaClass.simpleName)
        } catch (error: Exception) {
            draftStatus = "FAILED_OTHER"
            failureSide = "UNKNOWN"
            targetSource = "UNAVAILABLE"
            targetErrorBasis = "UNAVAILABLE"
            message = "${error.javaClass.simpleName}: ${singleLine(error.message ?: "no message")}" 
        }

        return AuditRow(
            garmentId = garmentId,
            sizeLabel = sizeLabel,
            draftStatus = draftStatus,
            failureSide = failureSide,
            targetSource = targetSource,
            targetErrorBasis = targetErrorBasis,
            frontArmholeLengthCm = frontArmhole,
            frontTargetCm = frontTarget,
            frontTargetErrorCm = frontError,
            backArmholeLengthCm = backArmhole,
            backTargetCm = backTarget,
            backTargetErrorCm = backError,
            frontChordLowerBoundCm = frontChord,
            backChordLowerBoundCm = backChord,
            currentFrontMaxArcCm = currentFront.maximumArcLengthCm,
            currentFrontMaxAt = currentFront.maximizingParameters,
            currentBackMaxArcCm = currentBack.maximumArcLengthCm,
            currentBackMaxAt = currentBack.maximizingParameters,
            proposedFrontMaxArcCm = proposedFront.maximumArcLengthCm,
            proposedFrontMaxAt = proposedFront.maximizingParameters,
            proposedBackMaxArcCm = proposedBack.maximumArcLengthCm,
            proposedBackMaxAt = proposedBack.maximizingParameters,
            currentFrontControlPolygonUpperCm = currentFront.controlPolygonUpperBoundCm,
            currentBackControlPolygonUpperCm = currentBack.controlPolygonUpperBoundCm,
            proposedFrontControlPolygonUpperCm = proposedFront.controlPolygonUpperBoundCm,
            proposedBackControlPolygonUpperCm = proposedBack.controlPolygonUpperBoundCm,
            frontCurrentStatus = classify(frontTarget, frontError, frontChord, currentFront),
            frontProposedStatus = classify(frontTarget, frontError, frontChord, proposedFront),
            backCurrentStatus = classify(backTarget, backError, backChord, currentBack),
            backProposedStatus = classify(backTarget, backError, backChord, proposedBack),
            exceptionLowerBoundCm = exceptionLower,
            exceptionReportedMaximumCm = exceptionMaximum,
            exceptionMaximumDeltaFromAuditedFamilyCm = exceptionMaximumDelta,
            frontSleeveCapLengthCm = frontCapLength,
            frontSleeveCapResidualCm = frontCapResidual,
            backSleeveCapLengthCm = backCapLength,
            backSleeveCapResidualCm = backCapResidual,
            message = message
        )
    }

    private fun measureEdge(edge: PatternEdge): PatternCurveSampler.ArcLengthMeasurement {
        val measured = PatternGeometryMetrics.edgeArcLengthMeasurementCm(edge)
        require(measured.converged && measured.lengthCm.isFinite() &&
            measured.estimatedAbsoluteErrorCm.isFinite() && measured.estimatedAbsoluteErrorCm >= 0.0
        ) { "Adaptive arc-length measurement did not converge for ${edge.id}" }
        return measured
    }

    private fun measureCurve(curve: PatternSegment.CubicBezier): PatternCurveSampler.ArcLengthMeasurement =
        measureEdge(PatternEdge("sleeve-cap-audit-candidate", listOf(curve)))

    private fun summarizeFamily(
        candidates: List<Pair<String, PatternSegment.CubicBezier>>
    ): FamilyMaximum {
        require(candidates.isNotEmpty()) { "Curve family has no parameter vertices" }
        val measured = candidates.map { (label, curve) -> label to measureCurve(curve) }
        val maxEntry = measured.maxBy { it.second.lengthCm }
        val controlPolygonUpper = candidates.maxOf { (_, curve) ->
            curve.start.distanceTo(curve.control1) +
                curve.control1.distanceTo(curve.control2) +
                curve.control2.distanceTo(curve.end)
        }
        return FamilyMaximum(
            maximumArcLengthCm = maxEntry.second.lengthCm,
            // Use the largest vertex error (not only the maximizing vertex's
            // error) for conservative family-maximum classification.
            estimatedErrorCm = measured.maxOf { it.second.estimatedAbsoluteErrorCm },
            maximizingParameters = maxEntry.first,
            controlPolygonUpperBoundCm = controlPolygonUpper
        )
    }

    private fun currentFrontCurve(
        start: PatternPointCm, crown: PatternPointCm, widthCm: Double,
        v: Double, h: Double
    ) = PatternSegment.CubicBezier(
        start = start,
        control1 = PatternPointCm(start.x, start.y * v),
        control2 = PatternPointCm(widthCm * h, crown.y),
        end = crown
    )

    private fun currentBackCurve(
        start: PatternPointCm, crown: PatternPointCm, widthCm: Double,
        v: Double, h: Double
    ) = PatternSegment.CubicBezier(
        start = crown,
        control1 = PatternPointCm(widthCm * (1.0 - h), crown.y),
        control2 = PatternPointCm(start.x, start.y * v),
        end = start
    )

    private fun proposedFrontCurve(
        start: PatternPointCm, crown: PatternPointCm, v: Double, h: Double
    ): PatternSegment.CubicBezier {
        val deltaX = crown.x - start.x
        val deltaY = start.y - crown.y
        return PatternSegment.CubicBezier(
            start = start,
            control1 = PatternPointCm(start.x, crown.y + deltaY * v),
            control2 = PatternPointCm(start.x + 2.0 * deltaX * h, crown.y),
            end = crown
        )
    }

    private fun proposedBackCurve(
        start: PatternPointCm, crown: PatternPointCm, v: Double
    ): PatternSegment.CubicBezier {
        val deltaY = start.y - crown.y
        return PatternSegment.CubicBezier(
            start = crown,
            control1 = PatternPointCm(start.x, crown.y + deltaY * v),
            control2 = PatternPointCm(crown.x, crown.y + deltaY * (1.0 - 0.5 * v)),
            end = start
        )
    }

    private fun currentFrontFamilyMaximum(
        start: PatternPointCm, crown: PatternPointCm, widthCm: Double
    ): FamilyMaximum = summarizeFamily(
        listOf(
            "v=$vMin,h=$hMin" to currentFrontCurve(start, crown, widthCm, vMin, hMin),
            "v=$vMin,h=$hMax" to currentFrontCurve(start, crown, widthCm, vMin, hMax),
            "v=$vMax,h=$hMin" to currentFrontCurve(start, crown, widthCm, vMax, hMin),
            "v=$vMax,h=$hMax" to currentFrontCurve(start, crown, widthCm, vMax, hMax)
        )
    )

    private fun currentBackFamilyMaximum(
        start: PatternPointCm, crown: PatternPointCm, widthCm: Double
    ): FamilyMaximum = summarizeFamily(
        listOf(
            "v=$vMin,h=$hMin" to currentBackCurve(start, crown, widthCm, vMin, hMin),
            "v=$vMin,h=$hMax" to currentBackCurve(start, crown, widthCm, vMin, hMax),
            "v=$vMax,h=$hMin" to currentBackCurve(start, crown, widthCm, vMax, hMin),
            "v=$vMax,h=$hMax" to currentBackCurve(start, crown, widthCm, vMax, hMax)
        )
    )

    private fun proposedFrontFamilyMaximum(
        start: PatternPointCm, crown: PatternPointCm
    ): FamilyMaximum = summarizeFamily(
        listOf(
            "v=$vMin,h=$hMin" to proposedFrontCurve(start, crown, vMin, hMin),
            "v=$vMin,h=$hMax" to proposedFrontCurve(start, crown, vMin, hMax),
            "v=$vMax,h=$hMin" to proposedFrontCurve(start, crown, vMax, hMin),
            "v=$vMax,h=$hMax" to proposedFrontCurve(start, crown, vMax, hMax)
        )
    )

    private fun proposedBackFamilyMaximum(
        start: PatternPointCm, crown: PatternPointCm
    ): FamilyMaximum = summarizeFamily(
        listOf(
            "v=$vMin" to proposedBackCurve(start, crown, vMin),
            "v=$vMax" to proposedBackCurve(start, crown, vMax)
        )
    )

    private fun classify(
        targetCm: Double?,
        targetErrorCm: Double?,
        chordLowerBoundCm: Double,
        familyMaximum: FamilyMaximum
    ): String {
        if (targetCm == null || !targetCm.isFinite()) return "UNKNOWN"
        if (!chordLowerBoundCm.isFinite()) return "UNKNOWN"
        val targetError = targetErrorCm?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val targetLow = targetCm - targetError
        val targetHigh = targetCm + targetError
        val familyHigh = familyMaximum.maximumArcLengthCm + familyMaximum.estimatedErrorCm
        if (targetHigh < chordLowerBoundCm - epsilonCm) return "BELOW_LOWER"
        if (targetLow > familyHigh + epsilonCm) return "ABOVE_UPPER"
        return "WITHIN_BOUNDS"
    }

    private fun buildReport(rows: List<AuditRow>): String {
        val columns = listOf(
            "garmentId", "sizeLabel", "draftStatus", "failureSide", "targetSource", "targetErrorBasis",
            "frontArmholeLengthCm", "frontTargetCm", "frontTargetErrorCm",
            "backArmholeLengthCm", "backTargetCm", "backTargetErrorCm",
            "frontChordLowerBoundCm", "backChordLowerBoundCm",
            "currentFrontMaxArcCm", "currentFrontMaxAt", "currentBackMaxArcCm", "currentBackMaxAt",
            "proposedFrontMaxArcCm", "proposedFrontMaxAt", "proposedBackMaxArcCm", "proposedBackMaxAt",
            "currentFrontControlPolygonUpperCm", "currentBackControlPolygonUpperCm",
            "proposedFrontControlPolygonUpperCm", "proposedBackControlPolygonUpperCm",
            "frontCurrentStatus", "frontProposedStatus", "backCurrentStatus", "backProposedStatus",
            "exceptionLowerBoundCm", "exceptionReportedMaximumCm", "exceptionMaximumDeltaFromAuditedFamilyCm",
            "frontSleeveCapLengthCm", "frontSleeveCapResidualCm",
            "backSleeveCapLengthCm", "backSleeveCapResidualCm", "message"
        )
        val data = rows.map { row ->
            listOf(
                row.garmentId, row.sizeLabel, row.draftStatus, row.failureSide,
                row.targetSource, row.targetErrorBasis,
                nullableFmt(row.frontArmholeLengthCm), nullableFmt(row.frontTargetCm), nullableFmt(row.frontTargetErrorCm),
                nullableFmt(row.backArmholeLengthCm), nullableFmt(row.backTargetCm), nullableFmt(row.backTargetErrorCm),
                fmt(row.frontChordLowerBoundCm), fmt(row.backChordLowerBoundCm),
                fmt(row.currentFrontMaxArcCm), row.currentFrontMaxAt,
                fmt(row.currentBackMaxArcCm), row.currentBackMaxAt,
                fmt(row.proposedFrontMaxArcCm), row.proposedFrontMaxAt,
                fmt(row.proposedBackMaxArcCm), row.proposedBackMaxAt,
                fmt(row.currentFrontControlPolygonUpperCm), fmt(row.currentBackControlPolygonUpperCm),
                fmt(row.proposedFrontControlPolygonUpperCm), fmt(row.proposedBackControlPolygonUpperCm),
                row.frontCurrentStatus, row.frontProposedStatus, row.backCurrentStatus, row.backProposedStatus,
                nullableFmt(row.exceptionLowerBoundCm), nullableFmt(row.exceptionReportedMaximumCm),
                nullableFmt(row.exceptionMaximumDeltaFromAuditedFamilyCm),
                nullableFmt(row.frontSleeveCapLengthCm), nullableFmt(row.frontSleeveCapResidualCm),
                nullableFmt(row.backSleeveCapLengthCm), nullableFmt(row.backSleeveCapResidualCm), row.message
            ).joinToString(",") { csv(it) }
        }
        return buildString {
            appendLine("Sleeve-cap family feasibility audit (Kotlin test output; not solver replacement)")
            appendLine("halfEaseCm=${fmt(halfEaseCm)}")
            appendLine("bicepEaseCm=${fmt(bicepEaseCm)}")
            appendLine("vRange=${fmt(vMin)}..${fmt(vMax)}; hRange=${fmt(hMin)}..${fmt(hMax)}")
            appendLine("Family maximum: maximum measured arc over affine parameter-box vertices; convexity argument in test KDoc.")
            appendLine("Control-polygon upper bounds are reported separately and are generally looser.")
            appendLine("BELOW_LOWER: target interval is below endpoint chord.")
            appendLine("ABOVE_UPPER: target interval is above the maximum arc of that parameterized family.")
            appendLine("WITHIN_BOUNDS: not ruled out by family maximum/lower chord; not proof the search finds a root.")
            appendLine("UNKNOWN: target unavailable for that side.")
            appendLine("Exception target has no integration-error field and is classified as a point estimate.")
            appendLine(columns.joinToString(","))
            data.forEach(::appendLine)
        }
    }

    private fun writeReportIfRequested(report: String) {
        val path = System.getenv("TAILORPRO_AUDIT_OUTPUT")?.takeIf { it.isNotBlank() } ?: return
        val file = File(path)
        file.parentFile?.mkdirs()
        file.writeText(report, Charsets.UTF_8)
        println("Audit report written to: ${file.absolutePath}")
    }

    private fun nullableFmt(value: Double?): String = value?.let(::fmt) ?: "UNKNOWN"
    private fun fmt(value: Double): String = String.format(Locale.ROOT, "%.9f", value)
    private fun csv(value: String): String = "\"${value.replace("\"", "\"\"")}\""
    private fun singleLine(value: String): String = value.replace('\n', ' ').replace('\r', ' ')

    private fun baseFixture(): Map<GarmentMeasurementKey, Double> = mapOf(
        GarmentMeasurementKey.BUST to 92.0,
        GarmentMeasurementKey.WAIST to 74.0,
        GarmentMeasurementKey.HIP to 98.0,
        GarmentMeasurementKey.WAIST_TO_HIP to 18.0,
        GarmentMeasurementKey.NECK to 36.0,
        GarmentMeasurementKey.BACK_NECK_WIDTH to 8.255,
        GarmentMeasurementKey.FRONT_ACROSS_SHOULDER to 21.5,
        GarmentMeasurementKey.BACK_ACROSS_SHOULDER to 22.0,
        GarmentMeasurementKey.FRONT_SHOULDER_SLOPE to 44.5,
        GarmentMeasurementKey.BACK_SHOULDER_SLOPE to 44.5,
        GarmentMeasurementKey.SHOULDER_LENGTH to 14.5,
        GarmentMeasurementKey.FRONT_BUST_ARC to 25.4,
        GarmentMeasurementKey.BACK_ARC to 21.9075,
        GarmentMeasurementKey.FRONT_BUST_DEPTH to 24.0,
        GarmentMeasurementKey.FRONT_BUST_SPAN to 9.5,
        GarmentMeasurementKey.FRONT_WAIST_ARC to 17.78,
        GarmentMeasurementKey.BACK_WAIST_ARC to 16.8275,
        GarmentMeasurementKey.FRONT_DART_PLACEMENT to 8.255,
        GarmentMeasurementKey.BACK_DART_PLACEMENT to 8.255,
        GarmentMeasurementKey.FRONT_STRAP to 38.0,
        GarmentMeasurementKey.SIDE_LENGTH to 20.0,
        GarmentMeasurementKey.FRONT_CROSS to 32.0,
        GarmentMeasurementKey.BACK_CROSS to 36.0,
        GarmentMeasurementKey.BACK_BODICE_LENGTH to 42.5,
        GarmentMeasurementKey.FRONT_BODICE_LENGTH to 37.0,
        GarmentMeasurementKey.FRONT_FULL_LENGTH to 45.0,
        GarmentMeasurementKey.BACK_FULL_LENGTH to 44.5,
        GarmentMeasurementKey.SLEEVE_LENGTH to 58.0,
        GarmentMeasurementKey.UPPER_ARM to 30.0,
        GarmentMeasurementKey.WRIST to 17.0,
        GarmentMeasurementKey.DRESS_LENGTH to 65.0
    )

    private fun sizeFixture(
        bustCm: Double,
        frontCrossCm: Double,
        upperArmCm: Double
    ): Map<GarmentMeasurementKey, Double> = baseFixture().toMutableMap().apply {
        this[GarmentMeasurementKey.BUST] = bustCm
        this[GarmentMeasurementKey.FRONT_CROSS] = frontCrossCm
        this[GarmentMeasurementKey.BACK_CROSS] = frontCrossCm + 4.0
        this[GarmentMeasurementKey.UPPER_ARM] = upperArmCm
    }
}