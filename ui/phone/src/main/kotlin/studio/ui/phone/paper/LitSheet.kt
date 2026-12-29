package studio.ui.phone.paper

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import kotlin.math.abs

/**
 * The page in the light of the lamp. [light] is a shader's, from whoever may see one, and lies on the page itself. Without it the
 * stills of the [relief] lie over the page. A sheet with nothing in it has no relief and gets as dark as any other, so that no page
 * says "nothing here" before anybody looked.
 */
@Composable
public fun LitSheet(
    relief: PaperRelief?,
    lamp: LampState,
    light: Modifier?,
    image: @Composable (String) -> ImageBitmap?,
    face: @Composable (Modifier) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        face(Modifier.matchParentSize().then(light ?: Modifier))
        when {
            light != null -> Unit
            relief == null -> Box(Modifier.matchParentSize().dusk(lamp))
            else -> stills(relief, lamp, image)
        }
    }
}

/** As in relief.agsl: the light grows with the way to the rim, and from one side to the next there is a narrow seam. */
@Composable
private fun BoxScope.stills(
    relief: PaperRelief,
    lamp: LampState,
    image: @Composable (String) -> ImageBitmap?,
) = Box(Modifier.matchParentSize().graphicsLayer { alpha = smooth(DARKENS, FLAT, lamp.at.getDistance()) }) {
    still(image(relief.still(PaperLight.RIGHT).value)) { WHOLE }
    still(image(relief.still(PaperLight.LEFT).value)) { seam(-lamp.at.x) }
    still(image(relief.still(PaperLight.TOP).value)) { lamp.at.let { seam(-it.y - abs(it.x)) } }
}

@Composable
private fun BoxScope.still(
    picture: ImageBitmap?,
    share: () -> Float,
) {
    if (picture == null) return
    Image(
        picture,
        contentDescription = null,
        Modifier.matchParentSize().graphicsLayer { alpha = share() },
        contentScale = ContentScale.FillBounds,
    )
}

/** The fall of the light in relief.agsl, without the grain of the paper. */
private fun Modifier.dusk(lamp: LampState): Modifier =
    drawWithCache {
        val half = size.width * HALF
        val reach = Offset(half, size.height * HALF) + Offset(half, half) * BESIDE
        val fall = Brush.radialGradient(FALL, Offset.Zero, half * FALL.lastIndex)
        onDrawBehind {
            val way = lamp.at.getDistance()
            val far = WHOLE + WHOLE - way
            val at = center + Offset(lamp.at.x * reach.x, lamp.at.y * reach.y) * far
            translate(at.x, at.y) {
                drawRect(fall, -at, size, smooth(DARKENS, FLAT, way), blendMode = BlendMode.Multiply)
            }
        }
    }

private fun seam(past: Float): Float = smooth(-SEAM, SEAM, past)

/** The shader's own smoothstep. */
private fun smooth(
    from: Float,
    to: Float,
    at: Float,
): Float {
    val part = ((at - from) / (to - from)).coerceIn(NONE, WHOLE)
    val rest = WHOLE - part
    return part * part * (WHOLE + rest + rest)
}

/** What is left of the light at the lamp, and half a sheet's width further each time. */
private const val AT_THE_LAMP = 0xFFF3E5CB
private const val NEAR = 0xFFD0C1A9
private const val AWAY = 0xFF7E7160
private const val FAR = 0xFF4C433A
private const val FARTHEST = 0xFF322D29
private val FALL = listOf(AT_THE_LAMP, NEAR, AWAY, FAR, FARTHEST).map(::Color)
private const val BESIDE = 0.9f // Of half the width: the lamp stands beside the sheet.
private const val NONE = 0f
private const val HALF = 0.5f
private const val WHOLE = 1f
private const val DARKENS = 0.35f
private const val FLAT = 0.70f
private const val SEAM = 0.05f
