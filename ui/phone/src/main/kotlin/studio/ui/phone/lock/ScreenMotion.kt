package studio.ui.phone.lock

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** A single layer reads an already sampled frame, leaving layout and composition untouched. */
internal fun Modifier.screenMotion(frame: State<ScreenLayer>): Modifier =
    graphicsLayer {
        val sample = frame.value
        alpha = sample.alpha
        scaleX = sample.scale
        scaleY = sample.scale
    }
