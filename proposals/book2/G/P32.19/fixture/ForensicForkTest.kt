package studio.sim

import kotlin.test.*
import studio.engine.vm.*
import studio.engine.world.*
import studio.kernel.Outcome
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.sim.moves.ForensicMoves

internal class ForensicForkTest {
    private val dots = List(9) { StoryInstant(it * 10L) }
    private val point = Target.Time(dots.first().clock, dots.first().clock)
    private val first = Step(World(Pending(0)), emptyList(), Block.NeedsChoice(0))
    private val end = Step(World(Pending(null)), emptyList(), Block.Ended)
    private val listKey = OptionKey(0, 0)
    private val reason = mapOf(listKey to "no selectable row")

    private fun inspect(
        reasons: Map<OptionKey, String> = reason,
        options: List<OptionDef> = listOf(OptionDef("other", result = ChoiceResult.WRONG),
            OptionDef("dot", targets = listOf(point))),
        step: Step = first,
        onPick: Step = end,
        onMiss: Step = step,
    ): ForensicMoves.Batch? {
        val question = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null, options)
        val pack = EpisodePack(listOf(question)) { world, input ->
            assertSame(step.world, world)
            Outcome.Ok(if (input is Input.Choose || (input as Input.Submit).target == point) onPick else onMiss)
        }
        return ForensicMoves.inspect(pack, step, Rng(42), ForensicMoves.ListReasons(pack, reasons), { q, target ->
            q.options.indexOfFirst { it.targets.any { t -> t.matches(target) } }.takeIf { it >= 0 }
        }) { ForensicMoves.View.Lanes(it, dots) }
    }

    @Test fun listOnlyWrongAndBoundPointShareOneBudget() {
        val batch = assertNotNull(inspect())
        assertEquals(Input.Choose(0, 0), batch.moves.first().input)
        assertEquals(false, batch.moves.first().right)
        assertEquals(Input.Submit(0, point), batch.moves[1].input)
        assertTrue(batch.misses > 0)
        assertTrue(batch.moves.size <= 24)
        val many = List(25) { OptionDef("choice$it") }
        val crowded = assertNotNull(inspect(many.indices.associate { OptionKey(0, it) to "listed" }, many))
        assertTrue(crowded.overflow)
        assertEquals(24, crowded.moves.size)
    }

    @Test fun staleReasonsNeverAuthorizeRawChoiceOrSpendATriedOption() {
        for (reasons in listOf(mapOf(OptionKey(1, 0) to "other"), mapOf(listKey to " "))) {
            val batch = assertNotNull(inspect(reasons))
            assertEquals(1, batch.unavailable)
            assertTrue(batch.moves.none { it.input is Input.Choose })
        }
        assertNull(inspect(mapOf(OptionKey(0, 1) to "has target")))
        val tried = first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(0))))))
        assertTrue(assertNotNull(inspect(step = tried)).moves.none { it.key == listKey })
    }

    @Test fun commitRequiresFinalWrongAndNonFinalMiss() {
        assertNull(inspect(onPick = first))
        assertNull(inspect(onMiss = end))
        assertNull(inspect(onMiss = first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(1))))))))
        assertNull(inspect(step = first.copy(block = Block.NeedsChoice(1))))
    }

    @Test fun listReasonsBelongToThePublicationThatLoweredThem() {
        fun publication(label: String): EpisodePack {
            val question = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null,
                listOf(OptionDef(label, result = ChoiceResult.WRONG)))
            return EpisodePack(listOf(question)) { _, input ->
                Outcome.Ok(if (input is Input.Choose) end else first)
            }
        }
        val original = publication("first")
        val draft = reason.toMutableMap()
        val approved = ForensicMoves.ListReasons(original, draft)
        draft.clear()
        fun moves(pack: EpisodePack) = ForensicMoves.inspect(pack, first, Rng(42), approved,
            { _, _ -> null }) { ForensicMoves.View.Lanes(it, dots) }
        assertNull(moves(publication("changed")))
        assertNull(moves(publication("first")))
        assertEquals(Input.Choose(0, 0), assertNotNull(moves(original)).moves.first().input)
    }

    @Test fun aRepeatedQuestionUsesOnlyTheRowsCapturedForThisStep() {
        val question = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null,
            listOf(OptionDef("other"), OptionDef("dot", targets = listOf(point))))
        val retry = first.copy(world = World(Pending(0, mapOf(0 to Attempt(setOf(0))))))
        var forks = 0
        val pack = EpisodePack(listOf(question)) { world, input ->
            forks++
            assertSame(retry.world, world)
            Outcome.Ok(if ((input as Input.Submit).target == point) end else retry)
        }
        val reasons = ForensicMoves.ListReasons(pack, reason)
        fun moves(step: Step, view: ForensicMoves.View) =
            ForensicMoves.inspect(pack, step, Rng(42), reasons, { _, t -> if (t == point) 1 else null }) { view }
        val source = dots.toMutableList()
        val current = ForensicMoves.View.Lanes(retry, source)
        source.clear()
        assertNull(moves(first, current))
        assertNull(moves(retry, ForensicMoves.View.Lanes(first, dots)))
        assertNull(moves(retry.copy(), current))
        assertNull(moves(retry, ForensicMoves.View.Lists(first, emptyList())))
        assertEquals(0, forks)
        val batch = assertNotNull(moves(retry, current))
        assertEquals(listOf(OptionKey(0, 1)), batch.moves.mapNotNull { it.key })
        assertTrue(batch.misses > 0)
        assertEquals(batch.moves.size, forks)
    }
}
