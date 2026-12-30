package studio.engine.sitting

import studio.engine.query.argumentView
import studio.engine.sitting.SittingReader.Tender
import studio.engine.vm.Input
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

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

    private companion object {
        const val FIRST = 0
        const val TOP = 1
        const val SECOND = 1
    }
}
