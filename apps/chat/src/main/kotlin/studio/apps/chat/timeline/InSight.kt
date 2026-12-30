package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import studio.engine.world.Item
import studio.kernel.ContactId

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

/** What of the new ones he has not seen yet: those that end below the last row whose end he sees. None is null. */
internal fun LazyListLayoutInfo.unseen(
    rows: Timeline<Item?>,
    unread: NewRows,
    cut: Int,
    player: ContactId?,
): NewRows? {
    val ended = visibleItemsInfo.filter { it.offset >= viewportStartOffset + cut }
    val seen = ended.mapNotNull { it.key as? Long }.maxOrNull()?.takeIf { it >= unread.first } ?: return unread
    val below = (NEWEST until rows.size).takeWhile { rows[it] == null || rows.key(it) > seen }
    val new = below.filter { index -> (rows[index] as? Item.Bubble)?.let { it.from != player } == true }
    return new.lastOrNull()?.let { NewRows(rows.key(it), new.size) }
}

private fun Item?.isMessage() = this is Item.Bubble || this is Item.Deleted
