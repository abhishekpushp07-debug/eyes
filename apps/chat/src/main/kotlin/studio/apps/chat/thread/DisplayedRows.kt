package studio.apps.chat.thread

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.map
import studio.apps.chat.live.ChatPlayback
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.ui.phone.notify.trackReadExposure

/** Leaving, pausing or replacing the thread discards all unfinished exposure timers. */
@Composable
internal fun reportDisplayedRows(
    playback: ChatPlayback,
    thread: ThreadId,
    clock: WallClock,
    batch: () -> DisplayBatch,
) {
    val owner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(batch)
    LaunchedEffect(owner, playback, thread, clock) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val session = playback.session
            val frame = session.state.value
            if (playback.owns(frame)) {
                val displayed =
                    snapshotFlow { latest() }.map {
                        if (it.thread == thread &&
                            it.focused
                        ) {
                            it.visible
                        } else {
                            emptySet()
                        }
                    }
                session.trackReadExposure(thread, frame.playback, clock, displayed)
            }
        }
    }
}
