package studio.apps.chat.timeline

import android.os.SystemClock
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.thread.UnreadDivider
import studio.engine.director.DirectorMode
import studio.engine.query.incomingMessages
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ir.OpContext
import studio.ui.phone.notify.trackReadExposure

private const val ZERO = 0L
private const val BOTTOM = 0

internal fun ChatPlayback.visibleHere(thread: ThreadId): Boolean {
    val current = session.state.value
    val signal = current.director
    return owns(current) && !signal.locked && signal.gate == null && signal.ending == null &&
        signal.focus == OpContext.InThread(thread) && signal.mode != DirectorMode.PAUSED && signal.mode != DirectorMode.ENDED
}

internal fun ChatPlayback.divider(thread: ThreadId): UnreadDivider? {
    val state = session.state.value
    if (!owns(state)) return null
    val through = state.readThrough[thread] ?: BOTTOM
    val ids = state.view.incomingMessages()[thread].orEmpty()
    val index = ids.binarySearch(through)
    val start = if (index < BOTTOM) index.inv() else index.inc()
    val first = ids.getOrNull(start) ?: return null
    return UnreadDivider(first.toLong(), ids.size - start)
}

internal object DisplayClock : WallClock {
    override fun monotonicMs(): Long = SystemClock.elapsedRealtime()

    override fun epochMs(): Long = System.currentTimeMillis()
}

@Composable
internal fun observeViewport(
    playback: ChatPlayback,
    state: LazyListState,
    thread: ThreadId,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(playback, state, thread, lifecycle) {
        val frame = playback.session.state.value
        if (!playback.owns(frame)) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val visible =
                snapshotFlow {
                    state.layoutInfo.visibleItemsInfo.mapNotNullTo(mutableSetOf()) { row ->
                        (row.key as? Long)?.takeIf { it > ZERO }
                    }
                }
            playback.session.trackReadExposure(thread, frame.playback, DisplayClock, visible)
        }
    }
}
