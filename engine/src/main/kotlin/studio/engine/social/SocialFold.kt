package studio.engine.social

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.edit.Wording
import studio.engine.edit.Wordings
import studio.engine.social.Social.Change
import studio.engine.social.Social.CommentView
import studio.engine.social.Social.Entry
import studio.engine.social.Social.Line
import studio.engine.social.Social.Note
import studio.engine.social.Social.PostView
import studio.engine.social.Social.StoryView
import studio.engine.social.Social.Thing
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.Body
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialRow
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine
import studio.engine.edit.Line as EditLine

/** One revealed line of a feed and the operation that made it. A line from before the episode has none. */
internal data class FeedLine(
    val place: PlayerPin,
    val op: StoryLine?,
    val item: Item,
    val words: LineWords? = null,
)

/** What the line with [number] among all [lines] of the season says, by whatever line and episode it was changed. */
internal class LineWords(
    private val wordings: Wordings,
    private val number: Int,
    private val lines: List<FeedLine>,
) {
    val now: Wording? get() = wordings.now(number)

    /** The lines that gave it words, its own first, each with what it said from there on. */
    val all: List<Pair<PlayerPin, Wording?>>
        get() = wordings.sources(number).map { lines[it].place to wordings.asOf(number, it) }
}

/** Puts every change to the message it belongs to. The line that brought it is no entry of its own. */
internal fun List<FeedLine>.worded(
    edits: List<Edit>,
    cast: Cast,
): List<FeedLine> {
    val pages =
        withIndex().groupBy { it.value.place.thread }.mapValues { (_, lines) ->
            Wordings(lines.map { (number, line) -> EditLine(line.op, line.item, number) }, edits, cast)
        }
    return mapIndexedNotNull { number, line ->
        val page = pages.getValue(line.place.thread)
        if (number in page.spent) null else line.copy(words = LineWords(page, number, this))
    }
}

/**
 * All the fold may know. [lines] are revealed lines only, in the order of the season, [tables] those of their episodes and
 * [kept] the player's own pins and those of the story, which are the [given] ones. A pin on the line that brought new words
 * holds these words, one on the message the first.
 */
internal class FeedSource(
    val lines: List<FeedLine>,
    val tables: List<SocialTable>,
    val minute: StoryInstant?,
    val kept: Set<PlayerPin> = emptySet(),
    val given: Set<PlayerPin> = emptySet(),
) {
    private val rows = tables.flatMap { it.rows }.associateBy { it.at }

    fun row(line: FeedLine): SocialRow? = line.op?.let(rows::get)
}

/** Nothing outside [FeedSource] can reach the result, so what is not revealed cannot either. */
internal fun FeedSource.feed(): Social.Feed {
    val hosts = ArrayList<Host>()
    val named = HashMap<String, Host>()
    val notes = ArrayList<Note>()
    val kept = ArrayList<Thing>()
    for (line in lines) {
        val bubble = line.item as? Item.Bubble
        if (bubble == null) {
            notes.add(Note(line.place, line.item))
            continue
        }
        val row = row(line)
        val shown = shown(line, bubble)
        val held = held(line, bubble, shown)
        if (row is Comment) {
            val id = row.id.ifEmpty { shown.name() }
            named[row.on]?.comments?.add(CommentView(id, shown))
            held.mapTo(kept) { CommentView(id, it) }
            continue
        }
        val host = Host(row, shown, held)
        hosts.add(host)
        if (row != null) named[row.id] = host
    }
    val stories = hosts.mapNotNull { it.story(minute) }
    val posts = hosts.filter { it.row !is Story }.map { it.post(minute) }
    for (host in hosts) host.held.mapTo(kept) { host.story(minute, it) ?: host.post(minute, it) }
    val said = lines.said()
    return Social.Feed(
        minute = minute,
        entries = (posts + notes).sortedWith(compareBy(newestFirst(said)) { it.place }).toPersistentList(),
        stories = stories.filter { it.leavesARing(minute) }.sortedWith(burning).toPersistentList(),
        kept = kept.sortedByDescending { it.line.at }.toPersistentList(),
        changed = lines.changed(),
        said = said,
    )
}

/** Everything that still says something, comments too, the newest first. What the player kept in other words is a thing of its own. */
internal fun Social.Feed.things(): List<Thing> =
    (kept + entries.filterIsInstance<PostView>() + stories)
        .flatMap { it.comments + it }
        .filter { it.line.body != null }
        .sortedWith(compareBy(newestFirst(said)) { it.line.place })

/** The lines whose words of now stand nowhere in the feed, as those of a story that ended. */
internal fun FeedSource.gone(): Set<PlayerPin> {
    val there = feed().things().mapTo(HashSet()) { it.line.keep }
    return lines.filter { it.item is Item.Bubble && it.wordings().last().first !in there }.mapTo(HashSet()) { it.place }
}

internal fun FeedSource.shown(
    line: FeedLine,
    bubble: Item.Bubble,
): Line {
    val now = line.words?.now
    val sources = line.wordings().map { it.first }
    return Line(
        place = line.place,
        from = bubble.from,
        at = bubble.at,
        body = bubble.body.saying(now),
        kept = sources.any { it in kept },
        change = now?.takeIf { it.before.isNotEmpty() }?.let { Change(it.changedAt, it.text == null) },
        keep = sources.last(),
        given = sources.last() in given,
    )
}

/** The same line in every wording the player took. */
private fun FeedSource.held(
    line: FeedLine,
    bubble: Item.Bubble,
    shown: Line,
): List<Line> =
    line.wordings().filter { (at) -> at in kept }.map { (at, words) ->
        shown.copy(body = bubble.body.saying(words), keep = at, given = at in given)
    }

private fun FeedLine.wordings(): List<Pair<PlayerPin, Wording?>> = words?.all ?: listOf(place to null)

private fun Body.saying(words: Wording?): Body? {
    if (words == null || words.before.isEmpty()) return this
    return words.text?.let(Body::Text)
}

private class Host(
    val row: SocialRow?,
    val line: Line,
    val held: List<Line>,
) {
    val comments = ArrayList<CommentView>()
    private val gone = line.change?.takeIf { it.gone }

    /** What was taken down has no number, no clip and no voice left. What he kept of it stands as in its last minute. */
    fun post(
        now: StoryInstant?,
        line: Line = this.line,
    ): PostView {
        val id = row?.id ?: line.name()
        if (line.body == null) return PostView(id, line, null, null, persistentListOf())
        val likes = (row as? Post)?.likes?.countedAt(last(now))
        return PostView(id, line, likes, row as? Reel, said(now))
    }

    /** What has ended and was not kept has no words, no watchers and no comments left to show by mistake. */
    fun story(
        now: StoryInstant?,
        line: Line = held.lastOrNull()?.takeIf { gone != null } ?: this.line,
    ): StoryView? {
        val row = row as? Story ?: return null
        val life = StoryLife(line.at, row.minutes, gone)
        val left = life.left(now)
        if (line.body == null || (left == GONE && !line.kept)) {
            val empty = line.copy(body = null)
            return StoryView(row.id, empty, life.endsAt, left, row.minutes, persistentListOf(), persistentListOf())
        }
        val until = last(now)
        val seen = row.watchers.filter { until != null && it.at <= until }.toPersistentList()
        return StoryView(row.id, line, life.endsAt, left, row.minutes, seen, said(now))
    }

    private fun last(now: StoryInstant?): StoryInstant? = gone?.at ?: now

    private fun said(now: StoryInstant?): PersistentList<CommentView> {
        val until = last(now).takeIf { gone != null } ?: return comments.toPersistentList()
        return comments.filter { one -> one.line.at.let { it == null || it <= until } }.toPersistentList()
    }
}

/** What nobody gave a name is named by its place. */
private fun Line.name() = "line-${place.episode}-${place.seq}"

private const val GONE = 0

/** The empty ring stands for one story day, so that he who comes to look learns what happened. */
private fun StoryView.leavesARing(now: StoryInstant?): Boolean =
    now == null || endsAt == null || now - endsAt < Story.ONE_DAY

/** The line whose words another line changed. */
private fun List<FeedLine>.changed(): Map<PlayerPin, PlayerPin> =
    flatMap { line -> line.wordings().map { (at) -> at to line.place } }.filter { (at, of) -> at != of }.toMap()

/** The minute of every line. One without a clock was said after the one before it, so it has the minute of that one. */
private fun List<FeedLine>.said(): Map<PlayerPin, StoryInstant?> {
    var minute: StoryInstant? = null
    return associate { line -> line.place to (line.item.at ?: minute).also { minute = it } }
}

private fun newestFirst(said: Map<PlayerPin, StoryInstant?>): Comparator<PlayerPin> =
    compareByDescending<PlayerPin> { said[it] }.thenByDescending { it.episode }.thenByDescending { it.seq }

private val burning = compareBy<StoryView> { !it.up }.thenBy { it.left }.thenByDescending { it.endsAt }
