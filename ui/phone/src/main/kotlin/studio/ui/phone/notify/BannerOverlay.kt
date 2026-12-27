package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.ui.phone.shell.LocalAlertAccess
import studio.ui.phone.shell.LocalNoticePlaced
import studio.ui.phone.shell.ResumeAccess
import studio.ui.phone.shell.rememberPageAccess
import kotlin.math.abs

private const val ENTERED = 1f
private const val HIDDEN = 0f
private const val IMMEDIATE_MS = 0
private const val DISMISS_DP = 36

internal class BannerAccess(
    val focus: (Long, Boolean) -> Unit,
    val active: (seq: Long, allowExit: Boolean) -> Boolean,
)

@Composable
private fun rememberBannerAccess(): () -> Boolean {
    val owner = LocalLifecycleOwner.current
    val resumed = remember(owner) { ResumeAccess(owner.lifecycle) }.current
    val allowed = LocalAlertAccess.current
    return { resumed() && allowed() }
}

private fun BannerAccess?.allows(
    seq: Long,
    visible: Boolean,
    resumed: () -> Boolean,
    allowExit: Boolean,
): Boolean = visible && resumed() && (this == null || active(seq, allowExit))

/** Place in the phone-column overlay slot below the status bar. Only the card owns pointer input. */
@Composable
internal fun <C : Any> bannerOverlay(
    current: State<Arrival<C>?>,
    style: NoticeStyle<C>,
    motion: BannerMotion,
    access: BannerAccess? = null,
    onAction: (BannerAction<C>) -> Unit,
) {
    val incoming = current.value
    var retained by remember { mutableStateOf<Arrival<C>?>(null) }
    // A replacement preview for the same row must survive the exit animation.
    if (incoming != null) SideEffect { retained = incoming }
    val row = incoming ?: retained ?: return
    val start = if (motion.durationMs == IMMEDIATE_MS) ENTERED else HIDDEN
    val progress = remember(row.seq, motion.reduceMotion) { Animatable(start) }
    LaunchedEffect(progress, incoming != null) {
        if (incoming != null) {
            progress.animateTo(ENTERED, motion.spec)
        } else {
            progress.animateTo(HIDDEN, motion.spec)
            retained = null
        }
    }
    val placement = Modifier.bannerPlacement(motion) { progress.value }
    val press = remember(row.seq) { BannerPress() }
    // Reserve the full slot before the first visible frame, without accepting a press or virtual focus.
    val visible by remember(progress) { derivedStateOf { progress.value > HIDDEN } }
    if (!visible) return measureBanner(row, style, placement)
    val layer = placement.then(press.target.modifier)
    val resumed = rememberBannerAccess()
    val buttons = press.buttons(row, current, { access.allows(row.seq, visible, resumed, it) }, onAction)
    val content: @Composable (Modifier, BannerButtons) -> Unit = { target, actions ->
        bannerCard(row, style, target.then(dismissGesture(row.seq, resumed, actions.dismiss)), actions.open)
    }
    if (access == null) return key(row.seq) { content(layer, buttons) }
    // A retained accessibility provider must not resolve the button from the next visit.
    key(row.seq, resumed) {
        val report by rememberUpdatedState(access.focus)
        // A nested accessibility root can stay active even after its parent stops placing it.
        if (noticeCovered()) {
            measureBanner(row, style, placement)
        } else if (bannerAccessibilityEnabled()) {
            accessibleBanner(layer, { report(row.seq, it) }) {
                accessibleBannerActions(press, buttons, content)
            }
        } else {
            DisposableEffect(Unit) { onDispose { report(row.seq, false) } }
            content(layer.onFocusChanged { report(row.seq, it.hasFocus) }, buttons)
        }
    }
}

private class BannerButtons(
    val open: () -> Boolean,
    val dismiss: () -> Boolean,
)

internal class NoticePress {
    private var card: LayoutCoordinates? = null
    private var origin: Offset? = null
    private var interrupted = false
    var missed = false
        private set

    // A temporarily unplaced slot can retain its old bounds and return before the next pointer event.
    private data class Placement(
        val press: NoticePress,
    ) : ModifierNodeElement<Placement.Node>() {
        override fun create(): Node = Node(press)

        override fun update(node: Node) {
            node.press = press
        }

        class Node(
            var press: NoticePress,
        ) : Modifier.Node(),
            LayoutAwareModifierNode,
            UnplacedAwareModifierNode {
            override fun onPlaced(coordinates: LayoutCoordinates) {
                press.card = coordinates
            }

            override fun onUnplaced() {
                press.interrupted = true
            }
        }
    }

    // A header can move away and back without a pointer event. Only track presses inside
    // the card so the stationary touch slop and virtual actions keep their normal behaviour.
    val modifier =
        Modifier
            .then(Placement(this))
            .onGloballyPositioned { frame ->
                val point = origin
                if (point != null && point !in frame.boundsInWindow()) interrupted = true
            }.pointerInput(this) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val frame = card?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val before = frame.boundsInWindow()
                    val start = frame.localToWindow(down.position)
                    interrupted = false
                    origin = start.takeIf { it in before }
                    try {
                        // Clickable can hand off to another finger. Its click fires on the last release.
                        var event = awaitPointerEvent(PointerEventPass.Initial)
                        while (event.changes.any { it.pressed }) event = awaitPointerEvent(PointerEventPass.Initial)
                        val up = event.changes.first()
                        val after = frame.takeIf { it.isAttached }?.boundsInWindow()
                        missed =
                            interrupted || after == null ||
                            (before != after && (start !in after || frame.localToWindow(up.position) !in after))
                        awaitPointerEvent(PointerEventPass.Final)
                    } finally {
                        origin = null
                        missed = false
                    }
                }
            }
}

// A new host for the same arrival must not reopen it.
private class BannerPress {
    var handled = false
    private var dismissed = false
    val target = NoticePress()

    private fun available(
        active: (Boolean) -> Boolean,
        allowExit: Boolean,
    ) = !handled && active(allowExit)

    fun <C : Any> buttons(
        row: Arrival<C>,
        current: State<Arrival<C>?>,
        active: (Boolean) -> Boolean,
        send: (BannerAction<C>) -> Unit,
    ): BannerButtons {
        fun open(): Boolean {
            // A visible timeout exit still accepts taps. A swipe or a replacement revokes them immediately.
            if (target.missed || dismissed || !available(active, allowExit = true) ||
                (current.value?.seq ?: row.seq) != row.seq
            ) {
                return false
            }
            // Retire this arrival before routing can invoke a held action again.
            handled = true
            send(BannerAction.Open(row.context))
            return true
        }

        fun dismiss(): Boolean {
            if (!available(active, allowExit = false) || current.value?.seq != row.seq) return false
            dismissed = true
            send(BannerAction.DismissOverlay(row.seq))
            return true
        }

        return BannerButtons(::open, ::dismiss)
    }
}

@Composable
private fun accessibleBannerActions(
    press: BannerPress,
    buttons: BannerButtons,
    content: @Composable (Modifier, BannerButtons) -> Unit,
) {
    val placed = LocalNoticePlaced.current
    val access = rememberPageAccess()
    var retired by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { retired = true } }

    fun perform(action: () -> Boolean): Boolean {
        if (retired || placed?.value == false || access?.invoke() != true || !action()) return false
        press.handled = true
        return true
    }

    val guarded = BannerButtons({ perform(buttons.open) }, { perform(buttons.dismiss) })
    val actions =
        Modifier.semantics {
            onClick(action = guarded.open)
            dismiss(action = guarded.dismiss)
        }
    content(actions, guarded)
}

@Composable
private fun dismissGesture(
    seq: Long,
    resumed: () -> Boolean,
    dismiss: () -> Boolean,
): Modifier {
    val latest by rememberUpdatedState(dismiss)
    return Modifier.pointerInput(seq, resumed) {
        val threshold = DISMISS_DP.dp.toPx()
        var travel = Offset.Zero
        detectDragGestures(
            onDragStart = { travel = Offset.Zero },
            onDragEnd = {
                val swiped = travel.y <= -threshold || abs(travel.x) >= threshold
                if (swiped && !latest()) return@detectDragGestures
            },
            onDrag = { _, delta -> travel += delta },
        )
    }
}

/** The screenshot clock and live arrivals apply the same transform at a given point on the curve. */
internal fun Modifier.bannerPlacement(
    motion: BannerMotion,
    progress: () -> Float,
): Modifier =
    clipToBounds().graphicsLayer {
        if (motion.reduceMotion) {
            alpha = progress().coerceIn(HIDDEN, ENTERED)
        } else {
            translationY = (progress() - ENTERED) * size.height
        }
    }
