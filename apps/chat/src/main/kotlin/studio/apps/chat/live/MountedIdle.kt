package studio.apps.chat.live

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.LiveSending
import studio.ui.kit.Studio

private const val START = 0L
private const val STILL = 1f
private const val PULSE = 0.07f

/** One clock per installed playback. Only an accepted input renews both hint allowances. */
@Stable
internal class MountedIdle(
    private val now: () -> Long = SystemClock::uptimeMillis,
) {
    val timer = IdleTimer()
    var displayed by mutableStateOf<Nudge?>(null)
        private set
    var frameMs by mutableLongStateOf(START)
        private set

    val scale: Float
        get() {
            val hint = displayed?.takeIf { it.target == NudgeTarget.SEND } ?: return STILL
            return STILL + PULSE * hint.brightness(hint.fraction(frameMs))
        }

    suspend fun show(nudge: Nudge) {
        frameMs = nudge.startedAtMs
        displayed = nudge
        try {
            do {
                frameMs = withFrameNanos { now() }
            } while (nudge.fraction(frameMs) < STILL)
        } finally {
            displayed = null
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

@Composable
internal fun Modifier.nudgeGlow(
    idle: MountedIdle,
    color: Color,
): Modifier = nudgeHighlight(idle.displayed, color, Studio.reduceMotion) { idle.frameMs }

@Composable
internal fun idleHints(
    sender: LiveSending,
    turn: Long,
    ready: Boolean,
    kind: BottomKind,
) {
    val service = sender.service
    if (!service.nudgesEnabled || sender.busy || !sender.visible() || Studio.reduceMotion) return
    val target = kind.hint(ready) ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val idle = service.idle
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
