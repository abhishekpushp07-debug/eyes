package studio.apps.chat.composer

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer

private const val ORIGIN = 0f
private const val FINISHED = 1f

/** The child is measured once at the destination. Its layer starts at the source field's bounds. */
internal fun Modifier.sendFly(
    flight: FlightPath,
    source: Rect,
    target: Rect,
    frameMs: () -> Long,
): Modifier =
    graphicsLayer {
        val t = flight.fraction(frameMs())
        val remaining = FINISHED - t
        transformOrigin = TransformOrigin(ORIGIN, ORIGIN)
        translationX = (source.left - target.left) * remaining
        translationY = (source.top - target.top) * remaining
        if (target.width > ORIGIN) scaleX = t + remaining * source.width / target.width
        if (target.height > ORIGIN) scaleY = t + remaining * source.height / target.height
    }
