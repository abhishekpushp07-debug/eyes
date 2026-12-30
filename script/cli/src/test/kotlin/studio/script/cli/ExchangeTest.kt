package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.Disk
import studio.script.cli.story.Exchange
import studio.script.cli.story.Seal
import java.io.IOException
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteExisting
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.io.path.setLastModifiedTime
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

/** What is on the disk, and in which order it came there: a power cut may come between any two steps. */
@Suppress("MagicNumber")
class ExchangeTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root: Path by lazy { temporary.newFolder().toPath() }
    private val place: Path by lazy { root.resolve("lamp").also { it.write("e1.txt" to "old") } }

    /** Does what is asked, and writes it down. Fails instead when [no] says so. */
    private inner class Watched(
        private val no: (String) -> Boolean = { false },
    ) : Disk() {
        val steps = mutableListOf<String>()

        private fun step(words: String) {
            if (no(words)) throw IOException("the disk is shut")
            steps.add(words)
        }

        private fun Path.short() = relativeTo(this@ExchangeTest.root).toString()

        override fun force(path: Path) {
            step("force ${path.short()}")
            super.force(path)
        }

        override fun move(
            from: Path,
            to: Path,
        ) {
            step("move ${from.name} ${to.name}")
            super.move(from, to)
        }

        override fun delete(path: Path) {
            step("delete ${path.name}")
            super.delete(path)
        }
    }

    private fun Path.write(vararg files: Pair<String, String>) =
        files.forEach { (name, text) -> resolve(name).also { it.parent.createDirectories() }.writeText(text) }

    private fun state() =
        root
            .toFile()
            .walk()
            .filter { it.isFile }
            .associate { it.relativeTo(root.toFile()).path to it.readText() }

    @Test
    fun theOldFolderGoesOnlyWhenTheNewOneWouldOutliveAPowerCut() {
        val disk = Watched()
        val exchange = Exchange(place, disk)
        exchange.open().write("e2.txt" to "new", "book/a.toml" to "a")
        disk.steps.clear()
        exchange.take()
        val (forced, rest) = disk.steps.partition { it.startsWith("force .lamp.new") }
        assertEquals(
            setOf("", "/e1.txt", "/e2.txt", "/book", "/book/a.toml").map { "force .lamp.new$it" }.toSet(),
            forced.toSet(),
        )
        assertEquals("force .lamp.new", forced.last(), "a folder comes after what is in it")
        assertEquals(forced, disk.steps.take(forced.size), "all of it before the first move")
        assertEquals(
            listOf("move lamp .lamp.old", "force ", "move .lamp.new lamp", "force ", "delete .lamp.old"),
            rest,
        )
        assertEquals(mapOf("lamp/e1.txt" to "old", "lamp/e2.txt" to "new", "lamp/book/a.toml" to "a"), state())
    }

    @Test
    fun whateverTheDiskRefusesTheOldFolderIsInItsPlaceAgain() {
        val before = mapOf("lamp/e1.txt" to "old")
        val steps =
            Watched()
                .also { disk ->
                    Exchange(place, disk).run {
                        open().write("e2.txt" to "new")
                        take()
                    }
                }.steps
        place.toFile().deleteRecursively()
        place.write("e1.txt" to "old")
        // Each step that comes before the new folder stands, refused once: the first and the second time it is asked for.
        for (refused in steps.dropWhile { it.startsWith("delete") }.dropLast(1).distinct()) {
            for (time in 1..steps.count { it == refused }) {
                var left = time
                val exchange = Exchange(place, Watched { it == refused && --left == 0 })
                exchange.open().write("e2.txt" to "new")
                assertFailsWith<IOException>("$refused, $time") { exchange.take() }
                Exchange(place).drop()
                assertEquals(before, state(), "$refused, $time")
            }
        }
    }

    @Test
    fun whatAPowerCutLeftIsWholeAndStaysUntilItIsOnTheDisk() {
        place.toFile().renameTo(root.resolve(".lamp.old").toFile())
        root.resolve(".lamp.new").write("e1.txt" to "new")
        val disk = Watched()
        Exchange(place, disk).settle()
        assertEquals(listOf("move .lamp.new lamp", "force ", "delete .lamp.new", "delete .lamp.old"), disk.steps)
        assertEquals(mapOf("lamp/e1.txt" to "new"), state())
    }

    /** The copy is read back before anything moves: a disk that lies gives no chapter a seal. */
    @Test
    fun aCopyThatCameOutOtherwiseIsNotTaken() {
        val chapter = ChapterFile(1, root.resolve("draft.txt").also { it.writeText("The gate") })
        val lying =
            object : Disk() {
                override fun write(
                    file: Path,
                    bytes: ByteArray,
                ) = super.write(file, if (file.name == "e1.txt") bytes.copyOf().also { it[0]++ } else bytes)
            }
        val season = root.resolve("s1")
        val taken = Seal.take(listOf(chapter), season, disk = lying)
        assertEquals(ProblemCode.IO_PACK_WRITE, assertIs<Outcome.Err>(taken).problems.single().code)
        assertNull(season.toFile().listFiles(), "nothing is there")
        assertEquals("The gate", chapter.file.readText())
    }

    /** She fixes a name in the cast while the chapters are on their way, and saves it. */
    @Test
    fun whatSomebodySavesInTheMeantimeIsNotTakenAway() {
        val later = FileTime.fromMillis(System.currentTimeMillis() + 60_000)
        val saves =
            listOf<Path.() -> Unit>(
                { write("cast.toml" to "typed") },
                { resolve("e1.txt").also { it.writeText("OLD") }.setLastModifiedTime(later) },
                { resolve("e1.txt").deleteExisting() },
            )
        for ((index, save) in saves.withIndex()) {
            place.write("e1.txt" to "old")
            val exchange = Exchange(place)
            exchange.open().write("e2.txt" to "new")
            place.save()
            val before = state().filterKeys { it.startsWith("lamp/") }
            assertFailsWith<IOException>("$index") { exchange.take() }
            exchange.drop()
            assertEquals(before, state(), "$index")
            place.resolve("cast.toml").deleteIfExists()
        }
    }

    /** What is written into the copy of a link would go through it, and nothing could be taken back. */
    @Test
    fun aFolderThatIsALinkIsLeftAlone() {
        place.resolveSibling("elsewhere").write("e1.txt" to "old")
        place.toFile().deleteRecursively()
        place.createSymbolicLinkPointingTo(root.resolve("elsewhere"))
        assertFailsWith<IOException> { Exchange(place).open().write("e2.txt" to "new") }
        assertEquals("old", root.resolve("elsewhere/e1.txt").readText())
        assertFalse(root.resolve("elsewhere/e2.txt").exists())
    }

    /** It takes long, so she types it again in another window. */
    @Test
    fun twoAtOnceDoNotShareAFolder() {
        val first = Exchange(place)
        first.alone {
            first.open().write("e2.txt" to "new")
            assertFails { Exchange(place).alone { Exchange(place).open() } }
            first.take()
        }
        assertEquals(mapOf("lamp/e1.txt" to "old", "lamp/e2.txt" to "new"), state(), "and no lock is left")
        assertEquals("free", Exchange(place).alone { "free" })
    }
}
