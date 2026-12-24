package studio.apps.chat.composer

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer

/** Keep glyph proportions constant as the bubble moves between differently sized rows. */
internal fun GraphicsLayerScope.moveBubble(
    source: Rect,
    target: Rect,
    layer: Rect,
    fraction: Float,
) {
    val centre = lerp(source.center, target.center, fraction)
    translationX = centre.x - layer.center.x
    translationY = centre.y - layer.center.y
}

internal fun Modifier.sendFly(
    flight: FlightPath,
    source: Rect,
    target: Rect,
    frameMs: () -> Long,
): Modifier =
    graphicsLayer {
        moveBubble(source, target, target, flight.fraction(frameMs()))
    }
