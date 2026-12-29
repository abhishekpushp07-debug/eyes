package studio.media.video

import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.host.rules.FilmBytes
import studio.media.video.host.rules.FilmFile
import studio.media.video.host.rules.decoderBudget
import studio.media.video.host.rules.seekMillis
import studio.media.video.host.rules.useSmall
import studio.media.video.host.rules.wallMoves
import studio.media.video.host.rules.writtenFrame
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Rates, times and bytes of made-up films.
internal class FilmNumbersTest {
    @Test
    fun everyFrameOfTwoMinutesIsTheFirstToComeAfterItsSeek() {
        for (fps in listOf(24, 25, 30, 50, 60)) {
            for (frame in 0 until 120 * fps) {
                // What is written in a file is cut down or rounded to a microsecond, by whoever wrote it.
                val written = listOf(frame * 1_000_000L / fps, (frame * 1_000_000L + fps - 1) / fps)
                val before = (frame - 1) * 1_000_000L / fps + 1
                val at = seekMillis(frame, fps, stands = -1)
                for (place in listOf(at, seekMillis(frame, fps, stands = at))) {
                    assertTrue(frame == 0 || place * 1_000 > before, "$frame at $fps comes too late")
                    assertTrue(place * 1_000 <= written.min(), "$frame at $fps is jumped over")
                }
                written.forEach { assertEquals(frame, writtenFrame(it, fps)) }
            }
        }
    }

    @Test
    fun aSeekToWhereThePlayerStandsStillMovesIt() {
        assertEquals(2_000, seekMillis(48, 24, stands = 1_999))
        assertEquals(1_999, seekMillis(48, 24, stands = 2_000))
        assertEquals(0, seekMillis(0, 24, stands = 0))
    }

    @Test
    fun theSizeThatIsThereIsTheSizeThatIsTaken() {
        fun sizes(
            small: Boolean,
            large: Boolean,
        ) = ClipRef(AssetId("yard"), small, large, 24, 24).let { listOf(it.useSmall(true), it.useSmall(false)) }
        assertEquals(listOf(true, false), sizes(small = true, large = true))
        assertEquals(listOf(true, true), sizes(small = true, large = false))
        assertEquals(listOf(false, false), sizes(small = false, large = true))
    }

    @Test
    fun aPhoneMovesAsManyFilmsAsItCanCarry() {
        // One GB, two, three, four, six, eight, as phones report them.
        val phones = listOf(950, 1_900, 2_850, 3_850, 5_600, 7_600)

        fun films(tier: String) = phones.map { decoderBudget(tier, it * 1_000_000L) }
        assertEquals(listOf(0, 1, 1, 1, 1, 1), films("LOW"))
        assertEquals(listOf(0, 1, 1, 1, 2, 2), films("STANDARD"))
        assertEquals(films("STANDARD"), films("HIGH"))
        assertEquals(films("LOW"), films("something new"))
        assertEquals(listOf(0, 1), listOf(1_499_999_999L, 1_500_000_000).map { decoderBudget("HIGH", it) })
        assertEquals(listOf(1, 2), listOf(4_999_999_999, 5_000_000_000).map { decoderBudget("HIGH", it) })
        assertEquals(1, decoderBudget("LOW", Long.MAX_VALUE))
        assertEquals(0, decoderBudget("HIGH", -1))
    }

    @Test
    fun aWallStandsOnAWeakPhoneWhateverItsMemoryAndMovesOnTheOthers() {
        val tiers = listOf("LOW", "something new", "STANDARD", "HIGH")
        assertEquals(listOf(false, false, true, true), tiers.map(::wallMoves))
    }

    /** As a sealed pack will do it: from any place, but never beyond the piece it has opened. */
    private class Pieces(
        val film: ByteArray,
        val piece: Int,
    ) : FilmFile {
        val asked = mutableListOf<Long>()
        var closed = 0
        override val length = film.size.toLong()

        override fun read(
            at: Long,
            into: ByteArray,
            offset: Int,
            count: Int,
        ): Int {
            asked += at
            val end = minOf((at / piece + 1).toInt() * piece, film.size)
            val given = minOf(count, end - at.toInt())
            film.copyInto(into, offset, at.toInt(), at.toInt() + given)
            return if (given == 0) -1 else given
        }

        override fun close() {
            closed++
        }
    }

    private val film = ByteArray(100) { it.toByte() }

    private fun FilmBytes.rest(): ByteArray {
        val all = ByteArrayOutputStream()
        val part = ByteArray(33)
        while (true) {
            val count = read(part, 1, 32)
            if (count == -1) return all.toByteArray()
            all.write(part, 1, count)
        }
    }

    @Test
    fun aFilmInPiecesIsReadFromAnyPlace() {
        for (piece in listOf(1, 7, 16, 64, 100, 1_000)) {
            for (from in 0..100) {
                val pieces = Pieces(film, piece)
                val bytes = FilmBytes { pieces }
                assertEquals(100L - from, bytes.open(from.toLong()))
                assertContentEquals(film.copyOfRange(from, 100), bytes.rest())
                assertEquals(-1, bytes.read(ByteArray(4), 0, 4))
                assertTrue(pieces.asked.all { it in from until 100 })
                bytes.close()
                bytes.close()
                assertEquals(1, pieces.closed)
            }
        }
    }

    @Test
    fun aRangeEndsWhereItWasAskedToEnd() {
        val pieces = Pieces(film, 16)
        val bytes = FilmBytes { pieces }
        assertEquals(20, bytes.open(60, most = 20))
        assertContentEquals(film.copyOfRange(60, 80), bytes.rest())
        assertEquals(10, bytes.open(90, most = 20))
        assertEquals(1, pieces.closed)
        assertEquals(0, bytes.open(100))
        assertEquals(0, bytes.rest().size)
        assertFailsWith<EOFException> { bytes.open(101) }
    }

    /** A stream may skip less than it is asked to, and it cannot go back. */
    @Test
    fun aStreamIsAFilmToo() {
        var opened = 0

        fun file() =
            FilmFile.of {
                opened++
                object : ByteArrayInputStream(film) {
                    override fun skip(count: Long) = super.skip(minOf(count, 7))
                }
            }
        val bytes = FilmBytes(::file)
        assertEquals(40, bytes.open(60))
        assertContentEquals(film.copyOfRange(60, 100), bytes.rest())
        assertEquals(1, opened)
        file().use {
            val one = ByteArray(1)
            for (at in listOf(50, 51, 50, 0, 99)) {
                assertEquals(1, it.read(at.toLong(), one, 0, 1))
                assertEquals(at, one[0].toInt())
            }
            assertEquals(-1, it.read(100, one, 0, 1))
        }
        assertEquals(4, opened)
    }

    @Test
    fun aFilmThatIsNotThereIsNoFaultAndOneThatIsCutIs() {
        assertNull(FilmBytes { null }.open(0))
        val cut =
            object : InputStream() {
                override fun available() = 10

                override fun read() = -1
            }
        val bytes = FilmBytes { FilmFile.of { cut } }
        assertEquals(10, bytes.open(0))
        assertFailsWith<EOFException> { bytes.read(ByteArray(4), 0, 4) }
    }
}
