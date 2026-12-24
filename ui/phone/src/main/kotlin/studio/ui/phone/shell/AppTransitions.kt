package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer

private const val CLOSED = 0f
private const val OPEN = 1f
private const val CENTER = 0.5f
private const val REDUCED_MS = 100

internal data class WindowMotion(
    val icon: Rect,
    val spring: FiniteAnimationSpec<Float>,
    val reduced: Boolean,
)

/** Preserve the outgoing composition only until its last visible frame. */
@Composable
internal fun appWindow(
    open: Boolean,
    motion: WindowMotion,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(CLOSED) }
    var visible by remember { mutableStateOf(open) }
    LaunchedEffect(open, motion.reduced) {
        if (!open && !visible) return@LaunchedEffect
        visible = true
        progress.animateTo(
            targetValue = if (open) OPEN else CLOSED,
            animationSpec = if (motion.reduced) tween(REDUCED_MS) else motion.spring,
            initialVelocity = progress.velocity,
        )
        visible = open
    }
    if (visible || open) windowLayer(motion, { progress.value }, content)
}

@Composable
internal fun windowLayer(
    motion: WindowMotion,
    progress: () -> Float,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            val openness = progress()
            alpha = openness.coerceIn(CLOSED, OPEN)
            if (!motion.reduced && !motion.icon.isEmpty && size.width > CLOSED && size.height > CLOSED) {
                val remaining = OPEN - openness
                val icon = motion.icon
                scaleX = openness + remaining * icon.width / size.width
                scaleY = openness + remaining * icon.height / size.height
                translationX = (icon.center.x - size.width * CENTER) * remaining
                translationY = (icon.center.y - size.height * CENTER) * remaining
            }
        },
    ) { content() }
}
