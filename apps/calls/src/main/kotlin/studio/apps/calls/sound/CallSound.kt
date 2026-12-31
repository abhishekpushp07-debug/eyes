package studio.apps.calls.sound

import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.engine.session.CallState
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.HapticSpec
import studio.ui.phone.call.LocalOnHold

private const val NONE = 0

/**
 * The sound and the touch of a call. Nothing is heard behind another app; back in front the ring starts a new round.
 * The result counts the rounds, for the picture that breathes with them.
 */
@Composable
internal fun rememberCallSound(
    call: CallState,
    cue: (String) -> Unit,
): IntState {
    val round = remember { mutableIntStateOf(NONE) }
    val out = rememberCallOutput(cue)
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val phone = remember(context) { context.getSystemService(AudioManager::class.java) }
    // Two phones that ring in one hand cannot be told apart: while somebody really calls him, ours is on hold.
    val held = LocalOnHold.current
    // Another caller is another ring, even when nobody saw the first one end.
    val ringing = call.takeIf { it.tone != null && !held }
    LaunchedEffect(ringing, lifecycle, phone) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            ringing?.tone.play({ phone.loudness }, out) { round.intValue = round.intValue.inc() }
        }
    }
    val before = remember { arrayOf(call) }
    LaunchedEffect(call::class) {
        val heard = phone.loudness == Loudness.HEARD && lifecycle.currentState == Lifecycle.State.RESUMED
        clickBetween(before.single(), call)?.takeIf { heard }?.let(out::sound)
        before[before.lastIndex] = call
    }
    return round
}

@Composable
private fun rememberCallOutput(cue: (String) -> Unit): CallOutput {
    val sound = rememberUpdatedState(cue)
    val player = rememberUpdatedState(LocalHapticPlayer.current)
    val fallback = rememberUpdatedState(LocalHapticFeedback.current)
    return remember {
        object : CallOutput {
            override fun sound(id: String) = sound.value(id)

            override fun touch(spec: HapticSpec) {
                player.value?.invoke(spec) ?: fallback.value.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
    }
}

/** A phone that is on silent stays silent in a game too. */
private val AudioManager?.loudness: Loudness
    get() =
        when (this?.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> Loudness.HEARD
            AudioManager.RINGER_MODE_VIBRATE -> Loudness.FELT
            else -> Loudness.SILENT
        }
