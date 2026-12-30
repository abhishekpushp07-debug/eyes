@file:UseSerializers(AssetIdSerializer::class, ContactIdSerializer::class, InstantSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.AssetIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ir.InstantSerializer

/**
 * What a line of a feed is. Its words, its writer and its minute stay in the script, so whatever is told to nobody yet cannot leak here.
 * A line of a feed that no row names is a plain post, so an unbound title still has its feed.
 */
public sealed interface SocialRow {
    public val id: String
    public val at: StoryLine
}

/** The number that stands under a thing from [at] on, until the next one. */
@Serializable
public data class Tally(
    val at: StoryInstant,
    val count: Long,
) {
    init {
        require(count >= NOTHING) { "count cannot be less than 0" }
    }

    public companion object {
        private const val NOTHING = 0L
    }
}

/** Somebody who opened a story, and when. */
@Serializable
public data class Watcher(
    val who: ContactId,
    val at: StoryInstant,
)

@Serializable
public data class Post(
    @property:Words(false)
    override val id: String,
    override val at: StoryLine,
    @Serializable(with = FrozenListSerializer::class)
    val likes: List<Tally> = emptyList(),
) : SocialRow {
    /** How wide a picture stands in the feed for its height, at least and at most. The middle is shown, the whole of it is one touch away. */
    public companion object {
        public const val TALLEST: Float = 4f / 3f
        public const val WIDEST: Float = 2f
    }
}

/** Gone [minutes] of story time after it was posted, unless the player kept it. */
@Serializable
public data class Story(
    @property:Words(false)
    override val id: String,
    override val at: StoryLine,
    val minutes: Int = ONE_DAY,
    @Serializable(with = FrozenListSerializer::class)
    val watchers: List<Watcher> = emptyList(),
) : SocialRow {
    init {
        require(minutes >= SHORTEST) { "A story stays up for $SHORTEST minutes or more, or hardly anybody meets it" }
    }

    public companion object {
        public const val ONE_DAY: Int = 1_440

        /** The same for a picture in a story. Nothing larger stands behind it. */
        public const val TALLEST: Float = 0.5f
        public const val WIDEST: Float = 1.6f
        private const val SHORTEST = 30
    }
}

/** [words] is what a player reads who cannot see or hear the clip. */
@Serializable
public data class Reel(
    @property:Words(false)
    override val id: String,
    override val at: StoryLine,
    @Shows("clip")
    val clip: AssetId,
    @Shows("image")
    val poster: AssetId,
    @property:Words
    val words: String,
) : SocialRow {
    init {
        require(words.isNotBlank()) { "words: what somebody reads who cannot see or hear the clip" }
    }
}

/** Stands under the row [on]. It needs an [id] only when a question asks for it. */
@Serializable
public data class Comment(
    override val at: StoryLine,
    @property:Words(false)
    val on: String,
    @property:Words(false)
    override val id: String = "",
) : SocialRow

/** What a person's page says beside his posts. Without [followers] none are counted. */
@Serializable
public data class Account(
    val who: ContactId,
    @property:Words
    val about: String = "",
    @Shows("image")
    val picture: AssetId? = null,
    @Serializable(with = FrozenListSerializer::class)
    val followers: List<Tally> = emptyList(),
)

/** The table `social` of an episode. Its field names are the blocks a writer types, `[[post]]` and so on. */
@Serializable
public data class SocialTable(
    @Serializable(with = FrozenListSerializer::class)
    val post: List<Post> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val story: List<Story> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val reel: List<Reel> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val comment: List<Comment> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val account: List<Account> = emptyList(),
) {
    public val rows: List<SocialRow> get() = post + story + reel + comment

    public companion object {
        public val TABLE: StoryTable<SocialTable> = StoryTable("social", serializer(), picture = true)
    }
}
