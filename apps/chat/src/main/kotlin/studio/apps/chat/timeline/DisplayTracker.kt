package studio.apps.chat.timeline

import android.os.SystemClock
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.apps.chat.ChatRoute
import studio.apps.chat.chatPlayback
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.live.observeVisitViewport
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.thread.unreadAfter
import studio.engine.director.DirectorMode
import studio.engine.query.incomingMessages
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.phone.notify.trackReadExposure
import studio.ui.phone.plugin.AppPluginHost

private const val ZERO = 0L
private const val NO_PIXELS = 0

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
    private var coveredByOverlay = false
    private var height by mutableIntStateOf(Int.MAX_VALUE)
    val viewport = Modifier.onSizeChanged { height = it.height }

    // A reversed list can extend below the visible edge while the player holds it still.
    fun visibleStart(layout: LazyListLayoutInfo): Int =
        maxOf(layout.viewportStartOffset, layout.viewportEndOffset - height)

    // A retained lazy slot can remain attached with its old bounds after it leaves the list.
    fun shows(
        host: AppPluginHost,
        key: Long,
    ): Boolean {
        if (coveredByOverlay || host.chatPlayback() !== playback) return false
        val layout = state.layoutInfo
        val bottom = visibleStart(layout)
        return layout.visibleItemsInfo.any { row ->
            row.key == key && row.offset < layout.viewportEndOffset && row.offset + row.size > bottom
        }
    }

    @Composable
    fun publish(
        messages: RevealedRows,
        player: ContactId,
        covered: Boolean,
        content: @Composable (ArrivalBatch) -> Unit,
    ) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        if (playback != null) {
            observeViewport(playback, this, covered)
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
        SideEffect {
            coveredByOverlay = covered
            batch.commit()
        }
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
    val incoming = state.view.incomingMessages()[thread].orEmpty()
    return unreadAfter(incoming, state.readThrough[thread])
}

internal object DisplayClock : WallClock {
    override fun monotonicMs(): Long = SystemClock.elapsedRealtime()

    override fun epochMs(): Long = System.currentTimeMillis()
}

@Composable
private fun observeViewport(
    playback: ChatPlayback,
    visit: ConversationVisit,
    covered: Boolean,
) {
    val state = visit.state
    val thread = visit.route.threadId
    val viewport =
        remember(playback, state, thread) {
            VisitViewport(thread) { visible ->
                val frame = playback.session.state.value
                if (playback.owns(frame)) {
                    playback.session.trackReadExposure(thread, frame.playback, DisplayClock, visible)
                }
            }
        }
    observeVisitViewport(viewport, ConversationFocus(thread, covered)) {
        val layout = state.layoutInfo
        val bottom = visit.visibleStart(layout)
        layout.visibleItemsInfo.mapNotNullTo(mutableSetOf()) { row ->
            (row.key as? Long)?.takeIf { it > ZERO && layout.exposes(row, bottom) }
        }
    }
}

// Ignore the sliver exposed when the previous bubble loses its trailing gap during a hold.
// Require half a row, or half a viewport for messages taller than the screen.
private fun LazyListLayoutInfo.exposes(
    row: LazyListItemInfo,
    bottom: Int,
): Boolean {
    val start = maxOf(row.offset, bottom)
    val end = minOf(row.offset + row.size, viewportEndOffset)
    val readable = minOf(row.size, viewportEndOffset - bottom)
    val shown = end - start
    return shown > NO_PIXELS && shown >= readable - shown
}
