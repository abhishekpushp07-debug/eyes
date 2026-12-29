package studio.ui.kit.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import studio.ui.kit.tokens.Haptics

/** The short tick that a button gives, for a hand that has reached something. */
@Composable
public fun rememberTick(): () -> Unit {
    val player = LocalHapticPlayer.current
    val feedback = LocalHapticFeedback.current
    return remember(player, feedback) {
        {
            if (player != null) player(Haptics.tick) else feedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
}
