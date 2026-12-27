package studio.apps.chat

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalView
import studio.apps.chat.timeline.visibleInRoot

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
    var interval by mutableStateOf<Any?>(null)
        private set
    private var source: MessageBounds.Node? = null

    fun place(node: MessageBounds.Node) {
        source = node
        interval = Any()
    }

    // A clipped row still owns its slot, but its previous actions must never become live again.
    fun refresh(node: MessageBounds.Node) {
        if (source !== node) return
        if (node.bounds?.visibleInRoot()?.isEmpty != false) {
            interval = null
        } else if (interval == null) {
            interval = Any()
        }
    }

    fun unplace(node: MessageBounds.Node) {
        if (source !== node) return
        source = null
        interval = null
    }

    fun available(issued: Any?): Boolean {
        val bounds = source?.bounds ?: return false
        return issued != null && issued === interval && visible() && bounds.isAttached &&
            !bounds.visibleInRoot().isEmpty
    }
}

// Lazy rows can keep both their composition and their last coordinates while unplaced.
private data class MessageBounds(
    val scope: MessageScope,
) : ModifierNodeElement<MessageBounds.Node>() {
    override fun create(): Node = Node(scope)

    override fun update(node: Node) {
        node.onUnplaced()
        node.scope = scope
    }

    class Node(
        var scope: MessageScope,
    ) : Modifier.Node(),
        GlobalPositionAwareModifierNode,
        LayoutAwareModifierNode,
        UnplacedAwareModifierNode {
        var bounds: LayoutCoordinates? = null
            private set

        override fun onPlaced(coordinates: LayoutCoordinates) {
            // Repositioning an older sibling must not reclaim its replacement's actions.
            if (bounds == null) scope.place(this)
            bounds = coordinates
        }

        // Reusing a cached child may place only its inner coordinator, past a size modifier.
        override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
            if (bounds == null) onPlaced(requireLayoutCoordinates())
            scope.refresh(this)
        }

        override fun onUnplaced() {
            scope.unplace(this)
            bounds = null
        }

        override fun onDetach() = onUnplaced()
    }
}

private val LocalMessageScope = staticCompositionLocalOf<MessageScope?> { null }

@Composable
internal fun Modifier.messageBounds(): Modifier {
    val scope = LocalMessageScope.current ?: return this
    return then(MessageBounds(scope))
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
    val interval = scope?.interval
    val action =
        remember(invokeIfCurrent, scope, thread, interval) {
            if (scope == null && thread == null) {
                ControlAction(invokeIfCurrent)
            } else {
                ControlAction {
                    thread?.available() != false && scope?.available(interval) != false && invokeIfCurrent()
                }
            }
        }
    DisposableEffect(action) {
        onDispose { action.retire() }
    }
    return action
}
