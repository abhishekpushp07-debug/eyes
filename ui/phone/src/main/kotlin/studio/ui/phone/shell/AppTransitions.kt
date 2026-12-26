package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.launch
import studio.ui.kit.tokens.MotionTokens

private const val CLOSED = 0f
private const val OPEN = 1f
private const val CENTER = 0.5f
private const val UNMEASURED = 0
private const val ACCEPT_WITHIN_PX = 3f

private class WindowPin {
    var held = false
}

@Stable
internal data class WindowMotion(
    val anchor: () -> Rect,
    val spring: FiniteAnimationSpec<Float>,
    val reduced: Boolean,
    val travel: Animatable<Float, AnimationVector1D>? = null,
) {
    constructor(
        icon: Rect,
        spring: FiniteAnimationSpec<Float>,
        reduced: Boolean,
    ) : this({ icon }, spring, reduced)
}

/** Preserve the outgoing composition only until its last visible frame. */
@Composable
internal fun appWindow(
    open: Boolean,
    motion: WindowMotion,
    launcher: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val progress = motion.travel ?: remember { Animatable(CLOSED) }
    val spring = if (motion.reduced) MotionTokens.Reduced.appOpen.spec else motion.spring
    val settled = settledWindow(open, progress, spring)
    var extent by remember { mutableIntStateOf(UNMEASURED) }
    val nearTarget = nearWindowTarget(open, extent, progress.asState())
    val moving = settled != open && !nearTarget
    Box(Modifier.fillMaxSize().onSizeChanged { extent = maxOf(it.width, it.height) }) {
        if (launcher != null && (!open || moving)) launcherLayer(open, launcher)
        if (open || moving) windowLayer(motion, { progress.value }, content)
        if (moving) windowShield()
    }
}

@Composable
private fun settledWindow(
    open: Boolean,
    progress: Animatable<Float, AnimationVector1D>,
    spring: FiniteAnimationSpec<Float>,
): Boolean? {
    var settled by remember(progress) { mutableStateOf<Boolean?>(false) }
    val requested by rememberUpdatedState(open)
    LaunchedEffect(progress, spring) {
        snapshotFlow { requested }.collect { opening ->
            if (settled == opening) return@collect
            settled = null
            // Let Animatable interrupt its own previous run. Cancelling the effect first loses velocity.
            launch {
                progress.animateTo(if (opening) OPEN else CLOSED, spring)
                settled = opening
            }
        }
    }
    return settled
}

@Composable
private fun nearWindowTarget(
    opening: Boolean,
    extent: Int,
    progress: State<Float>,
): Boolean {
    val near by remember(opening, extent, progress) {
        derivedStateOf {
            val remaining = if (opening) OPEN - progress.value else progress.value
            extent != UNMEASURED && remaining * extent <= ACCEPT_WITHIN_PX
        }
    }
    return near
}

@Composable
private fun windowShield() {
    // Hit this sibling during travel so a second tap cannot reach either moving page.
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent()
            }
        },
    )
}

@Composable
private fun launcherLayer(
    open: Boolean,
    launcher: @Composable () -> Unit,
) {
    val covered = if (open) Modifier.clearAndSetSemantics {} else Modifier
    Box(covered.fillMaxSize()) { launcher() }
}

@Composable
internal fun windowLayer(
    motion: WindowMotion,
    progress: () -> Float,
    content: @Composable () -> Unit,
) {
    val notice = windowAlert()
    val pin = remember { WindowPin() }
    Box(
        Modifier.fillMaxSize().windowNoticeSpace().graphicsLayer {
            val openness = progress()
            alpha = openness.coerceIn(CLOSED, OPEN)
            // Finish the fade in place if the notice leaves partway through the spring.
            pin.held = notice?.value == true || (pin.held && openness > CLOSED && openness < OPEN)
            val icon = if (motion.reduced || openness == OPEN || pin.held) Rect.Zero else motion.anchor()
            if (!icon.isEmpty && size.width > CLOSED && size.height > CLOSED) {
                val remaining = OPEN - openness
                scaleX = openness + remaining * icon.width / size.width
                scaleY = openness + remaining * icon.height / size.height
                translationX = (icon.center.x - size.width * CENTER) * remaining
                translationY = (icon.center.y - size.height * CENTER) * remaining
            } else {
                scaleX = OPEN
                scaleY = OPEN
                translationX = CLOSED
                translationY = CLOSED
            }
        },
    ) { content() }
}
