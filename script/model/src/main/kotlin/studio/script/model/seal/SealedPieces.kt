package studio.script.model.seal

import studio.kernel.TitleId
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.min

/** The file is not the one that was sealed: another key, another place, or changed, cut or exchanged bytes. */
public class BrokenSeal : IOException("The seal is broken")

/**
 * The known STREAM construction, as in the file format of age, over AES-256-GCM. Every file has a key of its own, made
 * from the key of its episode, its nonce, its header and its place. Under it each piece is sealed alone; its nonce is its
 * number, and one more byte that is set for the last one. So no piece can be changed, moved, left out or cut off, and
 * each can be opened without the others.
 */
internal class PieceCipher(
    key: ByteArray,
    head: ByteArray,
    title: TitleId,
    path: String,
) {
    private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    private val key =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, algorithm))
            update(head)
            SecretKeySpec(doFinal("${title.value}\n$path".encodeToByteArray()), "AES")
        }

    fun run(
        mode: Int,
        piece: Piece,
        from: ByteArray,
        into: ByteArray,
    ): Int {
        val nonce = ByteBuffer.allocate(SealedPack.NONCE).putLong(NUMBER_AT, piece.number)
        if (piece.last) nonce.put(LAST_AT, LAST)
        cipher.init(mode, key, GCMParameterSpec(TAG * Byte.SIZE_BITS, nonce.array()))
        return cipher.doFinal(from, piece.from, piece.size, into, piece.into)
    }

    companion object {
        const val PIECE = 64 * 1024
        const val TAG = 16
        private const val NUMBER_AT = 3
        private const val LAST_AT = 11
        private const val LAST: Byte = 1

        /** An empty file has one empty piece, so that its emptiness is proven as well. */
        fun pieces(plain: Long): Long = ((plain + PIECE).dec() / PIECE).coerceAtLeast(FIRST)

        private const val FIRST = 1L
    }
}

/** Where a piece lies in the array that is read, and where it goes. */
internal class Piece(
    val number: Long,
    val last: Boolean,
    val from: Int,
    val size: Int,
    val into: Int,
)

/** The plain bytes, opened piece by piece. A [skip] costs nothing: what lies between is neither read nor opened. */
internal class PieceStream(
    private val sealed: InputStream,
    private val size: Long,
    private val cipher: PieceCipher,
) : InputStream() {
    private val closed = ByteArray(min(size, PieceCipher.PIECE.toLong()).toInt() + PieceCipher.TAG)
    private val plain = ByteArray(closed.size)
    private val last = PieceCipher.pieces(size).dec()
    private var held = NONE
    private var at = START
    private var broken = false

    override fun available(): Int = min(size - at, Int.MAX_VALUE.toLong()).toInt()

    override fun skip(count: Long): Long {
        val step = count.coerceIn(START, size - at)
        at += step
        return step
    }

    override fun read(): Int {
        val one = ByteArray(SINGLE)
        return if (read(one) == END) END else one.first().toUByte().toInt()
    }

    override fun read(
        into: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (length == NOTHING) return NOTHING
        if (broken) throw BrokenSeal()
        val number = min(at / PieceCipher.PIECE, last)
        if (number != held) hold(number)
        if (at == size) return END
        val from = (at % PieceCipher.PIECE).toInt()
        val count = min(min(length, PieceCipher.PIECE - from).toLong(), size - at).toInt()
        plain.copyInto(into, offset, from, from + count)
        at += count
        return count
    }

    /** After a piece that does not open nothing more is given out, not even to somebody who tries again. */
    private fun hold(number: Long) {
        broken = true
        pass((number - held).dec() * (PieceCipher.PIECE + PieceCipher.TAG))
        val rest = min(size - number * PieceCipher.PIECE, PieceCipher.PIECE.toLong())
        val length = rest.toInt() + PieceCipher.TAG
        fill(length)
        try {
            cipher.run(Cipher.DECRYPT_MODE, Piece(number, number == last, NOTHING, length, NOTHING), closed, plain)
        } catch (_: GeneralSecurityException) {
            throw BrokenSeal()
        }
        held = number
        broken = false
    }

    private fun fill(length: Int) {
        var got = NOTHING
        while (got < length) {
            val count = sealed.read(closed, got, length - got)
            if (count == END) throw BrokenSeal()
            got += count
        }
    }

    /** A stream may skip less than it was asked to, or nothing at all without being at its end. */
    private fun pass(count: Long) {
        var left = count
        while (left > START) {
            val step = sealed.skip(left)
            if (step <= START && sealed.read() == END) throw BrokenSeal()
            left -= step.coerceAtLeast(LEAST)
        }
    }

    override fun close(): Unit = sealed.close()

    private companion object {
        const val START = 0L
        const val LEAST = 1L
        const val NOTHING = 0
        const val SINGLE = 1
        const val NONE = -1L
        const val END = -1
    }
}
