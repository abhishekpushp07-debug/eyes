package studio.apps.calls

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar
import studio.ui.phone.plugin.ImageSlot

private const val LARGEST = 144
private const val SMALLEST = 40

/** The halo needs the rest of the height. */
private const val SHARE = 0.78f
private const val STILL = 0f
private const val FULL = 1f
private const val HALF = 0.5f
private const val GROWS = 0.05f
private const val HALO = 0.24f
private const val HALO_LINE = 1.5f
private const val HALO_LIGHT = 0.6f

/** The caller, as large as the room allows. [breath] runs from 0 to 1 and back, and is read only while drawing. */
@Composable
internal fun callerPicture(
    caller: Caller,
    images: ImageSlot?,
    breath: () -> Float,
) {
    // The name above says it already.
    BoxWithConstraints(Modifier.clearAndSetSemantics {}, Alignment.TopCenter) {
        val side = minOf(maxWidth, maxHeight * SHARE, LARGEST.dp)
        if (side < SMALLEST.dp) return@BoxWithConstraints
        val grows =
            Modifier.breathing(breath).graphicsLayer {
                scaleX = FULL + breath() * GROWS
                scaleY = scaleX
            }
        Avatar(caller.contact, side, grows) {
            caller.photo?.let { photo ->
                val px = with(LocalDensity.current) { side.roundToPx() }
                images?.Image(photo, IntSize(px, px), Modifier.fillMaxSize(), null)
            }
        }
    }
}

/** A thin ring leaves the picture and fades on its way. */
@Composable
private fun Modifier.breathing(breath: () -> Float): Modifier {
    val halo = Studio.colors.accent
    return drawBehind {
        val out = breath()
        if (out > STILL) {
            val radius = size.minDimension * HALF * (FULL + out * HALO)
            drawCircle(halo, radius, alpha = HALO_LIGHT * (FULL - out), style = Stroke(HALO_LINE.dp.toPx()))
        }
    }
}
