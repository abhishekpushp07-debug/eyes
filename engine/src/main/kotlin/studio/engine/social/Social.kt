package studio.engine.social

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.director.RevealedWorld
import studio.engine.query.eventText
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.StreamState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.Moment
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.script.model.story.Reel
import studio.script.model.story.Watcher

/** The social app as the story has shown it so far. Everything in here is revealed, or counted from what is. */
public object Social {
    /** What earlier episodes left on the phone. It changes only with the episode, so a screen loads it once for a playback. */
    public class Past internal constructor(
        internal val episodes: List<RevealedWorld>,
    ) {
        public companion object {
            public val None: Past = Past(emptyList())
        }
    }

    /** The story may go on while the disk is read. Only another run has another past. */
    public suspend fun past(session: TitleSession): Past = Past(session.pastEpisodes(session.state.value))

    /** The feed of [app] in this [frame], on the phone in hand. Without [past] it begins with this episode. */
    public fun feed(
        frame: SessionState,
        app: AppId,
        past: Past = Past.None,
    ): Feed = frame.view.feedSource(app, past).feed()

    /** What the page of [who] says beside the posts. Null for somebody who has not said a word here yet, and without a row of the writer. */
    @Suppress("LongParameterList")
    public fun account(
        frame: SessionState,
        app: AppId,
        past: Past,
        who: ContactId,
    ): AccountView? = frame.view.feedSource(app, past).account(who)

    /** What the feed of [app] has to tell the session while it stands open: turn to a page, or this page is read. Null when all is well. */
    public fun attend(
        frame: SessionState,
        app: AppId,
    ): Intent? = frame.attendTo(app)

    /** Whose post or story the words that wait to be put up are a comment on. Null for a post of the player's own character. */
    public fun replyTo(
        frame: SessionState,
        past: Past,
    ): ContactId? = frame.replyTo(past)

    /** The search in [feed]. Build it once for a feed, away from the screen. */
    public fun search(
        frame: SessionState,
        feed: Feed,
    ): Search = SocialSearch(feed, frame.view.raw.cast)

    /** The words of a system line, as a chat has them. Null for one that says nothing. */
    public fun words(
        frame: SessionState,
        note: Item,
    ): String? = frame.view.raw.run { cast.eventText(note, lexicon) }

    /**
     * What one touch on "keep" plays for this line: take it, or give it back. Null when it cannot be done now, or nothing is
     * left to take. What the story kept for him is his for good, so there it is null too.
     */
    public fun keep(
        frame: SessionState,
        line: Line,
    ): Input? = frame.touchKeep(line.keep).takeIf { !line.given && (line.body != null || it is Input.DropPin) }

    /** The same touch for one [picture] of the clip of [post]. The clip is that of the post, whoever asks. */
    public fun keep(
        frame: SessionState,
        post: PostView,
        picture: Int,
    ): Input? = post.reel?.let { frame.touchKeep(post.line.place.copy(part = Moment(it.clip, picture))) }

    /** The pictures the player kept out of the clip of [line], by the number of their frame. */
    public fun frames(
        frame: SessionState,
        line: Line,
    ): PersistentSet<Int> =
        frame.view.raw.inventory.playerPins
            .filter { it.copy(part = null) == line.place }
            .mapNotNullTo(sortedSetOf()) { (it.part as? Moment)?.frame }
            .toPersistentSet()

    /** The [clip] of a reel or a broadcast with its frames and its words. Null when no episode has brought it. */
    public fun film(
        frame: SessionState,
        past: Past,
        clip: AssetId,
    ): FilmDef? =
        (listOf(frame.view) + past.episodes).firstNotNullOfOrNull {
            it.pack?.let(FilmTable.TABLE::of)?.get(clip)
        }

    /** The broadcast that runs on [app], or has just ended. */
    public fun room(
        frame: SessionState,
        app: AppId,
    ): RoomView = frame.room(app)

    /** The conversations that are pages of [app]. */
    public fun pages(
        cast: Cast,
        app: AppId,
    ): PersistentList<ThreadId> = cast.pages(app).map { it.id }.toPersistentList()

    /** Lines of others on the pages of [app] that the player has not had before him, on the phone in his hand. */
    public fun unread(
        frame: SessionState,
        app: AppId,
    ): Int = frame.view.pages(app).sumOf { frame.fresh(it.id).size }

    /** The picture behind an id of a feed, also of an earlier episode. */
    public fun picture(
        frame: SessionState,
        past: Past,
        id: AssetId,
    ): AssetRef? =
        (listOf(frame.view) + past.episodes).firstNotNullOfOrNull { view ->
            view.pack
                ?.header
                ?.assetRefs
                ?.find { it.id == id.value }
        }

    /**
     * One line somebody put up, as it stands now: [body] is null once it ended or was taken down. To keep it is to save [keep], which
     * holds the words of now. [kept] says that the player has it in some wording; what it said then stands in [Feed.kept].
     * [given] says that he has the words of [keep] from the story.
     */
    @Suppress("LongParameterList")
    public data class Line(
        val place: PlayerPin,
        val from: ContactId,
        val at: StoryInstant?,
        val body: Body?,
        val kept: Boolean = false,
        val change: Change? = null,
        val keep: PlayerPin = place,
        internal val given: Boolean = false,
    )

    /** New words at this minute, or taken down when [gone]. */
    public data class Change(
        val at: StoryInstant?,
        val gone: Boolean,
    )

    public interface Search {
        /** The newest first, as in the feed. [Feed.at] leads from a comment to what it stands under. */
        public fun find(text: String): PersistentList<Thing>
    }

    /** Something with a place of its own, which the player can keep. */
    public sealed interface Thing {
        public val id: String
        public val line: Line
        public val comments: PersistentList<CommentView> get() = persistentListOf()
    }

    /** What stands in the feed: a post, or a line of the script that nobody posted. */
    public sealed interface Entry {
        public val place: PlayerPin
        public val at: StoryInstant?
    }

    @Suppress("LongParameterList")
    public data class PostView(
        override val id: String,
        override val line: Line,
        val likes: Long?,
        val reel: Reel?,
        override val comments: PersistentList<CommentView>,
    ) : Thing,
        Entry {
        override val place: PlayerPin get() = line.place
        override val at: StoryInstant? get() = line.at
    }

    public data class CommentView(
        override val id: String,
        override val line: Line,
    ) : Thing

    /** [left] story minutes of [life] remain. At zero it is an empty ring that names only [endsAt]. */
    @Suppress("LongParameterList")
    public data class StoryView(
        override val id: String,
        override val line: Line,
        val endsAt: StoryInstant?,
        val left: Int,
        val life: Int,
        val watchers: PersistentList<Watcher>,
        override val comments: PersistentList<CommentView>,
    ) : Thing {
        public val up: Boolean get() = left > GONE

        /** Somebody took it down before its time was over. */
        public val takenDown: Boolean get() = line.change?.run { gone && at == endsAt } == true
    }

    /**
     * [name] is the page people write on, empty while nobody has written. [said] are their lines, the oldest first, the player's own too.
     * [endedAt] stands as long as the player is told that it is over. [clip] is the picture while it runs.
     */
    @Suppress("LongParameterList")
    public data class RoomView(
        val state: StreamState = StreamState.None,
        val name: String = "",
        val endedAt: StoryInstant? = null,
        val said: PersistentList<Line> = persistentListOf(),
        val clip: AssetId? = null,
    )

    /** [followers] at the minute of the feed. Null when the writer counts none. */
    public data class AccountView(
        val about: String,
        val picture: AssetId?,
        val followers: Long?,
    )

    public data class Note(
        override val place: PlayerPin,
        val item: Item,
    ) : Entry {
        override val at: StoryInstant? get() = item.at
    }

    /**
     * Posts newest first. Stories with the shortest time left first, then the empty rings.
     * [kept] holds what the player has, in the words of the moment he took it, also when it stands nowhere else any more.
     */
    @Suppress("LongParameterList")
    public data class Feed(
        val minute: StoryInstant?,
        val entries: PersistentList<Entry>,
        val stories: PersistentList<StoryView>,
        val kept: PersistentList<Thing>,
        /** The line whose words another line changed. */
        internal val changed: Map<PlayerPin, PlayerPin> = emptyMap(),
        /** When every line was said. */
        internal val said: Map<PlayerPin, StoryInstant?> = emptyMap(),
    ) {
        /** Where a link to one line leads: the thing itself, the one it is a comment on, or the one whose words it changed. */
        public fun at(place: PlayerPin): Thing? {
            val first = first(place)
            return (entries.filterIsInstance<PostView>() + stories).find { thing ->
                thing.line.place == first || thing.comments.any { it.line.place == first }
            }
        }

        /** The line that was put up, for one that changed its words and for a part of it. Every other line is its own. */
        public fun first(place: PlayerPin): PlayerPin = place.copy(part = null).let { changed[it] ?: it }
    }

    private const val GONE = 0
}
