package studio.apps.chat.live

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.LiveSending
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio

private const val NONE = 0f
private const val STILL = 1f
private const val PULSE = 0.07f
private const val TINT = 0.11f

/** One clock per installed playback. Only an accepted input renews both hint allowances. */
internal class MountedIdle {
    val timer = IdleTimer()
    var power by mutableFloatStateOf(NONE)
        private set

    val scale get() = STILL + PULSE * power

    suspend fun show(nudge: Nudge) {
        try {
            do {
                val progress = withFrameNanos { nudge.fraction(SystemClock.uptimeMillis()) }
                power = nudge.brightness(progress)
            } while (progress < STILL)
        } finally {
            power = NONE
        }
    }
}

internal fun Modifier.resetIdleOnTouch(idle: MountedIdle): Modifier =
    pointerInput(idle) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            idle.timer.touch()
        }
    }

internal fun Modifier.nudgeGlow(
    idle: MountedIdle,
    color: Color,
): Modifier =
    drawWithContent {
        drawContent()
        val alpha = idle.power * TINT
        if (alpha > NONE) drawRect(color, alpha = alpha)
    }

@Composable
internal fun idleHints(
    sender: LiveSending,
    frame: SessionState,
    kind: BottomKind,
) {
    val service = sender.service
    val screen = frame.director
    if (!service.nudgesEnabled || sender.busy || !sender.visible() || Studio.reduceMotion) return
    if (screen.mode != DirectorMode.IDLE) return
    val ready = screen.ready?.context == OpContext.InThread(sender.thread)
    val target = kind.hint(ready) ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val idle = service.idle
    val turn = frame.committedInputs.toLong()
    LaunchedEffect(lifecycle, idle, turn, target, idle.timer.revision) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            idle.timer.await(turn, target, SystemClock::uptimeMillis, idle::show)
        }
    }
}

private fun BottomKind.hint(ready: Boolean): NudgeTarget? =
    when (this) {
        BottomKind.COMPOSER -> NudgeTarget.SEND.takeIf { ready }
        BottomKind.OPTIONS -> NudgeTarget.OPTIONS
        BottomKind.PROOF -> NudgeTarget.PROOF
        else -> null
    }
