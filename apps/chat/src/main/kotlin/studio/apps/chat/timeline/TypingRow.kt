package studio.apps.chat.timeline

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import studio.apps.chat.LocalChatSkin
import studio.render.fx.rate.FrameRateIntent
import studio.render.fx.rate.motionRate
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.PI
import kotlin.math.sin

private const val DURATION_MS = 900
internal const val REPLACE_MS = 160f
private const val START = 0f
private const val END = 1f
private const val BASE = 0.65f
private const val WAVE = 0.35f
private const val DOTS = 3
private const val RADIUS = 3
private const val PADDING = 10
private const val WIDTH = 36
private const val HEIGHT = 16
private const val CORNER = 18
private const val HALF = 0.5f
private const val TURN = 2.0 * PI

@Stable
internal data class TypingStyle(
    val pill: PillStyle,
    val dot: Color,
    val description: String,
    val onComposed: (() -> Unit)? = null,
)

@Composable
internal fun typingRow(
    name: String?,
    style: TypingStyle,
    modifier: Modifier = Modifier,
    still: Boolean = false,
) {
    if (!LocalChatSkin.current.typing) return
    style.onComposed?.let { SideEffect(it) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val moving =
        !still && !Studio.reduceMotion &&
            lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    val phase =
        if (!moving) {
            null
        } else {
            rememberInfiniteTransition(label = "Typing").animateFloat(
                START,
                END,
                infiniteRepeatable(MotionTokens.timed(DURATION_MS, easing = LinearEasing)),
                label = "chat.typingDots",
            )
        }
    Column(
        modifier
            .motionRate(FrameRateIntent.TYPING_DOTS, moving)
            .background(style.pill.background, RoundedCornerShape(CORNER.dp))
            .padding(PADDING.dp)
            .semantics { contentDescription = style.description },
    ) {
        if (name != null) BasicText(name, style = style.pill.text)
        Canvas(Modifier.size(WIDTH.dp, HEIGHT.dp)) {
            val clock = phase?.value ?: START
            repeat(DOTS) { index ->
                val alpha = BASE + WAVE * sin(TURN * (clock - index.toFloat() / DOTS)).toFloat()
                val center = Offset((index + HALF) * size.width / DOTS, size.height * HALF)
                drawCircle(style.dot, RADIUS.dp.toPx(), center, alpha = alpha)
            }
        }
    }
}

internal fun Modifier.replaceTyping(
    from: PixelSize,
    elapsedMs: () -> Long,
): Modifier =
    graphicsLayer {
        val t = (elapsedMs() / REPLACE_MS).coerceIn(START, END)
        transformOrigin = TransformOrigin(START, END)
        alpha = t
        if (size.width > START) scaleX = t + (END - t) * from.width / size.width
        if (size.height > START) scaleY = t + (END - t) * from.height / size.height
    }

internal fun Modifier.dismissTyping(
    replaced: Boolean,
    elapsedMs: () -> Long,
): Modifier =
    graphicsLayer {
        val remaining = END - (elapsedMs() / REPLACE_MS).coerceIn(START, END)
        alpha = remaining
        if (!replaced) {
            scaleX = remaining
            scaleY = remaining
        }
    }
