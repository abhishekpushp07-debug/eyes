package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.BrokenHow
import studio.panel.PanelDay
import studio.panel.PanelReply
import studio.panel.PanelYes
import studio.script.model.seal.BuildMark
import java.nio.file.Files
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private const val ONE = 1
private const val THREE = 3
private const val FOUR = 4
private const val FIVE = 5
private const val SEVEN = 7
private const val SIXTEEN = 16
private const val EIGHTEEN = 18
private const val NINETEEN = 19
private const val OPEN_ONLY = "Where fewer than five of the others came"
private const val STOPPED = "3, stop, Someone just returned, DAY"
private const val END = "1, end, inside."

/** The writer leaves the page running while the files come in one by one, or lays yesterday's page beside it. */
class PanelNextPageTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath()) }
    private val folder get() = evening.folder

    @Test
    fun aSixthFileDoesNotMoveTheNumbersAndATenthDoes() {
        repeat(FIVE) { evening.player(STOPPED, END) }
        assertContains(evening.write(), "line 17: 5 of the 5 who came that far.")
        evening.player("2, lost, Someone just returned, WHO", END)
        val six = evening.write()
        assertContains(six, "6 players")
        assertContains(six, "line 17: 5 of the 5 who came that far.")
        assertFalse("who is this?" in six, "what the sixth said is the only thing that is new")
        repeat(FOUR) { evening.player(STOPPED, END) }
        val ten = evening.write()
        assertContains(ten, "line 17: 10 of the 10 who came that far.")
        assertContains(ten, "<li>1 thought: who is this?</li>")
    }

    /** Neither how many are waiting for the next five nor that there is anybody: that would be the file of today. */
    @Test
    fun thePageDoesNotSayThatAFileIsWaiting() {
        repeat(SEVEN) { evening.player(STOPPED, END) }
        val before = evening.write()
        evening.player("2, lost, CLOCK, WHO", END)
        assertEquals(before.replace("7 players", "8 players"), evening.write())
    }

    /** He goes, and no number falls by what he did. */
    @Test
    fun whoeverLeavesIsInNoFileAndNoNumberTellsWhatHeDid() {
        val names = List(SEVEN) { "Guest $it" }
        names.forEach(::invited)
        val before = evening.write()
        assertContains(before, "7 of the 7 who came that far")
        val gone =
            PanelFolder(folder)
                .book()
                .guests
                .first()
                .door.mark
        assertEquals(SUCCESS, evening.panel("leave", "$folder", names.first()).first)
        for (file in folder.toFile().listFiles().orEmpty()) {
            assertFalse(gone.replace("-", "") in file.readText().replace("-", ""), file.name)
        }
        assertEquals(before.replace("7 players", "6 players"), evening.write())
        // His old file comes back out of a mailbox, and four others hand in for the first time. He stood in the sums already.
        evening.player(STOPPED, END, mark = checkNotNull(BuildMark.of(gone)))
        repeat(FOUR) { invited("Later $it") }
        assertContains(evening.write(), "7 of the 7 who came that far")
        val (_, said) = evening.panel("page", "$folder", "${evening.title}")
        assertContains(said, "1 file bears a mark that is not in the book, and is not counted")
        assertFalse("not in the book" in evening.page)
        invited("Later still")
        assertContains(evening.write(), "12 of the 12 who came that far")
    }

    private fun invited(name: String) {
        evening.panel("invite", "$folder", "--name", name)
        val his =
            PanelFolder(folder)
                .book()
                .guests
                .last()
                .door.mark
        evening.player(STOPPED, END, mark = checkNotNull(BuildMark.of(his)))
    }

    /** Five open roads and one that is not: the count is of the five, and the page says so. */
    @Test
    fun thePageSaysThatOnlyTheOpenRoadsAreCounted() {
        repeat(FIVE) { evening.player(STOPPED, yes = PanelYes(ONE, ONE, ONE)) }
        assertFalse(OPEN_ONLY in evening.write())
        evening.player(STOPPED, END)
        val six = evening.write()
        assertContains(six, "5 of the 5 who came that far")
        assertContains(six, OPEN_ONLY)
        assertContains(six, "6 players")
    }

    /** Three of eight had the old build. Eight minus the five at the new lines would tell what those three did. */
    @Test
    fun whoeverHasAnotherBuildIsInNoNumberOfThisOne() {
        val old = evening.sheet.at.edition
        PanelFolder(folder).write(evening.sheet.file, evening.sheet.text())
        val script = evening.title.resolve("seasons/s1/e1.story")
        val lines = Files.readAllLines(script)
        Files.write(script, lines.take(SIXTEEN) + "23:49 Nell: Are you there?" + lines.drop(SIXTEEN))
        val new =
            ScriptSheet
                .all(evening.title)
                .first()
                .at.edition
        repeat(FIVE + THREE) { evening.player("2, lost, Someone just returned, WHO", END) }
        val files =
            folder
                .toFile()
                .listFiles()
                .orEmpty()
                .filter { "player" in it.name }
        for (file in files.sorted().drop(THREE)) {
            file.writeText(file.readText().replace("\"edition\":$old", "\"edition\":$new"))
        }
        val all = evening.write()
        assertContains(all, "5 of the 5 who came that far")
        assertContains(all, "5 opened it, 5 finished it")
        assertFalse("8 opened it" in all)
    }

    /** Without that memory the next page would show how the numbers moved by one player. */
    @Test
    fun aDamagedMemoryOfThePagesWritesNoneAndKeepsNobodyWhoLeaves() {
        evening.panel("invite", "$folder", "--name", "Guest")
        repeat(FIVE) { evening.player(STOPPED, END) }
        evening.write()
        val memory = folder.resolve("panel-counted.jsonl")
        memory.writeText(memory.readText().drop(ONE))
        val (code, said) = evening.panel("page", "$folder", "${evening.title}")
        assertEquals(CONTENT_ERROR, code)
        assertContains(said, "panel-counted.jsonl is damaged")
        assertEquals(SUCCESS, evening.panel("leave", "$folder", "Guest").first)
        assertFalse(Files.exists(memory))
    }

    /**
     * Nineteen handed in within the week, and the twentieth yesterday. Nobody else can have been silent for two weeks, so
     * "1 never came back" beside the day of one file names him.
     */
    @Test
    fun noTwoNumbersOfAPageNameOneOfTwenty() {
        repeat(NINETEEN) { evening.player("20, solved, CLOCK, 0", "19, end, inside.", handed = EIGHTEEN) }
        evening.player("20, left, Search the old", handed = ONE)
        val all = evening.write()
        assertContains(all, "20 opened it, 19 finished it")
        assertFalse("never came back" in all)
        assertFalse(Regex("\\([1-4]\\)").containsMatchIn(all), "so many files of one day")
    }

    /** What moves at an early line is not theirs, for they were counted there before. It is his, whose file is new. */
    @Test
    fun aNewcomerIsNotHiddenByFourWhoPlayOn() {
        val marks = List(FIVE) { BuildMark.create(ByteArray(BuildMark.LENGTH) { _ -> (-it).dec().toByte() }) }
        val end = "4, end, inside."
        marks.forEach { evening.player("5, solved, CLOCK, 0", end, mark = it) }
        assertContains(evening.write(), "5 opened it, 5 finished it")
        marks.drop(ONE).forEach { evening.player("5, solved, CLOCK, 0", end, "1, tonight, inside., YES", mark = it) }
        evening.player("2, lost, Someone just returned, WHO", "1, end, inside.")
        val next = evening.write()
        assertContains(next, "5 opened it, 5 finished it")
        assertFalse("who is this?" in next)
    }

    /** What is said to one of them is not for the others, so each has a box of his own. */
    @Test
    fun whoWroteAndWhoHadItBreakHaveBoxesOfTheirOwn() {
        repeat(FIVE) { evening.player(END, "3, broken, Which number, FELL", remark = "Who has the number?") }
        val all = evening.write()
        val line = all.substringAfter("<blockquote>").substringBefore("</details>")
        val boxes = Regex("data-reply=\"(.*?)\"").findAll(line).map { it.groupValues.last() }
        val meant = boxes.flatMap { PanelReply.read(it.replace("&quot;", "\"")) }.map { it.wrote to it.broke }.toList()
        val day = PanelDay(evening.today - THREE)
        assertEquals(listOf(null to null, day to null, null to BrokenHow.FELL), meant)
        assertContains(line, "To everybody who wrote here on ${day.spoken()}")
        assertContains(line, "To everybody who had the app fall over here")
        assertFalse(Files.exists(folder.resolve(PanelReply.FILE)))
    }
}
