package studio.apps.chat

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalView

private class MessageScope(
    val owner: View,
    private val visible: () -> Boolean,
) {
    var source: LayoutCoordinates? = null

    fun available(): Boolean {
        val bounds = source ?: return false
        return visible() && bounds.isAttached && !bounds.boundsInRoot().isEmpty
    }
}

private val LocalMessageScope = staticCompositionLocalOf<MessageScope?> { null }

@Composable
internal fun Modifier.messageBounds(): Modifier {
    val scope = LocalMessageScope.current ?: return this
    return onPlaced { scope.source = it }
}

/** A dialog inside a message owns its controls independently of the row behind it. */
@Composable
internal fun withMessageActions(
    visible: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val scope = remember(view, visible) { MessageScope(view, visible) }
    CompositionLocalProvider(LocalMessageScope provides scope, content = content)
}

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
    val scope = LocalMessageScope.current?.takeIf { it.owner === LocalView.current }
    val action =
        remember(invokeIfCurrent, scope) {
            if (scope == null) {
                ControlAction(invokeIfCurrent)
            } else {
                ControlAction { scope.available() && invokeIfCurrent() }
            }
        }
    DisposableEffect(action) {
        onDispose { action.retire() }
    }
    return action
}
