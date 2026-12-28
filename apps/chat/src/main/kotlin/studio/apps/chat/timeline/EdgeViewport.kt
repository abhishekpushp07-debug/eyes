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
import studio.apps.chat.composer.LocalArchivedConversation
import studio.apps.chat.composer.LocalFlight
import studio.apps.chat.earlierText
import studio.apps.chat.gesture.LocalSwipeRows
import studio.apps.chat.gesture.SwipeRows
import studio.apps.chat.rememberControlAction
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.LocalEvidenceAnchors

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
        val edges =
            remember(list, rows, thread, anchors, px, access) {
                EdgeButtons(list, rows, px, access) { anchors.source(thread, it) }
            }
        val idle by remember(list) { derivedStateOf { list.restingLayout() } }
        val layout = idle ?: return
        val swipes = LocalSwipeRows.current
        val buttons = visibleButtons(edges, layout, frame, swipes)
        controls(buttons, swipes) { sender.canRevealHistory() && edges.current(it, frame) }
    }

    @Composable
    internal fun controls(
        buttons: List<EdgeButton>,
        swipes: SwipeRows?,
        current: (EdgeButton) -> Boolean,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
            for (candidate in buttons) {
                key(candidate) {
                    val button = remember { candidate }
                    control(button, swipes) { current(button) }
                }
            }
        }
    }

    @Composable
    private fun visibleButtons(
        edges: EdgeButtons,
        layout: LazyListLayoutInfo,
        frame: LayoutCoordinates,
        swipes: SwipeRows?,
    ): List<EdgeButton> {
        var buttons by remember(edges, placement) { mutableStateOf(edges.buttons(layout, frame)) }
        // An unavailable voice can replace a toggle without changing the row size.
        val tokens = edges.access.transcripts.map { it.token }
        LaunchedEffect(edges, layout, placement, swipes?.active, tokens, edges.access.photos.interval) {
            withFrameNanos { }
            buttons = edges.buttons(layout, frame).filterNot { swipes?.crosses(it.bounds) == true }
        }
        return buttons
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
