package studio.script.model.seal

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.script.model.CanonicalJson
import studio.script.model.TitleIdSerializer

/**
 * The one small file that is signed. It holds the digest of the index, the index holds the digest of every plain file, so
 * one signature stands for the whole folder. It says in clear what a build may say to anybody: which title, which episodes
 * are in it, and how many doors. It names the released episodes and no person, and no digest of a plain file: with that
 * somebody without an invitation could try out what a short paper says.
 */
@Serializable
@Suppress("LongParameterList") // One row for each line of `seal.json`.
public data class SealStatement(
    @Serializable(with = TitleIdSerializer::class)
    val title: TitleId,
    val version: Int,
    /** SHA-256 of `index.json` as it lies in the folder: in a build with doors it is sealed like every other file. */
    val index: String,
    /** SHA-256 of [FILES_FILE], by which a finished build is checked without any key. The phone does not read it. */
    val files: String,
    /** The slots of the episodes that are here, in the order of play. What is not released is not named either. */
    val episodes: List<String>,
    /** The language of the title. The door speaks before anything of the title can be read. */
    val language: String,
    /** Empty in an ordinary release, which is signed and not sealed. */
    val doors: List<Door> = emptyList(),
) {
    /** A build with doors has every file sealed. There is no build with some files sealed and others open. */
    public val sealed: Boolean get() = doors.isNotEmpty()

    public fun door(number: Int): Door? = doors.firstOrNull { it.number == number }

    /** The key this invitation makes, or nothing when it does not open its door. Slow on purpose: see [Invitation.keyFor]. */
    public fun admit(invitation: Invitation): ByteArray? {
        val door = door(invitation.door) ?: return null
        val key = door.place(title)?.let(invitation::keyFor) ?: return null
        return key.takeIf { KeyRing.open(door, it, title) != null }
    }

    public fun encode(): ByteArray = CanonicalJson.encode(serializer(), this)

    private fun sound(): Boolean =
        version > UNSET && episodes.distinct() == episodes && doors.distinctBy { it.number } == doors &&
            doors.all { it.number in UNSET.inc()..Invitation.DOORS && BuildMark.of(it.mark)?.value == it.mark }

    public companion object {
        public const val FILE: String = "seal.json"
        public const val SIGNATURE_FILE: String = "seal.sig"
        public const val FILES_FILE: String = "seal.files"
        private const val UNSET = 0

        /** What [FILES_FILE] says of a folder: the digest of each file as it lies there, and its place. */
        public fun list(files: Map<String, ByteArray>): ByteArray =
            files
                .toSortedMap()
                .entries
                .joinToString("") { (path, bytes) -> "${Hash.sha256(bytes).hex} $path\n" }
                .encodeToByteArray()

        public fun read(bytes: ByteArray): SealStatement? = parse(serializer(), bytes)?.takeIf { it.sound() }

        internal fun <T> parse(
            reader: DeserializationStrategy<T>,
            bytes: ByteArray,
        ): T? =
            try {
                Json.decodeFromString(reader, bytes.decodeToString(throwOnInvalidSequence = true))
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: CharacterCodingException) {
                null
            }
    }
}
