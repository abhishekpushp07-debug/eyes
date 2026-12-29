package studio.ui.phone.paper

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import kotlin.math.abs

/**
 * The page in the light of the lamp. [light] is a shader's, from whoever may see one, and lies on the page itself. Without it the
 * stills of the [relief] lie over the page. A sheet with nothing in it has no relief. It gets as dark as any other and has the same
 * grain, so that no page says "nothing here" before anybody looked.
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

private fun seam(past: Float): Float = smooth(-SEAM, SEAM, past)

/** The shader's own smoothstep. */
internal fun smooth(
    from: Float,
    to: Float,
    at: Float,
): Float {
    val part = ((at - from) / (to - from)).coerceIn(NONE, WHOLE)
    val rest = WHOLE - part
    return part * part * (WHOLE + rest + rest)
}

private const val NONE = 0f
private const val WHOLE = 1f

/** Between these two the lamp goes down and the sheet gets dark. */
internal const val DARKENS = 0.35f
internal const val FLAT = 0.70f
private const val SEAM = 0.05f
