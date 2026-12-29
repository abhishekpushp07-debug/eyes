package studio.engine.social

import studio.engine.query.incomingMessages
import studio.engine.query.unreadCount
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.interactive
import studio.kernel.AppId
import studio.script.model.ir.OpContext

/**
 * An app of many pages stands open as one feed, and the director waits at one page. So the feed turns to the page where something is about
 * to come, and reads the others one after the other. It never takes the attention away from where the player is.
 */
internal fun SessionState.attendTo(app: AppId): Intent? {
    val pages =
        view.raw.cast
            .pages(app)
            .map { OpContext.InThread(it.id) }
    val here = director.focus
    if (status != SessionStatus.PLAYING || !director.interactive()) return null
    if (here != OpContext.InApp(app) && here !in pages) return null
    val called = director.notices.firstOrNull { it.context in pages }?.context
    return if (called != null && called != here) Intent.Focus(called) else read(pages, here)
}

private fun SessionState.read(
    pages: List<OpContext.InThread>,
    here: OpContext?,
): Intent? {
    val unread = pages.filter { unreadCount(it.id) > NONE }
    val page = unread.find { it == here } ?: unread.firstOrNull() ?: return null
    if (page == here) return Intent.Read(page.id, view.incomingMessages().getValue(page.id).last(), playback)
    return Intent.Focus(page).takeIf { director.composing == null && director.ready == null }
}

private const val NONE = 0
