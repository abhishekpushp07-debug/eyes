package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer

/** One short tick of the phone. */
@Composable
internal fun nightTick(): () -> Unit {
    val player = LocalHapticPlayer.current
    val fallback = LocalHapticFeedback.current
    val tick = Studio.haptics.tick
    return { player?.invoke(tick) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick) }
}
