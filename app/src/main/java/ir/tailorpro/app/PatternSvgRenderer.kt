package ir.tailorpro.app

import java.util.Locale

/**
 * Creates a self-contained SVG preview from TailorPro Pattern IR.
 * Coordinates and physical dimensions are expressed in centimetres.
 * Pieces are laid out side-by-side for a legible preview. This renderer does not
 * perform nesting, seam-allowance offsets, or tiled full-scale printing.
 */
object PatternSvgRenderer {
    private data class PieceLayout(
        val piece: PatternPieceGeometry,
        val minX: Double,
        val minY: Double,
        val width: Double,
        val height: Double,
        val translateX: Double,
        val translateY: Double
    )

    fun render(
        document: TailorPatternDocument,
        marginCm: Double = DEFAULT_MARGIN_CM
    ): String {
        require(marginCm.isFinite() && marginCm >= 0.0) {
            "marginCm must be finite and non-negative"
        }
        val errors = document.validate()
        require(errors.isEmpty()) { "Cannot render invalid pattern: ${errors.joinToString("؛ ")}" }

        val rawBounds = document.pieces.map { piece ->
            piece to (PatternGeometryMetrics.pieceBoundsCm(piece)
                ?: throw IllegalArgumentException("Pattern piece ${piece.id} has no drawable bounds"))
        }
        require(rawBounds.isNotEmpty()) { "Pattern has no drawable geometry" }

        var cursorX = 0.0
        val layouts = rawBounds.map { (piece, bounds) ->
            val pieceWidth = bounds.maxX - bounds.minX
            val pieceHeight = bounds.maxY - bounds.minY
            require(pieceWidth > 0.0 && pieceHeight > 0.0) {
                "Pattern piece ${piece.id} has zero dimensions"
            }
            PieceLayout(
                piece = piece,
                minX = bounds.minX,
                minY = bounds.minY,
                width = pieceWidth,
                height = pieceHeight,
                translateX = marginCm + cursorX - bounds.minX,
                translateY = marginCm - bounds.minY
            ).also {
                cursorX += pieceWidth + PIECE_GAP_CM
            }
        }
        val width = cursorX - PIECE_GAP_CM + marginCm * 2.0
        val height = layouts.maxOf { it.height } + marginCm * 2.0
        require(width > 0.0 && height > 0.0) { "Pattern drawing has zero dimensions" }

        return buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" version="1.1" """)
            append("""width="${format(width)}cm" height="${format(height)}cm" """)
            append("""viewBox="0 0 ${format(width)} ${format(height)}">""")
            append("<title>${xml(document.garmentId)} - ${xml(document.id)}</title>")
            append("""<metadata>TailorPro pattern ${xml(document.designVersion)} revision ${document.revision}; units=cm</metadata>""")
            append("""<g fill="none" stroke="#111" stroke-width="0.035" stroke-linejoin="round">""")

            layouts.forEach { layout ->
                val piece = layout.piece
                append(
                    """<g data-piece-layout="${xml(piece.id)}" transform="translate(${format(layout.translateX)} ${format(layout.translateY)})">"""
                )
                piece.edges.forEach { edge ->
                    append("<path data-piece=\"${xml(piece.id)}\" data-edge=\"${xml(edge.id)}\" d=\"")
                    edge.segments.forEachIndexed { index, segment ->
                        if (index == 0) append("M ${point(segment.start)} ")
                        when (segment) {
                            is PatternSegment.Line -> append("L ${point(segment.end)} ")
                            is PatternSegment.CubicBezier -> append(
                                "C ${point(segment.control1)} ${point(segment.control2)} ${point(segment.end)} "
                            )
                        }
                    }
                    append("\"/>")
                }

                piece.internalLines.forEach { line ->
                    append("<polyline data-internal-line=\"${xml(line.id)}\" points=\"")
                    append(line.points.joinToString(" ") { point(it) })
                    append("\" stroke-dasharray=\"0.2 0.1\"/>")
                }
                piece.internalPaths.forEach { path ->
                    append("<path data-internal-path=\\\"${xml(path.id)}\\\" d=\\\"")
                    path.segments.forEachIndexed { index, segment ->
                        if (index == 0) append("M ${point(segment.start)} ")
                        when (segment) {
                            is PatternSegment.Line -> append("L ${point(segment.end)} ")
                            is PatternSegment.CubicBezier -> append(
                                "C ${point(segment.control1)} ${point(segment.control2)} ${point(segment.end)} "
                            )
                        }
                    }
                    append("\\\" stroke-dasharray=\\\"0.15 0.1\\\"/>")
                }
                piece.darts.forEach { dart ->
                    append(
                        """<path data-dart="${xml(dart.id)}" d="M ${point(dart.legStart)} L ${point(dart.apex)} L ${point(dart.legEnd)}" stroke-dasharray="0.2 0.1"/>"""
                    )
                }
                piece.grainline?.let { grain ->
                    append(
                        """<path data-grainline="${xml(piece.id)}" d="M ${point(grain.start)} L ${point(grain.end)}" stroke-dasharray="0.4 0.1"/>"""
                    )
                }
                piece.notches.forEach { notch ->
                    val edge = piece.edges.first { it.id == notch.edgeId }
                    val located = PatternCurveSampler.sampleAtArcLengthOffset(
                        edge,
                        notch.offsetCm,
                        absoluteToleranceCm = NOTCH_ARC_LENGTH_TOLERANCE_CM
                    )
                    require(located.converged) {
                        "Cannot place notch ${notch.id}: edge arc-length sampling did not converge"
                    }
                    val half = NOTCH_LENGTH_CM / 2.0
                    val nx = -located.tangentY * half
                    val ny = located.tangentX * half
                    val start = PatternPointCm(located.point.x - nx, located.point.y - ny)
                    val end = PatternPointCm(located.point.x + nx, located.point.y + ny)
                    append("<path data-notch=\"${xml(notch.id)}\" data-notch-edge=\"${xml(notch.edgeId)}\" d=\"M ${point(start)} L ${point(end)}\"/>")
                }
                append(
                    """<text x="${format(layout.minX + 0.2)}" y="${format(layout.minY + 0.5)}" font-size="0.35" fill="#111" stroke="none">${xml(piece.label.text)}</text>"""
                )
                append("</g>")
            }
            append("</g></svg>")
        }
    }

    private fun point(point: PatternPointCm): String = "${format(point.x)} ${format(point.y)}"

    private fun format(value: Double): String = String.format(Locale.US, "%.3f", value)

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    const val DEFAULT_MARGIN_CM = 1.0
    const val PIECE_GAP_CM = 3.0
    const val NOTCH_LENGTH_CM = 0.6
    const val NOTCH_ARC_LENGTH_TOLERANCE_CM = 1e-6
}
