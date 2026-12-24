package studio.apps.chat.timeline

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.drop
import studio.ui.kit.components.Pill
import studio.ui.kit.components.StudioLazyColumn

private const val BOTTOM = 0
private const val INITIAL_POSITION = 1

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
    save: (TimelineAnchor?, Int) -> Unit,
) {
    val callback = rememberUpdatedState(save)
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.drop(INITIAL_POSITION).collect { moving ->
            if (!moving) state.reportAnchor(callback.value)
        }
    }
}

private fun LazyListState.reportAnchor(save: (TimelineAnchor?, Int) -> Unit) {
    val index = firstVisibleItemIndex
    val offset = firstVisibleItemScrollOffset
    val row = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val key = row.key as? Long ?: return
    if (key !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return
    val anchor = if (index == BOTTOM && offset == BOTTOM) null else TimelineAnchor(key, offset)
    save(anchor, row.size)
}

private class AppendState(
    var count: Int,
)

private fun <R> LazyListState.holdAnchor(
    rows: Timeline<R>,
    followBottom: Boolean,
    previousCount: Int,
) {
    if (isScrollInProgress) return
    if (followBottom && !canScrollBackward) {
        requestScrollToItem(BOTTOM)
        return
    }
    val before = layoutInfo
    val old = before.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex } ?: return
    val shifted = old.index + rows.size - previousCount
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
        if (rows.size > appended.count) state.holdAnchor(rows, followBottom, appended.count)
        appended.count = rows.size
    }
    val observe = if (TimelineBuild.COUNTERS) LocalTimelineObservation.current else null
    state.StudioLazyColumn(reverseLayout = true, modifier = modifier.fillMaxSize()) {
        items(rows.size, key = rows::key, contentType = rows::kind) { index ->
            val item = rows[index]
            if (observe == null) content(item) else observe(rows.key(index)) { content(item) }
        }
        // A count is not a message. Its string key cannot enter read tracking or jumps.
        rows.earlier?.let { label ->
            item(key = "earlier", contentType = RowKind.PILL) { Pill(label) }
        }
    }
}
