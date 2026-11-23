package ir.tailorpro.app

import kotlin.math.max
import kotlin.math.min

/**
 * First parametric drafting pass for basic women's blouse/shirt/tunic blocks.
 *
 * This is an explicitly experimental fitting block, not a production-validated
 * pattern. All inputs and coordinates are centimetres. Ease is a design input,
 * not a body measurement.
 */
data class BasicTopDraftMeasurementsCm(
    val bust: Double,
    val waist: Double,
    val shoulder: Double,
    val backLength: Double,
    val garmentLength: Double,
    val sleeveLength: Double,
    val upperArm: Double,
    val wrist: Double,
    val ease: Double = 8.0
) {
    fun validate(): List<String> = buildList {
        val values = listOf(bust, waist, shoulder, backLength, garmentLength,
            sleeveLength, upperArm, wrist, ease)
        if (values.dropLast(1).any { !it.isFinite() || it <= 0.0 } || !ease.isFinite() || ease < 0.0) {
            add("اندازه‌های بدن باید بزرگ‌تر از صفر و آزادی لباس می‌تواند صفر یا بیشتر باشد.")
        }
        if (bust !in 50.0..200.0 || waist !in 40.0..200.0 ||
            shoulder !in 20.0..80.0 || backLength !in 20.0..80.0 ||
            garmentLength !in 25.0..160.0 || sleeveLength !in 5.0..100.0 ||
            upperArm !in 10.0..80.0 || wrist !in 8.0..50.0 || ease !in 0.0..40.0) {
            add("یک یا چند اندازه خارج از محدوده قابل پشتیبانی این بلوک آزمایشی است.")
        }
        if (garmentLength < backLength * 0.65) add("قد لباس برای این بلوک کوتاه‌تر از حد پشتیبانی است.")
        if (wrist > upperArm) add("دور مچ نباید از دور بازو بزرگ‌تر باشد.")
    }
}

object BasicTopPatternDrafting {
    const val DESIGN_VERSION = "basic-top-block-experimental-1"

    fun draft(
        garmentId: String,
        measurements: BasicTopDraftMeasurementsCm,
        revision: Int = 1,
        seamAllowanceCm: Double = 1.0
    ): TailorPatternDocument {
        require(garmentId in SUPPORTED_GARMENT_IDS) { "این مولد فقط برای بلوز، شومیز و تونیک پایه فعال است." }
        require(measurements.validate().isEmpty()) { measurements.validate().joinToString("؛ ") }
        require(seamAllowanceCm.isFinite() && seamAllowanceCm in 0.0..3.0)
        val m = measurements
        val quarterBust = (m.bust + m.ease) / 4.0
        val waistWidth = (m.waist + m.ease) / 4.0
        val shoulderHalf = m.shoulder / 2.0
        val armDepth = max(m.bust / 6.0 + 4.0, 18.0)
        val bodyLength = max(m.garmentLength, m.backLength)
        val neckWidth = min(quarterBust * 0.42, max(6.5, m.shoulder / 5.0))
        val neckDepth = max(2.5, neckWidth * 0.55)
        val shoulderDrop = 3.0

        fun bodice(id: String, title: String, front: Boolean): PatternPieceGeometry {
            val sideWaistX = waistWidth
            val p0 = PatternPointCm(0.0, 0.0)
            val p1 = PatternPointCm(neckWidth, 0.0)
            val p2 = PatternPointCm(shoulderHalf, shoulderDrop)
            val p3 = PatternPointCm(quarterBust, armDepth)
            val p4 = PatternPointCm(sideWaistX, m.backLength)
            val p5 = PatternPointCm(quarterBust, bodyLength)
            val p6 = PatternPointCm(0.0, bodyLength)
            val neckEnd = PatternPointCm(0.0, if (front) neckDepth * 1.65 else neckDepth)
            val segments = listOf(
                PatternSegment.Line(p0, p1),
                PatternSegment.Line(p1, p2),
                PatternSegment.CubicBezier(
                    p2,
                    PatternPointCm(shoulderHalf + 1.0, shoulderDrop + armDepth * 0.18),
                    PatternPointCm(quarterBust - 1.0, armDepth * 0.48),
                    p3
                ),
                PatternSegment.Line(p3, p4),
                PatternSegment.Line(p4, p5),
                PatternSegment.Line(p5, p6),
                PatternSegment.Line(p6, neckEnd),
                PatternSegment.CubicBezier(
                    neckEnd,
                    PatternPointCm(0.0, neckEnd.y * 0.55),
                    PatternPointCm(neckWidth * 0.18, 0.0),
                    p0
                )
            )
            return PatternPieceGeometry(
                id = id,
                title = title,
                edges = listOf(PatternEdge("outline", segments, seamAllowanceCm)),
                darts = listOf(
                    PatternDart(
                        id = if (front) "front-waist-dart" else "back-waist-dart",
                        apex = PatternPointCm(
                            min(quarterBust * 0.42, waistWidth - 1.0),
                            (m.backLength - if (front) 9.0 else 11.0).coerceAtLeast(1.0)
                        ),
                        legStart = PatternPointCm(
                            min(quarterBust * 0.42, waistWidth - 1.0) - 0.75,
                            m.backLength
                        ),
                        legEnd = PatternPointCm(
                            min(quarterBust * 0.42, waistWidth - 1.0) + 0.75,
                            m.backLength
                        )
                    )
                ),
                internalLines = buildList {
                    add(PatternInternalLine("center-line", listOf(p0, p6)))
                    add(PatternInternalLine("waist-line", listOf(PatternPointCm(0.0, m.backLength), p4)))
                    if (front && garmentId == "w_shirt") {
                        // Two construction guides for a 3 cm turned button placket.
                        add(PatternInternalLine(
                            "button-placket-fold",
                            listOf(PatternPointCm(3.0, 0.0), PatternPointCm(3.0, bodyLength))
                        ))
                        add(PatternInternalLine(
                            "button-placket-edge",
                            listOf(PatternPointCm(6.0, 0.0), PatternPointCm(6.0, bodyLength))
                        ))
                    }
                    if (garmentId == "w_tunic") {
                        val slitStart = (bodyLength - 18.0).coerceAtLeast(m.backLength)
                        add(PatternInternalLine(
                            if (front) "front-side-slit-guide" else "back-side-slit-guide",
                            listOf(
                                PatternPointCm(sideWaistX, slitStart),
                                PatternPointCm(quarterBust, bodyLength)
                            )
                        ))
                    }
                },
                grainline = PatternGrainline(
                    PatternPointCm(quarterBust * 0.55, 8.0),
                    PatternPointCm(quarterBust * 0.55, bodyLength - 8.0)
                ),
                label = PatternLabel(
                    title,
                    cutQuantity = if (front && garmentId == "w_shirt") 2 else 1,
                    cutOnFold = !front || garmentId != "w_shirt"
                )
            )
        }

        val sleeveTopY = 0.0
        val sleeveCapHeight = max(m.upperArm * 0.42, 9.0)
        val halfUpper = (m.upperArm + m.ease * 0.35) / 2.0
        val halfWrist = (m.wrist + m.ease * 0.15) / 2.0
        val sleeveBottomY = m.sleeveLength
        val leftCap = PatternPointCm(-halfUpper, sleeveCapHeight)
        val rightCap = PatternPointCm(halfUpper, sleeveCapHeight)
        val leftWrist = PatternPointCm(-halfWrist, sleeveBottomY)
        val rightWrist = PatternPointCm(halfWrist, sleeveBottomY)
        val sleeve = PatternPieceGeometry(
            id = "sleeve",
            title = "آستین پایه",
            edges = listOf(PatternEdge("outline", listOf(
                PatternSegment.CubicBezier(
                    leftCap,
                    PatternPointCm(-halfUpper * 0.95, sleeveCapHeight * 0.35),
                    PatternPointCm(-halfUpper * 0.35, sleeveTopY),
                    PatternPointCm(0.0, sleeveTopY)
                ),
                PatternSegment.CubicBezier(
                    PatternPointCm(0.0, sleeveTopY),
                    PatternPointCm(halfUpper * 0.35, sleeveTopY),
                    PatternPointCm(halfUpper * 0.95, sleeveCapHeight * 0.35),
                    rightCap
                ),
                PatternSegment.Line(rightCap, rightWrist),
                PatternSegment.Line(rightWrist, leftWrist),
                PatternSegment.Line(leftWrist, leftCap)
            ), seamAllowanceCm)),
            grainline = PatternGrainline(
                PatternPointCm(0.0, sleeveCapHeight + 2.0),
                PatternPointCm(0.0, sleeveBottomY - 2.0)
            ),
            label = PatternLabel("آستین پایه", cutQuantity = 2)
        )

        return TailorPatternDocument(
            id = "$garmentId-$DESIGN_VERSION-r$revision",
            garmentId = garmentId,
            designVersion = DESIGN_VERSION,
            revision = revision,
            pieces = listOf(
                bodice("front", "نیم‌تنه جلو", true),
                bodice("back", "نیم‌تنه پشت", false),
                sleeve
            )
        ).also { document ->
            val errors = document.validate()
            require(errors.isEmpty()) { errors.joinToString("؛ ") }
        }
    }

    val SUPPORTED_GARMENT_IDS = setOf("w_blouse", "w_shirt", "w_tunic")
}
