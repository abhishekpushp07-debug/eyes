package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private const val ENTERED = 1f
private const val HIDDEN = 0f
private const val DISMISS_DP = 36
private const val SINGLE = 1

internal data class BannerMotion(
    val durationMs: Int,
    val reduceMotion: Boolean,
)

/** Place in the phone-column overlay slot below the status bar. Only the card owns pointer input. */
@Composable
internal fun <C : Any> bannerOverlay(
    current: State<Arrival<C>?>,
    style: NoticeStyle<C>,
    motion: BannerMotion,
    modifier: Modifier = Modifier,
    onAction: (BannerAction<C>) -> Unit,
) {
    val incoming = current.value
    var retained by remember { mutableStateOf<Arrival<C>?>(null) }
    val progress = remember { Animatable(HIDDEN) }
    LaunchedEffect(incoming?.seq) {
        if (incoming != null) {
            retained = incoming
            progress.snapTo(HIDDEN)
            progress.animateTo(ENTERED, tween(motion.durationMs))
        } else if (retained != null) {
            progress.animateTo(HIDDEN, tween(motion.durationMs))
            retained = null
        }
    }
    val row = incoming ?: retained ?: return
    val layer =
        modifier.graphicsLayer {
            if (motion.reduceMotion) {
                alpha = progress.value
            } else {
                translationY = (progress.value - ENTERED) * size.height
            }
        }
    val swipes = dismissGesture(row.seq) { onAction(BannerAction.DismissOverlay(row.seq)) }
    noticeCard(NoticeGroup(row, SINGLE), style, layer.then(swipes), announce = true) {
        onAction(BannerAction.Open(it.context))
    }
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
