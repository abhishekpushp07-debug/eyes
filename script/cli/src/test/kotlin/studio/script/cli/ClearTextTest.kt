package studio.script.cli

import org.junit.Test
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class ClearTextTest {
    private val text = ClearText(listOf(PLANTED, "Two \"doors\" and a key"))
    private val noise = ByteArray(NOISE) { (it * it).toByte() }

    @Test
    fun aPlantedLineIsFoundWhereverItLies() {
        val line = PLANTED.encodeToByteArray()
        assertEquals(listOf(BundleHit("a", NOISE.toLong())), text.search("a", noise + line + noise))
        assertEquals("a > packed at $NOISE", text.search("a", noise + gzip(noise + line)).single().file)
        assertEquals("a > deep/b.bin", text.search("a", noise + zip("deep/b.bin", noise + line)).single().file)
        val nested = zip("base.apk", zip("s1/e02.pack", "STPK\u0001".encodeToByteArray() + gzip(line)))
        assertEquals("a > base.apk > s1/e02.pack > packed at 5", text.search("a", nested).single().file)
        for (letters in listOf(Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            assertEquals(ONE, text.search("a", byteArrayOf(ONE.toByte()) + PLANTED.toByteArray(letters)).size)
            assertEquals(ONE, text.search("a", zip("b", PLANTED.uppercase().toByteArray(letters))).size)
        }
        assertEquals(ONE, text.search("a", """{"t":"Two \"doors\" and a key"}""".encodeToByteArray()).size)
        assertTrue(text.search("a", noise + gzip(noise) + zip("b", noise)).isEmpty())
    }

    @Test
    fun aMemberThatBreaksOffIsStillSearched() {
        val whole = gzip(PLANTED.encodeToByteArray() + noise)
        assertEquals(ONE, text.search("a", whole.copyOf(whole.size / TWO)).size)
        assertTrue(text.search("a", whole.copyOf(TWO)).isEmpty())
    }

    @Test
    fun aNameThatIsALineIsNotPrinted() {
        val hits = text.search("a", zip("$PLANTED.txt", PLANTED.encodeToByteArray()))
        assertEquals(TWO, hits.size)
        assertFalse(hits.any { PLANTED in it.file })
    }

    @Test
    fun noLineStandsInASealedTitleAndEveryLineInTheOpenOne() {
        val title = PracticeTitle.compiled()
        val lines = PracticeTitle.folder.lines()
        assertTrue(PracticeTitle.later.filter { it.split(' ').size >= WORDS }.all(lines::contains))
        for (line in lines) {
            val one = ClearText(listOf(line))
            val found = PracticeTitle.folder.files.any { (path, bytes) -> one.search(path, bytes).isNotEmpty() }
            assertTrue(found, "line ${lines.indexOf(line)} is in the open title and was not found")
        }
        val (open, told) = check(title, title)
        assertEquals(CONTENT_ERROR, open)
        assertTrue(lines.none(told::contains))
        assertTrue("In clear: s1/e01.pack > packed at 5, byte" in told, told)

        val sealed = Files.createTempDirectory("sealed-")
        writeFiles(sealed, SealedPractice().build)
        val (closed, said) = check(sealed, title)
        assertEquals(SUCCESS, closed, said)
        val archive = Files.createTempFile("app-", ".apk")
        val build = SealedPractice().build
        Files.write(archive, zip(*build.map { (path, bytes) -> "assets/titles/mini/$path" to bytes }.toTypedArray()))
        assertEquals(SUCCESS, check(archive, title).first)
        Files.write(
            archive,
            zip(
                *PracticeTitle.folder.files
                    .toList()
                    .toTypedArray(),
            ),
        )
        assertNotEquals(SUCCESS, check(archive, title).first)
    }

    private fun check(
        target: Path,
        title: Path,
    ): Pair<Int?, String> {
        val sink = ByteArrayOutputStream()
        val words = arrayOf("seal-check", "$target", "--title", "$title")
        return panelCommand(words, Fixtures.repoRoot(), PrintStream(sink)) to sink.toString()
    }

    private fun gzip(bytes: ByteArray) = packed(::GZIPOutputStream) { it.write(bytes) }

    private fun zip(
        name: String,
        bytes: ByteArray,
    ) = zip(name to bytes)

    private fun zip(vararg files: Pair<String, ByteArray>) =
        packed(::ZipOutputStream) { archive ->
            for ((name, bytes) in files) {
                archive.putNextEntry(ZipEntry(name))
                archive.write(bytes)
                archive.closeEntry()
            }
        }

    private fun <T : OutputStream> packed(
        wrap: (OutputStream) -> T,
        write: (T) -> Unit,
    ): ByteArray = ByteArrayOutputStream().also { out -> wrap(out).use(write) }.toByteArray()

    private companion object {
        const val PLANTED = "He left by night"
        const val NOISE = 300
        const val ONE = 1
        const val TWO = 2
        const val WORDS = 4
    }
}
