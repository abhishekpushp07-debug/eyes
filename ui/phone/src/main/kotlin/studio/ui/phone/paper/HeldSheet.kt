package studio.ui.phone.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import studio.script.model.story.PaperLayer
import kotlin.math.roundToInt

/**
 * The page with the light behind it: the room gets darker, the paper glows, and what lies in it comes through. A thin place lets
 * more light through and is laid on with screen; ink holds the light back and is laid on with multiply.
 */
@Composable
public fun HeldSheet(
    lamp: BackLamp,
    image: @Composable (String) -> ImageBitmap?,
    face: @Composable (Modifier) -> Unit,
) {
    val layers = lamp.layers
    val pictures = layers.map { image(it.picture.value) }
    face(
        Modifier.fillMaxSize().drawWithCache {
            val room = Brush.radialGradient(listOf(Color(WARM), Color(DUSK)), radius = size.maxDimension * REACH)
            val flame = Brush.radialGradient(listOf(Color(GLOW), Color.Black), radius = size.minDimension * REACH)
            val whole = IntSize(size.width.roundToInt(), size.height.roundToInt())
            onDrawWithContent {
                drawContent()
                val strength = lamp.strength
                val lit = strength.toFloat() / BackLamp.BRIGHT
                drawRect(room, alpha = lit, blendMode = BlendMode.Multiply)
                drawRect(flame, alpha = lit, blendMode = BlendMode.Screen)
                for (at in layers.indices) {
                    val picture = pictures[at] ?: continue
                    val alpha = layers[at].strength(strength)
                    drawImage(picture, dstSize = whole, alpha = alpha, blendMode = layers[at].kind.blend())
                }
            }
        },
    )
}

private fun PaperLayer.Kind.blend(): BlendMode =
    when (this) {
        PaperLayer.Kind.WATERMARK, PaperLayer.Kind.RUBBED_OUT -> BlendMode.Screen
        PaperLayer.Kind.SECOND_INK, PaperLayer.Kind.BACK -> BlendMode.Multiply
    }

/** Lamp light behind paper is yellow in the middle and gives out towards the edge. */
private const val WARM = 0xFFF0D29A
private const val DUSK = 0xFF6B4E30
private const val GLOW = 0xFF4A3A18
private const val REACH = 0.72f
