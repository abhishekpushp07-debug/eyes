package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import studio.apps.chat.ChatStrings
import studio.apps.chat.gesture.LocalSwipeRows
import studio.apps.chat.gesture.SwipeRows
import studio.apps.chat.thread.LocalSign
import studio.apps.chat.thread.belowTheHeader
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.shell.threadNoticeInset

private const val BOTTOM = 0
private const val INITIAL_POSITION = 1

@Composable
internal fun saveTimelineAnchor(
    state: LazyListState,
    save: () -> Unit,
) {
    val callback = rememberUpdatedState(save)
    DisposableEffect(state) {
        onDispose { callback.value() }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.drop(INITIAL_POSITION).collect { moving ->
            if (!moving) callback.value()
        }
    }
}

private class AppendState(
    var count: Int,
)

private fun <R> LazyListState.holdAnchor(
    rows: Timeline<R>,
    followBottom: Boolean,
    previousCount: Int,
    outerGap: Int,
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
        // A same-sender continuation removes the old tail's extra padding. Anchor its text, not that padding.
        val joined = old.index == BOTTOM && rows.continuesRun(shifted)
        val offset = if (joined) firstVisibleItemScrollOffset - outerGap else firstVisibleItemScrollOffset
        requestScrollToItem(shifted, offset)
    }
}

private fun Timeline<*>.continuesRun(index: Int): Boolean {
    if (index >= size) return false
    val item = this[index] as? Item.Bubble ?: return false
    return item.from == (this[index.dec()] as? Item.Bubble)?.from
}

@Composable
internal fun <R> conversationTimeline(
    rows: Timeline<R>,
    state: LazyListState,
    modifier: Modifier = Modifier,
    followBottom: Boolean = true,
    content: @Composable (R) -> Unit,
) {
    timelineRows(rows, state, modifier, RowAlignment(followBottom)) { index ->
        val item = rows[index]
        observeTimelineRow(rows.key(index)) { content(item) }
    }
}

@Composable
internal fun observeTimelineRow(
    key: Long,
    content: @Composable () -> Unit,
) {
    val observe = if (TimelineBuild.COUNTERS) LocalTimelineObservation.current?.observe else null
    if (observe == null) content() else observe(key, content)
}

internal data class RowAlignment(
    val followBottom: Boolean,
    val outerGap: Int = BOTTOM,
)

@Composable
internal fun FollowLatest.rowAlignment(covered: Boolean): RowAlignment {
    val gap = with(LocalDensity.current) { Studio.dimens.space8.roundToPx() }
    return RowAlignment(!covered && followBottom, gap)
}

@Composable
internal fun rememberFollowLatest(
    state: LazyListState,
    rows: Timeline<Item?>,
    player: ContactId,
    covered: Boolean = false,
    unread: NewRows? = null,
): FollowLatest {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val reduced = Studio.reduceMotion
    val notice = threadNoticeInset()
    val sign = LocalSign.current
    val noticeInset = remember(notice, sign) { derivedStateOf { (notice?.value ?: BOTTOM) + (sign?.height ?: BOTTOM) } }
    val follow =
        remember(state, density, reduced, unread, noticeInset) {
            FollowLatest(state, scope, density, reduced, FollowLatest.Opening(rows, unread, noticeInset))
        }
    bindEarlierAccess(follow)
    SideEffect { follow.published(rows, player, covered) }
    LaunchedEffect(follow) {
        if (unread != null) state.placedLayout()
        launch { follow.countDown() }
        snapshotFlow { follow.end }.collect { layout -> if (layout != null) follow.reachedEnd(layout) }
    }
    return follow
}

/** Project only the visible slots. The reverse index changes on append, the item's source index does not. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun timelineRows(
    rows: Timeline<*>,
    state: LazyListState,
    modifier: Modifier,
    alignment: RowAlignment,
    content: @Composable (Int) -> Unit,
) {
    val (followBottom, outerGap) = alignment
    val appended = remember(state) { AppendState(rows.size) }
    SideEffect {
        if (rows.size > appended.count) state.holdAnchor(rows, followBottom, appended.count, outerGap)
        appended.count = rows.size
    }
    val animate = outerGap > BOTTOM && !Studio.reduceMotion
    state.StudioLazyColumn(reverseLayout = true, modifier = modifier.fillMaxSize()) {
        items(rows.size, key = rows::key, contentType = rows::kind) { index ->
            val start =
                remember(rows.key(index), animate) {
                    if (animate) state.shortEntry(rows, index, outerGap) else null
                }
            if (start == null) content(index) else growingSlot(start) { content(index) }
        }
        // A count is not a message. Its string key cannot enter read tracking or jumps.
        rows.earlier?.let { label ->
            item(key = "earlier", contentType = RowKind.PILL) { Pill(label) }
        }
    }
}

/** [timelineRows] whose bubbles can get other words, and another height, while they stand there. */
@Composable
internal fun wordedRows(
    rows: Timeline<*>,
    state: LazyListState,
    modifier: Modifier,
    alignment: RowAlignment,
    content: @Composable (Int) -> Unit,
) {
    val now = rememberUpdatedState(rows)
    val held = state.interactionSource.collectIsDraggedAsState()
    val growth = remember(state) { RowGrowth(state, now::value, held::value) }
    CompositionLocalProvider(LocalRowGrowth provides growth) { timelineRows(rows, state, modifier, alignment, content) }
}

/** A reverse list with spare room cannot scroll. Let only the new slot consume that room gradually. */
private fun LazyListState.shortEntry(
    rows: Timeline<*>,
    index: Int,
    gap: Int,
): Int? {
    val before = layoutInfo.totalItemsCount
    val count = if (rows.earlier == null) rows.size else rows.size.inc()
    if (before == BOTTOM || index >= count - before || canScrollForward || canScrollBackward) return null
    val joinsOldTail = index.inc() == count - before && rows.continuesRun(index.inc())
    return if (joinsOldTail) gap else BOTTOM
}

@Composable
private fun growingSlot(
    start: Int,
    content: @Composable () -> Unit,
) {
    val amount = remember { Animatable(START) }
    LaunchedEffect(amount) { amount.animateTo(FINISH, MotionTokens.returning()) }
    val rise =
        Modifier.clipToBounds().layout { measurable, constraints ->
            val child = measurable.measure(constraints)
            val height = constraints.constrainHeight(lerp(start, child.height, amount.value))
            layout(child.width, height) { child.place(BOTTOM, height - child.height) }
        }
    Box(rise) { content() }
}

private const val START = 0f
private const val FINISH = 1f

private const val CHIP = 1

@Stable
internal class HistoryArea(
    private val content: Modifier,
    private val space: Modifier,
    val covered: Boolean,
    val clear: Boolean,
) {
    // The chip takes its measured height before the alert tests for 48 dp of remaining history. If the rows then show
    // that there is nothing to look for, they stand at the foot and the chip is not drawn, not even for one frame.
    @Composable
    fun history(
        follow: FollowLatest,
        words: ChatStrings,
        kind: ThreadKind,
        viewport: Modifier,
        rows: @Composable () -> Unit,
    ) {
        Layout({
            Box(space, propagateMinConstraints = true) {
                belowTheHeader(words.header.sign.where, kind) {
                    Box(viewport) {
                        CompositionLocalProvider(LocalSwipeRows provides remember { SwipeRows() }, content = rows)
                    }
                }
            }
            if (!covered) follow.chip(words, Modifier)
        }, content) { parts, room ->
            val chip = parts.getOrNull(CHIP)?.measure(room.copy(minWidth = BOTTOM, minHeight = BOTTOM))
            val foot = chip?.height ?: BOTTOM
            val height = (room.maxHeight - foot).coerceAtLeast(BOTTOM)
            val list = parts.first().measure(Constraints.fixed(room.maxWidth, height))
            layout(room.maxWidth, room.maxHeight) {
                if (follow.nothingHidden) {
                    list.place(BOTTOM, foot)
                } else {
                    list.place(BOTTOM, BOTTOM)
                    chip?.run { place(CenterHorizontally.align(width, room.maxWidth, layoutDirection), list.height) }
                }
            }
        }
    }
}
