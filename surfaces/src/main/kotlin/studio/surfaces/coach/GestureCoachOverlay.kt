package studio.surfaces.coach

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.ui.kit.tokens.MotionTokens

/** Draw-only overlay with no pointer input. The player's first real gesture always reaches the tool. */
@Composable
internal fun showGestureCoach(
    hint: CoachHint?,
    fingertip: Color,
    captionStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    when (hint) {
        null -> Unit
        is CoachHint.Caption -> BasicText(hint.text, modifier, style = captionStyle, maxLines = SINGLE)
        is CoachHint.Demo -> demonstrateGesture(hint, fingertip, modifier)
    }
}

@Composable
private fun demonstrateGesture(
    hint: CoachHint.Demo,
    color: Color,
    modifier: Modifier,
) {
    val elapsed = remember(hint) { Animatable(START) }
    LaunchedEffect(hint) {
        elapsed.animateTo(END.toFloat(), MotionTokens.timed(END, easing = LinearEasing))
    }
    Canvas(modifier.fillMaxSize()) {
        val time = elapsed.value.toLong()
        if (time < END) {
            val point = Offset(size.width * hint.x(time), size.height * hint.y(time))
            drawCircle(color, radius = RADIUS.dp.toPx(), center = point, alpha = hint.opacity(time))
        }
    }
}

private const val SINGLE = 1
private const val START = 0f
private const val END = 1200
private const val RADIUS = 14
