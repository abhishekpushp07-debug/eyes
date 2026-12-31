package studio.engine.social

import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.query.handed
import studio.engine.query.sourceBubble
import studio.engine.session.SessionState
import studio.engine.vm.sourceThread
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.story.EditTable
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine

/** Reads the pages of [app] out of the episodes that were played and out of the running one, up to its last revealed line. */
internal fun RevealedWorld.feedSource(
    app: AppId,
    past: Social.Past,
): FeedSource {
    val views = past.episodes + this
    val packs = views.mapNotNull { it.pack }
    val minute = minute(past)
    val given = views.flatMapTo(HashSet()) { it.given(app) }
    return FeedSource(
        lines =
            lines(pages(app), past)
                .filter { isDue(it.item, minute) }
                .seedsFirst()
                .worded(
                    packs.flatMap {
                        EditTable.TABLE
                            .of(it)
                            ?.edit
                            .orEmpty()
                    },
                    raw.cast,
                ),
        tables = packs.mapNotNull(SocialTable.TABLE::of),
        minute = minute,
        kept = raw.inventory.playerPins.addingAll(given),
        given = given,
    )
}

/** The lines of [app] that the story kept for him in this episode: a pin he was handed by now names each as its source. */
private fun RevealedWorld.given(app: AppId): List<PlayerPin> {
    val pages = raw.cast.pages(app).mapTo(HashSet()) { it.id }
    return raw.inventory.pins.entries.mapNotNull { (id, pin) ->
        val page = sourceThread(pin.source)?.takeIf { it in pages } ?: return@mapNotNull null
        val line = sourceBubble(page, pin).takeIf { pin.grantedSeq <= revealed && raw.handed(id, pin) }
        line?.let { PlayerPin(page, it.seq, raw.episode.episode) }
    }
}

/** The hour of an episode that has not said a word yet is the one it opens with, or else that of the last line played. */
private fun RevealedWorld.minute(past: Social.Past): StoryInstant? =
    storyClock ?: openingMinute ?: past.episodes.asReversed().firstNotNullOfOrNull { it.storyClock }

/**
 * What the feeds of all apps took away by themselves, and what stands on the pages of another phone or is still to come on
 * this one. The phone's own search must not find it either.
 */
internal fun SessionState.goneLines(past: Social.Past): Set<PlayerPin> {
    val tables = (past.episodes + view).mapNotNull { it.pack?.let(SocialTable.TABLE::of) }
    val onePhone = Phones.inHand(this) == null
    if (onePhone && tables.all { it.rows.isEmpty() }) return emptySet()
    val apps =
        view.raw.cast.threads
            .filter { it.kind == ThreadKind.APP }
            .mapTo(mutableSetOf()) { it.host }
    return apps.flatMapTo(mutableSetOf()) { app ->
        val here = view.feedSource(app, past)
        val all = if (onePhone) here.lines else view.lines(view.raw.cast.pages(app), past)
        here.gone() + (all.places() - here.lines.places())
    }
}

private fun List<FeedLine>.places(): Set<PlayerPin> = filter { it.item is Item.Bubble }.mapTo(HashSet()) { it.place }

/** Every episode begins with the seeds of the title. They are the same rows, so only the running one brings them. */
private fun RevealedWorld.lines(
    pages: List<ThreadDef>,
    past: Social.Past,
): List<FeedLine> =
    (past.episodes + this).flatMap { it.lines(pages, from = if (it === this) Int.MIN_VALUE else FIRST_LIVE) }

private fun RevealedWorld.lines(
    pages: List<ThreadDef>,
    from: Int,
): List<FeedLine> {
    val key = raw.episode
    return pages
        .flatMap { page ->
            items(OpContext.InThread(page.id)).filter { it.seq >= from }.map { item ->
                val op = pcOf(item.seq)?.let { StoryLine(key.season, key.episode, it) }
                FeedLine(PlayerPin(page.id, item.seq, key.episode), op, item)
            }
        }.sortedBy { it.place.seq }
}

internal fun Cast.pages(app: AppId): List<ThreadDef> = threads.filter { it.kind == ThreadKind.APP && it.host == app }

private fun List<FeedLine>.seedsFirst() = sortedBy { if (it.place.seq < FIRST_LIVE) BEFORE else it.place.episode }

internal const val FIRST_LIVE = 1
private const val BEFORE = 0
