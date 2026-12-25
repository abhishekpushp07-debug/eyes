package studio.ui.phone.lock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import studio.ui.kit.layout.toEdges

private const val LIT = 1f

/** A single layer reads an already sampled frame, leaving layout and composition untouched. */
@Composable
internal fun screenMotion(
    frame: State<ScreenLayer>,
    content: @Composable () -> Unit,
) {
    val size =
        Modifier.graphicsLayer {
            scaleX = frame.value.scale
            scaleY = frame.value.scale
        }
    Box(size.fillMaxSize()) { content() }
    darkness { frame.value.alpha }
}

/** Black in front of the page. A page that fades itself is cut off at the bars, and its ground with it. */
@Composable
internal fun darkness(light: () -> Float) {
    Box(Modifier.toEdges().fillMaxSize().drawBehind { drawRect(Color.Black, alpha = LIT - light()) })
}
