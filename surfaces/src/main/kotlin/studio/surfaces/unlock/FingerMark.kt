package studio.surfaces.unlock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

/** The lamp passes over the glass once. Without motion it has passed already and the marks are simply there. */
@Composable
internal fun rememberLamp(): () -> Float {
    val still = Studio.motion.reduced
    val lamp = remember { Animatable(if (still) GONE else BEFORE) }
    LaunchedEffect(lamp, still) {
        if (still) lamp.snapTo(GONE) else lamp.animateTo(GONE, MotionTokens.timed(PASS_MS, LinearEasing))
    }
    return remember(lamp) { { lamp.value } }
}

/** One fingertip on the glass: longer than wide, a little beside the middle, never an icon. Only drawing reads the lamp. */
internal fun Modifier.fingerMark(
    marks: Int,
    ink: Color,
    place: Float,
    lamp: () -> Float,
): Modifier {
    if (marks <= NONE) return this
    return drawWithCache {
        val centre = Offset(size.width * ACROSS, size.height * DOWN)
        val reach = size.minDimension * REACH
        val grease =
            Brush.radialGradient(
                CORE to ink,
                RIM to ink.copy(alpha = THIN),
                GONE to Color.Transparent,
                center = centre,
                radius = reach,
            )
        onDrawBehind {
            withTransform({
                rotate(TILT, centre)
                scale(NARROW, GONE, centre)
            }) { drawCircle(grease, reach, centre, alpha = STRONGEST * shine(lamp(), place, marks)) }
        }
    }
}

private const val NONE = 0
private const val BEFORE = 0f
private const val GONE = 1f
private const val PASS_MS = 1_400
private const val ACROSS = 0.54f
private const val DOWN = 0.47f
private const val REACH = 0.56f
private const val NARROW = 0.74f
private const val TILT = 28f
private const val CORE = 0f
private const val RIM = 0.7f
private const val THIN = 0.55f
private const val STRONGEST = 0.6f
