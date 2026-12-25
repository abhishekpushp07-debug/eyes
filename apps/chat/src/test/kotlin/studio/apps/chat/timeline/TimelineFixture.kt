package studio.apps.chat.timeline

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private const val START = 0

internal fun Timeline<*>.anchor(position: TimelinePosition): TimelineAnchor? {
    if (position.index !in START until size) return null
    return TimelineAnchor.fromViewport(key(position.index), position.index, position.offsetPx)
}

internal fun Timeline<*>.restore(anchor: TimelineAnchor?): TimelinePosition =
    anchor?.let { resolve(it) } ?: TimelinePosition(START, START)

/** A fixed starting viewport for tests without a title session. */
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
