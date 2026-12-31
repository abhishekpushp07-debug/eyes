package studio.ui.phone.paper

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * How the second cut lies on the first: the middle of the one from the middle of the other in heights of the first, the height of
 * the second in the same measure, and how far its letter is leaned to the right, in degrees.
 */
@Immutable
public class Laid(
    public val right: Float = NOWHERE,
    public val down: Float = NOWHERE,
    public val height: Float = SOLID,
    public val lean: Float = NOWHERE,
)

/**
 * Two cuts beside each other. While [over] is true the second lies on the first as [laid] says, at half strength and as if both
 * were held against a light: what is alike falls together and what is not stands out twice. Nobody has to say which it is.
 */
@Composable
public fun CutPair(
    over: Boolean,
    modifier: Modifier = Modifier,
    laid: Laid = Laid(),
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    val time = if (Studio.reduceMotion) NOW else SLIDE_MS
    val way = animateFloatAsState(if (over) LAID else BESIDE, MotionTokens.timed(time))
    val light = Studio.colors.paper
    Layout(
        {
            Box { first() }
            Box(
                Modifier.drawWithContent { leaned(laid.lean * way.value) }.graphicsLayer {
                    alpha = lerp(SOLID, HALF, way.value)
                    blendMode = if (way.value > BESIDE) BlendMode.Multiply else BlendMode.SrcOver
                },
            ) { second() }
        },
        modifier.drawBehind { if (way.value > BESIDE) drawRect(light) },
    ) { cuts, limits ->
        val gap = GAP.dp.roundToPx()
        val room = if (limits.hasBoundedWidth) (limits.maxWidth - gap) / SIDES else limits.maxWidth
        val (left, right) = cuts.map { it.measure(Constraints(maxWidth = room, maxHeight = limits.maxHeight)) }
        val width = left.width + gap + right.width
        val height = maxOf(left.height, right.height)
        layout(width, height) {
            val part = way.value
            val aside = (laid.right * left.height).roundToInt()
            val down = (laid.down * left.height).roundToInt()
            left.place(lerp(NOW, (width - left.width) / SIDES, part), (height - left.height) / SIDES)
            right.place(
                lerp(left.width + gap, (width - right.width) / SIDES + aside, part),
                (height - right.height) / SIDES + lerp(NOW, down, part),
            )
        }
    }
}

/** As a hand leans its letters: the stems go over and what is level stays level. */
private fun ContentDrawScope.leaned(degrees: Float) {
    val slope = tan(degrees / HALF_TURN * PI.toFloat())
    val lean = Matrix()
    lean.values[Matrix.SkewX] = -slope
    lean.values[Matrix.TranslateX] = slope * center.y
    withTransform({ transform(lean) }) { this@leaned.drawContent() }
}

private const val NOW = 0
private const val SIDES = 2
private const val SLIDE_MS = 320
private const val NOWHERE = 0f
private const val BESIDE = 0f
private const val LAID = 1f
private const val SOLID = 1f
private const val HALF = 0.5f
private const val HALF_TURN = 180f
private const val GAP = 4
