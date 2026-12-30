package studio.script.model.seal

import com.sun.management.ThreadMXBean
import org.junit.Test
import studio.kernel.Hash
import studio.kernel.TitleId
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.lang.management.ManagementFactory
import java.security.SecureRandom
import kotlin.experimental.xor
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** A film is watched from anywhere in it, and nobody can take a piece of it away unseen. */
class SealedPiecesTest {
    private val random = SecureRandom()
    private val title = TitleId("mini")
    private val path = "assets/film"
    private val key = bytes(SealedPack.KEY_BYTES)
    private val film = bytes(PIECE * PIECES + SHORT)
    private val sealed = seal(film)
    private val head = sealed.size - film.size - PIECES.inc() * TAG

    private fun bytes(size: Int) = ByteArray(size).also(random::nextBytes)

    private fun seal(plain: ByteArray) =
        SealedPack.seal(plain, SealedPack.TITLE_SLOT, key, bytes(SealedPack.NONCE), title, path)

    private fun stream(
        bytes: ByteArray,
        key: ByteArray = this.key,
    ) = SealedPack.stream(bytes.inputStream(), bytes.size.toLong(), title, path) { key }

    private fun whole(bytes: ByteArray) = SealedPack.read(bytes)?.open(key, title, path)

    /** The sealed piece of this number, with its tag. */
    private fun piece(number: Int) =
        head + number * (PIECE + TAG)..<minOf(sealed.size, head + number.inc() * (PIECE + TAG))

    private fun broken(number: Int) =
        sealed.copyOf().also {
            it[piece(number).first] =
                it[piece(number).first] xor ONE_BIT
        }

    /** Computed apart from this code, in Python with HMAC and AES-GCM of its `cryptography` package. */
    @Test
    fun theFormatIsTheOneThatIsWrittenDown() {
        val fixed = ByteArray(SealedPack.KEY_BYTES) { it.toByte() }
        val nonce = fixed.copyOf(SealedPack.NONCE)
        val plain = ByteArray(FIXED_SIZE) { (it % FIXED_ROUND).toByte() }
        assertEquals(FIXED, Hash.sha256(SealedPack.seal(plain, "s1/e03", fixed, nonce, title, "s1/e03.pack")).hex)
        assertEquals(FIXED_EMPTY, SealedPack.seal(ByteArray(EMPTY), "title", fixed, nonce, title, "a").toHexString())
    }

    @Test
    fun everyPlaceCanBeTheFirst() {
        for (place in listOf(EMPTY, PIECE.dec(), PIECE, PIECE + PIECE.inc(), film.size.dec())) {
            assertNotNull(stream(sealed)).use { part ->
                assertEquals(film.size, part.available())
                assertEquals(place.toLong(), part.skip(place.toLong()))
                assertContentEquals(film.copyOfRange(place, film.size), part.readBytes())
                assertEquals(END, part.read())
                assertEquals(EMPTY.toLong(), part.skip(PIECE.toLong()))
            }
        }
    }

    @Test
    fun aHundredKilobytesFromTheMiddleOfAFilmNeedLessThanAMegabyte() {
        val film = bytes(FILM)
        val file = File.createTempFile("film", null).apply { writeBytes(seal(film)) }
        try {
            val read = Counted(file.inputStream())
            val part = ByteArray(PART)
            val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
            val before = threads.currentThreadAllocatedBytes
            val stream = SealedPack.stream(read, file.length(), title, path) { key }
            assertNotNull(stream).use {
                it.skip(MIDDLE.toLong())
                var got = EMPTY
                while (got < PART) got += it.read(part, got, PART - got)
            }
            val used = threads.currentThreadAllocatedBytes - before
            assertContentEquals(film.copyOfRange(MIDDLE, MIDDLE + PART), part)
            assertTrue(used < MEGABYTE, "$used bytes of memory")
            assertTrue(read.count < MOST_READ, "${read.count} bytes read")
        } finally {
            file.delete()
        }
    }

    @Test
    fun aChangedExchangedMissingOrCutPieceIsRefused() {
        val (first, second, last) = listOf(EMPTY, FIRST, PIECES).map(::piece)
        val swapped = sealed.copyOf()
        sealed.copyInto(swapped, first.first, second.first, second.last.inc())
        sealed.copyInto(swapped, second.first, first.first, first.last.inc())
        val without = { gone: IntRange -> sealed.copyOf(gone.first) + sealed.copyOfRange(gone.last.inc(), sealed.size) }
        val twice = sealed.copyOf(second.first) + sealed.copyOfRange(first.first, sealed.size)
        val cases =
            listOf(
                swapped,
                without(first),
                without(second),
                without(last),
                twice,
                sealed + sealed.copyOfRange(last.first, sealed.size),
            )
        for ((at, case) in cases.withIndex()) assertNull(whole(case), "case $at")
        for (number in EMPTY..PIECES) {
            assertNull(whole(broken(number)), "piece $number")
        }
        assertContentEquals(film, whole(sealed))
    }

    /** What stands before a broken piece can be watched. The broken one is an error and never the end of the film. */
    @Test
    fun aBrokenPieceIsNeverTheEndOfTheFile() {
        val broken = broken(FIRST)
        for (case in listOf(
            broken,
            sealed.copyOf(piece(PIECES).first),
            sealed.copyOf(piece(FIRST).first.inc()) + ByteArray(PIECE),
        )) {
            val stream = assertNotNull(stream(case))
            assertFailsWith<BrokenSeal> { stream.readBytes() }
            assertFailsWith<BrokenSeal> { stream.read() }
        }
        assertFailsWith<BrokenSeal> { stream(sealed, bytes(SealedPack.KEY_BYTES))?.read() }
        assertNull(stream(sealed, bytes(SHORT)))
        assertNull(stream(film))
    }

    /** The first version had one tag for the whole file. It is told apart by its head, before any key is asked for. */
    @Test
    fun aFileOfAnotherVersionIsNotTried() {
        for (version in listOf(EMPTY, FIRST, PIECES)) {
            val other = sealed.copyOf().also { it[VERSION_AT] = version.toByte() }
            assertNull(SealedPack.read(other))
            assertNull(
                SealedPack.stream(
                    other.inputStream(),
                    other.size.toLong(),
                    title,
                    path,
                ) { fail("a key was asked for") },
            )
        }
    }

    @Test
    fun anEmptyFileIsProvenToBeEmpty() {
        val empty = seal(ByteArray(EMPTY))
        assertContentEquals(ByteArray(EMPTY), whole(empty))
        assertNull(whole(empty.also { it[it.size.dec()] = it.last() xor ONE_BIT }))
    }

    /** A source that is slow and skips only a little, as a compressed one does. */
    private class Counted(
        source: InputStream,
    ) : FilterInputStream(source) {
        var count = EMPTY

        override fun read(
            into: ByteArray,
            offset: Int,
            length: Int,
        ): Int = super.read(into, offset, minOf(length, PIECE / PIECES)).also { count += it }

        override fun skip(count: Long): Long = super.skip(minOf(count, MEGABYTE.toLong()))
    }

    private companion object {
        const val ONE_BIT: Byte = 1
        const val EMPTY = 0
        const val FIRST = 1
        const val END = -1
        const val SHORT = 5
        const val VERSION_AT = 4
        const val PIECES = 3
        const val TAG = 16
        const val PIECE = 64 * 1024
        const val MEGABYTE = 1024 * 1024
        const val FILM = 24 * MEGABYTE
        const val MIDDLE = FILM / 2 + 12_345
        const val PART = 100 * 1024
        const val MOST_READ = 4 * PIECE
        const val FIXED_SIZE = 150_000
        const val FIXED_ROUND = 251
        const val FIXED = "be01d3b1f14efc9091998f9bf149fb07ae52d944952080655b786989ebcb1d62"
        const val FIXED_EMPTY = "5354534c02057469746c65000102030405060708090a0b3eeff9f5ccfb2f517a0756b47c92aef5"
    }
}
