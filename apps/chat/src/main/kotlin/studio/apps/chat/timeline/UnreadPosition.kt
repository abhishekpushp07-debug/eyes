package studio.apps.chat.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState

private const val START = 0
private const val THIRDS = 3

/** A reversed column measures from the bottom. Position the top of the divider one third down. */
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
        val initial = state.placedLayout()
        val index = current.value.indexOf(first) ?: return@LaunchedEffect
        val visible = initial.visibleItemsInfo.firstOrNull { it.key == first }
        if (visible != null && visible.offset + visible.size <= initial.viewportEndOffset) return@LaunchedEffect
        if (visible == null) state.scrollToItem(index)
        val layout = state.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == first } ?: return@LaunchedEffect
        val height = layout.viewportSize.height
        state.scrollToItem(item.index, item.size - (height - height / THIRDS))
    }
}
