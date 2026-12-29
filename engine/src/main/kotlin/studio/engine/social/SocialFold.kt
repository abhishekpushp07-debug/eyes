package studio.engine.social

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.social.Social.CommentView
import studio.engine.social.Social.Entry
import studio.engine.social.Social.Line
import studio.engine.social.Social.Note
import studio.engine.social.Social.PostView
import studio.engine.social.Social.StoryView
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.StoryInstant
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialRow
import studio.script.model.story.SocialTable
import studio.script.model.story.Story

/** One revealed line of a feed and the operation that made it. A line from before the episode has none. */
internal data class FeedLine(
    val place: PlayerPin,
    val op: Int?,
    val item: Item,
)

/**
 * All the fold may know. [lines] are revealed lines only, in the order of the season. [tables] are by episode;
 * [BEFORE] holds the title's own, for the lines that stood there before the first episode.
 */
internal class FeedSource(
    val lines: List<FeedLine>,
    val tables: Map<Int, SocialTable>,
    val minute: StoryInstant?,
    val kept: (FeedLine) -> Boolean = { false },
) {
    private val rows = tables.mapValues { (_, table) -> table.rows.associateBy { it.item } }

    fun row(line: FeedLine): SocialRow? =
        if (line.place.seq <
            BEFORE
        ) {
            rows[BEFORE]?.get(line.place.seq)
        } else {
            line.op?.let { rows[line.place.episode]?.get(it) }
        }

    companion object {
        const val BEFORE = 0
    }
}

/** Nothing outside [FeedSource] can reach the result, so what is not revealed cannot either. */
internal fun FeedSource.feed(): Social.Feed {
    val hosts = ArrayList<Host>()
    val named = HashMap<String, Host>()
    val notes = ArrayList<Note>()
    for (line in lines) {
        val bubble = line.item as? Item.Bubble
        if (bubble == null) {
            notes.add(Note(line.place, line.item))
            continue
        }
        val row = row(line)
        val shown = Line(line.place, bubble.from, bubble.at, bubble.body, kept(line))
        if (row is Comment) {
            named[row.on]?.comments?.add(CommentView(row.id, shown))
            continue
        }
        val host = Host(row, shown)
        hosts.add(host)
        if (row != null) named[row.id] = host
    }
    val stories = hosts.mapNotNull { it.story(minute) }
    val posts = hosts.filter { it.row !is Story }.map { it.post(minute) }
    val kept = (posts + stories).flatMap { listOf(it) + it.comments }.filter { it.line.kept }
    return Social.Feed(
        minute = minute,
        entries = (posts + notes).sortedWith(newest).toPersistentList(),
        stories = stories.filter { it.life().leavesARing(minute) }.sortedWith(burning).toPersistentList(),
        kept = kept.sortedByDescending { it.line.at }.toPersistentList(),
    )
}

private class Host(
    val row: SocialRow?,
    val line: Line,
) {
    val comments = ArrayList<CommentView>()

    fun post(now: StoryInstant?): PostView {
        val likes = (row as? Post)?.likes?.lastOrNull { now != null && it.at <= now }?.count
        val id = row?.id ?: "line-${line.place.episode}-${line.place.seq}"
        return PostView(id, line, likes, row as? Reel, comments.toPersistentList())
    }

    /** What has ended and was not kept has no words, no watchers and no comments left to show by mistake. */
    fun story(now: StoryInstant?): StoryView? {
        val row = row as? Story ?: return null
        val life = StoryLife(line.at, row.minutes)
        val left = life.left(now)
        if (left == GONE && !line.kept) {
            val empty = line.copy(body = null)
            return StoryView(row.id, empty, life.endsAt, left, row.minutes, persistentListOf(), persistentListOf())
        }
        val seen = row.watchers.filter { now != null && it.at <= now }.toPersistentList()
        return StoryView(row.id, line, life.endsAt, left, row.minutes, seen, comments.toPersistentList())
    }
}

private const val GONE = 0

private fun StoryView.life() = StoryLife(line.at, life)

private val newest =
    compareByDescending<Entry> { it.at }.thenByDescending { it.place.episode }.thenByDescending { it.place.seq }

private val burning = compareBy<StoryView> { !it.up }.thenBy { it.left }.thenByDescending { it.endsAt }
