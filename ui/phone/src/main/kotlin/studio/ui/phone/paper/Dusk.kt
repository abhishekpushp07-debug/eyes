package studio.ui.phone.paper

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.random.Random

/**
 * relief.agsl on a sheet with nothing in it, for a phone that runs no shader: the fall of the light, and the tooth of the paper as
 * lively as on a still. Smooth, the sheet would say "nothing here" before anybody looked.
 */
internal fun Modifier.dusk(lamp: LampState): Modifier =
    graphicsLayer {
        alpha = lamp.shows
        blendMode = BlendMode.Multiply
        clip = true
    }.drawWithCache {
        val half = size.width * HALF
        val reach = Offset(half, size.height * HALF) + Offset(half, half) * BESIDE
        val fall = Brush.radialGradient(FALL, Offset.Zero, half * FALL.lastIndex)
        onDrawBehind {
            val low = maxOf(lamp.at.getDistance(), HIGH)
            val far = WHOLE + WHOLE - low
            val at = center + Offset(lamp.at.x * reach.x, lamp.at.y * reach.y) * far
            translate(at.x, at.y) { drawRect(fall, -at, size) }
            tooth(FINE, LEVEL, CLEAR, lamp.at / low)
            tooth(COARSE, RUN, SOFTER, lamp.at / low)
        }
    }

/** Small heights seen from two sides: what rises towards the lamp is lit and what falls away is not, so they turn with the lamp. */
private fun DrawScope.tooth(
    cells: Int,
    turn: Float,
    strength: Float,
    way: Offset,
) {
    val cell = size.width / cells
    heights(UP, way * (cell * HALF), turn, strength, cell)
    heights(DOWN, way * (-cell * HALF), turn, strength, cell)
}

private fun DrawScope.heights(
    tile: Brush,
    shift: Offset,
    turn: Float,
    strength: Float,
    cell: Float,
) = withTransform({
    translate(shift.x, shift.y)
    rotate(turn, Offset.Zero)
    scale(cell, cell, Offset.Zero)
}) {
    // Turned about its corner the sheet still lies inside this.
    val reach = (size.width + size.height) / cell
    drawRect(tile, Offset(-reach, -reach), Size(reach + reach, reach + reach), strength, blendMode = BlendMode.Plus)
}

/** One point for each cell of the grain. What is up in one of the two tiles is down in the other. */
private fun heights(up: Boolean): Brush {
    val chance = Random(SEED)
    val points = IntArray(TILE * TILE) { if (chance.nextBoolean() == up) GLINT else NOTHING }
    val tile = Bitmap.createBitmap(points, TILE, TILE, Bitmap.Config.ARGB_8888).asImageBitmap()
    return ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

private const val TILE = 128
private const val SEED = 7
private const val GLINT = 0xFF0B0908.toInt()
private const val NOTHING = 0
private val UP by lazy { heights(true) }
private val DOWN by lazy { heights(false) }

/** The two grains of relief.agsl: cells across the sheet, the way they run, and how much they count. */
private const val FINE = 430
private const val LEVEL = 0f
private const val CLEAR = 0.85f
private const val COARSE = 170
private const val RUN = 37f
private const val SOFTER = 0.75f

/** What is left of the light at the lamp, and half a sheet's width further each time, less what the grain gives back. */
private const val AT_THE_LAMP = 0xFFF7EFD9
private const val NEAR = 0xFFC1B49C
private const val AWAY = 0xFF6B6151
private const val FAR = 0xFF39342C
private const val FARTHEST = 0xFF211F1D
private val FALL = listOf(AT_THE_LAMP, NEAR, AWAY, FAR, FARTHEST).map(::Color)
private const val BESIDE = 0.9f // Of half the width: the lamp stands beside the sheet.
private const val HIGH = 0.35f // Nearer to overhead nothing of this is drawn.
private const val HALF = 0.5f
private const val WHOLE = 1f
