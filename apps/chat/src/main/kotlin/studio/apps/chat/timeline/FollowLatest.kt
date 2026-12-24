package studio.apps.chat.timeline

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import studio.apps.chat.ChatStrings
import studio.apps.chat.live.arrivalDistance
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.ui.kit.Studio

private const val AT_BOTTOM = 0
private const val NO_DISTANCE = 0f
private const val DOWN = "↓ "

/** Keep only a cursor and chip. New rows never make this controller walk message history. */
@Stable
internal class FollowLatest(
    private val list: LazyListState,
    private val scope: CoroutineScope,
    private val density: Float,
    private val reduced: Boolean,
    initial: Timeline<Item?>,
) {
    private val motion = AutoScroll()
    private var rows = initial
    private var pending by mutableStateOf<NewRows?>(null)
    private var holding by mutableStateOf(false)
    private var awaitingReturn = false
    private var measuredKey: Any? = null
    private var measuredOffsets = IntArray(AT_BOTTOM)
    val followBottom get() = !holding && pending == null

    private fun distancePx(): Float {
        if (!list.canScrollBackward) return NO_DISTANCE
        val index = list.firstVisibleItemIndex
        val offset = list.firstVisibleItemScrollOffset.toFloat()
        if (index == AT_BOTTOM) return offset
        if (index !in measuredOffsets.indices || rows.size == AT_BOTTOM || measuredKey != rows.key(AT_BOTTOM)) {
            return Float.POSITIVE_INFINITY
        }
        return measuredOffsets[index] + offset
    }

    private fun followDistance(covered: Boolean): Float =
        arrivalDistance(covered, awaitingReturn) { distancePx() / density }

    fun published(
        next: Timeline<Item?>,
        player: ContactId,
        covered: Boolean,
    ) {
        if (rows === next) return
        val before = rows
        val distance = followDistance(covered)
        rows = next
        val count = next.messageCount() - before.messageCount()
        val typing = next.hasTyping()
        var request: ScrollRequest = ScrollRequest.Stay
        for (i in count.dec() downTo AT_BOTTOM) {
            val item = next[if (typing) i.inc() else i] as? Item.Bubble ?: continue
            val kind = if (item.from == player) ArrivalKind.SENT else ArrivalKind.INCOMING
            request = motion.reveal(item.seq.toLong(), kind, distance)
        }
        if (typing && !before.hasTyping() && request == ScrollRequest.Stay) {
            request = motion.reveal(next.key(AT_BOTTOM), ArrivalKind.TYPING, distance)
        }
        issue(request, covered)
    }

    /** Short messages can disappear entirely within the 120 dp follow range. Keep only measured offsets. */
    fun reachedBottom(layout: LazyListLayoutInfo) {
        val visible = layout.visibleItemsInfo
        measuredKey = visible.firstOrNull()?.key
        if (measuredOffsets.size != visible.size) measuredOffsets = IntArray(visible.size)
        visible.forEachIndexed { index, item -> measuredOffsets[index] = item.offset }
        // A short thread still fits beneath the overlay. It has not been read until the player returns.
        if (awaitingReturn && !list.isScrollInProgress) return
        awaitingReturn = false
        motion.reachedBottom()
        pending = null
    }

    private fun issue(
        request: ScrollRequest,
        covered: Boolean = false,
    ) {
        pending = motion.chip
        awaitingReturn = pending != null && (covered || awaitingReturn)
        if (request == ScrollRequest.Stay) return
        scope.launch {
            if (reduced && request == ScrollRequest.SpringToBottom) {
                list.scrollToItem(AT_BOTTOM)
            } else {
                list.applyScroll(request, rows, distancePx())
            }
        }
    }

    /** Watch without consuming any input. The lazy list owns scrolling and the row owns the click. */
    fun watch(): Modifier = pointer

    private val pointer =
        Modifier.pointerInput(this) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                holding = true
                motion.touchDown()
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                } finally {
                    holding = false
                    issue(motion.release(followDistance(covered = false)))
                }
            }
        }

    @Composable
    fun chip(
        words: ChatStrings,
        modifier: Modifier,
    ) {
        val count = pending?.count ?: return
        val style = PillStyle(Studio.colors.surface3, Studio.type.label.copy(color = Studio.colors.accent))
        newMessagesChip(DOWN + words.divider(count), style, { issue(motion.tapChip()) }, modifier)
    }
}

private fun Timeline<Item?>.hasTyping(): Boolean = size > AT_BOTTOM && this[AT_BOTTOM] == null

private fun Timeline<Item?>.messageCount(): Int = if (hasTyping()) size.dec() else size

@Composable
internal fun rememberFollowLatest(
    state: LazyListState,
    rows: Timeline<Item?>,
    player: ContactId,
    covered: Boolean = false,
): FollowLatest {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val reduced = Studio.reduceMotion
    val follow = remember(state, density, reduced) { FollowLatest(state, scope, density, reduced, rows) }
    SideEffect { follow.published(rows, player, covered) }
    LaunchedEffect(follow) {
        snapshotFlow { if (state.canScrollBackward) null else state.layoutInfo }.collect { layout ->
            if (layout != null) follow.reachedBottom(layout)
        }
    }
    return follow
}
