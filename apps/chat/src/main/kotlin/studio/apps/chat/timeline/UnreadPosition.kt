package studio.apps.chat.timeline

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

/** A reversed column measures from the bottom. Position the first unread row one third down. */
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
    scrollToItem(item.index, item.size - (height - height / THIRDS))
}
