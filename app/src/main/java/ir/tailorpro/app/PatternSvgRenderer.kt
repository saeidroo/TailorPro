package ir.tailorpro.app

import java.util.Locale

/**
 * Creates a self-contained SVG preview from TailorPro Pattern IR.
 * Coordinates and physical dimensions are expressed in millimetres.
 * This renderer does not perform nesting, seam-allowance offsets, or print tiling.
 */
object PatternSvgRenderer {
    fun render(
        document: TailorPatternDocument,
        marginMm: Double = DEFAULT_MARGIN_MM
    ): String {
        require(marginMm.isFinite() && marginMm >= 0.0) {
            "marginMm must be finite and non-negative"
        }
        val errors = document.validate()
        require(errors.isEmpty()) { "Cannot render invalid pattern: ${errors.joinToString("؛ ")}" }

        val bounds = document.pieces.mapNotNull { PatternGeometryMetrics.pieceBoundsMm(it) }
        require(bounds.isNotEmpty()) { "Pattern has no drawable geometry" }

        val minX = bounds.minOf { it.minX } - marginMm
        val minY = bounds.minOf { it.minY } - marginMm
        val maxX = bounds.maxOf { it.maxX } + marginMm
        val maxY = bounds.maxOf { it.maxY } + marginMm
        val width = maxX - minX
        val height = maxY - minY
        require(width > 0.0 && height > 0.0) { "Pattern drawing has zero dimensions" }

        return buildString {
            append("""<svg xmlns="http://www.w3.org/2000/svg" version="1.1" """)
            append("""width="${format(width)}mm" height="${format(height)}mm" """)
            append("""viewBox="${format(minX)} ${format(minY)} ${format(width)} ${format(height)}">""")
            append("<title>${xml(document.garmentId)} - ${xml(document.id)}</title>")
            append("""<metadata>TailorPro pattern ${xml(document.designVersion)} revision ${document.revision}; units=mm</metadata>""")
            append("""<g fill="none" stroke="#111" stroke-width="0.35" stroke-linejoin="round">""")

            document.pieces.forEach { piece ->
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
                    append(""""/>""")
                }

                piece.internalLines.forEach { line ->
                    append("<polyline data-internal-line=\\\"${xml(line.id)}\\\" points=\\\"")
                    append(line.points.joinToString(" ") { point(it) })
                    append("\\\" stroke-dasharray=\\\"2 1\\\"/>")
                }
                piece.darts.forEach { dart ->
                    append("""<path data-dart="${xml(dart.id)}" d="M ${point(dart.legStart)} L ${point(dart.apex)} L ${point(dart.legEnd)}" stroke-dasharray="2 1"/>""")
                }
                piece.grainline?.let { grain ->
                    append("""<path data-grainline="${xml(piece.id)}" d="M ${point(grain.start)} L ${point(grain.end)}" stroke-dasharray="4 1"/>""")
                }
                val pieceBounds = PatternGeometryMetrics.pieceBoundsMm(piece)
                if (pieceBounds != null) {
                    append(
                        """<text x="${format(pieceBounds.minX + 2.0)}" y="${format(pieceBounds.minY + 5.0)}" """ +
                            """font-size="3.5" fill="#111" stroke="none">${xml(piece.label.text)}</text>"""
                    )
                }
            }
            append("</g></svg>")
        }
    }

    private fun point(point: PatternPointMm): String = "${format(point.x)} ${format(point.y)}"

    private fun format(value: Double): String = String.format(Locale.US, "%.3f", value)

    private fun xml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    const val DEFAULT_MARGIN_MM = 10.0
}
