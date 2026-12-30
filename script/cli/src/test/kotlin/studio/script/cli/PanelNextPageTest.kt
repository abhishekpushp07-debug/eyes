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
private const val HELD = "The counts are as they were with"
private const val OPEN_ONLY = "Where fewer than five of the others came"
private const val STOPPED = "3, stop, Someone just returned, DAY"

/** The writer leaves the page running while the files come in one by one, or lays yesterday's page beside it. */
class PanelNextPageTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath()) }
    private val folder get() = evening.folder

    @Test
    fun aSixthFileDoesNotMoveTheNumbersAndATenthDoes() {
        repeat(FIVE) { evening.player(STOPPED) }
        assertFalse(HELD in evening.write())
        evening.player("2, lost, Someone just returned, WHO")
        val six = evening.write()
        assertContains(six, "6 players")
        assertContains(six, "line 17: 5 of the 5 who came that far.")
        assertContains(six, "$HELD 5 players. They go on when 4 more players have brought something new:")
        assertFalse("who is this?" in six, "what the sixth said is the only thing that is new")
        repeat(FOUR) { evening.player(STOPPED) }
        val ten = evening.write()
        assertContains(ten, "line 17: 10 of the 10 who came that far.")
        assertContains(ten, "<li>1 thought: who is this?</li>")
        assertFalse(HELD in ten)
    }

    /** He goes, and nothing says by how much the numbers fell. */
    @Test
    fun whoeverLeavesIsInNoFileAndNoNumberTellsWhatHeDid() {
        val names = List(SEVEN) { "Guest $it" }
        for (name in names) {
            evening.panel("invite", "$folder", "--name", name)
            val his =
                PanelFolder(folder)
                    .book()
                    .guests
                    .last()
                    .door.mark
            evening.player(STOPPED, mark = checkNotNull(BuildMark.of(his)))
        }
        assertContains(evening.write(), "7 of the 7 who came that far")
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
        val next = evening.write()
        assertContains(next, "Somebody left the counts. They come back when 4 more players have brought something new.")
        assertFalse(Regex("[0-9] of the|opened it").containsMatchIn(next))
    }

    /** Five open roads and one that is not: the count is of the five, and the page says so. */
    @Test
    fun thePageSaysThatOnlyTheOpenRoadsAreCounted() {
        repeat(FIVE) { evening.player(STOPPED, yes = PanelYes(ONE, ONE, ONE)) }
        assertFalse(OPEN_ONLY in evening.write())
        evening.player(STOPPED)
        val six = evening.write()
        assertContains(six, "5 of the 5 who came that far")
        assertContains(six, OPEN_ONLY)
        assertContains(six, "6 players")
    }

    /** Without that memory the next page would show how the numbers moved by one player. */
    @Test
    fun aDamagedMemoryOfThePagesWritesNoneAndKeepsNobodyWhoLeaves() {
        evening.panel("invite", "$folder", "--name", "Guest")
        repeat(FIVE) { evening.player(STOPPED) }
        evening.write()
        val memory = folder.resolve("panel-counted.jsonl")
        memory.writeText(memory.readText().drop(ONE))
        val (code, said) = evening.panel("page", "$folder", "${evening.title}")
        assertEquals(CONTENT_ERROR, code)
        assertContains(said, "panel-counted.jsonl is damaged")
        assertEquals(SUCCESS, evening.panel("leave", "$folder", "Guest").first)
        assertFalse(Files.exists(memory))
    }

    /** What is said to one of them is not for the others, so each has a box of his own. */
    @Test
    fun whoWroteAndWhoHadItBreakHaveBoxesOfTheirOwn() {
        repeat(FIVE) { evening.player("3, broken, Which number, FELL", remark = "Who has the number?") }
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
