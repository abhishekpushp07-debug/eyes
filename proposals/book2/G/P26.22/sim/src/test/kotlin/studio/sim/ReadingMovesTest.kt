package studio.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.engine.vm.matches
import studio.kernel.AssetId
import studio.kernel.Rng
import studio.script.model.ir.Details
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.sim.moves.ReadingMoves

internal class ReadingMovesTest {
    private val files = (1..32).map { Target.File(AssetId("file$it")) }
    private val line = Target.Line(files.first().id, 1)
    private val words = mapOf<Target, String>(line to "A blue circle near the square")
    private fun batch(
        answers: List<Target>,
        tried: Set<Int> = emptySet(),
        capacity: Int = 3,
        seed: Long = 42,
    ): ReadingMoves.Batch {
        val options = answers.mapIndexed { i, target -> OptionDef("pick$i", targets = listOf(target)) }
        val question = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "", null, options)
        return ReadingMoves.collect(7, question, tried, words, files.take(5), capacity, files, Rng(seed))
    }

    @Test fun fourQuestionsHaveAllListedOptionsAndAtLeastOneMiss() {
        val small = SetOf(files.take(2))
        val large = SetOf(files.take(3))
        val cases = listOf(
            listOf(Phrase(line, "BLUE circle"), Phrase(line, "square")),
            listOf(small, large),
            listOf(small, EmptyAnswer),
            files.take(3).map(::Details),
        )
        for (answers in cases) {
            val plan = batch(answers)
            assertFalse(plan.overflow)
            assertTrue(plan.probes > 0)
            assertEquals(0, plan.unavailable)
            assertEquals(plan, batch(answers))
            assertTrue(plan.inputs.all { it.interaction == 7 })
            assertTrue(plan.inputs.size <= 24)
            val picks = plan.inputs.map { it.target }
            assertEquals(picks.distinct(), picks)
            assertTrue(answers.all { answer -> picks.any { answer.matches(it) } })
            assertTrue(picks.any { pick -> answers.none { it.matches(pick) } })
        }
    }

    @Test fun threeUnboundRunsComeFromTheSameLine() {
        val bound = Phrase(line, "circle")
        for (seed in 0L..20L) {
            val plan = batch(listOf(bound), seed = seed)
            assertEquals(4, plan.inputs.size)
            for (input in plan.inputs.drop(1)) {
                val run = input.target as Phrase
                assertEquals(line, run.of)
                assertFalse(bound.matches(run))
                assertTrue(run.words.split(" ").size in 1..3)
                assertTrue(run.words in words.getValue(line).lowercase())
            }
        }
    }

    @Test fun capacityAndTriedOptionsConstrainSupersets() {
        val small = SetOf(files.take(2))
        val tried = SetOf(files.take(3))
        val moves = batch(listOf(small, tried), setOf(1)).inputs.map { it.target as SetOf }
        assertFalse(tried in moves)
        assertTrue(moves.any { it.items.size == 1 })
        assertEquals(1, moves.count { it.items.size == 3 && it.items.containsAll(small.items) })
        assertTrue(batch(listOf(small), capacity = 2).inputs.all { (it.target as SetOf).items.size <= 2 })
    }

    @Test fun unseenOrTriedAnswersCannotBecomeMisses() {
        val missing = listOf(Phrase(line, "absent"), SetOf(files.takeLast(2)), Details(Target.File(AssetId("hidden"))))
        val plan = batch(missing + EmptyAnswer, setOf(3))
        assertEquals(3, plan.unavailable)
        assertTrue(plan.inputs.isEmpty())
        val panels = batch(files.take(2).map(::Details), setOf(1)).inputs
        assertEquals(2, panels.size)
        assertTrue(panels.none { it.target == Details(files[1]) })
    }

    @Test fun noUnlistedPanelIsReportedAsZeroProbes() {
        val question = InteractionDef(Presentation.TOOL, null, Resolution.RETRY, "", null,
            listOf(OptionDef("only", targets = listOf(Details(files.first())))))
        val plan = ReadingMoves.collect(7, question, emptySet(), emptyMap(), emptyList(), 0, files.take(1), Rng(4))
        assertEquals(1, plan.inputs.size)
        assertEquals(0, plan.probes)
        assertEquals(0, plan.unavailable)
    }

    @Test fun overflowIsExplicitAndOptionsPrecedeMisses() {
        val answers = files.take(30).map(::Details)
        val plan = batch(answers)
        assertTrue(plan.overflow)
        assertEquals(answers.take(24), plan.inputs.map { it.target })
    }
}
