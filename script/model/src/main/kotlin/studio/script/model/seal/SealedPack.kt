package studio.script.model.seal

import studio.kernel.TitleId
import java.io.InputStream
import javax.crypto.Cipher
import kotlin.math.min

/**
 * One sealed file: magic, version, the name of the key it needs, a nonce, then the pieces of [PieceCipher]. All of it,
 * the title and the path are bound to the key of the pieces, so a file that was moved, renamed or taken from another
 * title does not open. The path is always the one in the index of the title: under which name the file lies on a disk or
 * comes over a wire is free. It wraps the bytes of any file as they are; what is inside is no concern of the seal.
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
    ): ByteArray? =
        try {
            stream(bytes.inputStream(), bytes.size.toLong(), title, path) { key }?.use { it.whole() }
        } catch (_: BrokenSeal) {
            null
        }

    private fun InputStream.whole(): ByteArray {
        val plain = ByteArray(available())
        var got = NOTHING
        while (got < plain.size) got += read(plain, got, plain.size - got)
        // One more look behind the last byte: it proves that an empty file was meant to be empty.
        read()
        return plain
    }

    public companion object {
        public const val KEY_BYTES: Int = 32
        public const val NONCE: Int = 12
        public const val TITLE_SLOT: String = "title"
        private const val VERSION: Byte = 2
        private const val NOTHING = 0
        private const val MIN_SLOT = 1
        private const val MAX_SLOT = 64
        private const val SEALED_PIECE = PieceCipher.PIECE + PieceCipher.TAG
        private val magic = "STSL".encodeToByteArray()
        private val slotAt = magic.size + Byte.SIZE_BYTES + Byte.SIZE_BYTES
        private val slotName = Regex("""[a-z0-9]+(?:-[a-z0-9]+)*(?:/e[0-9]{2,})?""")

        /** How long the sealed file of [size] plain bytes is. Anybody can work the plain length out of the sealed one. */
        public fun sealedSize(
            size: Long,
            slot: String,
        ): Long = slotAt + slot.length + NONCE + size + PieceCipher.pieces(size) * PieceCipher.TAG

        private fun plainSize(body: Long): Long? {
            val pieces = (body + SEALED_PIECE).dec() / SEALED_PIECE
            val size = body - pieces * PieceCipher.TAG
            return size.takeIf { it >= NOTHING && PieceCipher.pieces(it) == pieces }
        }

        public fun isSealed(bytes: ByteArray): Boolean =
            bytes.size > magic.size && magic.indices.all { bytes[it] == magic[it] }

        public fun read(bytes: ByteArray): SealedPack? {
            val head = head(bytes.inputStream())?.takeIf { plainSize(bytes.size.toLong() - it.size) != null }
            return head?.let { SealedPack(slotOf(it), bytes) }
        }

        /**
         * The plain bytes of the [sealed] file of this [length] as they are asked for, with 64 KiB of them in memory at a
         * time. What is skipped is never opened, so a film can begin in its middle. Null when this is no sealed file or
         * [key] has nothing for its slot. A piece that does not open is a [BrokenSeal], never the end of the file.
         */
        public fun stream(
            sealed: InputStream,
            length: Long,
            title: TitleId,
            path: String,
            key: (String) -> ByteArray?,
        ): InputStream? {
            val head = head(sealed) ?: return null
            val size = plainSize(length - head.size) ?: return null
            val secret = key(slotOf(head))?.takeIf { it.size == KEY_BYTES } ?: return null
            return PieceStream(sealed, size, PieceCipher(secret, head, title, path))
        }

        /** Everything before the first piece, the nonce included. */
        private fun head(sealed: InputStream): ByteArray? {
            val fixed = sealed.exactly(slotAt)?.takeIf { isSealed(it) && it[magic.size] == VERSION } ?: return null
            val length = fixed.last().toInt()
            if (length !in MIN_SLOT..MAX_SLOT) return null
            val head = fixed + (sealed.exactly(length + NONCE) ?: return null)
            return head.takeIf { slotName.matches(slotOf(it)) }
        }

        private fun slotOf(head: ByteArray) = String(head, slotAt, head.size - slotAt - NONCE, Charsets.US_ASCII)

        private fun InputStream.exactly(count: Int): ByteArray? {
            val bytes = ByteArray(count)
            var got = NOTHING
            while (got < count) {
                val more = read(bytes, got, count - got)
                if (more < NOTHING) return null
                got += more
            }
            return bytes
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
            require(slotName.matches(slot) && slot.length <= MAX_SLOT && nonce.size == NONCE && key.size == KEY_BYTES)
            val head = magic + VERSION + slot.length.toByte() + slot.encodeToByteArray() + nonce
            val sealed = head.copyOf(sealedSize(plain.size.toLong(), slot).toInt())
            val cipher = PieceCipher(key, head, title, path)
            val pieces = PieceCipher.pieces(plain.size.toLong()).toInt()
            for (number in NOTHING..<pieces) {
                val from = number * PieceCipher.PIECE
                val size = min(plain.size - from, PieceCipher.PIECE)
                val into = head.size + number * SEALED_PIECE
                cipher.run(
                    Cipher.ENCRYPT_MODE,
                    Piece(number.toLong(), number.inc() == pieces, from, size, into),
                    plain,
                    sealed,
                )
            }
            return sealed
        }
    }
}
