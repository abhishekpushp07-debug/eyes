package studio.surfaces.field

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.script.model.words.P65Words
import studio.ui.kit.Studio

/** It works when the finger comes down and not when it goes up: the picture he saw is the picture he gets. */
@Composable
internal fun shutter(
    ready: Boolean,
    press: () -> Unit,
) {
    val label = Studio.lexicon.text(P65Words.KEEP)
    val latest by rememberUpdatedState(press)
    var held by remember { mutableStateOf(false) }
    val ink = if (ready) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceLow
    Spacer(
        Modifier
            .size(SHUTTER.dp)
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick {
                    latest()
                    true
                }
            }.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    held = true
                    latest()
                    waitForUpOrCancellation()
                    held = false
                }
            }.drawBehind { button(ink, held) },
    )
}

private fun DrawScope.button(
    ink: Color,
    held: Boolean,
) {
    val ring = RING.dp.toPx()
    val radius = size.minDimension / HALF - ring
    drawCircle(ink, radius, style = Stroke(ring))
    drawCircle(ink, (radius - ring * HALF) * if (held) PRESSED else FULL)
}

private const val FULL = 1f
private const val HALF = 2f
private const val SHUTTER = 76
private const val RING = 3
private const val PRESSED = 0.86f
