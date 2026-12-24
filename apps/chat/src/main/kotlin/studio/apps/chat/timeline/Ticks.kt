package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.list.Receipt

private const val FADE_MS = 150
private const val FROM = 0f
private const val TO = 1f
private const val WIDTH = 18
private const val HEIGHT = 12
private const val OFFSET = 4
private const val LINE = 1.5f
private const val LEFT = 1
private const val START = 6
private const val TURN = 5
private const val LOW = 10
private const val RIGHT = 13
private const val HIGH = 2

internal data class TickStyle(
    val muted: Color,
    val accent: Color,
)

internal class TickLayer(
    initial: Receipt,
) {
    private val fade = Animatable(TO)
    private var previous = initial
    private var current = initial

    suspend fun update(next: Receipt) {
        if (current == next) return
        previous = current
        current = next
        fade.snapTo(FROM)
        fade.animateTo(TO, tween(FADE_MS))
    }

    fun draw(
        scope: DrawScope,
        style: TickStyle,
    ) {
        val progress = fade.value
        if (progress < TO) scope.marks(previous, style, TO - progress)
        if (progress > FROM) scope.marks(current, style, progress)
    }
}

/** Owned per open thread. Only attached meta layers subscribe to the keyed stream. */
internal class ThreadTicks {
    private val layers = mutableMapOf<Long, TickLayer>()

    fun attach(
        key: Long,
        current: Receipt,
    ): TickLayer = layers.getOrPut(key) { TickLayer(current) }

    fun detach(key: Long) {
        layers.remove(key)
    }

    suspend fun changed(
        key: Long,
        state: Receipt,
    ) {
        layers[key]?.update(state)
    }
}

@Composable
internal fun receiptTicks(
    layer: TickLayer,
    style: TickStyle,
    show: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!show || !LocalChatSkin.current.ticks) return
    Canvas(modifier.size(WIDTH.dp, HEIGHT.dp).graphicsLayer()) { layer.draw(this, style) }
}

private fun DrawScope.marks(
    state: Receipt,
    style: TickStyle,
    opacity: Float,
) {
    val color = if (state == Receipt.READ) style.accent else style.muted
    mark(color, FROM, opacity)
    if (state != Receipt.SENT) mark(color, OFFSET.dp.toPx(), opacity)
}

private fun DrawScope.mark(
    color: Color,
    x: Float,
    opacity: Float,
) {
    val left = Offset(x + LEFT.dp.toPx(), START.dp.toPx())
    val bend = Offset(x + TURN.dp.toPx(), LOW.dp.toPx())
    val right = Offset(x + RIGHT.dp.toPx(), HIGH.dp.toPx())
    val width = LINE.dp.toPx()
    drawLine(color, left, bend, width, StrokeCap.Round, alpha = opacity)
    drawLine(color, bend, right, width, StrokeCap.Round, alpha = opacity)
}
