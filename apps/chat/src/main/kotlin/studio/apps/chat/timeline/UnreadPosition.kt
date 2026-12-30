package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState

private const val START = 0
private const val THIRDS = 3

@Composable
internal fun <R> openAtUnread(
    first: Long?,
    rows: Timeline<R>,
    state: LazyListState,
) {
    if (first == null) return
    val current = rememberUpdatedState(rows)
    LaunchedEffect(first, state) {
        if (rows.indexOf(first) == null) return@LaunchedEffect
        state.positionUnread(first, { current.value }, keepVisible = true)
    }
}

/** A reversed column measures from the bottom. Position the first unread row one third down, or go on in it. */
internal suspend fun LazyListState.positionUnread(
    first: Long,
    rows: () -> Timeline<*>,
    keepVisible: Boolean = false,
) {
    val initial = placedLayout()
    val index = rows().indexOf(first) ?: return
    val visible = initial.visibleItemsInfo.firstOrNull { it.key == first }
    if (keepVisible && visible != null && visible.offset + visible.size <= initial.viewportEndOffset) return
    if (visible == null) scrollToItem(index)
    val layout = layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull { it.key == first } ?: return
    val height = layout.viewportSize.height
    val below = if (keepVisible || visible == null) START else -visible.offset
    scrollToItem(item.index, item.next(below, height - height / THIRDS))
}

/**
 * Its first line stands a [page] above the edge. If it stands there already, or higher, and the row still has lines
 * [below] the edge, it is taller than the room: the next page of it comes, and a third stays to find the place by.
 */
private fun LazyListItemInfo.next(
    below: Int,
    page: Int,
): Int {
    val top = size - page
    return if (below in START.inc()..top) (below - page).coerceAtLeast(START) else top
}
