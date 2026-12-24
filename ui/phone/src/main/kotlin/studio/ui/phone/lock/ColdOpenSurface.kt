package studio.ui.phone.lock

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import studio.ui.kit.Studio

private const val STEADY = 1f
private const val PULSE_LOW = 0.74f

@Composable
internal fun <C : Any> coldOpenSurface(
    opening: ColdOpen<C>,
    elapsedMs: State<Long>,
    style: LockStyle<C>,
    home: () -> Unit = {},
    onStep: (OpeningStep<C>) -> Unit,
) {
    val spec = Studio.motion.pillIn.spec
    val pulse = remember { Animatable(STEADY) }
    LaunchedEffect(opening.nudged) {
        if (opening.nudged) {
            pulse.animateTo(PULSE_LOW, spec)
            pulse.animateTo(STEADY, spec)
        }
    }
    val first =
        opening.rows
            .firstOrNull()
            ?.newest
            ?.seq
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.graphicsLayer { alpha = opening.alpha(elapsedMs.value) }) {
            lockSurface(
                opening.screen,
                style,
                decorate = { seq -> if (seq == first) Modifier.graphicsLayer { alpha = pulse.value } else Modifier },
            ) { unlock ->
                if (unlock == Unlock.Home) home()
                if (unlock is Unlock.Open) {
                    val row = opening.rows.firstOrNull { it.newest.context == unlock.context }
                    row?.let { onStep(opening.tap(it.newest.seq)) }
                }
            }
        }
    }
}
