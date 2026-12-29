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

private const val ALBUM = "album"
private const val PHOTO = "photo"
private const val KEEP_DAYS = 30
private const val ONE = 1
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

    public fun faults(): List<RowFault> {
        val homes = albums.associateBy(Album::id)
        val frames = photos.filter { it.burst != null }.groupBy(Photo::burst)
        return albums.repeated(ALBUM, Album::id) { "id = \"${it.id}\" is taken, give each album its own" } +
            albums.faults(ALBUM) { it.fault() } +
            photos.repeated(PHOTO, { it.phone to it.asset }) { "${it.asset} is on phone ${it.phone} already" } +
            photos.faults(PHOTO) { it.placeFault(homes) ?: it.timeFault() ?: it.burstFault(frames[it.burst]) } +
            keepFault()
    }

    private fun keepFault(): List<RowFault> =
        if (keepDays >= ONE) emptyList() else listOf(RowFault(PHOTO, -ONE, "keepDays = $keepDays must be 1 or more"))

    private fun Album.fault(): String? =
        when {
            !id.isLine() || !name.isLine() -> "id and name must each be one line of text"
            photos.none { it.album == id } -> "no photo says album = \"$id\", add one or leave the album out"
            else -> null
        }

    private fun Photo.placeFault(homes: Map<String, Album>): String? {
        val home = album?.let { homes[it] ?: return "album = \"$it\" is not there, add an [[album]] with that id" }
        return when {
            home != null && home.phone != phone -> "album \"$album\" is on phone ${home.phone}, but $asset is on $phone"
            after != null && after < FIRST_OP -> "at must point to a line of the story"
            else -> null
        }
    }

    private fun Photo.timeFault(): String? {
        val says = facts[asset] ?: return null
        val made = says.made
        return when {
            !says.valid() -> "device and place must each be one line of text"
            made == null -> null
            says.sent != null && says.sent < made -> "made = ${made.spoken()} is later than sent, ${says.sent.spoken()}"
            deleted != null && deleted < made -> "deleted = ${deleted.spoken()} is before made = ${made.spoken()}"
            else -> null
        }
    }

    private fun Photo.burstFault(frames: List<Photo>?): String? =
        when {
            frames == null -> null
            frames.size == ONE -> "burst = \"$burst\" has one frame, add another or leave the key out"
            frames.any { it.phone != phone || it.album != album } -> "burst = \"$burst\" lies in two albums or phones"
            else -> null
        }

    public companion object {
        /** The phone of a title without a phones table, which is one phone and has no name for it. */
        public val ONLY_PHONE: PhoneId = PhoneId("phone")

        public val TABLE: StoryTable<PhotoTable> = wholeTable("photos", serializer(), PhotoTable::faults)
    }
}
