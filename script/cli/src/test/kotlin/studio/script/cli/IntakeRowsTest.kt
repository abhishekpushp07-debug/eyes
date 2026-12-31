package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.check.RuleResult
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What the page of the intake counts, and which lines it names, on chapters of a few lines. */
@Suppress("MagicNumber")
internal class IntakeRowsTest {
    @get:Rule val temporary = TemporaryFolder()
    private val folder: Path get() = temporary.root.toPath()

    private fun chapter(
        number: Int,
        vararg lines: String,
    ) {
        val name = "e0$number"
        val text = listOf("= EP $number | One | 1 Jan 2030 | A day.", *lines, "! 10:00 \u00b7 Tove: Well?")
        folder
            .resolve(name)
            .createDirectories()
            .resolve("$name.txt")
            .writeText(text.joinToString("\n"))
    }

    private fun read(): Intake = readIntake(folder)

    private fun page(): String = read().let { intakePage(it, it.aside(folder)) }

    /** Windows turns `e02.txt` into `e02.txt.txt`, and nothing on the page had said that a chapter was missing. */
    @Test
    fun aChapterThatNobodyReadIsCounted() {
        chapter(1, "@ Tove", "09:00 Tove: The key.")
        folder.resolve("RULES.md").writeText("Places: Gate\n")
        assertFalse("Left aside" in page())
        folder
            .resolve("e02")
            .createDirectories()
            .resolve("e02.txt.txt")
            .writeText("= EP 2")
        folder.resolve("Quagga.txt").writeText("= EP 3")
        val line = page().lines()[4]
        assertContains(line, "Left aside and not read: 1 file and 1 folder. Chapter 2 is read from e02/e02.txt")
        val facts = Json.parseToJsonElement(read().let { intakeJson(it, it.aside(folder)) }).jsonObject
        assertEquals("""{"files":1,"folders":1}""", facts["aside"].toString())
        assertFalse("Quagga" in page())
    }

    /** He holds his phone in both chapters, and she is asked who he is where he does so first. */
    @Test
    fun aPhoneThatNobodyKnowsIsAskedAboutInItsFirstChapterOnly() {
        chapter(1, "# PHONE: Tapir, from 09:00", "@ Tove", "09:00 Tove: The key.")
        chapter(2, "# PHONE: tapir, from 09:00", "@ Tove", "09:00 Tove: The key.")
        assertEquals(listOf(Finding(PHONE_NAME, 1, 2)), read().questions)
    }

    /** The same word twice is one tool to build, on two lines. What can be read is put right after what cannot. */
    @Test
    fun aThingIsCountedOnceAndNamedAtEachOfItsLines() {
        val asks =
            listOf("? RADAR \u00b7 Where?", "- [ok] North => Yes.", "? RADAR \u00b7 And now?", "- [ok] South => Yes.")
        chapter(1, "@ Tove", *asks.toTypedArray(), "09:00 Tove: [video, 1:24]")
        val page = page()
        assertContains(page.lines()[2], "1 place needs a look. 1 thing nobody has built. The rest plays.")
        assertContains(page, "| Thing 1: a prompt of a kind nobody knows | 2 | 1: 3, 5 |")
        assertFalse("Mend those first" in page)
        chapter(1, "@ Tove", "Quagga", "09:00 Tove: Hm\u0007")
        assertContains(page(), "Mend those first")
    }

    @Test
    fun aChapterInTheFolderOfAnotherIsNamed() {
        chapter(1, "@ Tove", "09:00 Tove: The key.")
        folder.resolve("e01/e01.txt").toFile().copyTo(folder.resolve("e02/e02.txt").toFile())
        assertEquals(listOf(Finding(ProblemCode.SEMANTIC_EPISODE_GAP.name, 2, 1)), read().doubtful)
    }

    /** The name of a rule may hold a name of hers. Only words of this list and numbers leave the folder. */
    @Test
    fun aRuleIsNamedByItsKindOnly() {
        assertEquals("clue.2", RuleResult("clue.2", 1, false).name())
        assertEquals("rule", RuleResult("quagga.2", 1, false).name())
        assertEquals("rule", RuleResult("clue.quagga", 1, false).name())
    }
}
