package studio.sim

import org.junit.Test
import studio.kernel.Rng
import kotlin.test.assertEquals

internal class BotTest {
    private val first = Policy<Int> { moves, _, _ -> moves.first() }

    @Test
    fun anAcceptedJournalReplaysAndTheLastBudgetedInputCanEnd() {
        val bot =
            Bot<Int, Int>(
                terminal = { if (it == FOUR) Stop.ENDED else null },
                valid = { world, _ -> listOf(Move(ONE, MoveKind.CHOOSE, OptionKey(world, ZERO))) },
                apply = { before, input, ops ->
                    ops.set(before)
                    before + input
                },
            )
        val trace = bot.play(ZERO, first, Rng(ONE_LONG), budget = FOUR)
        assertEquals(Stop.ENDED, trace.stop)
        assertEquals(trace.world, trace.journal.fold(ZERO, Int::plus))
        assertEquals(FOUR, trace.ops.cardinality())
        assertEquals(FOUR, trace.picks.size)
        assertEquals(FOUR, trace.counts[MoveKind.CHOOSE])
        assertEquals(Stop.BUDGET, bot.play(ZERO, first, Rng(ONE_LONG), budget = THREE).stop)
    }

    @Test
    fun invalidPolicyOrRejectedMoveCannotAppendAnything() {
        val bot = Bot<Int, Int>({ null }, { _, _ -> listOf(Move(ONE, MoveKind.SEND)) }, { _, _, _ -> null })
        val invalid = Policy<Int> { _, _, _ -> Move(TWO, MoveKind.SEND) }
        for (policy in listOf(first, invalid)) {
            val trace = bot.play(ZERO, policy, Rng(ONE_LONG))
            assertEquals(Stop.FAULTED, trace.stop)
            assertEquals(emptyList(), trace.journal)
        }
        val stuck = Bot<Int, Int>({ null }, { _, _ -> emptyList() }, { _, _, _ -> null })
        assertEquals(Stop.SOFT_LOCK, stuck.play(ZERO, first, Rng(ONE_LONG)).stop)
    }
}

private const val FOUR = 4
private const val ONE = 1
private const val THREE = 3
private const val TWO = 2
private const val ZERO = 0
private const val ONE_LONG = 1L
