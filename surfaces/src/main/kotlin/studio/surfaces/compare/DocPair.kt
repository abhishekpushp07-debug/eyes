package studio.surfaces.compare

internal data class DetailRow(
    val field: String,
    val left: String?,
    val right: String?,
)

/** Align by declared field name, preserving each template's original values and declaration order. */
internal fun pairedDetails(
    left: Map<String, String>,
    right: Map<String, String>,
): List<DetailRow> = (left.keys + right.keys).map { DetailRow(it, left[it], right[it]) }

internal data class LinkedScroll(
    val firstLine: Int,
    val fraction: Float,
) {
    fun offset(lineHeight: Float): Float = (firstLine + fraction) * lineHeight
}
