package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.ui.phone.shell.LocalNoticePlaced
import studio.ui.phone.shell.rememberPageAccess
import kotlin.math.abs

private const val ENTERED = 1f
private const val HIDDEN = 0f
private const val IMMEDIATE_MS = 0
private const val DISMISS_DP = 36
private const val SINGLE = 1

/** Place in the phone-column overlay slot below the status bar. Only the card owns pointer input. */
@Composable
internal fun <C : Any> bannerOverlay(
    current: State<Arrival<C>?>,
    style: NoticeStyle<C>,
    motion: BannerMotion,
    accessibilityFocus: ((Long, Boolean) -> Unit)? = null,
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
    val layer = Modifier.bannerPlacement(motion) { progress.value }
    val press = remember(row.seq) { BannerPress() }
    // Reserve the full slot before the first visible frame, without accepting a press or virtual focus.
    val visible by remember(progress) { derivedStateOf { progress.value > HIDDEN } }
    if (!visible) return measureBanner(row, style, layer)
    val open = { onAction(BannerAction.Open(row.context)) }
    val dismiss = { onAction(BannerAction.DismissOverlay(row.seq)) }
    val content: @Composable (Modifier, () -> Unit, () -> Unit) -> Unit = { placement, activate, close ->
        val swipes = dismissGesture(row.seq, close)
        noticeCard(NoticeGroup(row, SINGLE), style, placement.then(swipes), announce = true) { activate() }
    }
    if (accessibilityFocus == null) return content(layer, open, dismiss)
    key(row.seq) {
        val report by rememberUpdatedState(accessibilityFocus)
        // A nested accessibility root can stay active even after its parent stops placing it.
        if (noticeCovered()) {
            measureBanner(row, style, layer)
        } else if (bannerAccessibilityEnabled()) {
            accessibleBanner(layer, { report(row.seq, it) }) {
                accessibleBannerActions(press, open, dismiss, { current.value?.seq == row.seq }, content)
            }
        } else {
            DisposableEffect(Unit) { onDispose { report(row.seq, false) } }
            content(layer.onFocusChanged { report(row.seq, it.hasFocus) }, open, dismiss)
        }
    }
}

// A new host for the same arrival must not reopen it.
private class BannerPress {
    var handled = false
}

@Composable
private fun accessibleBannerActions(
    press: BannerPress,
    open: () -> Unit,
    onDismiss: () -> Unit,
    showing: () -> Boolean,
    content: @Composable (Modifier, () -> Unit, () -> Unit) -> Unit,
) {
    val placed = LocalNoticePlaced.current
    val access = rememberPageAccess()
    var retired by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { retired = true } }

    fun perform(action: () -> Unit): Boolean {
        if (retired || press.handled || placed?.value == false || access?.invoke() != true) return false
        press.handled = true
        action()
        return true
    }

    val actions =
        Modifier.semantics {
            onClick { perform(open) }
            dismiss { showing() && perform(onDismiss) }
        }
    content(
        actions,
        { perform(open) },
        { if (showing()) perform(onDismiss) },
    )
}

@Composable
private fun dismissGesture(
    seq: Long,
    dismiss: () -> Unit,
): Modifier {
    val latest by rememberUpdatedState(dismiss)
    return Modifier.pointerInput(seq) {
        val threshold = DISMISS_DP.dp.toPx()
        var travel = Offset.Zero
        detectDragGestures(
            onDragStart = { travel = Offset.Zero },
            onDragEnd = { if (travel.y <= -threshold || abs(travel.x) >= threshold) latest() },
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
