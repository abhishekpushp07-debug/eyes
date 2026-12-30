package studio.ui.phone.shell

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CancellationException

/** Only the destination changes composition. Progress goes straight to the caller's layer state. */
@Composable
internal fun <R> shellBackHandler(
    readState: () -> PhoneUiState<R>,
    preview: (PhoneUiState<R>?) -> Unit,
    progress: (Float) -> Unit,
    commit: (BackTarget) -> Unit,
) {
    val current = rememberUpdatedState(readState)
    val finish = rememberUpdatedState(commit)
    PredictiveBackHandler(enabled = !underACall()) { events ->
        val gesture = BackHandling(current.value())
        val previewable = gesture.target == BackTarget.Pop || gesture.target == BackTarget.DismissOverlay
        try {
            if (previewable) preview(gesture.destination)
            events.collect { event ->
                if (previewable) progress(event.progress.coerceIn(GESTURE_START, GESTURE_END))
            }
            // A new conversation can replace the route before Compose runs its next frame.
            gesture.commit(current.value(), finish.value)
        } catch (cancelled: CancellationException) {
            gesture.cancel()
            throw cancelled
        } finally {
            if (previewable) {
                progress(GESTURE_START)
                preview(null)
            }
        }
    }
}

private const val GESTURE_START = 0f
private const val GESTURE_END = 1f
