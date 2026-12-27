package studio.apps.chat.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import studio.apps.chat.composer.LocalArchivedConversation
import studio.apps.chat.composer.LocalFlight
import studio.apps.chat.earlierText
import studio.apps.chat.gesture.LocalSwipeRows
import studio.apps.chat.gesture.SwipeRows
import studio.apps.chat.gesture.expandedTouchBounds
import studio.apps.chat.rememberControlAction
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors

private const val ZERO = 0
private const val BOTH = 2
private const val DOWN = 90f

private data class EdgeButton(
    val item: Item.Bubble,
    val offset: IntOffset,
    val top: Boolean,
    val bounds: Rect,
    val reveal: EarlierSlice,
) {
    fun chevronRotation(direction: LayoutDirection): Float {
        val rtl = direction == LayoutDirection.Rtl
        return if (top == rtl) DOWN else -DOWN
    }
}

private class Edges(
    val list: LazyListState,
    val rows: Timeline<Item?>,
    val thread: ThreadId,
    val anchors: EvidenceAnchors,
    val target: Int,
    val access: EarlierAccess,
) {
    private fun bubble(row: LazyListItemInfo): Item.Bubble? {
        val item = if (row.index < rows.size) rows[row.index] as? Item.Bubble else null
        return item?.takeIf { it.seq >= ZERO && it.seq.toLong() == row.key && !it.meta.forwarded }
    }

    private fun clipped(
        source: LayoutCoordinates,
        top: Boolean,
    ): Rect? {
        val crop = source.visibleInRoot()
        if (crop.isEmpty) return null
        val y = source.positionInRoot().y
        val cut = if (top) crop.top > y else crop.bottom < y + source.size.height
        return crop.takeIf { cut }
    }

    fun current(
        button: EdgeButton,
        frame: LayoutCoordinates,
    ): Boolean = !list.isScrollInProgress && find(list.layoutInfo, frame, button.top) == button

    private fun find(
        info: LazyListLayoutInfo,
        frame: LayoutCoordinates,
        top: Boolean,
    ): EdgeButton? {
        val area = frame.edgeArea(info.viewportSize, target) ?: return null
        val slot = info.edgeSlot(area, top) ?: return null
        val item = bubble(slot) ?: return null
        val source = anchors.source(thread, item.seq) ?: return null
        val crop = clipped(source, top) ?: return null
        val child = access.clippedTranscript(source, crop, top, area.height)
        if (child == null && !item.needsReveal(crop.height, target.toFloat(), source.size.height, area.height)) {
            return null
        }
        val left = if (crop.center.x < frame.visibleInRoot().center.x) area.right - target else area.left
        val offset = IntOffset(left, if (top) area.top else area.bottom - target)
        val corner = frame.localToRoot(Offset(offset.x.toFloat(), offset.y.toFloat()))
        val button = Rect(corner, Size(target.toFloat(), target.toFloat()))
        if (!clear(info, button, offset.y)) return null
        val step = child?.distance ?: source.revealDistance(crop, area.height, top)
        val reveal =
            EarlierSlice(list, item.seq, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, step, child)
        return EdgeButton(item, offset, top, button, reveal)
    }

    fun buttons(
        info: LazyListLayoutInfo,
        frame: LayoutCoordinates,
    ): List<EdgeButton> {
        val upper = find(info, frame, true)
        val lower = find(info, frame, false)
        return listOfNotNull(upper, lower?.takeIf { upper == null || !upper.bounds.overlaps(it.bounds) })
    }

    // Include every adjacent row, even a short text row whose touch bounds exceed the paint.
    private fun clear(
        info: LazyListLayoutInfo,
        button: Rect,
        localTop: Int,
    ): Boolean {
        for (slot in info.visibleItemsInfo) {
            val bottom = info.viewportSize.height - slot.offset
            if (bottom + target / BOTH <= localTop || bottom - slot.size - target / BOTH >= localTop + target) continue
            val item = bubble(slot) ?: return false
            val bounds = anchors.source(thread, item.seq)?.expandedTouchBounds(button.size) ?: return false
            if (bounds.isEmpty || bounds.overlaps(button)) return false
        }
        return true
    }
}

private fun LazyListState.restingLayout() = if (isScrollInProgress) null else layoutInfo

// A viewport can move under a fixed clip, or the clip can move over a stationary viewport.
@Stable
internal class EdgeViewport {
    private var placement by mutableStateOf<Triple<LayoutCoordinates, Offset, Rect>?>(null)
    private val targets = mutableMapOf<EdgeButton, () -> Boolean>()
    val viewport: LayoutCoordinates? get() = placement?.first

    // The list keeps the complete drag stream. Only take an unconsumed tap in a clear gutter.
    val modifier =
        Modifier
            .onGloballyPositioned {
                placement = Triple(it, it.positionInRoot(), it.visibleInRoot())
            }.pointerInput(this) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val frame = viewport?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    if (down.isConsumed) return@awaitEachGesture
                    val button =
                        targets.keys.firstOrNull { frame.localToRoot(down.position) in it.bounds }
                            ?: return@awaitEachGesture
                    val press = targets[button] ?: return@awaitEachGesture
                    // Reserve this press even if reflow invalidates the button before release.
                    down.consume()
                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                    if ((up.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        return@awaitEachGesture
                    }
                    if (frame.isAttached && frame.localToRoot(up.position) in button.bounds && press()) up.consume()
                }
            }

    @Composable
    fun actions(
        thread: ThreadId,
        rows: Timeline<Item?>,
        list: LazyListState,
    ) {
        val anchors = LocalEvidenceAnchors.current ?: return
        val frame = viewport ?: return
        if (LocalArchivedConversation.current) return
        // Keep observing resume even when returning before the list subscribes to layout.
        val sender = LocalFlight.current?.takeUnless { it.paused.value }?.sender ?: return
        if (!sender.canRevealHistory()) return
        val px = with(LocalDensity.current) { Studio.dimens.minTouchTarget.roundToPx() }
        val access = LocalEarlierAccess.current ?: return
        val edges = remember(list, rows, thread, anchors, px, access) { Edges(list, rows, thread, anchors, px, access) }
        val idle by remember(list) { derivedStateOf { list.restingLayout() } }
        val layout = idle ?: return
        val swipes = LocalSwipeRows.current
        var buttons by remember(edges, placement) { mutableStateOf(edges.buttons(layout, frame)) }
        // An unavailable voice can replace a toggle without changing the row size.
        val tokens = access.transcripts.map { it.token }
        LaunchedEffect(edges, layout, placement, swipes?.active, tokens) {
            withFrameNanos { }
            buttons = edges.buttons(layout, frame).filterNot { swipes?.crosses(it.bounds) == true }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
            for (candidate in buttons) {
                key(candidate) {
                    val button = remember { candidate }
                    control(button, swipes) { sender.canRevealHistory() && edges.current(button, frame) }
                }
            }
        }
    }

    @Composable
    private fun control(
        button: EdgeButton,
        swipes: SwipeRows?,
        current: () -> Boolean,
    ) {
        if (swipes?.crosses(button.bounds) == true) return
        val access = LocalEarlierAccess.current ?: return
        // MOVE and CANCEL may both arrive before Compose sees the moving row.
        val token = remember { mutableStateOf(Any()) }
        val issued = token.value
        var used by remember { mutableStateOf(false) }
        val press =
            rememberControlAction {
                if (issued !== token.value || swipes?.crosses(button.bounds) == true) return@rememberControlAction false
                if (used || !current()) return@rememberControlAction false
                used = access.reveal(button.reveal)
                used
            }
        DisposableEffect(button, press, swipes) {
            targets[button] = press
            swipes?.watch(button.bounds, token)
            onDispose {
                swipes?.forget(button.bounds)
                targets.remove(button)
            }
        }
        val lex = Studio.lexicon
        val subject = button.item.body.earlierText(lex)
        val label = lex.text(LexKeys.MEDIA_SHOW_IN_CHAT)
        val turn = button.chevronRotation(LocalLayoutDirection.current)
        val modifier =
            Modifier
                .absoluteOffset { button.offset }
                .size(Studio.dimens.minTouchTarget)
                .background(Studio.colors.surface3, CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                    stateDescription = subject
                    onClick(action = press)
                }.then(revealKeys(press))
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Chevron, null, Modifier.rotate(turn), Studio.colors.accent)
        }
    }
}

@Composable
private fun revealKeys(press: () -> Boolean): Modifier {
    var held by remember(press) { mutableStateOf<Key?>(null) }
    return Modifier
        .onFocusChanged { if (!it.isFocused) held = null }
        .onKeyEvent { event ->
            when (event.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                    if (event.type == KeyEventType.KeyDown) {
                        held = event.key
                        true
                    } else {
                        val matched = held == event.key && event.type == KeyEventType.KeyUp
                        held = null
                        matched && press()
                    }
                }

                else -> {
                    false
                }
            }
        }.focusable()
}
