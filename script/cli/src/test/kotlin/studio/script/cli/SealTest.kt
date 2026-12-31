package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.Seal
import studio.script.cli.story.Sealed
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.moveTo
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class SealTest {
    @get:Rule val temporary = TemporaryFolder()
    private val drafts: Path by lazy { temporary.newFolder("drafts").toPath() }
    private val season: Path by lazy { temporary.newFolder("title").toPath().resolve("s1") }

    private fun chapter(
        number: Int,
        bytes: ByteArray,
    ): ChapterFile = ChapterFile(number, drafts.resolve("draft $number.txt").also { it.writeBytes(bytes) })

    private fun chapter(
        number: Int,
        text: String,
    ) = chapter(number, text.encodeToByteArray())

    private fun take(
        vararg chapters: ChapterFile,
        replace: Set<Int> = emptySet(),
    ): Map<String, String> = assertIs<Outcome.Ok<Sealed>>(Seal.take(chapters.toList(), season, replace)).value.sums

    private fun refused(vararg chapters: ChapterFile): List<Problem> =
        assertIs<Outcome.Err>(Seal.take(chapters.toList(), season)).problems

    /** Every file of the title with its bytes, leftovers included. */
    private fun state(): Map<String, String> =
        season.parent
            .toFile()
            .walk()
            .filter { it.isFile }
            .associate { it.relativeTo(season.parent.toFile()).path to Hash.sha256(it.readBytes()).hex }

    @Test
    fun everyByteArrivesAsItWasWritten() {
        val odd =
            listOf(
                "one\r\ntwo\r\n".encodeToByteArray(),
                "\uFEFFwith a mark".encodeToByteArray(),
                "no last line".encodeToByteArray(),
                "मेरे पिता ₹500\n".encodeToByteArray(),
                byteArrayOf(0, -1, -2, 13, 10, 0),
                byteArrayOf(),
            )
        val sums = take(*odd.mapIndexed { index, bytes -> chapter(index + 1, bytes) }.toTypedArray())
        odd.forEachIndexed {
            index,
            bytes,
            ->
            assertContentEquals(bytes, season.resolve("e${index + 1}.txt").readBytes())
        }
        val list = sums.entries.joinToString("") { (name, sum) -> "$sum  $name\n" }
        assertEquals(list, season.resolve(Seal.SUMS).readText())
        assertEquals(Hash.sha256(odd[3]).hex, sums["e4.txt"])
        assertEquals(emptyList(), Seal.broken(season))
        assertEquals(listOf("s1"), season.parent.listDirectoryEntries().map { it.name })
    }

    @Test
    fun oneByteIsNamedByItsFileAndNeverByItsWords() {
        take(chapter(1, "The gate"), chapter(2, "The key"))
        season.resolve("e2.txt").writeText("The kez")
        val fault = Seal.broken(season).single()
        assertEquals(ProblemCode.STORY_SEAL_BROKEN to "e2.txt", fault.code to fault.ref?.file)
        assertFalse("The k" in fault.message)
        assertEquals(listOf(fault), refused(chapter(3, "New")))
        assertFalse(season.resolve("e3.txt").exists())
    }

    @Test
    fun aLostChapterAStrangeOneAndADamagedListAreNamed() {
        take(chapter(1, "a"), chapter(2, "b"))
        season.resolve("e2.txt").moveTo(season.resolve("e3.txt"))
        season.resolve(Seal.SUMS).let { it.writeText(it.readText() + "../e9.txt\n") }
        assertEquals(setOf("e2.txt", "e3.txt", Seal.SUMS), Seal.broken(season).mapNotNull { it.ref?.file }.toSet())
    }

    /** A link points to a file that may be gone tomorrow, so the letters behind it are no chapter of this season. */
    @Test
    fun aLinkIsNoNewNameOfAChapter() {
        take(chapter(1, "a"), chapter(2, "b"))
        val away = season.resolve("e2.txt").moveTo(drafts.resolve("away.txt"))
        season.resolve("two.txt").createSymbolicLinkPointingTo(away)
        val fault = Seal.broken(season, played = listOf("e1.txt", "two.txt")).single()
        assertEquals(ProblemCode.STORY_CHAPTER_GONE to "e2.txt", fault.code to fault.ref?.file)
    }

    @Test
    fun aNewChapterLeavesWhatTheWriterTypedBesideTheOldOnes() {
        take(chapter(1, "a"))
        season.resolve("e1.bind.toml").writeText("mine")
        season
            .resolve("notes")
            .createDirectories()
            .resolve("n.md")
            .writeText("mine too")
        val before = state()
        take(chapter(1, "a"))
        assertEquals(before, state())
        take(chapter(10, "j"), chapter(2, "b"))
        assertEquals(before - "s1/${Seal.SUMS}", state().filterKeys { it in before && it != "s1/${Seal.SUMS}" })
        val names =
            season
                .resolve(Seal.SUMS)
                .readText()
                .lines()
                .dropLast(1)
                .map { it.substringAfter("  ") }
        assertEquals(listOf("e1.txt", "e2.txt", "e10.txt"), names)
    }

    @Test
    fun aSealedChapterIsReplacedOnlyWhenHeSaysSo() {
        take(chapter(1, "old"), chapter(2, "b"))
        val before = state()
        val fault = refused(chapter(1, "new"), chapter(3, "c")).single()
        assertEquals(ProblemCode.STORY_CHAPTER_SEALED to "e1.txt", fault.code to fault.ref?.file)
        assertEquals(before, state())
        take(chapter(1, "new"), chapter(3, "c"), replace = setOf(1))
        assertEquals("new", season.resolve("e1.txt").readText())
        assertEquals(emptyList(), Seal.broken(season))
    }

    /** The list cannot be written, because something else stands in its place. By then the chapters are copied. */
    @Test
    fun aCopyThatFailsHalfWayLeavesEverythingAsItWas() {
        season
            .resolve(Seal.SUMS)
            .createDirectories()
            .resolve("x")
            .writeText("x")
        season.resolve("e1.bind.toml").writeText("mine")
        val before = state()
        assertEquals(ProblemCode.IO_PACK_WRITE, refused(chapter(1, "a")).single().code)
        assertEquals(before, state())
        assertEquals(ProblemCode.IO_PACK_WRITE, refused(ChapterFile(1, drafts.resolve("gone.txt"))).single().code)
        assertEquals(before, state())
    }

    @Test
    fun aPowerCutLeavesTheOldSeasonOrTheNewOne() {
        val (made, old) = listOf("new", "old").map { season.resolveSibling(".s1.$it") }
        take(chapter(1, "a"))
        made.createDirectories().resolve("e1.txt").writeText("half")
        take(chapter(1, "a"))
        assertEquals("a", season.resolve("e1.txt").readText())
        assertFalse(made.exists())

        // Between the two moves: the old season is out of the way, the new one is whole.
        val whole = temporary.newFolder().toPath().resolve("s1")
        assertIs<Outcome.Ok<*>>(Seal.take(listOf(chapter(1, "a"), chapter(2, "b")), whole))
        season.moveTo(old)
        whole.moveTo(made)
        take(chapter(3, "c"))
        assertTrue(listOf("e1.txt", "e2.txt", "e3.txt").all { season.resolve(it).exists() })
        assertEquals(listOf("s1"), season.parent.listDirectoryEntries().map { it.name })

        season.moveTo(old)
        take(chapter(3, "c"))
        assertEquals(emptyList(), Seal.broken(season))
    }
}
