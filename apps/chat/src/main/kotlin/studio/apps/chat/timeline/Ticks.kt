package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.list.Receipt
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.MotionTokens

private const val FADE_MS = 150
private const val FROM = 0f
private const val TO = 1f
private const val OFFSET = 4
private const val LINE = 1.5f
private const val LEFT = 1
private const val START = 6
private const val TURN = 5
private const val LOW = 10
private const val RIGHT = 13
private const val HIGH = 2

private const val BLUE_HUE = 218f
private const val SKY_HUE = 199f
private const val BLUE_SATURATION = 0.96f
private const val BLUE_LIGHTNESS = 0.44f
private const val SKY_LIGHTNESS = 0.68f
private const val CONTRAST_BASE = 0.05f
private const val MIN_MARK_CONTRAST = 3f

/** Keep the two read checks blue, including when the chat accent is green. */
internal fun ColorTokens.readTick(surface: Color): Color {
    val paper = surface.luminance() + CONTRAST_BASE
    val dark = Color.hsl(BLUE_HUE, BLUE_SATURATION, BLUE_LIGHTNESS)
    val light = Color.hsl(SKY_HUE, BLUE_SATURATION, SKY_LIGHTNESS)
    val blue = if (paper >= MIN_MARK_CONTRAST * (dark.luminance() + CONTRAST_BASE)) dark else light
    val ink = blue.luminance() + CONTRAST_BASE
    return if (maxOf(ink, paper) >= MIN_MARK_CONTRAST * minOf(ink, paper)) blue else link
}

internal data class TickStyle(
    val muted: Color,
    val accent: Color,
)

@Stable
internal class TickLayer(
    initial: Receipt?,
) {
    private class Glyph(
        val current: Receipt?,
        val previous: Receipt? = current,
    )

    private val fade = Animatable(TO)
    private var glyph by mutableStateOf(Glyph(initial))
    val hasReceipt: Boolean get() = glyph.current != null

    fun reset(next: Receipt?) {
        glyph = Glyph(next)
    }

    suspend fun update(next: Receipt?) {
        val current = glyph.current
        if (current == next) return
        if (current == null || next == null) return reset(next)
        val transition = Glyph(next, current)
        glyph = transition
        try {
            fade.snapTo(FROM)
            fade.animateTo(TO, MotionTokens.timed(FADE_MS))
        } finally {
            // A resumed collector can see the same projection. Settle only the fade that still owns this layer.
            if (glyph === transition) reset(next)
        }
    }

    fun draw(
        scope: DrawScope,
        style: TickStyle,
    ) {
        val frame = glyph
        val active = frame.current ?: return
        val progress = if (frame.previous == active) TO else fade.value
        if (progress < TO) frame.previous?.let { scope.marks(it, style, TO - progress) }
        if (progress > FROM) scope.marks(active, style, progress)
    }
}

/** Owned per open thread. Only attached meta layers subscribe to the keyed stream. */
internal class ThreadTicks {
    private val layers = mutableMapOf<Long, TickLayer>()

    fun attach(
        key: Long,
        current: Receipt?,
    ): TickLayer = layers.getOrPut(key) { TickLayer(current) }

    /** Retire the displaced draw state even when the old node disposes after the new node enters. */
    fun replace(
        key: Long,
        current: Receipt?,
    ): TickLayer {
        val next = TickLayer(current)
        layers.put(key, next)?.reset(null)
        return next
    }

    fun registered(
        key: Long,
        receipt: Receipt?,
    ) {
        layers[key]?.reset(receipt)
    }

    fun detach(key: Long) {
        layers.remove(key)?.reset(null)
    }

    suspend fun changed(
        key: Long,
        state: Receipt?,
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
    Canvas(modifier.size(TickBounds.WIDTH_DP.dp, TickBounds.HEIGHT_DP.dp).graphicsLayer()) { layer.draw(this, style) }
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
