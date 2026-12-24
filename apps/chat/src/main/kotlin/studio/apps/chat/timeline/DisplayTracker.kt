package studio.apps.chat.timeline

import android.os.SystemClock
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.apps.chat.ChatRoute
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.UnreadDivider
import studio.engine.director.DirectorMode
import studio.engine.query.incomingMessages
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.phone.notify.trackReadExposure

private const val ZERO = 0L
private const val BOTTOM = 0
private const val AT_BOTTOM = 0f

/** Each visit captures its original unread boundary and commits only successfully displayed arrivals. */
@Stable
internal class ConversationVisit(
    val route: ChatRoute.Thread,
    val playback: ChatPlayback?,
    val swap: TypingSwap?,
    val state: LazyListState,
) {
    val divider = playback?.divider(route.threadId)
    private val arrivals = ArrivalWindow()

    @Composable
    fun publish(
        messages: RevealedRows,
        player: ContactId,
        covered: Boolean,
        content: @Composable (ArrivalBatch) -> Unit,
    ) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        if (playback != null) {
            observeViewport(playback, state, route.threadId, covered)
            if (!covered) announceArrivals(playback, route.threadId, messages, player)
        }
        val reduced = Studio.reduceMotion
        val batch =
            remember(this, messages) {
                val visible =
                    !covered && !reduced && playback?.visibleHere(route.threadId) == true &&
                        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                arrivals.prepare(messages.items, player, visible, DisplayClock.monotonicMs())
            }
        SideEffect(batch.commit)
        content(batch)
    }
}

internal fun ChatPlayback.visibleHere(thread: ThreadId): Boolean {
    val current = session.state.value
    val signal = current.director
    return owns(current) && !signal.locked && signal.gate == null && signal.ending == null &&
        signal.focus == OpContext.InThread(thread) && signal.mode != DirectorMode.PAUSED &&
        signal.mode != DirectorMode.ENDED
}

private fun ChatPlayback.divider(thread: ThreadId): UnreadDivider? {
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
private fun observeViewport(
    playback: ChatPlayback,
    state: LazyListState,
    thread: ThreadId,
    covered: Boolean,
) {
    val viewport =
        remember(playback, state, thread) {
            VisitViewport(thread) { visible ->
                val frame = playback.session.state.value
                if (playback.owns(frame)) {
                    playback.session.trackReadExposure(thread, frame.playback, DisplayClock, visible)
                }
            }
        }
    observeVisitViewport(viewport, ConversationFocus(thread, covered, AT_BOTTOM)) {
        state.layoutInfo.visibleItemsInfo.mapNotNullTo(mutableSetOf()) { row ->
            (row.key as? Long)?.takeIf { it > ZERO }
        }
    }
}
