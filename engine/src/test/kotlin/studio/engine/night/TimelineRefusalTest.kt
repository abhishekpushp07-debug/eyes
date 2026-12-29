package studio.engine.night

import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the line does not take, and what it takes as a miss. */
internal class TimelineRefusalTest {
    /** The first question is an ordinary card. It knows nothing of a line, however well the line is laid. */
    @Test
    fun onlyTheQuestionOnTheScreenIsAnswered() =
        Night().use { night ->
            night.keep("home")
            night.keepLine()
            val pair =
                SetOf(
                    night
                        .board()
                        .entries
                        .map { it.source }
                        .toSet(),
                )
            assertEquals(REFUSED, night.answer(pair, FIRST))
            night.goOn()
            assertEquals(REFUSED, night.answer(pair, FIRST))
            assertEquals(MISSED, night.answer(pair))
        }

    @Test
    fun aSilenceBelongsToOneThread() =
        Night().use { night ->
            night.goOn()
            night.keep("I saw him")
            val (gap) = night.board().gaps()
            assertEquals(REFUSED, night.answer(SpanTarget(gap.at, gap.until, "desk")))
        }

    /** He is asked how long, and hands in two papers that are both on his line. That is an answer, and a wrong one. */
    @Test
    fun aPairWhereASilenceWasAskedForIsAMiss() {
        Night(nightPack(options = whenWasHeAway.take(ONE))).use { night ->
            night.goOn()
            night.keep("home")
            night.keepLine()
            val (gate, clue, home) = night.board().entries.map { it.source }
            assertEquals(MISSED, night.answer(SetOf(setOf(gate, home))))
            assertEquals(MISSED, night.answer(SetOf(setOf(clue, home))))
        }
    }
}
