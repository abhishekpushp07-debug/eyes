package studio.app

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.evidence.stackBoard
import studio.surfaces.StackBoard
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.ExhibitTray
import studio.surfaces.cross.PickerJournal

@RunWith(Parameterized::class)
internal class PartialCaseInterruptionTest(private val trial: InterruptionTrial) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun trials() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.PARTIAL_CASE &&
                it.interruption in setOf(Interruption.FOLD, Interruption.INCOMING_CALL)
        }.also { check(it.size == 8) }
    }

    @get:Rule val folder = TemporaryFolder()
    private val accepted = trial.point.episode in listOf(2, 5)
    private val recorded = trial.point.episode in listOf(5, 6)

    @Test fun onlyAcknowledgedPaperCanEnterReorderedCase() {
        val expected = if (accepted) listOf("file:b", "pin:a", "file:a") else listOf("file:b", "pin:a")
        assertEquals(expected, play(null))
        assertEquals(expected, play(trial.interruption))
    }

    private fun play(cut: Interruption?): List<String> {
        val cards = listOf("pin:a", "file:b", "file:c")
        val case = CaseBoard("Q", "D", ExhibitTray(cards, listOf("file:a")))
        assertTrue(case.place(cards[0]))
        assertTrue(case.place(cards[1]))
        assertTrue(case.move(1, 0))
        val prefix = case.answer!!
        assertEquals(listOf("file:b", "pin:a"), prefix.items)
        val first = case.Finder()
        val question = first.find()!!
        val path = folder.newFolder().toPath().resolve("selection")
        fun open() = PickerJournal(path, trial.point.toString(), setOf(1))
        var journal = open()
        var reads = 0
        fun mount(): StackBoard {
            val board = journal.board
            assertTrue(board.install(board.prepare()!!) {
                reads++
                listOf("file:a")
            })
            return StackBoard(journal)
        }
        val sent = mutableListOf<List<String>>()
        try {
            var stack = mount()
            val view = stack.View()
            val parent = view.gather({ it }, Int::toString) { error("unexpected send") }!!.find!!()!!
            val picker = view.Picker(parent, stackBoard(), "a", "X", false, true)
            picker.expanded = true
            val paper = picker.files.last()
            val original = picker.begin(paper)!!
            val saved = stack.board.checkpoint(original)!!
            assertEquals("file:a", saved.item)
            val before = reads
            if (recorded) assertTrue(stack.receipt(saved.id, accepted))
            stack.board.cancel(parent)
            assertFalse(stack.board.receive(parent, true))
            assertSame(original, journal.outstanding)
            val finder = when (cut) {
                null -> first
                Interruption.FOLD -> {
                    stack.View()
                    case.Finder()
                }
                Interruption.INCOMING_CALL -> {
                    view.dispose()
                    first.dispose()
                    journal.close()
                    journal = open()
                    stack = mount()
                    stack.View()
                    assertNotSame(original, journal.outstanding)
                    assertFalse(stack.board.receive(original, accepted))
                    case.Finder()
                }
                else -> error("unsupported cut")
            }
            val board = stack.board
            val current = journal.outstanding!!
            assertEquals(saved, board.checkpoint(current))
            assertSame(question, finder.pending)
            if (cut != null) assertFalse(first.use(question, saved.item))
            assertNull(picker.begin(paper))
            assertNull(board.find())
            assertNull(finder.find())
            assertFalse(case.submit(prefix) { error("early answer") })
            assertFalse(board.reconcile(parent))
            if (!recorded) {
                assertFalse(board.reconcile(current))
                assertTrue(stack.receipt(saved.id, accepted))
            }
            assertFalse(stack.receipt(saved.id, !accepted))
            assertTrue(board.chips.isEmpty())
            assertSame(current, journal.outstanding)
            assertNull(board.find())
            assertEquals(before, reads)
            assertTrue(board.reconcile(current))
            assertFalse(board.reconcile(current))
            assertNull(journal.outstanding)
            assertNull(board.pending)
            if (accepted) {
                assertTrue(finder.use(question, board.chips.single()))
            } else {
                assertTrue(board.chips.isEmpty())
                finder.cancel(question)
            }
            assertFalse(finder.use(question, saved.item))
            assertEquals(listOf("file:c"), case.tray)
            assertFalse(case.submit(prefix) { error("stale answer") })
            val answer = case.answer!!
            val bar = FinalAnswer(true, "Confirm") { case.answer }
            val hold = bar.down(answer, 0L, {}) { case.submit(answer) { sent.add(it.items) } }!!
            assertFalse(bar.advance(hold, 399L))
            assertTrue(sent.isEmpty())
            assertTrue(bar.advance(hold, 400L))
            assertFalse(bar.advance(hold, 401L))
            return sent.single()
        } finally {
            journal.close()
        }
    }
}
