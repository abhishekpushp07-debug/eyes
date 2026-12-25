package studio.ui.kit.layout

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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

/** The host supplies an occluding hinge in local window pixels. A flat open display remains one pane. */
@Immutable
public sealed interface PhonePosture {
    public data object Flat : PhonePosture

    public data class Vertical(
        val left: Int,
        val right: Int,
    ) : PhonePosture

    public data class Horizontal(
        val top: Int,
        val bottom: Int,
    ) : PhonePosture
}

private const val MAX_WIDTH = 480
private const val SHORT = 9
private const val MIN_HEIGHT = 16
private const val MAX_HEIGHT = 21
private const val HALF = 2
private const val BLUR = 16
private const val EDGE = 0

/** Keep the same phone composition while the window changes size or the hinge moves. */
@Composable
public fun PhoneFrame(
    modifier: Modifier = Modifier,
    posture: PhonePosture = PhonePosture.Flat,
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
        val frame = phoneBounds(window, limit, posture)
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
    posture: PhonePosture,
): IntRect {
    val pane = window.largestPane(posture)
    if (pane == window && window.width <= widthLimit) return window
    val width = minOf(widthLimit, pane.width, pane.height * SHORT / MIN_HEIGHT)
    val height = minOf(pane.height, width * MAX_HEIGHT / SHORT)
    val left = pane.left + (pane.width - width) / HALF
    val top = pane.top + (pane.height - height) / HALF
    return IntRect(left, top, left + width, top + height)
}

private fun fits(
    bounds: IntRange,
    start: Int,
    end: Int,
): Boolean = start in bounds && end in start..bounds.last

private fun IntRect.largestPane(posture: PhonePosture): IntRect =
    when (posture) {
        PhonePosture.Flat -> {
            this
        }

        is PhonePosture.Vertical -> {
            when {
                !fits(left..right, posture.left, posture.right) -> this
                posture.left - left >= right - posture.right -> copy(right = posture.left)
                else -> copy(left = posture.right)
            }
        }

        is PhonePosture.Horizontal -> {
            when {
                !fits(top..bottom, posture.top, posture.bottom) -> this
                posture.top - top >= bottom - posture.bottom -> copy(bottom = posture.top)
                else -> copy(top = posture.bottom)
            }
        }
    }
