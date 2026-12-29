package studio.engine.social

import studio.engine.query.hasPinRoom
import studio.engine.query.incomingMessages
import studio.engine.query.unreadCount
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.interactive
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.script.model.ir.OpContext
import studio.script.model.story.Comment
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine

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
    if (page == here) return view.incomingMessages()[page.id]?.lastOrNull()?.let { Intent.Read(page.id, it, playback) }
    return Intent.Focus(page).takeIf { director.composing == null && director.ready == null }
}

/** What a touch on "keep" plays, also for a line of an earlier evening. Nothing when it is over or there is no room. */
internal fun SessionState.touchKeep(pin: PlayerPin): Input? {
    val earlier = pin.episode.takeIf { it != episode.episode }
    return when {
        !director.interactive() || pin.seq < FIRST_LIVE -> null
        pin in view.raw.inventory.playerPins -> Input.DropPin(pin.thread, pin.seq, pin.part, earlier)
        hasPinRoom(pin.episode) -> Input.SavePin(pin.thread, pin.seq, pin.part, earlier)
        else -> null
    }
}

/**
 * Whose post or story the words of the player's own character are for, while they wait to be put up. Null for a post of his own.
 * He reads the words already, so where they go is no secret.
 */
internal fun SessionState.replyTo(past: Social.Past): ContactId? {
    val views = past.episodes + view
    val rows = views.mapNotNull { it.pack?.let(SocialTable.TABLE::of) }.flatMap { it.rows }
    val next = StoryLine(episode.season, episode.episode, view.raw.cursor.pc)
    val on = (rows.find { it.at == next } as? Comment)?.on ?: return null
    val host = rows.find { it.id == on && it !is Comment }?.at ?: return null
    val there = views.find { it.raw.episode.season == host.season && it.raw.episode.episode == host.episode }
    val seq = there?.playedAt(host.pc) ?: return null
    return there.raw.threads.values
        .firstNotNullOfOrNull { page -> page.items.find { it.seq == seq } as? Item.Bubble }
        ?.from
}

private const val NONE = 0
