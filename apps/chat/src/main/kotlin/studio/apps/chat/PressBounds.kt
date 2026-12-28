package studio.apps.chat

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import studio.apps.chat.timeline.visibleInRoot

// A banner can move or clip a placed target without sending a pointer move. Observe the
// existing clickable's stream without consuming it or changing its scroll or hold timers.
internal class PressBounds(
    private val exposure: MutableState<Any?>? = null,
) {
    private var coordinates: LayoutCoordinates? = null
    private var initial: Rect? = null
    private var interrupted = false
    private var start = Offset.Unspecified
    private var latest = Offset.Unspecified

    val modifier =
        Modifier.then(Placement(this)).pointerInput(this) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val frame = coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                interrupted = false
                initial = frame.boundsInRoot()
                start = frame.findRootCoordinates().localPositionOf(frame, down.position)
                latest = start
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pointer = event.changes.firstOrNull { it.id == down.id }
                        latest =
                            if (pointer != null && frame.isAttached) {
                                frame.findRootCoordinates().localPositionOf(frame, pointer.position)
                            } else {
                                Offset.Unspecified
                            }
                        // The clickable runs on Main. Retain the positions through the release.
                        awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                } finally {
                    initial = null
                    start = Offset.Unspecified
                    latest = Offset.Unspecified
                }
            }
        }

    // A child can be fully clipped while the rest of its message is still visible.
    val token get() = exposure?.value
    val exposed: LayoutCoordinates?
        get() = coordinates?.takeIf { token != null && it.isAttached }

    fun visible(): Boolean {
        val frame = coordinates ?: return false
        return frame.isAttached && !frame.visibleInRoot().isEmpty
    }

    fun interrupt() {
        interrupted = true
    }

    fun accepts(): Boolean {
        val original = initial ?: return true // Keyboard or accessibility.
        if (interrupted) return false
        val bounds = coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: return false
        // Preserve the normal touch target and slop when nothing moved.
        if (bounds == original) return true
        return start in bounds && latest.isSpecified && latest in bounds
    }

    // A cached row can return to the exact press coordinates before the long-press timeout.
    private data class Placement(
        val press: PressBounds,
    ) : ModifierNodeElement<Placement.Node>() {
        override fun create(): Node = Node(press)

        override fun update(node: Node) {
            // A same-size replacement can precede the next placement. Retire the old owner immediately.
            node.onUnplaced()
            node.press.coordinates = null
            node.press = press
        }

        class Node(
            var press: PressBounds,
        ) : Modifier.Node(),
            GlobalPositionAwareModifierNode,
            LayoutAwareModifierNode,
            UnplacedAwareModifierNode,
            SemanticsModifierNode {
            override fun SemanticsPropertyReceiver.applySemantics() = Unit

            override fun onPlaced(coordinates: LayoutCoordinates) {
                press.coordinates = coordinates
            }

            // A moving clip can hide a child without unplacing its row or moving the finger.
            override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
                val exposure = press.exposure
                if (press.initial == null && exposure == null) return
                // A partially exposed row may leave the finger and return before UP or timeout.
                if (!press.accepts()) press.interrupt()
                if (!press.visible()) {
                    onUnplaced()
                } else if (exposure != null && exposure.value == null) {
                    expose(Any())
                }
            }

            // Placement can finish after the frame's snapshot notifications.
            private fun expose(value: Any?) {
                val state = press.exposure ?: return
                if (state.value === value) return
                state.value = value
                if (isAttached) invalidateSemantics()
            }

            override fun onUnplaced() {
                expose(null)
                press.interrupt()
            }

            override fun onDetach() = onUnplaced()
        }
    }
}
