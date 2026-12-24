package studio.apps.chat.timeline

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier

private const val VIEWPORT = 1f
private const val BOTTOM = 0

/** The host keys this state by conversation. Restoration is always by row key and offset. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun <R> rememberTimelineState(
    rows: Timeline<R>,
    anchor: TimelineAnchor?,
): LazyListState =
    remember {
        val initial = rows.restore(anchor)
        LazyListState(initial.index, initial.offsetPx)
    }

@Composable
internal fun saveTimelineAnchor(
    state: LazyListState,
    save: (TimelineAnchor?) -> Unit,
) {
    val callback = rememberUpdatedState(save)
    LaunchedEffect(state) {
        snapshotFlow {
            val offset = state.firstVisibleItemScrollOffset
            val index = state.firstVisibleItemIndex
            val first = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            val key = first?.key as? Long
            if (key == null || (index == BOTTOM && offset == BOTTOM)) null else TimelineAnchor(key, offset)
        }.collect { callback.value(it) }
    }
}

private class AppendState(
    var count: Int,
)

private fun <R> LazyListState.holdAnchor(
    rows: Timeline<R>,
    followBottom: Boolean,
) {
    if (isScrollInProgress) return
    if (followBottom && !canScrollBackward) {
        requestScrollToItem(BOTTOM)
        return
    }
    val before = layoutInfo
    val old = before.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex } ?: return
    val shifted = old.index + rows.size - before.totalItemsCount
    if (shifted in BOTTOM until rows.size && rows.key(shifted) == old.key) {
        requestScrollToItem(shifted, firstVisibleItemScrollOffset)
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun <R> conversationTimeline(
    rows: Timeline<R>,
    state: LazyListState,
    modifier: Modifier = Modifier,
    followBottom: Boolean = true,
    content: @Composable (R) -> Unit,
) {
    val appended = remember(state) { AppendState(rows.size) }
    SideEffect {
        if (rows.size > appended.count) state.holdAnchor(rows, followBottom)
        appended.count = rows.size
    }
    val window = remember { LazyLayoutCacheWindow(aheadFraction = VIEWPORT, behindFraction = VIEWPORT) }
    LazyColumn(modifier = modifier.fillMaxSize(), state = state, reverseLayout = true, cacheWindow = window) {
        items(rows.size, key = rows::key, contentType = rows::kind) { index ->
            content(rows[index])
        }
    }
}
