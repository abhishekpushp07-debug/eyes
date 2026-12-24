package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

private const val ORIGIN = 0f
private const val END = 1f
private const val BOTTOM = 68
private const val LIMIT = 280

internal class FlightBounds(
    val sender: LiveSending,
) {
    var field: LayoutCoordinates? = null
    var destination: LayoutCoordinates? = null
    var sequence: Long? = null
    var layer: LayoutCoordinates? = null
}

internal val LocalFlight = staticCompositionLocalOf<FlightBounds?> { null }

/** Read the travelling sequence only on the row layer. Existing bubbles do not subscribe to frame time. */
@Composable
internal fun Modifier.sendLanding(sequence: Long): Modifier {
    val bounds = LocalFlight.current ?: return this
    return onPlaced {
        if (bounds.sender.sequence == sequence) {
            bounds.destination = it
            bounds.sequence = sequence
        }
    }.graphicsLayer {
        alpha = if (bounds.sender.sequence == sequence && bounds.sender.busy) ORIGIN else END
    }
}

@Composable
internal fun liveFlight(bounds: FlightBounds) {
    val sender = bounds.sender
    val path = sender.path ?: return
    LaunchedEffect(path) {
        while (sender.path === path) withFrameNanos { sender.advance(SystemClock.uptimeMillis()) }
    }
    if (Studio.reduceMotion || path.text.isEmpty()) return
    val style = Studio.type.body
    Box(Modifier.fillMaxSize().padding(bottom = BOTTOM.dp, end = Studio.dimens.space12), Alignment.BottomEnd) {
        Text(
            path.text,
            Modifier
                .clearAndSetSemantics {}
                .widthIn(max = LIMIT.dp)
                .onPlaced { bounds.layer = it }
                .travel(bounds, path)
                .background(Studio.colors.bubbleOut, Studio.shapes.bubble)
                .padding(Studio.dimens.space12),
            style,
            Studio.colors.onBubbleOut,
        )
    }
}

private fun Modifier.travel(
    bounds: FlightBounds,
    path: FlightPath,
): Modifier =
    graphicsLayer {
        val time = bounds.sender.clock
        val layer = bounds.layer?.takeIf { it.isAttached }?.boundsInRoot() ?: return@graphicsLayer
        val source = bounds.field?.takeIf { it.isAttached }?.boundsInRoot() ?: return@graphicsLayer
        if (source.isEmpty || layer.isEmpty) return@graphicsLayer
        val target =
            bounds.destination
                ?.takeIf { it.isAttached && bounds.sequence == bounds.sender.sequence }
                ?.boundsInRoot() ?: layer
        val t = path.fraction(time)
        val remaining = END - t
        transformOrigin = TransformOrigin(ORIGIN, ORIGIN)
        translationX = source.left * remaining + target.left * t - layer.left
        translationY = source.top * remaining + target.top * t - layer.top
        scaleX = (source.width * remaining + target.width * t) / layer.width
        scaleY = (source.height * remaining + target.height * t) / layer.height
    }
