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

internal class ThreadAccess(
    val owner: View,
    private val open: (() -> Boolean)?,
) {
    fun available(): Boolean = open?.invoke() == true
}

internal val LocalThreadAccess = staticCompositionLocalOf<ThreadAccess?> { null }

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
    val view = LocalView.current
    val thread = LocalThreadAccess.current?.takeIf { it.owner === view }
    val scope = LocalMessageScope.current?.takeIf { it.owner === view }
    val action =
        remember(invokeIfCurrent, scope, thread) {
            if (scope == null && thread == null) {
                ControlAction(invokeIfCurrent)
            } else {
                ControlAction { thread?.available() != false && scope?.available() != false && invokeIfCurrent() }
            }
        }
    DisposableEffect(action) {
        onDispose { action.retire() }
    }
    return action
}
