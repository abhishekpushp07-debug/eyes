package studio.apps.chat.timeline

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.apps.chat.ChatStrings
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.live.arrivalDistance
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.ui.kit.Studio
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.shell.threadNoticeInset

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
    initial: Opening,
) {
    class Opening(
        val rows: Timeline<Item?>,
        val unread: NewRows?,
        val noticeInset: State<Int>?,
    )

    val edges = EdgeViewport()
    private val motion = AutoScroll(initial.unread)
    private var rows = initial.rows
    private var pending by mutableStateOf(initial.unread)
    private var holding by mutableStateOf(false)
    private val noticeInset = initial.noticeInset
    private val topGap get() = noticeInset?.value ?: AT_BOTTOM
    private var heldHeight by mutableStateOf<Int?>(null)
    private var clipped = AT_BOTTOM
    private var awaitingReturn = false
    private var measuredKey: Any? = null
    private var measuredOffsets = IntArray(AT_BOTTOM)
    private var spring by mutableStateOf<Job?>(null)
    private var obscured = false
    private val reveal = HistoryReveal()

    // An append can change the first visible key before the spring reaches it. Keep the viewport steady.
    private val far by derivedStateOf { spring == null && distancePx() / density > FOLLOW_LATEST_DP }

    // With motion, retain the existing key until the appended rows have their first layout.
    val followBottom get() = reduced && !holding && pending == null

    fun earlierSlice(
        thread: ThreadId,
        anchors: EvidenceAnchors,
        access: EarlierAccess,
    ): EarlierSlice? {
        if (holding || obscured || spring != null || list.isScrollInProgress || !list.canScrollForward) return null
        return edges.viewport?.let { list.earlierSlice(rows, thread, anchors, CHAT_TARGET_DP * density, it, access) }
    }

    fun reveal(request: HistoryRequest) = reveal.request(request, pending == null && !far, distancePx(), density)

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
        arrivalDistance(covered, awaitingReturn) {
            if (spring?.isActive == true) NO_DISTANCE else distancePx() / density
        }

    fun published(
        next: Timeline<Item?>,
        player: ContactId,
        covered: Boolean,
    ) {
        reveal.cancelIf(covered || rows !== next)
        updateCoverage(covered)
        if (rows === next) return
        val before = rows
        val distance = followDistance(covered)
        rows = next
        val count = next.messageCount() - before.messageCount()
        val typing = next.hasTyping()
        var request = revealMessages(count, player, distance, typing)
        if (typing && !before.hasTyping() && request == ScrollRequest.Stay) {
            request = motion.reveal(next.key(AT_BOTTOM), ArrivalKind.TYPING, distance)
        }
        if (count > AT_BOTTOM && request == ScrollRequest.Stay && !holding && distance == NO_DISTANCE) {
            // A visible event or pin also belongs at the bottom, but never adds to the unread count.
            request = ScrollRequest.SpringToBottom
        }
        issue(request, covered)
    }

    private fun updateCoverage(covered: Boolean) {
        val returned = obscured && !covered
        obscured = covered
        if (covered) spring?.cancel()
        if (returned && !list.canScrollBackward) {
            // Every message fits on the screen. A button to the new ones would only lie over the last.
            awaitingReturn = false
            reachedBottom(list.layoutInfo)
        }
    }

    private fun revealMessages(
        count: Int,
        player: ContactId,
        distance: Float,
        typing: Boolean,
    ): ScrollRequest {
        var request: ScrollRequest = ScrollRequest.Stay
        for (i in count.dec() downTo AT_BOTTOM) {
            val item = rows[if (typing) i.inc() else i] as? Item.Bubble ?: continue
            val kind = if (item.from == player) ArrivalKind.SENT else ArrivalKind.INCOMING
            request = motion.reveal(item.seq.toLong(), kind, distance)
        }
        return request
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
        spring?.cancel()
        if (request != ScrollRequest.SpringToBottom || reduced) {
            scope.launch { list.applyScroll(request, { rows }, reduced) }
            return
        }
        val job =
            scope.launch {
                withFrameNanos { }
                if (!holding && !obscured) list.applyScroll(request, { rows }, reduced)
            }
        spring = job
        job.invokeOnCompletion { if (spring === job) spring = null }
    }

    /** Watch without consuming any input. The lazy list owns scrolling and the row owns the click. */
    fun watch(): Modifier {
        val held = heldHeight ?: return pointer
        // A notice takes space at the top. Only growth below the reverse list should
        // clip the held page, even before the new unread chip has been composed.
        return pointer.clipToBounds().layout { measurable, constraints ->
            val height = maxOf(held - topGap, constraints.maxHeight)
            clipped = height - constraints.maxHeight
            val child = measurable.measure(constraints.copy(maxHeight = height))
            layout(child.width, constraints.maxHeight) { child.place(AT_BOTTOM, AT_BOTTOM) }
        }
    }

    private val pointer =
        Modifier.pointerInput(this) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val interrupted = spring?.isActive == true
                if (heldHeight == null && pending == null && !far) {
                    heldHeight = list.layoutInfo.viewportSize.height + topGap
                }
                spring?.cancel()
                var dragged = false
                holding = true
                motion.touchDown()
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (list.isScrollInProgress) dragged = true
                    } while (event.changes.any { it.pressed })
                } finally {
                    holding = false
                    val request = motion.release(followDistance(obscured))
                    val resume = interrupted && !dragged && !obscured && pending == null
                    issue(if (resume) ScrollRequest.SpringToBottom else request, obscured)
                    releaseViewport()
                }
            }
        }

    // Let a fling finish, then keep the same visible pixels when the footer takes its permanent place.
    private fun releaseViewport() {
        if (clipped == AT_BOTTOM) {
            heldHeight = null
            return
        }
        scope.launch {
            snapshotFlow { list.isScrollInProgress || spring != null }.first { !it }
            if (holding || heldHeight == null) return@launch
            if (list.canScrollBackward && (pending != null || far)) {
                list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset + clipped)
            }
            clipped = AT_BOTTOM
            heldHeight = null
        }
    }

    @Composable
    fun chip(
        words: ChatStrings,
        modifier: Modifier,
    ) {
        val count = pending?.count
        val keepFooter = holding && heldHeight == null
        if (count == null && !far && !keepFooter && !reveal.measuring) return
        val label = if (count == null) words.latest else words.divider(count)
        val style = PillStyle(Studio.colors.surface3, Studio.type.label.copy(color = Studio.colors.accent))
        newMessagesChip(DOWN + label, style, ::tapChip, reveal.measure(modifier))
    }

    private fun tapChip() {
        awaitingReturn = false
        if (!list.canScrollBackward) {
            reachedBottom(list.layoutInfo)
        } else {
            issue(motion.tapChip())
        }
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
    unread: NewRows? = null,
): FollowLatest {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val reduced = Studio.reduceMotion
    val noticeInset = threadNoticeInset()
    val follow =
        remember(state, density, reduced, unread, noticeInset) {
            FollowLatest(state, scope, density, reduced, FollowLatest.Opening(rows, unread, noticeInset))
        }
    bindEarlierAccess(follow)
    SideEffect { follow.published(rows, player, covered) }
    LaunchedEffect(follow) {
        if (unread != null) state.placedLayout()
        snapshotFlow { if (state.canScrollBackward) null else state.layoutInfo }.collect { layout ->
            if (layout != null) follow.reachedBottom(layout)
        }
    }
    return follow
}
