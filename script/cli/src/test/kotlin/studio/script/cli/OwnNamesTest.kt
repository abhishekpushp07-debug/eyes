package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.IntakeEvening.Companion.chapter
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.charset.Charset
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What her files are called is up to her, in her folder and in the title, and no name costs her a chapter. */
@Suppress("MagicNumber")
class OwnNamesTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { IntakeEvening(temporary.newFolder().toPath()) }

    private fun asked(vararg again: Int): List<String> {
        evening.replace = again.toSet()
        val moved = evening.move()
        assertEquals(emptyList(), moved.faults)
        return moved.questions.filter { it.ask.stops }.map { "${it.doubt.code} ${it.doubt.ref.file}" }
    }

    private fun call(
        old: String,
        new: String,
    ) {
        evening.season.resolve(old).moveTo(evening.season.resolve(new))
        val list = evening.place.resolve("title.toml")
        list.writeText(list.readText().replace("\"$old\"", "\"$new\""))
    }

    private fun played(): List<String> =
        evening.place
            .resolve("title.toml")
            .readText()
            .lines()
            .filter { it.startsWith("file = ") }
            .map { it.substringAfter('"').dropLast(1) }

    /** In the title her second chapter is called e3, for once there was one before it. Then the third one comes. */
    @Test
    fun aNewChapterNeverGetsTheNameOfAnotherOne() {
        for (number in 1..2) evening.file("e$number.txt", chapter(number))
        assertEquals(emptyList(), asked())
        call("e2.txt", "e3.txt")
        assertEquals(emptyList(), asked(2), "it is still the second one")
        evening.file("e3.txt", chapter(3))
        assertEquals(emptyList(), asked())
        assertEquals(listOf("e1.txt", "e3.txt", "e3.story"), played())
        assertEquals(chapter(2), evening.season.resolve("e3.txt").readText())
        assertEquals(chapter(3), evening.season.resolve("e3.story").readText())
        assertEquals(emptyList(), asked(), "and a second time")
    }

    /** Both names that a third chapter could have are those of the first two. Nobody loses a chapter over it. */
    @Test
    fun aNewChapterFindsANameOfItsOwnWhenBothAreTaken() {
        for (number in 1..2) evening.file("e$number.txt", chapter(number))
        assertEquals(emptyList(), asked())
        call("e2.txt", "e3.txt")
        call("e1.txt", "e3.story")
        assertEquals(emptyList(), asked(1, 2))
        evening.file("e3.txt", chapter(3))
        assertEquals(emptyList(), asked())
        val texts = played().map { evening.season.resolve(it).readText() }
        assertEquals((1..3).map { chapter(it) }, texts, "${played()}")
        assertEquals(emptyList(), asked(), "and a second time")
    }

    /** Her first chapter is called e2 there and her second one two. A question about the second must not lead her to the first. */
    @Test
    fun aQuestionNamesTheChapterAsTheTitleCallsIt() {
        for (number in 1..2) evening.file("e$number.txt", chapter(number))
        assertEquals(emptyList(), asked())
        call("e2.txt", "two.txt")
        call("e1.txt", "e2.txt")
        evening.file("e2.txt", chapter(2, "@ Rue\n\n10:00 Rue: Hello.\n10:01 rue: So.\n10:02 ME: Hi."))
        evening.replace = setOf(1, 2)
        val alike = evening.move().questions.single { it.doubt.code == "STORY_NAME_ALIKE" }
        assertEquals(SourceRef("two.txt", 6), alike.doubt.ref)
    }

    /** A computer that knows no Hindi has no file with a Hindi name either. The letters inside are the same everywhere. */
    private fun hindi(name: String) =
        name.takeIf { Charset.forName(System.getProperty("sun.jnu.encoding")).newEncoder().canEncode(it) }
            ?: "Pahla.txt"

    @Test
    fun hindiNamesAndLettersArriveAsTheyAre() {
        val (hers, played) = hindi("पहला अध्याय.txt") to hindi("पहला.txt")
        val text = chapter(1, "@ रीना\n\n10:00 रीना: चाबी ₹500 की है। 🔑\n10:01 ME: ठीक है।")
        evening.file(hers, text)
        assertEquals(emptyList(), asked())
        assertEquals(text, evening.season.resolve("e1.txt").readText())
        call("e1.txt", played)
        assertEquals(emptyList(), asked())
        assertEquals(emptyList(), asked(), "and a second time")
        evening.file(hers, text.replace("चाबी", "कुंजी"))
        assertEquals(listOf("STORY_CHAPTER_SEALED $played"), asked())
        assertEquals(emptyList(), asked(1))
        assertTrue("कुंजी" in evening.season.resolve(played).readText())
        assertFalse(evening.season.resolve("e1.txt").exists())
    }

    /** She points at the folder in the title itself. */
    @Test
    fun theFolderOfTheTitleItselfIsNoTrap() {
        for (number in 1..2) evening.file("e$number.txt", chapter(number))
        assertEquals(emptyList(), asked())
        val before = evening.state()
        val out = ByteArrayOutputStream()
        val words = arrayOf("story", "intake", "titles/lamp/seasons/s1", "--into", "lamp")
        assertEquals(SUCCESS, runCli(words, evening.root, PrintStream(out)), "$out")
        assertEquals(before, evening.state())
    }

    /** One file in two folders, once as it was and once with a letter more. */
    @Test
    fun theSameChapterTwiceIsNeverChosenForHer() {
        evening.file("e1.txt", chapter(1))
        evening.file("e01/e01.txt", chapter(1))
        assertEquals(listOf("STORY_CHAPTER_TWICE the file called 1 and the file called 1"), asked())
        evening.drafts.resolve("e1.txt").deleteExisting()
        assertEquals(emptyList(), asked())
        assertEquals(chapter(1), evening.season.resolve("e1.txt").readText())
    }

    /** Season one lies in a folder of its own. Nobody read it, so nothing has come, and nobody says that something has. */
    @Test
    fun aFolderInsideAFolderIsNotReadInSilence() {
        evening.file("Season 1/e1.txt", chapter(1))
        val (code, said) = evening.type("--play")
        assertEquals(CONTENT_ERROR, code, "$said")
        assertFalse(evening.place.exists())
        assertTrue(said.first().startsWith("It cannot be played tonight."), "$said")
        assertEquals(listOf("STORY_CHAPTER_GAP the folder"), asked())
    }

    /** Half of a chapter's letters are zeros that nobody sees, and neither its name nor its first line tells what it is. */
    @Test
    fun aChapterInAnotherCodingWithoutANumberIsAskedAbout() {
        evening.file("e1.txt", chapter(1))
        val plain = "Here it is.\n\n" + chapter(2).replace("·", "")
        evening.drafts.resolve("The end.txt").writeBytes(plain.toByteArray(Charsets.UTF_16LE))
        assertEquals(listOf("STORY_CHAPTER_UNNAMED a file without a number in its name"), asked())
    }

    @Test
    fun aNumberOfFourDigitsIsNoChapterOfThree() {
        evening.file("e1.txt", chapter(1))
        evening.file("The end.txt", chapter(1234))
        assertEquals(listOf("STORY_CHAPTER_UNNAMED a file without a number in its name"), asked())
    }
}
