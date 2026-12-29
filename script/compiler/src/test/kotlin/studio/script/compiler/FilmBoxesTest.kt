package studio.script.compiler

import org.junit.Test
import studio.script.compiler.assets.FilmFault
import studio.script.compiler.assets.FilmReading
import studio.script.compiler.assets.FilmSize
import studio.script.compiler.assets.clockOf
import studio.script.compiler.assets.faults
import studio.script.compiler.assets.readFilm
import studio.script.compiler.assets.samePictures
import studio.script.model.story.FrameClock
import java.nio.ByteBuffer
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One good film, and what other programs would have written in its place. */
@Suppress("MagicNumber") // Places, ticks and lengths inside one small film.
internal class FilmBoxesTest {
    private val plain = checkNotNull(javaClass.getResourceAsStream("/film/plain.mp4")).use { it.readBytes() }
    private val table = listOf("moov", "trak", "mdia", "minf", "stbl")

    @Test
    fun aFilmWithLongTimesReadsTheSame() {
        val clock = box("mdhd", 1 shl 24, 0, 7, 0, 7, 15_000, 0, 15_000, 0)
        val edits = box("elst", 1 shl 24, 1, 0, 1_000, 0, 0, 1 shl 16)
        val long = plain.put("mdhd", clock, table.take(3)).put("elst", edits, listOf("moov", "trak", "edts"))
        assertEquals(readFilm(plain), readFilm(long))
        assertEquals(FrameClock.of(15, 15), clockOf(plain))
        assertNull(clockOf(plain.copyOf(plain.size / 2)))
    }

    @Test
    fun aFilmThatSaysTwoThingsAtOnceIsBroken() {
        val sizes = plain.box("stsz")
        val last = plain.name("mdat") - 4
        val beyond = ByteBuffer.allocate(16).putInt(1).put("mdat".toByteArray())
        beyond.putLong((1L shl 32) + plain.size - last + 8)
        val films =
            mapOf(
                "two tables of sizes" to plain.put("stsz", sizes + sizes, table),
                "two pictures" to plain.copyOf().also { "vide".toByteArray().copyInto(it, plain.name("soun")) },
                "keys in no order" to plain.put("stss", box("stss", 0, 3, 1, 15, 8), table),
                "four gigabytes too long" to plain.copyOf(last) + beyond.array() + plain.drop(last + 8),
            )
        for ((what, film) in films) assertTrue(readFilm(film) is FilmReading.Broken, what)
    }

    @Test
    fun aFilmThatCannotStartAtItsFirstFrameIsRefused() {
        val late = plain.put("stss", box("stss", 0, 3, 2, 8, 15), table)
        assertEquals(listOf(FilmFault.BIND_FILM_KEYS), readFilm(late).faults(FilmSize.SMALL))
        val times = plain.box("stts")
        for ((shift, faults) in mapOf(0 to emptyList(), 1_000 to listOf(FilmFault.BIND_FILM_CUT))) {
            val shifted = plain.put("stts", times + box("ctts", 0, 1, 15, shift), table)
            "free".toByteArray().copyInto(shifted, shifted.name("edts"))
            assertEquals(faults, readFilm(shifted).faults(FilmSize.SMALL), "$shift")
        }
    }

    @Test
    fun aFrameIsTheSameMomentInBothSizes() {
        val film = readFilm(plain) as FilmReading.Film
        val fast = FilmReading.Film(film.header.run { copy(time = time.copy(fps = 30)) })
        assertEquals(FilmFault.BIND_FILM_PAIR, samePictures(film, fast))
    }

    private fun box(
        name: String,
        vararg numbers: Int,
    ): ByteArray {
        val box = ByteBuffer.allocate(8 + 4 * numbers.size)
        box.putInt(box.capacity()).put(name.toByteArray())
        numbers.forEach(box::putInt)
        return box.array()
    }

    private fun ByteArray.name(box: String): Int = toString(Charsets.ISO_8859_1).indexOf(box)

    private fun ByteArray.box(name: String): ByteArray =
        (name(name) - 4).let { copyOfRange(it, it + ByteBuffer.wrap(this).getInt(it)) }

    /** Puts [box] where the first box called [name] stands; the boxes [around] it grow with it. */
    private fun ByteArray.put(
        name: String,
        box: ByteArray,
        around: List<String>,
    ): ByteArray {
        val old = box(name).size
        val start = name(name) - 4
        val sizes = ByteBuffer.wrap(copyOf())
        for (parent in around) (name(parent) - 4).let { sizes.putInt(it, sizes.getInt(it) + box.size - old) }
        return sizes.array().run { copyOf(start) + box + drop(start + old) }
    }
}
