package studio.surfaces

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions as Actions
import androidx.compose.ui.semantics.SemanticsProperties as Props
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.Lane
import studio.surfaces.clock.ClockModel.Mark
import studio.surfaces.clock.LaneAnswer
import studio.surfaces.compare.HeardAgainstRead
import studio.surfaces.compare.HeardAgainstRead.Line
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.ExhibitTray
import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.tool.PictureRows.Span

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], manifest = Config.NONE)
internal class CaseScreenTest : MountedSemantics() {
    private val speech = mutableListOf<String>()
    private val words = ForensicsA11y.Lexicon(
        "From", "To", "Select", "Tie", "Untie", "Send", "Confirm", "Final",
        time = { if (it.from == it.to) "${it.from}" else "${it.from}–${it.to}" },
        summary = { _, _ -> error("unexpected tie") },
    )
    private var preview by mutableStateOf<Any?>(Any())
    private var generation by mutableStateOf(0L)
    private val reader = ForensicsA11y(words, true, speech::add) { preview }
    private val case = CaseA11y(reader)
    private val board = CaseBoard("Asker", "Demand", ExhibitTray(listOf("A", "B", "C")))
    private val boardWords = CaseA11y.BoardWords("Open", "Place next", "Move earlier", "Move later", "Return") {
        action, order -> action + " " + order.joinToString(", ")
    }
    private val sent = mutableListOf<List<String>>()
    private var ticket: Removal? = null

    private fun boardScreen(check: () -> Unit) = mount({
        if (preview != null) CaseBoardScreen(reader, generation, { number, name -> "$number $name" }) {
            case.board(board, boardWords, { it }, { preview = null }, { _, receipt -> ticket = receipt }) {
                sent.add(it.items)
            }
        }
    }, check)

    @Test fun openingAnExhibitAndReturningKeepsTheOrderAndRetiresOnlyTheOldPage() = boardScreen {
        assertEquals(listOf("A", "B", "C"), nodes().mapNotNull { it.label })
        press(action("B", "Place next"))
        press(action("A", "Place next"))
        press(action("2 A", "Move earlier"))
        press(action("1 A", "Move later"))
        press(click("Send B, A"))
        val confirm = click("Confirm B, A")
        val previous = reader.stagedArrival()
        press(action("C", "Open"))
        assertTrue(nodes().none { it.label != null })
        preview = Any()
        frame()
        assertFalse(previous("Old"))
        assertFalse(confirm())
        assertEquals(listOf("1 B", "2 A", "C", "Send B, A"), nodes().mapNotNull { it.label })
        press(click("Send B, A"))
        val ready = reader.stagedArrival()
        assertTrue(ready("Arrived"))
        assertTrue(sent.isEmpty())
        press(click("Confirm B, A"))
        assertFalse(ready("Late"))
        assertEquals(listOf(listOf("B", "A")), sent)
        assertEquals(listOf("Final", "Arrived"), speech)
    }

    @Test fun aReturnSurvivesDisposalAndOnlyItsOwnTerminalReceiptCanRestoreEditing() = boardScreen {
        press(action("A", "Place next"))
        press(action("B", "Place next"))
        press(click("Send A, B"))
        val stale = click("Confirm A, B")
        val remove = action("1 A", "Return")
        press(remove)
        val pending = requireNotNull(ticket)
        preview = null
        frame()
        preview = Any()
        frame()
        assertFalse(stale())
        assertFalse(remove())
        assertFalse(board.settle(Removal(), true))
        assertFalse(board.depart())
        assertTrue(nodes().none { it.label != null })
        assertTrue(board.settle(pending, false))
        generation++
        frame()
        assertEquals("Send A, B", row("Send A, B").label)
        press(action("1 A", "Return"))
        assertFalse(board.settle(pending, true))
        assertTrue(board.settle(requireNotNull(ticket), true))
        generation++
        frame()
        assertEquals(listOf("1 B", "A", "C", "Send B"), nodes().mapNotNull { it.label })
        press(click("Send B"))
        assertTrue(sent.isEmpty())
        press(click("Confirm B"))
        assertEquals(listOf(listOf("B")), sent)
    }

    @Test fun timeOrderNamesTheRecordAndOnlyTheAnswerLaneCanSubmit() {
        val model = ClockModel(listOf(
            Lane("A", listOf(Mark("Range", Span(10, 30), "a"))),
            Lane("B", listOf(Mark("Dot", Span(5), "b"), Mark("Dot", Span(20), "c"))),
        ))
        val answers = mutableListOf<ClockLanes.Answer<String>>()
        val lanes = case.Lanes(LaneAnswer(model, answerOn = 0), answers::add)
        val range = "A\n10–30\nRange"
        mount({ ForensicsScreen(reader, generation, read = lanes::read) }) {
            assertEquals(listOf("B\n5\nDot", range, "B\n20\nDot"), nodes().mapNotNull { it.label })
            assertEquals(listOf(range), nodes().filter { Actions.CustomActions in it }.map { it.label })
            press(action(range, "Select"))
            press(click("Send"))
            val old = click("Confirm")
            generation++
            frame()
            assertFalse(old())
            assertTrue(row(range)[Props.Selected])
            press(click("Send"))
            assertTrue(answers.isEmpty())
            press(click("Confirm"))
            assertEquals(listOf(ClockLanes.Row("a")), answers)
        }
    }

    @Test fun playAndDocumentHaveSeparateRegionsAndOnlyAChosenLineCanBeConfirmed() {
        val question = HeardAgainstRead(listOf(Line("First", 1), Line("Second", 2)), listOf("Spoken"))
        val answers = mutableListOf<Int>()
        mount({
            HearingScreen(reader, generation) {
                case.hearing(question, "Document", "Note", "Play", "Pause", { question.playback(it, 0) }, answers::add)
            }
        }) {
            assertEquals(2, nodes().count { Props.Heading in it })
            assertEquals(2, nodes().count { it.getOrNull(Props.Role) == Role.RadioButton })
            assertEquals(1, nodes().count { Props.SelectableGroup in it })
            assertEquals(Role.Button, row("Play")[Props.Role])
            assertFalse(Actions.OnClick in row("Spoken"))
            press(click("Second"))
            press(click("Send"))
            press(click("Play"))
            assertTrue(row("Spoken")[Props.Selected])
            assertTrue(row("Second")[Props.Selected])
            val old = click("Confirm")
            question.narrow = true
            generation++
            frame()
            assertFalse(old())
            press(click("Note"))
            assertTrue(nodes().none { it.label == "Second" || it.label == "Confirm" || it.label == "Send" })
            press(click("Pause"))
            press(click("Document"))
            assertTrue(row("Second")[Props.Selected])
            press(click("Send"))
            assertTrue(answers.isEmpty())
            press(click("Confirm"))
            assertEquals(listOf(2), answers)
        }
    }
}
