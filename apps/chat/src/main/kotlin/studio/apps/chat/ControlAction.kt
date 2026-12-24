package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember

/** A screen reader can retain an action after the node is reused or removed. */
private class ControlAction(
    private var invokeIfCurrent: (() -> Boolean)?,
) : () -> Boolean {
    override fun invoke(): Boolean = invokeIfCurrent?.invoke() ?: false

    fun retire() {
        invokeIfCurrent = null
    }
}

@Composable
internal fun rememberControlAction(invokeIfCurrent: () -> Boolean): () -> Boolean {
    val action = remember(invokeIfCurrent) { ControlAction(invokeIfCurrent) }
    DisposableEffect(action) {
        onDispose { action.retire() }
    }
    return action
}
