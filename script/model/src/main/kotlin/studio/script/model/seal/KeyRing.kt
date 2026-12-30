package studio.script.model.seal

import kotlinx.serialization.Serializable
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.script.model.CanonicalJson
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Where a door stands: in which title, which number, and for whom. A ring cannot be carried to another place. */
public data class DoorPlace(
    val title: TitleId,
    val number: Int,
    val mark: BuildMark,
) {
    internal val path: String get() = "door/$number/${mark.value}"

    /** The mark is random and belongs to one invitation, so no two doors share a salt. */
    internal fun salt(): ByteArray = Hash.sha256("$title/$path".encodeToByteArray()).hex.encodeToByteArray()
}

/** One invited player in a build: his number, his mark, and the ring of keys that only his invitation opens. */
@Serializable
public data class Door(
    val number: Int,
    val mark: String,
    val ring: String,
) {
    internal fun place(title: TitleId): DoorPlace? = BuildMark.of(mark)?.let { DoorPlace(title, number, it) }
}

/** The keys of one build, one for each episode and one for what belongs to the whole title. */
public class KeyRing(
    private val keys: Map<String, ByteArray>,
) {
    init {
        require(keys.values.all { it.size == SealedPack.KEY_BYTES })
    }

    public val slots: Set<String> get() = keys.keys

    public operator fun get(slot: String): ByteArray? = keys[slot]

    /**
     * Where a file of the title lies in this build. The compiler names a picture by the digest of its bytes, and by that
     * name whoever owns the same picture could prove that it is in here. The key of the title also makes the keys of its
     * files, out of messages that begin with the head of a [SealedPack] and never with [ASSETS]: a name is no key.
     */
    public fun place(path: String): String {
        if (!path.startsWith(ASSETS)) return path
        val key = SecretKeySpec(keys.getValue(SealedPack.TITLE_SLOT), HMAC)
        val name = Mac.getInstance(HMAC).apply { init(key) }.doFinal(path.encodeToByteArray())
        return ASSETS + name.toHexString()
    }

    /** [nonce] is random and used once. The [key] of the door comes from [Invitation.keyFor]. */
    public fun wrap(
        place: DoorPlace,
        key: ByteArray,
        nonce: ByteArray,
    ): Door {
        val text = keys.mapValues { (_, value) -> Base64.getEncoder().encodeToString(value) }
        val plain = CanonicalJson.encode(rows, text)
        val ring = SealedPack.seal(plain, DOOR_SLOT, key, nonce, place.title, place.path)
        return Door(place.number, place.mark.value, Base64.getEncoder().encodeToString(ring))
    }

    override fun toString(): String = "KeyRing(slots=$slots)"

    public companion object {
        private const val DOOR_SLOT = "door"
        private const val ASSETS = "assets/"
        private const val HMAC = "HmacSHA256"
        private val rows = kotlinx.serialization.serializer<Map<String, String>>()

        /** Nothing for the key of another door, another build or another title. */
        public fun open(
            door: Door,
            key: ByteArray,
            title: TitleId,
        ): KeyRing? {
            val place = door.place(title) ?: return null
            val plain = decode(door.ring)?.let(SealedPack::read)?.open(key, title, place.path) ?: return null
            val keys = SealStatement.parse(rows, plain)?.mapValues { (_, value) -> decode(value) } ?: return null
            if (keys.values.any { it?.size != SealedPack.KEY_BYTES }) return null
            return KeyRing(keys.mapValues { (_, value) -> requireNotNull(value) })
        }
    }
}
