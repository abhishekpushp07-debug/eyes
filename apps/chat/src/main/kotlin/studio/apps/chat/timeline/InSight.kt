package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import studio.engine.world.Item

private const val NEWEST = 0

/** He sees where the newest message ends, whatever other rows stand under it. [cut] pixels are hidden at the foot. */
internal fun LazyListLayoutInfo.showsNewest(
    rows: Timeline<Item?>,
    cut: Int,
): Boolean {
    val newest = (NEWEST until rows.size).firstOrNull { rows[it].isMessage() }?.let(rows::key) ?: return false
    return visibleItemsInfo.any { it.key == newest && it.offset >= viewportStartOffset + cut }
}

/** Everything from the message [first] on stands before his eyes at once. */
internal fun LazyListLayoutInfo.showsAll(
    rows: Timeline<Item?>,
    first: Long,
    cut: Int,
): Boolean =
    showsNewest(rows, cut) &&
        visibleItemsInfo.any { it.key == first && it.offset + it.size <= viewportEndOffset }

private fun Item?.isMessage() = this is Item.Bubble || this is Item.Deleted
