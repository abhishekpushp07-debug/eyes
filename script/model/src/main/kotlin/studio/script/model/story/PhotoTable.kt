@file:UseSerializers(AssetIdSerializer::class, InstantSerializer::class, PhoneIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.EncodeDefault.Mode.NEVER
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.PhoneIdSerializer
import studio.script.model.frozenList
import studio.script.model.frozenMap
import studio.script.model.ir.InstantSerializer

private const val KEEP_DAYS = 30
private const val SHORTEST_KEEP = 1
private const val PAIR = 2
private const val FIRST_OP = 0
private const val LAST_DAY = 0L
private const val DAY = 1_440L

/** One picture or clip in the gallery of one phone. What the file says about itself is in [PhotoTable.facts]. */
@OptIn(ExperimentalSerializationApi::class)
@Suppress("LongParameterList")
@Serializable
public data class Photo(
    val asset: AssetId,
    val phone: PhoneId,
    /** Null: it lies among the others, in no album. */
    @EncodeDefault(NEVER) val album: String? = null,
    @EncodeDefault(NEVER) val kind: Kind = Kind.PHOTO,
    /** Frames of one press of the shutter share this name and lie together. */
    @EncodeDefault(NEVER) val burst: String? = null,
    /** The operation whose reveal adds the picture. Null: it was there before the episode began. */
    @EncodeDefault(NEVER) val after: Int? = null,
    /** When the owner threw it away, or will. */
    @EncodeDefault(NEVER) val deleted: StoryInstant? = null,
) {
    @Serializable
    public enum class Kind {
        @SerialName("photo")
        PHOTO,

        @SerialName("screenshot")
        SCREENSHOT,

        @SerialName("clip")
        CLIP,
    }
}

/** The galleries of one episode. Table `photos` of its pack. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@ConsistentCopyVisibility
public data class PhotoTable private constructor(
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(NEVER)
    val albums: List<Album> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(NEVER)
    val photos: List<Photo> = emptyList(),
    /** By file, also for a picture that lies in a chat only. A copy that lost its facts is a file of its own. */
    @Serializable(with = FrozenMapSerializer::class)
    @EncodeDefault(NEVER)
    val facts: Map<AssetId, PictureFacts> = emptyMap(),
    /** Whole days that a phone keeps what was thrown away. */
    @EncodeDefault val keepDays: Int = KEEP_DAYS,
) {
    public constructor(
        albums: Collection<Album>,
        photos: Collection<Photo>,
        facts: Map<AssetId, PictureFacts>,
        keepDays: Int = KEEP_DAYS,
    ) : this(albums.frozenList(), photos.frozenList(), facts.frozenMap(), keepDays)

    @Serializable
    public data class Album(
        val id: String,
        val name: String,
        val phone: PhoneId,
    )

    /** Where the player finds a picture at one minute of the story. */
    public sealed interface Shelf {
        public data object Album : Shelf

        /** Zero is the last day. */
        public data class Bin(
            val daysLeft: Int,
        ) : Shelf

        public data object Gone : Shelf
    }

    /** Midnights count, not hours. Nothing tells of a deletion that is still to come or whose day nobody knows yet. */
    public fun shelf(
        photo: Photo,
        now: StoryInstant?,
    ): Shelf {
        val deleted = photo.deleted
        if (deleted == null || now == null || now < deleted) return Shelf.Album
        val left = keepDays - (now.day() - deleted.day())
        return if (left < LAST_DAY) Shelf.Gone else Shelf.Bin(left.toInt())
    }

    private fun StoryInstant.day(): Long = epochMinute.floorDiv(DAY)

    public fun fault(): String? {
        val homes = albums.associateBy(Album::id)
        return albums.twice(Album::id)?.let { "two albums are called $it" }
            ?: albums.firstNotNullOfOrNull { it.fault() }
            ?: photos.twice { it.phone to it.asset }?.let { (phone, asset) -> "$asset lies twice on phone $phone" }
            ?: facts.firstNotNullOfOrNull { (asset, says) -> says.fault()?.let { "$asset: $it" } }
            ?: photos.firstNotNullOfOrNull { it.fault(homes) }
            ?: burstFault()
            ?: "keepDays must be 1 or more, not $keepDays".takeIf { keepDays < SHORTEST_KEEP }
    }

    private fun Album.fault(): String? =
        when {
            !id.isLine() || !name.isLine() -> "album $id needs an id and a name, one line each"
            photos.none { it.album == id } -> "album $id holds no photo"
            else -> null
        }

    private fun Photo.fault(homes: Map<String, Album>): String? {
        val home = album?.let { homes[it] ?: return "$asset names album $it, which is not there" }
        return when {
            home != null && home.phone != phone -> "$asset is on phone $phone, but album $album is on ${home.phone}"
            after != null && after < FIRST_OP -> "$asset has no moment in the story"
            else -> deletedFault()
        }
    }

    private fun Photo.deletedFault(): String? {
        val made = facts[asset]?.made ?: return null
        if (deleted == null || deleted >= made) return null
        return "$asset was deleted (${deleted.spoken()}) before it was made (${made.spoken()})"
    }

    private fun burstFault(): String? {
        val bursts = photos.filter { it.burst != null }.groupBy { it.burst }.entries
        return bursts.firstNotNullOfOrNull { (name, frames) ->
            when {
                frames.size < PAIR -> "burst $name has one frame, it needs $PAIR or more"
                frames.distinctBy { it.phone to it.album }.size != SHORTEST_KEEP -> "burst $name lies in two places"
                else -> null
            }
        }
    }

    public companion object {
        public val TABLE: StoryTable<PhotoTable> = soundTable("photos", serializer(), PhotoTable::fault)
    }
}
