package studio.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.engine.vm.Input
import studio.engine.vm.matches
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.sim.moves.CaseMoves

internal class CaseMovesTest {
    private val cards = List(3) { Target.File(AssetId("f$it")) } + Target.Pin(PinId("p"))
    private val answers = listOf(
        Target.Sequence(cards.take(3)), Target.Sequence(cards.take(2)),
        Target.Sequence(listOf(cards[1], cards[2]), true), Target.Sequence(listOf(cards[3], cards[0]), true),
    )

    private fun plan(keys: List<Target>, tried: Set<Int> = emptySet()): CaseMoves {
        val options = keys.mapIndexed { i, target ->
            OptionDef("o$i", result = if (i == 0) ChoiceResult.RIGHT else ChoiceResult.WRONG, targets = listOf(target))
        }
        val q = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null, options)
        return CaseMoves(9, q, tried) { selection -> keys.indices.firstOrNull { keys[it].matches(selection) } }
    }

    @Test fun allFourAnswersAndRealMissesAcrossSeeds() {
        repeat(64) { s ->
            val batch = plan(answers).case(cards, Rng(s.toLong()))
            assertEquals(batch, plan(answers).case(cards + cards, Rng(s.toLong())))
            assertEquals(answers.indices.toList(), batch.moves.mapNotNull { it.key?.option })
            assertTrue(batch.moves.size in 5..24)
            assertEquals(0, batch.unavailable)
            for (move in batch.moves) {
                val target = (move.input as Input.Submit).target as Target.Sequence
                assertFalse(target.openTail)
                assertEquals(target.items.distinct(), target.items)
                assertTrue(target.items.size in 1..3)
                assertEquals(move.key?.option, answers.indices.firstOrNull { answers[it].matches(target) })
            }
            for (miss in batch.moves.filter { it.key == null }) {
                val next = FirstRight<Input>().choose(batch.moves, listOf(miss.input), Rng(0))
                assertEquals(OptionKey(9, 0), next.key)
            }
        }
    }

    @Test fun noRetriedPrefixOrHiddenExhibit() {
        val batch = plan(answers, setOf(2)).case(cards.dropLast(1), Rng(7))
        assertEquals(1, batch.unavailable)
        assertTrue(batch.moves.none { answers[2].matches((it.input as Input.Submit).target) })
        assertTrue(plan(answers).case(emptyList(), Rng(8)).moves.isEmpty())
    }

    @Test fun invalidRepeatedCardAndShadowAreReported() {
        val keys = listOf(answers[2], Target.Sequence(cards.drop(1)), Target.Sequence(listOf(cards[0], cards[0])))
        assertEquals(2, plan(keys).case(cards, Rng(0)).unavailable)
    }

    @Test fun allDocumentLinesAndLaneRowsWithNoDuplicates() {
        for (rows in listOf(List(8) { Target.Line(AssetId("d"), it + 1) },
            List(3) { LogRowTarget(AssetId("l"), it + 1) })) {
            val moves = plan(listOf(rows.last())).rows(rows + rows).moves
            assertEquals(rows.size, moves.size)
            assertEquals(rows.toSet(), moves.map { (it.input as Input.Submit).target }.toSet())
            assertEquals(OptionKey(9, 0), moves.first().key)
        }
    }

    @Test fun lateAnswersSurviveCeilingAndImpossibleBindingsAreFlagged() {
        val lines = List(100) { Target.Line(AssetId("d"), it + 1) }
        val batch = plan(lines.takeLast(2)).rows(lines)
        assertEquals(24, batch.moves.size)
        assertEquals(listOf(0, 1), batch.moves.mapNotNull { it.key?.option })
        assertFalse(batch.overflow)
        assertTrue(plan(lines).rows(lines).overflow)
        assertTrue(plan(lines).foundDate().overflow)
    }

    @Test fun dateKeepsOriginalIndicesIncludingZero() {
        val moves = plan(answers, setOf(1, 3)).foundDate().moves
        assertEquals(listOf(Input.Choose(9, 0), Input.Choose(9, 2)), moves.map { it.input })
        assertEquals(listOf(true, false), moves.map { it.right })
    }

    @Test fun settleOnlyRemainingTimeAndWakeOnce() {
        val lock = CaseMoves.Lock(4)
        val events = mutableListOf<Long>()
        repeat(2) { lock.resume(300, { lock }, events::add) { events.add(0L) } }
        assertEquals(listOf(3700L, 0L), events)
    }

    @Test fun replacementDuringAdvanceCannotWakeAnotherLock() {
        val first = CaseMoves.Lock(4)
        var current = first
        first.resume(0, { current }, { current = CaseMoves.Lock(4) }) { error("retired") }
        first.resume(0, { current }, { error("stale") }) { error("retired") }
        var woke = false
        current.resume(4001, { current }, { error("late") }) { woke = true }
        assertTrue(woke)
    }
}
