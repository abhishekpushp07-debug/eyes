package studio.surfaces.compare

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/** Align by declared field name, preserving each template's original values and declaration order. */
internal fun pairedDetails(
    left: Map<String, String>,
    right: Map<String, String>,
): PersistentList<DetailRow> = (left.keys + right.keys).map { DetailRow(it, left[it], right[it]) }.toPersistentList()
