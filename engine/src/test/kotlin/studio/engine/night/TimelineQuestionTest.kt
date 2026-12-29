package studio.engine.night

import studio.engine.query.answerOnLine
import studio.engine.vm.Input
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The question of the evening: when did nobody see the guard? */
internal class TimelineQuestionTest {
    @Test
    fun theSilenceOnHisOwnLineIsTheAnswer() =
        asked { night ->
            night.keep("I saw him")
            night.keepLine()
            val (gap) = night.board().gaps(setOf(BOOK))
            assertEquals("sent", night.answer(gap.answer))
        }

    @Test
    fun whatHeHasNotKeptHeCannotHandIn() =
        asked { night ->
            night.keep("I saw him")
            val (seen) =
                night
                    .board()
                    .entries
                    .map { it.source }
                    .filterIsInstance<Target.Message>()
            assertEquals("refused", night.answer(SetOf(setOf(seen, GATE))))
            night.keepLine()
            assertEquals("sent", night.answer(SetOf(setOf(GATE, seen))))
        }

    private fun Night.answer(target: Target): String {
        var result = "refused"
        val input = Input.Submit(ONE, target)
        val taken = session.answerOnLine(frame, input, { result = "missed" }, { result = "sent" })
        assertEquals(taken, result != "refused")
        return result
    }

    private fun asked(test: (Night) -> Unit) =
        Night().use { night ->
            night.goOn()
            assertTrue(night.board().clocks.isNotEmpty())
            assertFalse(night.board().entries.isEmpty())
            test(night)
        }
}
