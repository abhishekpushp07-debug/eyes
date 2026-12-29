package studio.script.cli

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

internal data class BundleHit(
    val file: String,
    val byteOffset: Long,
)

/**
 * Inspect every decompressed entry. Unpackers for title pack formats can feed the same
 * stream scanner their decoded payloads. Keep source lines and matched snippets out of diagnostics.
 */
internal class BundleTextScan(
    lines: Sequence<String>,
    shortest: Int = MIN_LENGTH,
) {
    private val words = FoldedWords(lines, shortest)

    fun inspect(bundle: File): List<BundleHit> =
        buildList {
            ZipFile(bundle).use { archive ->
                for ((index, entry) in archive.entries().asSequence().withIndex()) {
                    val nameHit = firstHit(entry.name.byteInputStream())
                    val safeName =
                        if (nameHit != NO_HIT ||
                            entry.name.any { it.isISOControl() }
                        ) {
                            "entry-$index"
                        } else {
                            entry.name
                        }
                    if (nameHit != NO_HIT) add(BundleHit(safeName, nameHit))
                    val offset = archive.getInputStream(entry).use { firstHit(it) }
                    if (offset != NO_HIT) add(BundleHit(safeName, offset))
                }
            }
        }

    /** Android resources can contain unaligned UTF-16 strings as well as UTF-8 text. */
    fun firstHit(source: InputStream): Long {
        val scan = StreamScan(words)
        val bytes = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = source.read(bytes)
            if (count == END_OF_STREAM) return NO_HIT
            for (index in BUFFER_START until count) {
                val hit = scan.consume(bytes[index].toInt() and MASK)
                if (hit != NO_HIT) return hit
            }
        }
    }

    private class StreamScan(
        words: FoldedWords,
    ) {
        private val utf8 = Utf8(words.Cursor())
        private val little = Array(PARITIES) { Scalars(words.Cursor()) }
        private val big = Array(PARITIES) { Scalars(words.Cursor()) }
        private var previous = NONE
        private var offset = START

        fun consume(next: Int): Long {
            val hit = utf8.accept(next, offset)
            if (hit != NO_HIT) return hit
            if (previous != NONE) {
                val parity = offset.toInt() and PARITY_MASK
                val le = little[parity].accept(previous or (next shl Byte.SIZE_BITS), offset.dec())
                if (le != NO_HIT) return le
                val be = big[parity].accept((previous shl Byte.SIZE_BITS) or next, offset.dec())
                if (be != NO_HIT) return be
            }
            previous = next
            offset++
            return NO_HIT
        }
    }

    // A DEX string encodes each UTF-16 code unit separately in modified UTF-8.
    // Keep the first byte of a pair, even if the two units cross a read boundary.
    private class Scalars(
        private val cursor: FoldedWords.Cursor,
    ) {
        private var high = NONE
        private var highOffset = START

        fun accept(
            value: Int,
            offset: Long,
        ): Long {
            val prior = high
            high = NONE
            val unit = Character.isBmpCodePoint(value)
            if (prior != NONE && unit && Character.isLowSurrogate(value.toChar())) {
                val point = Character.toCodePoint(prior.toChar(), value.toChar())
                return cursor.accept(point, highOffset)
            }
            if (prior != NONE) cursor.accept(REPLACEMENT, highOffset)
            if (unit && Character.isHighSurrogate(value.toChar())) {
                highOffset = offset
                high = value
                return NO_HIT
            }
            return cursor.accept(value, offset)
        }
    }

    private class Utf8(
        cursor: FoldedWords.Cursor,
    ) {
        private val scalars = Scalars(cursor)
        private var remaining = NO_TAIL
        private var modifiedNull = false
        private var scalar = Character.MIN_CODE_POINT
        private var start = START

        fun accept(
            value: Int,
            offset: Long,
        ): Long {
            if (remaining > NO_TAIL) {
                if (value in CONTINUATIONS && (!modifiedNull || value == CONTINUATIONS_START)) {
                    scalar = (scalar shl TAIL_BITS) or (value and TAIL_MASK)
                    remaining--
                    if (remaining > NO_TAIL) return NO_HIT
                    return scalars.accept(if (Character.isValidCodePoint(scalar)) scalar else REPLACEMENT, start)
                }
                scalars.accept(REPLACEMENT, start)
            }
            if (value < ASCII_END) {
                remaining = NO_TAIL
                return scalars.accept(value, offset)
            }
            start = offset
            // DEX encodes U+0000 as C0 80. No other continuation is valid after C0.
            modifiedNull = value == MODIFIED_NULL_START
            remaining = if (modifiedNull) SINGLE_TAIL else followingBytes(value)
            if (remaining == NO_TAIL) return scalars.accept(REPLACEMENT, offset)
            scalar = value and (TAIL_MASK shr remaining)
            return NO_HIT
        }

        private fun followingBytes(value: Int): Int =
            when (value) {
                in TWO_BYTES -> SINGLE_TAIL
                in THREE_BYTES -> DOUBLE_TAIL
                in FOUR_BYTES -> TRIPLE_TAIL
                else -> NO_TAIL
            }

        private companion object {
            const val TAIL_BITS = 6
            const val TAIL_MASK = 0x3f
            const val ASCII_END = 0x80
            const val NO_TAIL = 0
            const val SINGLE_TAIL = 1
            const val DOUBLE_TAIL = 2
            const val TRIPLE_TAIL = 3
            const val CONTINUATIONS_START = 0x80
            const val CONTINUATIONS_END = 0xbf
            val CONTINUATIONS = CONTINUATIONS_START..CONTINUATIONS_END
            const val MODIFIED_NULL_START = 0xc0
            const val TWO_BYTES_START = 0xc2
            const val TWO_BYTES_END = 0xdf
            val TWO_BYTES = TWO_BYTES_START..TWO_BYTES_END
            const val THREE_BYTES_START = 0xe0
            const val THREE_BYTES_END = 0xef
            val THREE_BYTES = THREE_BYTES_START..THREE_BYTES_END
            const val FOUR_BYTES_START = 0xf0
            const val FOUR_BYTES_END = 0xf4
            val FOUR_BYTES = FOUR_BYTES_START..FOUR_BYTES_END
        }
    }

    private companion object {
        const val START = 0L
        const val BUFFER_START = 0
        const val END_OF_STREAM = -1
        const val PARITY_MASK = 1
        const val PARITIES = 2
        const val MASK = 0xff
        const val REPLACEMENT = 0xfffd
        const val NONE = -1
    }
}
