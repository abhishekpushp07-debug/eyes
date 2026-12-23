package studio.ui.phone.notify

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState

/** A nudge belongs to the outstanding request, never to another entry in a banner bundle. */
internal fun Leading<NoticeTarget>.follow(
    state: DirectorState,
    selection: NoticeSelection<NoticeTarget>,
    banner: Arrival<NoticeTarget>?,
    scrollingHistory: Boolean,
): Leading<NoticeTarget> {
    val source = state.notices.lastOrNull()
    val id = source?.occurrence(state.revealed)
    val waiting =
        if (!state.locked && state.mode == DirectorMode.WAITING_FOCUS) {
            selection.notices.lastOrNull { it.seq == id && it.context is NoticeTarget.Open }
        } else {
            null
        }
    val nudge = waiting?.seq?.takeIf { it != banner?.seq && state.nudge?.context == source?.context }
    return advance(waiting, selection.focus, banner, scrollingHistory, nudge)
}
