package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import studio.script.model.CallRole
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.PI
import kotlin.math.sin

private const val START = 0f
private const val END = 1f
private const val SHAKE_MS = 240
private const val SWINGS = 6
private const val SWING = 5
private const val DIMS = 0.6f

/** What the story does not offer shakes a little. With reduced motion it dims for the same moment. A reader says it. */
@Composable
internal fun Modifier.refusal(
    role: CallRole,
    face: RingHand.Face,
): Modifier {
    val refused = face.refused?.takeIf { it.role == role }
    val shake = remember { Animatable(START) }
    LaunchedEffect(refused) {
        if (refused == null) return@LaunchedEffect
        shake.snapTo(START)
        shake.animateTo(END, MotionTokens.timed(SHAKE_MS))
    }
    val still = Studio.reduceMotion
    val notNow = Studio.lexicon.text(P64Words.NOT_NOW)
    return semantics { if (refused != null) stateDescription = notNow }
        .graphicsLayer {
            val half = shake.value * PI
            if (still) {
                alpha = END - DIMS * sin(half).toFloat()
            } else {
                translationX = sin(half * SWINGS).toFloat() * SWING.dp.toPx()
            }
        }
}
