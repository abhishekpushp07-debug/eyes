@file:UseSerializers(AssetIdSerializer::class, ContactIdSerializer::class, InstantSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.StoryInstant
import studio.script.model.AssetIdSerializer
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ir.InstantSerializer
import studio.script.model.ir.Op

/**
 * What a line of a feed is. Its words, its writer and its minute stay in the script line at [item]:
 * an operation of the episode, or a negative number for a line that stood there before the episode.
 * A line of a feed that no row names is a plain post, so an unbound title still has its feed.
 */
public sealed interface SocialRow {
    public val id: String
    public val item: Int
}

/** The number that stands under a thing from [at] on, until the next one. */
@Serializable
public data class Tally(
    val at: StoryInstant,
    val count: Long,
)

/** Somebody who opened a story, and when. */
@Serializable
public data class Watcher(
    val who: ContactId,
    val at: StoryInstant,
)

@Serializable
public data class Post(
    override val id: String,
    override val item: Int,
    @Serializable(with = FrozenListSerializer::class)
    val likes: List<Tally> = emptyList(),
) : SocialRow

/** Gone [minutes] of story time after it was posted, unless the player kept it. */
@Serializable
public data class Story(
    override val id: String,
    override val item: Int,
    val minutes: Int = ONE_DAY,
    @Serializable(with = FrozenListSerializer::class)
    val watchers: List<Watcher> = emptyList(),
) : SocialRow {
    public companion object {
        public const val ONE_DAY: Int = 1_440
    }
}

/** [words] is what a player reads who cannot see or hear the clip. */
@Serializable
public data class Reel(
    override val id: String,
    override val item: Int,
    val clip: AssetId,
    val poster: AssetId,
    val words: String,
) : SocialRow

/** Stands under the row [on]. */
@Serializable
public data class Comment(
    override val id: String,
    override val item: Int,
    val on: String,
) : SocialRow

/** One person's page. The number of posts is never written here: it is counted from what stands on the page. */
@Serializable
public data class Account(
    val who: ContactId,
    val about: String = "",
    val picture: AssetId? = null,
    @Serializable(with = FrozenListSerializer::class)
    val followers: List<Tally> = emptyList(),
)

/** The table `social` of an episode or of a title. */
@Serializable
public data class SocialTable(
    @Serializable(with = FrozenListSerializer::class)
    val posts: List<Post> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val stories: List<Story> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val reels: List<Reel> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val comments: List<Comment> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val accounts: List<Account> = emptyList(),
) {
    public val rows: List<SocialRow> get() = posts + stories + reels + comments

    public fun encode(): JsonObject = Json.encodeToJsonElement(serializer(), this) as JsonObject

    /** What a comment can stand under. A later episode may still comment on these. */
    public val hosts: Set<String> get() = (posts + stories + reels).mapTo(mutableSetOf()) { it.id }

    /** Everything a compiler or a pack reader must refuse. [ops] is the episode the rows point into. */
    public fun problems(
        ops: List<Op>,
        earlier: Set<String> = emptySet(),
    ): List<Problem> {
        val hosts = hosts + earlier
        return buildList {
            repeated(rows.map { it.id }).forEach { add(refuse("Two social rows are called '$it'")) }
            repeated(rows.map { it.item }).forEach { add(refuse("Two social rows name line $it")) }
            repeated(accounts.map { it.who.value }).forEach { add(refuse("Two pages belong to '$it'")) }
            rows
                .filter { it.item >= FIRST && ops.getOrNull(it.item) !is Op.Say }
                .forEach { add(refuse("'${it.id}' must point at a message, not at line ${it.item}")) }
            comments.filter { it.on !in hosts }.forEach { add(refuse("'${it.id}' stands under unknown '${it.on}'")) }
            stories.filter { it.minutes < SHORTEST }.forEach { add(refuse("Story '${it.id}' must last a minute")) }
            reels.filter { it.words.isBlank() }.forEach { add(refuse("Reel '${it.id}' needs its words")) }
        }
    }

    public companion object {
        public const val NAME: String = "social"
        private const val FIRST = 0
        private const val SHORTEST = 1
        private const val ONCE = 1

        /** An episode without the table has an empty one. */
        public fun read(table: JsonObject?): Outcome<SocialTable> =
            try {
                Outcome.Ok(table?.let { Json.decodeFromJsonElement(serializer(), it) } ?: SocialTable())
            } catch (failure: SerializationException) {
                Outcome.Err(listOf(refuse("The social table cannot be read: ${failure.message}")))
            }

        private fun <T> repeated(values: List<T>): Set<T> =
            values
                .groupingBy { it }
                .eachCount()
                .filterValues { it > ONCE }
                .keys

        private fun refuse(text: String) = Problem(ProblemCode.BIND_INVALID, Severity.ERROR, text)
    }
}
