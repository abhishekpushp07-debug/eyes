package studio.apps.chat

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import studio.apps.chat.timeline.visibleInRoot

// A banner can move or clip a placed target without sending a pointer move. Observe the
// existing clickable's stream without consuming it or changing its scroll or hold timers.
internal class PressBounds {
    private var coordinates: LayoutCoordinates? = null
    private var initial: Rect? = null
    private var start = Offset.Unspecified
    private var latest = Offset.Unspecified

    val modifier =
        Modifier.onPlaced { coordinates = it }.pointerInput(this) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val frame = coordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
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
    fun visible(): Boolean {
        val frame = coordinates ?: return false
        return frame.isAttached && !frame.visibleInRoot().isEmpty
    }

    fun accepts(): Boolean {
        val original = initial ?: return true // Keyboard or accessibility.
        val bounds = coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: return false
        // Preserve the normal touch target and slop when nothing moved.
        if (bounds == original) return true
        return start in bounds && latest.isSpecified && latest in bounds
    }
}
