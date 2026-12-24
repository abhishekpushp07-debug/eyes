package studio.surfaces.compare

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

@Immutable
internal data class DetailRow(
    val field: String,
    val left: String?,
    val right: String?,
)

/** Align by declared field name, preserving each template's original values and declaration order. */
internal fun pairedDetails(
    left: Map<String, String>,
    right: Map<String, String>,
): PersistentList<DetailRow> =
    (left.keys + right.keys).map { DetailRow(it, left[it], right[it]) }.toPersistentList()

internal data class LinkedScroll(
    val firstLine: Int,
    val fraction: Float,
) {
    fun offset(lineHeight: Float): Float = (firstLine + fraction) * lineHeight
}
