package studio.engine.night

import studio.engine.query.answerOnLine
import studio.engine.query.forgottenClocks
import studio.engine.query.localToolOptions
import studio.engine.vm.Input
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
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
            assertEquals(SENT, night.answer(gap.answer))
        }

    /** Without the guard's book the silence runs on to the ticket. He may say so, and he is wrong. */
    @Test
    fun aSilenceThatIsOnlyThereBecauseSomethingIsMissingIsAMiss() =
        asked { night ->
            night.keep("I saw him")
            val (gap) = night.board().gaps()
            assertEquals(MISSED, night.answer(gap.answer))
            assertEquals(emptyList(), night.session.forgottenClocks(night.frame, gap, emptySet()))
        }

    @Test
    fun aMissNamesTheClockHeHasReadAboutAndNotTurned() =
        asked { night ->
            night.keep("I saw him")
            night.keepLine()
            val (gap) = night.board().gaps()
            assertEquals(MISSED, night.answer(gap.answer))
            assertEquals(listOf(BOOK), night.session.forgottenClocks(night.frame, gap, emptySet()).map { it.id })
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
            assertEquals(REFUSED, night.answer(SetOf(setOf(seen, GATE))))
            night.keepLine()
            assertEquals(SENT, night.answer(SetOf(setOf(GATE, seen))))
        }

    /** The clock would make another silence of it, and that one is wrong too. So the clock is not what he missed. */
    @Test
    fun aClockThatLeadsToAWrongAnswerIsNotNamed() {
        val (minutes, pair) = whenWasHeAway
        val wrong = OptionDef(minutes.label, targets = minutes.targets, result = ChoiceResult.WRONG)
        asked(nightPack(options = listOf(wrong, pair))) { night -> assertEquals(emptyList(), night.hint()) }
    }

    /** Something he can read stands in the silence and he has not kept it. That is no reason to hold back the hint. */
    @Test
    fun whatHeHasNotKeptDoesNotHoldBackTheHint() {
        val home = nightTable.facts.last().copy(source = Target.Message(NEIGHBOUR, "home"), lane = LaneId("guard"))
        val table = TimelineTable(nightTable.lanes, nightTable.facts + home, nightTable.clocks, nightTable.ways)
        asked(nightPack(table)) { night -> assertEquals(listOf(BOOK), night.hint()) }
    }

    /** The list is the way of last resort. It asks for nothing to be kept, and it names nothing he cannot read. */
    @Test
    fun theListOffersWhatHeCouldHaveKept() {
        val row = OptionDef("The call", targets = listOf(SetOf(setOf(GATE, RING))))
        asked(nightPack(options = whenWasHeAway + row)) { night ->
            val offered = night.session.localToolOptions(night.frame, MISSES, NO_TIME)
            assertEquals(listOf("Twelve minutes", "Those two", "The call"), offered.map { it.label })
        }
    }

    /** The clocks that are named after he has marked the silence as the papers print it. */
    private fun Night.hint(): List<String> {
        keep("I saw him")
        keepLine()
        val (gap) = board().gaps()
        return timelines.forgotten(session, frame, gap, emptySet()).map { it.id }
    }

    private fun asked(
        pack: EpisodePack = nightPack(),
        test: (Night) -> Unit,
    ) = Night(pack).use { night ->
        night.goOn()
        assertTrue(night.board().clocks.isNotEmpty())
        assertFalse(night.board().entries.isEmpty())
        test(night)
    }
}

private const val MISSES = 3
private const val NO_TIME = 0L
