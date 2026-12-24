package studio.apps.chat.proof

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.swipeReply
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

/** The platform reports reserved gesture edges in window coordinates. */
@Composable
public fun ProofSwipe(
    outgoing: Boolean,
    reserved: (Float) -> Boolean,
    tick: () -> Unit,
    release: () -> Unit,
    content: @Composable () -> Unit,
) {
    Modifier.proofSwipe(outgoing, reserved, tick, release, content)
}

@Composable
internal fun Modifier.proofSwipe(
    outgoing: Boolean,
    reserved: (Float) -> Boolean,
    tick: () -> Unit,
    release: () -> Unit,
    content: @Composable () -> Unit,
) {
    val latest = rememberUpdatedState(release)
    val pulse = rememberUpdatedState(tick)
    val edge = rememberUpdatedState(reserved)
    val target =
        remember(outgoing) {
            SwipeTarget(SwipeReply(outgoing, { pulse.value() }, { latest.value() }), outgoing) { edge.value(it) }
        }
    swipeReply(target, { Icon(Icons.Pin, null) }, this, content = content)
}
