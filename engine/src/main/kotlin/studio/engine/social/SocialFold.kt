package studio.engine.social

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
 * [kept] the player's own pins. A pin on the line that brought new words holds these words, one on the message the first.
 */
internal class FeedSource(
    val lines: List<FeedLine>,
    val tables: List<SocialTable>,
    val minute: StoryInstant?,
    val kept: Set<PlayerPin> = emptySet(),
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
    return Social.Feed(
        minute = minute,
        entries = (posts + notes).sortedWith(newest).toPersistentList(),
        stories = stories.filter { it.life().leavesARing(minute) }.sortedWith(burning).toPersistentList(),
        kept = kept.sortedByDescending { it.line.at }.toPersistentList(),
        changed =
            lines
                .flatMap { line ->
                    line.wordings().map { (at) -> at to line.place }
                }.filter { (at, of) -> at != of }
                .toMap(),
    )
}

/** The lines the feed took away by itself: a story that ended and was not kept, and what stood under it and was not kept either. */
internal fun FeedSource.gone(): Set<PlayerPin> {
    val over = HashSet<String>()
    val gone = HashSet<PlayerPin>()
    for (line in lines) {
        val shown = shown(line, line.item as? Item.Bubble ?: continue)
        val row = row(line)
        val ended = row is Story && row.over(shown, minute)
        if (ended) over.add(row.id)
        if (ended || (row is Comment && row.on in over && shown.keep !in kept)) gone.add(line.place)
    }
    return gone
}

private fun Story.over(
    line: Line,
    now: StoryInstant?,
): Boolean = !line.kept && StoryLife(line.at, minutes).left(now) == GONE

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
    )
}

/** The same line in every wording the player took. */
private fun FeedSource.held(
    line: FeedLine,
    bubble: Item.Bubble,
    shown: Line,
): List<Line> =
    line.wordings().filter { (at) -> at in kept }.map { (at, words) ->
        shown.copy(body = bubble.body.saying(words), keep = at)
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

    fun post(
        now: StoryInstant?,
        line: Line = this.line,
    ): PostView {
        val likes = (row as? Post)?.likes?.countedAt(now)
        return PostView(row?.id ?: line.name(), line, likes, row as? Reel, comments.toPersistentList())
    }

    /** What has ended and was not kept has no words, no watchers and no comments left to show by mistake. */
    fun story(
        now: StoryInstant?,
        line: Line = this.line,
    ): StoryView? {
        val row = row as? Story ?: return null
        val life = StoryLife(line.at, row.minutes)
        val left = life.left(now)
        if (row.over(line, now)) {
            val empty = line.copy(body = null)
            return StoryView(row.id, empty, life.endsAt, left, row.minutes, persistentListOf(), persistentListOf())
        }
        val seen = row.watchers.filter { now != null && it.at <= now }.toPersistentList()
        return StoryView(row.id, line, life.endsAt, left, row.minutes, seen, comments.toPersistentList())
    }
}

/** What nobody gave a name is named by its place. */
private fun Line.name() = "line-${place.episode}-${place.seq}"

private const val GONE = 0

private fun StoryView.life() = StoryLife(line.at, life)

private val newest =
    compareByDescending<Entry> { it.at }.thenByDescending { it.place.episode }.thenByDescending { it.place.seq }

private val burning = compareBy<StoryView> { !it.up }.thenBy { it.left }.thenByDescending { it.endsAt }
