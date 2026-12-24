package studio.apps.chat.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import studio.ui.kit.tokens.Dimens

private const val ICON = 12
private const val BORDER = 1
private const val HAND = 3
private const val ZERO = 0f

@Composable
internal fun delayedClock(color: Color) {
    Canvas(Modifier.padding(horizontal = Dimens.space4).size(ICON.dp)) {
        val stroke = BORDER.dp.toPx()
        val length = HAND.dp.toPx()
        drawCircle(color, center.x - stroke, style = Stroke(stroke))
        drawLine(color, center, center - Offset(ZERO, length), stroke)
        drawLine(color, center, center + Offset(length, ZERO), stroke)
    }
}
