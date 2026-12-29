package studio.engine.social

import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.story.EditTable
import studio.script.model.story.FilmTable
import studio.script.model.story.SocialTable
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable

/** Reads the pages of [app] out of the episodes that were played and out of the running one, up to its last revealed line. */
internal fun SessionState.feedSource(
    app: AppId,
    past: Social.Past,
): FeedSource {
    val views = past.episodes + view
    val packs = views.mapNotNull { it.pack }
    // Every episode begins with the seeds of the title. They are the same rows, so only the running one brings them.
    val lines = views.flatMap { it.lines(app, from = if (it === view) Int.MIN_VALUE else FIRST_LIVE) }
    return FeedSource(
        lines =
            lines
                .seedsFirst()
                .worded(
                    packs.flatMap {
                        EditTable.TABLE
                            .of(it)
                            ?.edit
                            .orEmpty()
                    },
                    view.raw.cast,
                ),
        tables = packs.mapNotNull(SocialTable.TABLE::of),
        minute = view.storyClock,
        kept = view.raw.inventory.playerPins,
    )
}

/** What the feeds of all apps took away by themselves. The phone's own search must not find it either. */
internal fun SessionState.goneLines(past: Social.Past): Set<PlayerPin> {
    val stories =
        (past.episodes + view).any {
            !it.pack
                ?.let(SocialTable.TABLE::of)
                ?.story
                .isNullOrEmpty()
        }
    if (!stories) return emptySet()
    val apps =
        view.raw.cast.threads
            .filter { it.kind == ThreadKind.APP }
            .mapTo(mutableSetOf()) { it.host }
    return apps.flatMapTo(mutableSetOf()) { feedSource(it, past).gone() }
}

private fun RevealedWorld.lines(
    app: AppId,
    from: Int,
): List<FeedLine> {
    val key = raw.episode
    return raw.cast
        .pages(app)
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

/** Read once for each pack, like every table. The films are S04's, and so is their type. */
internal val FILMS = StoryTable(FilmTable.NAME, FilmTable.serializer())
