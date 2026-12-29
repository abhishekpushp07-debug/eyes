package studio.script.model.seal

import studio.kernel.TitleId
import java.io.ByteArrayOutputStream
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * One sealed file: magic, version, the name of the key it needs, a nonce, then AES-256-GCM with its tag. The header, the
 * title and the path are authenticated with the body, so a file that was moved, renamed or taken from another title does
 * not open. It wraps the bytes of any file as they are; what is inside is no concern of the seal.
 */
public class SealedPack private constructor(
    /** Which key of the ring opens it: `title`, or the path of the episode without its ending, `s1/e03`. */
    public val slot: String,
    private val bytes: ByteArray,
) {
    /** The plain bytes, or nothing at all. A wrong key, another place and a broken file look the same. */
    public fun open(
        key: ByteArray,
        title: TitleId,
        path: String,
    ): ByteArray? {
        if (key.size != KEY_BYTES) return null
        val start = headerSize(slot)
        val nonce = bytes.copyOfRange(start, start + NONCE)
        val body = start + NONCE
        return try {
            cipher(Cipher.DECRYPT_MODE, key, nonce, place(bytes.copyOf(start), title, path))
                .doFinal(bytes, body, bytes.size - body)
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    public companion object {
        public const val KEY_BYTES: Int = 32
        public const val NONCE: Int = 12
        public const val TITLE_SLOT: String = "title"
        private const val VERSION: Byte = 1
        private const val TAG = 16
        private const val MIN_SLOT = 1
        private const val MAX_SLOT = 64
        private val magic = "STSL".encodeToByteArray()
        private val slotAt = magic.size + Byte.SIZE_BYTES + Byte.SIZE_BYTES
        private val slotName = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*(?:/e[0-9]{2,})?""")

        /** How many bytes longer a sealed file is than the plain one, so a build can be checked without a key. */
        public fun overhead(slot: String): Int = headerSize(slot) + NONCE + TAG

        public fun isSealed(bytes: ByteArray): Boolean =
            bytes.size > magic.size && magic.indices.all { bytes[it] == magic[it] }

        public fun read(bytes: ByteArray): SealedPack? {
            if (!isSealed(bytes) || bytes.size <= slotAt || bytes[magic.size] != VERSION) return null
            val length = bytes[slotAt.dec()].toInt()
            if (length !in MIN_SLOT..MAX_SLOT || bytes.size < slotAt + length + NONCE + TAG) return null
            val slot = String(bytes, slotAt, length, Charsets.US_ASCII)
            return if (slotName.matches(slot)) SealedPack(slot, bytes) else null
        }

        /** The same key must never see the same [nonce] twice. The studio draws it from the system's own source. */
        @Suppress("LongParameterList")
        public fun seal(
            plain: ByteArray,
            slot: String,
            key: ByteArray,
            nonce: ByteArray,
            title: TitleId,
            path: String,
        ): ByteArray {
            require(slotName.matches(slot) && slot.length <= MAX_SLOT && nonce.size == NONCE)
            val header = magic + VERSION + slot.length.toByte() + slot.encodeToByteArray()
            val body = cipher(Cipher.ENCRYPT_MODE, key, nonce, place(header, title, path)).doFinal(plain)
            return header + nonce + body
        }

        private fun headerSize(slot: String) = slotAt + slot.length

        private fun place(
            header: ByteArray,
            title: TitleId,
            path: String,
        ): ByteArray =
            ByteArrayOutputStream()
                .apply {
                    write(header)
                    write(title.value.encodeToByteArray())
                    write('\n'.code)
                    write(path.encodeToByteArray())
                }.toByteArray()

        private fun cipher(
            mode: Int,
            key: ByteArray,
            nonce: ByteArray,
            place: ByteArray,
        ): Cipher {
            require(key.size == KEY_BYTES)
            return Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG * Byte.SIZE_BITS, nonce))
                updateAAD(place)
            }
        }
    }
}
