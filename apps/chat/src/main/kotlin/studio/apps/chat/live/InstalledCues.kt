package studio.apps.chat.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.AppPluginHost

/** All mounted controls resolve the same semantic sound and haptic tokens. */
@Composable
internal fun rememberChatCues(host: AppPluginHost): ChatCues {
    val player = LocalHapticPlayer.current
    val fallback = LocalHapticFeedback.current
    val touch = Studio.haptics
    return remember(host, player, fallback, touch) {
        ChatCues(host.title.manifest.phone, emptyMap(), { _, id -> host.cue(id) }) { _, cue ->
            if (cue == "tick") {
                player?.invoke(touch.tick) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick)
            } else {
                player?.invoke(touch.confirm) ?: fallback.performHapticFeedback(HapticFeedbackType.Confirm)
            }
        }
    }
}
