package studio.apps.chat.composer

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** The unanswered proof remains on its original message while another line waits to be sent. */
internal fun SessionState.showsDeferredProof(thread: ThreadId): Boolean {
    if (status != SessionStatus.PLAYING || !director.showsWaitingLine(thread)) return false
    // The query withholds the whole prompt until every preceding row has been revealed.
    val prompt = interaction ?: return false
    if (prompt.present != Presentation.PROOF) return false
    val anchor = prompt.anchor
    return if (anchor == null) {
        prompt.context == OpContext.InThread(thread)
    } else {
        anchor.thread == thread && anchor.seq <= director.revealed
    }
}

private fun DirectorState.showsWaitingLine(thread: ThreadId): Boolean {
    if (focus != OpContext.InThread(thread) || locked || gate != null || ending != null) return false
    return when (mode) {
        DirectorMode.WAITING_FOCUS -> true
        DirectorMode.IDLE -> ready != null
        DirectorMode.REVEALING -> composing != null
        else -> false
    }
}
