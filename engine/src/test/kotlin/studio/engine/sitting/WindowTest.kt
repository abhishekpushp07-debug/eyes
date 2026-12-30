package studio.engine.sitting

import studio.engine.query.argumentMessage
import studio.engine.query.argumentView
import studio.engine.query.roaming
import studio.engine.query.routeAnswer
import studio.engine.sitting.SittingReader.Tender
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** A table that stays open while he is asked something else. */
internal class WindowTest {
    private val paper = Target.Line(register, TOP)
    private val exhibit =
        Round(
            move(MoveKind.EXHIBIT),
            listOf(OptionDef("Shown", targets = listOf(Target.Against(nobody, paper)))),
            resolution = Resolution.OPTIONAL,
        )

    private fun Bench.asked() =
        session.state.value.interaction
            ?.index

    /** He may ask her something, or say nothing and lay a paper down: both lie before him at the same time. */
    @Test
    fun aPaperGoesDownWhileAQuestionIsAskedAndTheQuestionStays() {
        val asked = Round(move(MoveKind.QUESTION), listOf(OptionDef("Who else?"), OptionDef("Nothing")))
        hearing(exhibit, asked, floor = nell).sit {
            assertEquals(SECOND, asked())
            assertEquals(MoveKind.EXHIBIT, assertNotNull(reader.view(session.state.value)?.move).kind)
            val held =
                assertNotNull(session.argumentView(session.state.value, assertNotNull(session.state.value.window)))
            assertTrue(held.evidence.any { it.first == Target.Thread(desk) })
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(listOf(FIRST), chosen(FIRST))
            assertEquals(SECOND, asked())
            assertEquals(MoveKind.QUESTION, assertNotNull(reader.view(session.state.value)?.move).kind)
            assertEquals(null, session.state.value.window)
            assertEquals(Tender.Unmoved, lay(paper))
            play(Input.Choose(SECOND, FIRST))
            assertEquals(listOf(FIRST), chosen(SECOND))
        }
    }

    @Test
    fun theQuestionMayComeFirstAndThePaperAfterIt() {
        val asked = Round(move(MoveKind.QUESTION), listOf(OptionDef("Who else?")))
        hearing(exhibit, asked, asked).sit {
            play(Input.Choose(SECOND, FIRST))
            assertEquals(SECOND.inc(), asked())
            assertEquals(Tender.Sent, lay(paper))
            assertEquals(listOf(FIRST), chosen(FIRST))
        }
    }

    /** What was closed takes nothing more, and what he hands in never goes to the question that is open instead. */
    @Test
    fun aClosedTableTakesNoPaperForAnotherQuestion() {
        val asked = Round(move(MoveKind.QUESTION), listOf(OptionDef("Who else?")))
        hearing(exhibit, asked, floor = nell).sit {
            val table = assertNotNull(session.state.value.window)
            assertEquals(Tender.Sent, lay(paper))
            val late = Input.Submit(FIRST, Target.Against(nobody, paper))
            assertFalse(session.routeAnswer(session.state.value, late, miss = { fail("No table") }) { fail("$it") })
            assertNull(session.state.value.question(FIRST))
            assertNull(session.argumentView(session.state.value, table))
        }
    }

    /** What he takes along from a conversation is for the table, whatever he is asked in the meantime. */
    @Test
    fun aMessageGoesToTheTableBesideTheQuestion() {
        val asked = Round(move(MoveKind.QUESTION), listOf(OptionDef("Who else?")))
        hearing(exhibit, asked).sit {
            val frame = session.state.value
            assertEquals(FIRST, frame.roaming?.index)
            val rows = frame.view.items(OpContext.InThread(desk)).filterIsInstance<Item.Bubble>()
            val taken = rows.mapNotNull { session.argumentMessage(frame, desk, it.seq)?.fragment }
            assertEquals(listOf("I closed at six.", "Nobody came.", "Go on."), taken)
        }
    }

    /** They speak, and the table opens when he has heard them. */
    @Test
    fun theTableOpensWhenHeHasReadThatFar() {
        val asked = Round(move(MoveKind.QUESTION), listOf(OptionDef("Who else?")))
        val room = hearing(exhibit, asked)
        assertEquals(FIRST, room.frame().window?.index)
        assertNull(room.frame(room.world.seq.dec()).window)
    }

    /** One table, one place on the screen: a window is only what stands beside something else, and only a table. */
    @Test
    fun onlyATableBesideAQuestionIsAWindow() {
        val alone = hearing(exhibit.copy(next = says(ash, "I have it here."))).frame()
        assertEquals(FIRST, alone.interaction?.index)
        assertNull(alone.window)
        val card = Round(move(MoveKind.QUESTION), listOf(OptionDef("Say it")), resolution = Resolution.OPTIONAL)
        val asked = Round(move(MoveKind.QUESTION), listOf(OptionDef("Who else?")))
        assertNull(hearing(card, asked).frame().window)
        assertEquals(SECOND, hearing(card, exhibit, asked).frame().window?.index)
    }

    private companion object {
        const val FIRST = 0
        const val TOP = 1
        const val SECOND = 1
    }
}
