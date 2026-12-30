package studio.ui.phone.notify

import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.LocalDirectedCues

/** The host resolves sound assets. The system can suppress audio or vibration at any arrival. */
@Composable
internal fun noticeCues(
    notices: SessionNotices,
    emit: (String) -> Unit,
    table: NotifyCues,
) {
    val directed = LocalDirectedCues.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val fallback = rememberUpdatedState(LocalHapticFeedback.current)
    val haptic = rememberUpdatedState(LocalHapticPlayer.current)
    val sound = rememberUpdatedState(emit)
    val tones = rememberUpdatedState(table)
    LaunchedEffect(notices, lifecycle, context, directed) {
        val audio = context.getSystemService(AudioManager::class.java)
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            notices.cues(directed).collect { key ->
                val cue = tones.value.resolve(key.kind, key.situation, ringer(audio?.ringerMode))
                cue.sound?.let { sound.value(it.token) }
                cue.haptic?.let { pulse ->
                    haptic.value?.invoke(pulse.pattern)
                        ?: fallback.value.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            }
        }
    }
}

private fun ringer(mode: Int?): Ringer =
    when (mode) {
        AudioManager.RINGER_MODE_NORMAL -> Ringer.NORMAL
        AudioManager.RINGER_MODE_VIBRATE -> Ringer.VIBRATE
        else -> Ringer.SILENT
    }
