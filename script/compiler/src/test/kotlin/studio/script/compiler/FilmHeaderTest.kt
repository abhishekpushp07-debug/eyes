package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.TitleId
import studio.script.compiler.assets.FilmFault
import studio.script.compiler.assets.FilmFault.BIND_FILM_BROKEN
import studio.script.compiler.assets.FilmFault.BIND_FILM_CODEC
import studio.script.compiler.assets.FilmFault.BIND_FILM_CUT
import studio.script.compiler.assets.FilmFault.BIND_FILM_KEYS
import studio.script.compiler.assets.FilmFault.BIND_FILM_LENGTH
import studio.script.compiler.assets.FilmFault.BIND_FILM_NOTES
import studio.script.compiler.assets.FilmFault.BIND_FILM_ORDER
import studio.script.compiler.assets.FilmFault.BIND_FILM_PAIR
import studio.script.compiler.assets.FilmFault.BIND_FILM_RATE
import studio.script.compiler.assets.FilmFault.BIND_FILM_SIDE
import studio.script.compiler.assets.FilmHeader
import studio.script.compiler.assets.FilmKind
import studio.script.compiler.assets.FilmReading
import studio.script.compiler.assets.FilmSize
import studio.script.compiler.assets.faults
import studio.script.compiler.assets.readFilm
import studio.script.compiler.assets.samePictures
import studio.script.model.seal.SealedPack
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.file.Files

/** The films are real files of ffmpeg, and facts.tsv is what ffprobe says of them: tools/video/tests/film_fixtures.py. */
@Suppress("MagicNumber") // Frame counts, offsets and sizes of the films beside this test.
internal class FilmHeaderTest {
    private val names = listOf("broadcast", "cut", "long", "narrow", "other", "plain.large", "plain", "uneven", "wild")

    @Test
    fun readsWhatAnotherProgramReadsInTheSameFiles() {
        val told = resource("facts.tsv").decodeToString().trim().lines()
        val read =
            names.map { name ->
                val (picture, time, sound, _, first) = header(name)
                val size = listOf(picture.codec, picture.width, picture.height)
                (listOf(name) + size + listOf(time.frames, time.fps ?: "-", time.keyDistance, sound, first))
                    .joinToString("\t")
            }
        assertEquals(told, read)
        assertEquals(1.0, header("plain").time.seconds, 0.0)
        assertEquals(listOf(77, null, 100), listOf("cut", "other", "wild").map { header(it).picture.profile })
    }

    @Test
    fun bothSizesOfAFilmFromTheHouseToolPass() {
        val small = film("plain")
        val large = film("plain.large")
        assertEquals(emptyList<FilmFault>(), small.faults(FilmSize.SMALL))
        assertEquals(emptyList<FilmFault>(), large.faults(FilmSize.LARGE))
        assertNull(samePictures(small, large))
    }

    /** The films of the practice title, each longer than one piece of a sealed file. */
    @Test
    fun aSealedFilmReadsAsThePlainOne() {
        val (key, nonce) = ByteArray(SealedPack.KEY_BYTES) { 7 } to ByteArray(SealedPack.NONCE) { 5 }
        val title = TitleId("p54")
        for ((name, frames) in listOf("street" to 150, "yard" to 105, "store-one" to 75, "store-two" to 75)) {
            val path = "assets/clip/e1/$name.mp4"
            val plain = Files.readAllBytes(Fixtures.repoRoot().resolve("titles/_fixtures/p54/$path"))
            assertTrue("$name has ${plain.size} bytes", plain.size > PIECE)
            val sealed = SealedPack.seal(plain, "s1/e01", key, nonce, title, path)
            assertEquals(listOf(BIND_FILM_BROKEN), readFilm(sealed).faults(FilmSize.SMALL))
            val opened = checkNotNull(SealedPack.read(sealed)?.open(key, title, path))
            assertEquals(readFilm(plain), readFilm(opened))
            assertEquals(frames, (readFilm(opened) as FilmReading.Film).header.time.frames)
            assertEquals(emptyList<FilmFault>(), readFilm(opened).faults(FilmSize.SMALL))
            assertNull("under another name", SealedPack.read(sealed)?.open(key, title, "$path.old"))
        }
    }

    @Test
    fun eachFaultHasItsOwnName() {
        val found = names.associateWith { film(it).faults(FilmSize.LARGE) }
        val side = BIND_FILM_SIDE
        val expected =
            mapOf(
                "broadcast" to listOf(BIND_FILM_RATE, side),
                "cut" to listOf(BIND_FILM_CUT, side),
                "long" to listOf(side, BIND_FILM_LENGTH),
                "narrow" to listOf(side),
                "other" to listOf(BIND_FILM_CODEC, side),
                "plain.large" to emptyList(),
                "plain" to listOf(side),
                "uneven" to listOf(BIND_FILM_RATE, side),
                "wild" to listOf(BIND_FILM_CODEC, BIND_FILM_KEYS, BIND_FILM_ORDER, side),
            )
        assertEquals(expected, found)
        assertEquals(listOf(BIND_FILM_BROKEN), readFilm(ByteArray(0)).faults(FilmSize.SMALL))
        assertEquals(BIND_FILM_PAIR, samePictures(film("plain"), film("cut")))
    }

    @Test
    fun limitsHoldToTheLastFrame() {
        fun faults(
            seconds: Double,
            keyDistance: Int,
            kind: FilmKind,
        ): List<FilmFault> {
            val plain = header("plain")
            val time = plain.time.copy(seconds = seconds, keyDistance = keyDistance)
            return FilmReading.Film(plain.copy(time = time)).faults(FilmSize.SMALL, kind)
        }
        assertEquals(emptyList<FilmFault>(), faults(90.0, 7, FilmKind.CLIP))
        assertEquals(listOf(BIND_FILM_LENGTH), faults(90 + 1 / 15.0, 7, FilmKind.CLIP))
        assertEquals(emptyList<FilmFault>(), faults(120.0, 7, FilmKind.OPENING))
        assertEquals(listOf(BIND_FILM_LENGTH), faults(120 + 1 / 15.0, 7, FilmKind.OPENING))
        assertEquals(listOf(BIND_FILM_KEYS), faults(1.0, 8, FilmKind.CLIP))
    }

    @Test
    fun longAndOpenBoxSizesReadTheSame() {
        val bytes = resource("plain.mp4")
        val at = bytes.indexOf("mdat") - 4
        val size = ByteBuffer.wrap(bytes).getInt(at)
        assertEquals(bytes.size, at + size)
        val long =
            ByteBuffer
                .allocate(16)
                .putInt(1)
                .put("mdat".toByteArray())
                .putLong(size + 8L)
                .array()
        val open = bytes.copyOf().also { ByteBuffer.wrap(it).putInt(at, 0) }
        val expected = readFilm(bytes)
        assertEquals(expected, readFilm(bytes.copyOf(at) + long + bytes.drop(at + 8)))
        assertEquals(expected, readFilm(open))
    }

    @Test
    fun aListOfEditsMayNotHideAFrameAtEitherEnd() {
        fun whole(
            offset: Int,
            value: Int,
        ): Boolean {
            val bytes = resource("plain.mp4")
            val at = bytes.indexOf("elst") + offset
            return (readFilm(bytes.also { ByteBuffer.wrap(it).putInt(at, value) }) as FilmReading.Film).header.whole
        }
        assertTrue("as it came", whole(offset = 12, value = 1_000))
        assertEquals("the last frame hidden", false, whole(offset = 12, value = 934))
        assertEquals("the first frame hidden", false, whole(offset = 16, value = 1_000))
        assertEquals("a wait before the first", false, whole(offset = 16, value = -1))
        assertEquals("two pieces", false, whole(offset = 8, value = 2))
    }

    /** A phone writes where it stood into the film. Each box around the note grows by its length. */
    @Test
    fun aNoteOfWhoeverMadeTheFilmIsRefusedWhereverItStands() {
        val plain = resource("plain.mp4")
        val place = "+28.6139+077.2090/"
        for (around in listOf(listOf("moov", "udta"), listOf("moov", "udta", "meta", "ilst"), listOf("moov", "trak"))) {
            val note = ByteBuffer.allocate(8 + place.length).putInt(8 + place.length)
            note.put("\u00a9xyz".toByteArray(Charsets.ISO_8859_1)).put(place.toByteArray())
            val sizes = ByteBuffer.wrap(plain.copyOf())
            for (box in around) (plain.indexOf(box) - 4).let { sizes.putInt(it, sizes.getInt(it) + note.capacity()) }
            val end = (plain.indexOf(around.last()) - 4).let { it + ByteBuffer.wrap(plain).getInt(it) }
            val told = sizes.array().run { copyOf(end) + note.array() + drop(end) }
            assertEquals("$around", listOf(BIND_FILM_NOTES), readFilm(told).faults(FilmSize.SMALL))
        }
        plain.indexOf("free").let { "uuid".toByteArray().copyInto(plain, it) }
        assertEquals(listOf(BIND_FILM_NOTES), readFilm(plain).faults(FilmSize.SMALL))
    }

    @Test
    fun falseCountsAndSizesAreFoundWithoutBelievingThem() {
        // The first number after each name is the box's version, the next is a count or a size.
        val places =
            listOf("stsz" to 8, "stsz" to 12, "stts" to 8, "stss" to 8, "stsd" to 8, "stbl" to -4, "moov" to -4)
        for ((box, offset) in places) {
            for (value in listOf(Int.MAX_VALUE, -1, Int.MIN_VALUE)) {
                val bytes = resource("plain.mp4")
                ByteBuffer.wrap(bytes).putInt(bytes.indexOf(box) + offset, value)
                assertTrue("$box $offset $value", readFilm(bytes) is FilmReading.Broken)
            }
        }
    }

    @Test(timeout = 20_000)
    fun aFilmCutAnywhereIsBroken() {
        for (name in names) {
            val bytes = resource("$name.mp4")
            val betweenBoxes = bytes.indexOf("mdat") - 4
            for (length in (0 until bytes.size step 97) + betweenBoxes) {
                assertTrue("$name $length", readFilm(bytes.copyOf(length)) is FilmReading.Broken)
            }
        }
    }

    @Test(timeout = 60_000)
    fun flippedBytesNeverThrowAndNeverHang() {
        var dice = 20261229
        var broken = 0
        for (name in names) {
            val whole = resource("$name.mp4")
            val head = whole.indexOf("moov")
            repeat(5_000) {
                val bytes = whole.copyOf()
                repeat(1 + it % 4) {
                    dice = dice * 1_103_515_245 + 12_345
                    val at = head + (dice ushr 8) % minOf(2_500, bytes.size - head)
                    bytes[at] = (dice ushr 20).toByte()
                }
                val read = readFilm(bytes)
                if (BIND_FILM_BROKEN in read.faults(FilmSize.SMALL)) broken++
            }
        }
        assertTrue("$broken", broken in 5_000..30_000)
    }

    private fun header(name: String): FilmHeader = (film(name) as FilmReading.Film).header

    private fun film(name: String): FilmReading = readFilm(resource("$name.mp4"))

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/film/$name")) { name }.use { it.readBytes() }

    private fun ByteArray.indexOf(box: String): Int = toString(Charsets.ISO_8859_1).indexOf(box)

    private companion object {
        /** One piece of a sealed file, decision 32. */
        const val PIECE = 64 * 1024
    }
}
