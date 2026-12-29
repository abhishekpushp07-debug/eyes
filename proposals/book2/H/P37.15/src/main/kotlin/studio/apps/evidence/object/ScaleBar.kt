package studio.apps.evidence.`object`

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.tan

/** Prepare on zoom or layout change. Draw one labelled line of this width below the frame or pair. */
internal data class ScaleBar(val metres: Double, val widthPx: Double, val label: String)

/** Length at the camera target plane, with side and eye distance in the same world units. */
internal fun projectedSpanPx(side: Double, distance: Double, verticalFovDegrees: Double, heightPx: Int): Double {
    if (!side.isFinite() || side <= 0 || !distance.isFinite() || distance <= 0 || heightPx <= 0 ||
        !verticalFovDegrees.isFinite() || verticalFovDegrees <= 0 || verticalFovDegrees >= 180) return 0.0
    val span = heightPx * (side / distance) / (2 * tan(Math.toRadians(verticalFovDegrees / 2)))
    return if (span.isFinite()) span else 0.0
}

/** Pass the projected longest side, before clipping, from the live or still camera. */
internal fun scaleBar(
    scale: Boolean?,
    longestMetres: Double,
    spanPx: Double,
    viewWidthPx: Int,
    formatLength: (metres: Double) -> String?,
): ScaleBar? {
    if (scale != true || viewWidthPx <= 0 || !longestMetres.isFinite() || longestMetres <= 0 ||
        !spanPx.isFinite() || spanPx <= 0) return null
    val pixelsPerMetre = spanPx / longestMetres
    val maxMetres = (viewWidthPx * 0.5) / pixelsPerMetre
    if (!maxMetres.isFinite() || maxMetres <= 0) return null
    // Consecutive steps differ by at most 2.5, so the largest fitting step covers at least one fifth.
    val decade = 10.0.pow(floor(log10(maxMetres)))
    val metres = when {
        5 * decade <= maxMetres -> 5 * decade
        2 * decade <= maxMetres -> 2 * decade
        decade <= maxMetres -> decade
        else -> decade / 2 // log10 rounded up at the next power of ten
    }
    val width = metres * pixelsPerMetre
    if (width !in viewWidthPx * 0.2 - 1e-6..viewWidthPx * 0.5 + 1e-6) return null
    val label = formatLength(metres)?.takeIf { it.isNotBlank() } ?: return null
    return ScaleBar(metres, width.coerceIn(viewWidthPx * 0.2, viewWidthPx * 0.5), label)
}
