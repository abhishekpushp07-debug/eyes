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
import studio.script.model.PhoneIdSerializer
import studio.script.model.frozenList
import studio.script.model.ir.InstantSerializer

private const val ALBUM = "album"
private const val PHOTO = "photo"
private const val KEEP_DAYS = 30
private const val ONE = 1
private const val FIRST_LINE = 0
private const val LAST_DAY = 0L
private const val DAY = 1_440L
private const val OWN_FILE = "a copy that lost or changed its facts needs its own file"

/** `[[photo]]`: one picture or clip in the gallery of one phone, and what its file says about itself. */
@OptIn(ExperimentalSerializationApi::class)
@Suppress("LongParameterList")
@Serializable
public data class Photo(
    @Shows("image") val asset: AssetId,
    @EncodeDefault(NEVER) val phone: PhoneId = PhotoTable.ONLY_PHONE,
    /** Null: it lies among the others, in no album. */
    @Words(false) @EncodeDefault(NEVER) val album: String? = null,
    @EncodeDefault(NEVER) val kind: Kind = Kind.PHOTO,
    /** Frames of one press of the shutter share this name and lie together. */
    @Words(false) @EncodeDefault(NEVER) val burst: String? = null,
    /** The line whose reveal adds the picture. Null: it was there before the episode began. */
    @EncodeDefault(NEVER) val at: StoryLine? = null,
    /** When the owner threw it away, or will. */
    @EncodeDefault(NEVER) val deleted: StoryInstant? = null,
    @EncodeDefault(NEVER) val made: StoryInstant? = null,
    @Words @EncodeDefault(NEVER) val device: String? = null,
    @Words @EncodeDefault(NEVER) val place: String? = null,
    @EncodeDefault(NEVER) val edited: Boolean? = null,
) {
    public val after: Int? get() = at?.pc

    /** Null: the file says nothing. */
    internal val facts: PictureFacts?
        get() = PictureFacts(made, null, device, place, edited).takeIf { PictureFacts.Field.entries.any(it::records) }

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

/** The galleries of one episode, as the writer types them. Table `photos` of its pack. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@ConsistentCopyVisibility
public data class PhotoTable private constructor(
    @SerialName("album")
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(NEVER)
    val albums: List<Album> = emptyList(),
    @SerialName("photo")
    @Serializable(with = FrozenListSerializer::class)
    @EncodeDefault(NEVER)
    val photos: List<Photo> = emptyList(),
    /** Whole days that a phone keeps what was thrown away. */
    @EncodeDefault val keepDays: Int = KEEP_DAYS,
) {
    public constructor(
        albums: Collection<Album>,
        photos: Collection<Photo>,
        keepDays: Int = KEEP_DAYS,
    ) : this(albums.frozenList(), photos.frozenList(), keepDays)

    /** By file, because a file carries its facts to every phone and chat. Its first row speaks for it. */
    public val facts: Map<AssetId, PictureFacts> by lazy {
        photos.asReversed().mapNotNull { photo -> photo.facts?.let { photo.asset to it } }.toMap()
    }

    @Serializable
    public data class Album(
        @Words(false) val id: String,
        @Words val name: String,
        @EncodeDefault(NEVER) val phone: PhoneId = ONLY_PHONE,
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
            photos.faults(PHOTO) { it.placeFault(homes) ?: it.factFault() ?: it.burstFault(frames[it.burst]) } +
            keepFault()
    }

    private fun keepFault(): List<RowFault> =
        if (keepDays >=
            ONE
        ) {
            emptyList()
        } else {
            listOf(RowFault("keepDays", -ONE, "keepDays = $keepDays must be 1 or more"))
        }

    private fun Album.fault(): String? =
        when {
            !id.isLine() || !name.isLine() -> "id and name must each be one line of text"
            photos.none { it.album == id } -> "no photo says album = \"$id\", add one or leave the album out"
            else -> null
        }

    private fun Photo.placeFault(homes: Map<String, Album>): String? {
        val home = album?.let { homes[it] ?: return "album = \"$it\" is not there, add an [[album]] with that id" }
        return when {
            after?.let { it < FIRST_LINE } == true -> "at must point to a line of this episode"
            home != null && home.phone != phone -> "album \"$album\" is on phone ${home.phone}, but $asset is on $phone"
            else -> null
        }
    }

    private fun Photo.factFault(): String? =
        when {
            facts?.valid() == false -> "device and place must each be one line of text"
            facts != this@PhotoTable.facts[asset] -> "$asset says something else in another row, $OWN_FILE"
            made == null || deleted == null || made <= deleted -> null
            else -> "deleted = ${deleted.spoken()} is before made = ${made.spoken()}"
        }

    private fun Photo.burstFault(frames: List<Photo>?): String? =
        when {
            frames == null -> null
            burst?.isLine() == false -> "burst must be one line of text"
            kind != Photo.Kind.PHOTO -> "burst holds photos of one camera, and this is a ${kind.name.lowercase()}"
            frames.size == ONE -> "burst = \"$burst\" has one frame, add another or leave the key out"
            frames.any { it.phone != phone || it.album != album } -> "burst = \"$burst\" lies in two albums or phones"
            else -> null
        }

    public companion object {
        /** The phone of a title without a phones table, which is one phone and has no name for it. */
        public val ONLY_PHONE: PhoneId = PhoneId("phone")

        public val TABLE: StoryTable<PhotoTable> =
            wholeTable("photos", serializer(), PhotoTable::faults, picture = true)
    }
}
