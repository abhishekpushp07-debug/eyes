package studio.apps.chat.composer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import studio.engine.session.SessionState
import studio.kernel.ThreadId

/** Attach to the conversation list. Reading the publication on down and up avoids a layout subscription. */
@Composable
internal fun Modifier.conversationBodyTap(
    frame: State<SessionState>,
    controls: SessionControls,
    thread: ThreadId,
): Modifier {
    val tap =
        remember(controls, thread) {
            { expected: SessionState -> controls.bodyTap(expected, thread, onControl = false) }
        }
    return observeBodyTap(frame, tap)
}

/** Observe the final pass so buttons, list scrolling, message menus and swipe replies retain ownership. */
internal fun <T : Any> Modifier.observeBodyTap(
    frame: State<T>,
    tap: (T) -> Boolean,
): Modifier =
    pointerInput(frame, tap) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            if (down.isConsumed || currentEvent.changes.singleOrNull() == null) return@awaitEachGesture
            val held = frame.value
            val up = releaseInPlace(down) ?: return@awaitEachGesture
            if (held === frame.value && tap(held)) up.consume()
        }
    }

private suspend fun AwaitPointerEventScope.releaseInPlace(down: PointerInputChange): PointerInputChange? {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Final)
        val change = event.changes.singleOrNull() ?: return null
        if (change.id != down.id || change.isConsumed) return null
        if (change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) return null
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return null
        if (!change.pressed) return change
    }
}
