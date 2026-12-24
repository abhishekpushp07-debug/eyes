package studio.apps.chat.timeline

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private const val SETTLED = 1f

/** The caller supplies frame time in the same monotonic domain as reveal. No measurement reads the clock. */
internal fun Modifier.bubbleIn(
    enter: Arrival.Enter,
    nowMs: () -> Long,
): Modifier =
    graphicsLayer {
        val fraction = enter.progress(nowMs())
        alpha = fraction
        translationY = Arrival.TRAVEL_DP.dp.toPx() * (SETTLED - fraction)
    }
