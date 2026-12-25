package studio.ui.kit.layout

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.effects.permitsBlur

private const val MAX_WIDTH = 480
private const val SHORT = 9
private const val MIN_HEIGHT = 16
private const val MAX_HEIGHT = 21
private const val HALF = 2
private const val BLUR = 16
private const val EDGE = 0

/** Keep the same phone composition while the window changes size. */
@Composable
public fun PhoneFrame(
    modifier: Modifier = Modifier,
    wallpaper: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val blur = permitsBlur(LocalDeviceTier.current, Build.VERSION.SDK_INT)
    val colors = Studio.colors
    Layout(
        content = {
            Box(Modifier.background(colors.surface0).clearAndSetSemantics {}) {
                val background = Modifier.matchParentSize()
                Box(if (blur) background.blur(BLUR.dp) else background) { wallpaper() }
                Box(background.background(colors.scrim))
            }
            Box(Modifier.clipToBounds().background(colors.surface0)) { content() }
        },
        modifier = modifier.fillMaxSize(),
    ) { children, constraints ->
        val limit = MAX_WIDTH.dp.roundToPx()
        val window = constraints.window(limit)
        val frame = phoneBounds(window, limit)
        val (extension, phone) = children
        val behind = if (frame == window) null else extension.measure(Constraints.fixed(window.width, window.height))
        val panel = phone.measure(Constraints.fixed(frame.width, frame.height))
        layout(window.width, window.height) {
            behind?.place(EDGE, EDGE)
            panel.place(frame.left, frame.top)
        }
    }
}

private fun Constraints.window(limit: Int): IntRect {
    val width = if (hasBoundedWidth) maxWidth else maxOf(minWidth, limit)
    val height = if (hasBoundedHeight) maxHeight else maxOf(minHeight, minOf(limit, width) * MIN_HEIGHT / SHORT)
    return IntRect(EDGE, EDGE, width, height)
}

internal fun phoneBounds(
    window: IntRect,
    widthLimit: Int,
    pane: IntRect = window,
): IntRect {
    if (pane == window && window.width <= widthLimit) return window
    val width = minOf(widthLimit, pane.width, pane.height * SHORT / MIN_HEIGHT)
    val height = minOf(pane.height, width * MAX_HEIGHT / SHORT)
    val left = pane.left + (pane.width - width) / HALF
    val top = pane.top + (pane.height - height) / HALF
    return IntRect(left, top, left + width, top + height)
}
