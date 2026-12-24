package studio.apps.chat.live

import androidx.compose.runtime.Immutable
import studio.apps.chat.timeline.ArrivalKind
import studio.apps.chat.timeline.AutoScroll
import studio.apps.chat.timeline.ScrollRequest
import studio.kernel.ThreadId

@Immutable
internal data class ConversationFocus(
    val visibleThread: ThreadId?,
    val coveredByViewerOrInfo: Boolean,
    val distanceDp: Float,
)

internal sealed interface ArrivalRoute {
    data object Notify : ArrivalRoute

    data object NewRowsChip : ArrivalRoute

    data class Inline(
        val scroll: ScrollRequest,
    ) : ArrivalRoute
}

/** Exactly one destination owns each reveal. Notification playback belongs to the external host. */
internal class ArrivalRouting(
    private val thread: ThreadId,
    private val scroll: AutoScroll,
    private val receive: () -> Unit,
) {
    fun route(
        key: Long,
        focus: ConversationFocus,
    ): ArrivalRoute {
        if (focus.visibleThread != thread) return ArrivalRoute.Notify
        val distance = if (focus.coveredByViewerOrInfo) Float.POSITIVE_INFINITY else focus.distanceDp
        val request = scroll.reveal(key, ArrivalKind.INCOMING, distance)
        receive()
        return if (request == ScrollRequest.Stay) ArrivalRoute.NewRowsChip else ArrivalRoute.Inline(request)
    }
}
