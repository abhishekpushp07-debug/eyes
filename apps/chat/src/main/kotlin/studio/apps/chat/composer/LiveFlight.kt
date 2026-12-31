package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import studio.apps.chat.timeline.BubbleSpec
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

private const val ORIGIN = 0f
private const val END = 1f
private const val BOTTOM = 68
private const val LIMIT = 280

@Stable
internal class FlightBounds(
    val sender: LiveSending,
    val paused: State<Boolean>,
) {
    var field by mutableStateOf<LayoutCoordinates?>(null)
    var destination by mutableStateOf<LayoutCoordinates?>(null)
    var sequence by mutableStateOf<Long?>(null)
    var layer by mutableStateOf<LayoutCoordinates?>(null)

    /** The row's own bubble, so that its words, margins and time land exactly on themselves. */
    var bubble by mutableStateOf<(@Composable (Modifier) -> Unit)?>(null)
}

/** What is under way to the conversation stands still with the story. */
@Composable
internal fun rememberBounds(
    sender: LiveSending,
    frame: State<SessionState>,
): FlightBounds {
    val paused = remember(frame) { derivedStateOf { frame.value.director.mode == DirectorMode.PAUSED } }
    return remember(sender, paused) { FlightBounds(sender, paused) }
}

internal val LocalFlight = staticCompositionLocalOf<FlightBounds?> { null }

/** Read the travelling sequence only on the row layer. Existing bubbles do not subscribe to frame time. */
@Composable
internal fun Modifier.sendLanding(
    sequence: Long,
    bubble: @Composable (Modifier) -> Unit,
): Modifier {
    val bounds = LocalFlight.current ?: return this
    return onPlaced {
        if (bounds.sender.sequence == sequence) {
            bounds.destination = it
            bounds.bubble = bubble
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
    val row = bounds.bubble.takeIf { bounds.sequence == sender.sequence }
    Box(Modifier.fillMaxSize().padding(bottom = BOTTOM.dp, end = Studio.dimens.space12), Alignment.BottomEnd) {
        val moving = Modifier.clearAndSetSemantics {}.onPlaced { bounds.layer = it }.travel(bounds, path)
        if (row != null) return@Box row(moving)
        Text(
            path.text,
            moving
                .widthIn(max = LIMIT.dp)
                .background(Studio.colors.bubbleOut, Studio.shapes.bubble)
                .padding(BubbleSpec.HORIZONTAL_DP.dp, BubbleSpec.VERTICAL_DP.dp),
            Studio.type.body,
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
        moveBubble(source, target, layer, path.fraction(time))
    }
