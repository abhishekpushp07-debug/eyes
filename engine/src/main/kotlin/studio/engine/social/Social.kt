package studio.engine.social

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.story.Reel
import studio.script.model.story.Watcher

/** The social app as the story has shown it so far. Everything in here is revealed, or counted from what is. */
public object Social {
    /**
     * One line somebody put up. [body] is null once it ended or was taken down, unless the player had kept it: then it has the words
     * of that moment. [change] is the last thing that happened to it, also to a kept one.
     */
    @Suppress("LongParameterList")
    public data class Line(
        val place: PlayerPin,
        val from: ContactId,
        val at: StoryInstant?,
        val body: Body?,
        val kept: Boolean = false,
        val change: Change? = null,
    )

    /** New words at this minute, or taken down when [gone]. */
    public data class Change(
        val at: StoryInstant?,
        val gone: Boolean,
    )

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
    }

    public data class Note(
        override val place: PlayerPin,
        val item: Item,
    ) : Entry {
        override val at: StoryInstant? get() = item.at
    }

    /**
     * Posts newest first. Stories with the shortest time left first, then the empty rings.
     * [kept] holds what the player has, also when it stands nowhere else any more.
     */
    public data class Feed(
        val minute: StoryInstant?,
        val entries: PersistentList<Entry>,
        val stories: PersistentList<StoryView>,
        val kept: PersistentList<Thing>,
    )

    private const val GONE = 0
}
