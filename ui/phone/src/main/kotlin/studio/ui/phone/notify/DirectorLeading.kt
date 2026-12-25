package studio.ui.phone.notify

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Notice

/** A nudge belongs to the outstanding request, never to another entry in a banner bundle. */
internal fun Leading<NoticeTarget>.follow(
    state: DirectorState,
    selection: NoticeSelection<NoticeTarget>,
    banner: Arrival<NoticeTarget>?,
    scrollingHistory: Boolean,
    pending: Arrival<NoticeTarget>? = null,
): Leading<NoticeTarget> {
    val source = state.notices.lastOrNull()
    val waiting =
        when {
            state.locked -> null
            pending != null -> pending
            source != null && state.mode == DirectorMode.WAITING_FOCUS -> selection.waitingFor(source, state.revealed)
            else -> null
        }
    val nudge = waiting?.seq?.takeIf { it != banner?.seq && state.nudge?.context == source?.context }
    return advance(waiting, selection.focus, banner, scrollingHistory, nudge)
}

// An input request shares the newest message card for its chat. Keep that route after its banner expires.
private fun NoticeSelection<NoticeTarget>.waitingFor(
    source: Notice,
    revealed: Int,
): Arrival<NoticeTarget>? {
    val id = source.occurrence(revealed) ?: return null
    return notices.lastOrNull {
        val target = it.context as? NoticeTarget.Open
        target != null && (it.seq == id || (source.seq == null && target.context == source.context))
    }
}
