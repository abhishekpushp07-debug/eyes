package studio.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.engine.vm.matches
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.sim.moves.ForensicMoves

internal class ForensicMovesTest {
    private val dots = List(8) { StoryInstant(it * 10L) }
    private fun time(a: Int, b: Int = a) = Target.Time(dots[a].clock, dots[b].clock)
    private val columns = List(3) { c -> List(4) { LogRowTarget(AssetId("c$c"), it + 1) } }
    private val tie = SetOf(columns.map { it.first() })
    private fun plan(answers: List<Target>, seed: Long = 7L, tried: Set<Int> = emptySet()): ForensicMoves {
        val options = answers.mapIndexed { i, target ->
            OptionDef("o$i", result = if (i == 0) ChoiceResult.WRONG else ChoiceResult.RIGHT, targets = listOf(target))
        }
        val question = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null, options)
        return ForensicMoves(8, question, tried, Rng(seed)) { selected ->
            answers.indexOfFirst { it.matches(selected) }.takeIf { it >= 0 }
        }
    }

    @Test fun pointAndIntervalsUseTheRealDirectionalMatcher() {
        val answers = listOf(time(0, 1), time(2, 3), time(4, 5), time(6))
        val batch = plan(answers).lanes(dots.reversed() + dots.first())
        assertEquals(batch, plan(answers).lanes(dots))
        assertEquals(answers.indices.toList(), batch.moves.mapNotNull { it.key?.option })
        assertTrue(batch.misses > 0)
        assertTrue(batch.moves.size <= 24)
        batch.moves.filter { it.key == null }.forEach { move ->
            val t = (move.input as Input.Submit).target as Target.Time
            assertTrue(t.from.minuteOfDay < t.to.minuteOfDay)
            assertTrue(answers.none { it.matches(t) })
        }
    }

    @Test fun overlappingTriedAnswersAreNeverMisses() {
        val answers = listOf(time(0, 6), time(1), time(7))
        val batch = plan(answers, tried = setOf(0)).lanes(dots)
        assertEquals(1, batch.unavailable)
        assertEquals(listOf(2), batch.moves.mapNotNull { it.key?.option })
        assertTrue(batch.moves.none { answers.first().matches((it.input as Input.Submit).target) })
    }

    @Test fun cannotInventAnEndpointOrMergeDays() {
        val robot = plan(listOf(time(0, 7)))
        assertEquals(1, robot.lanes(dots.dropLast(1)).unavailable)
        assertTrue(robot.lanes(dots + StoryInstant(1440L)).moves.isEmpty())
    }

    @Test fun listedTiesAndExplicitNothingKeepTheirIndices() {
        val answers = listOf(EmptyAnswer, tie, SetOf(columns.drop(1).map { it.last() }))
        val batch = plan(answers).lists(columns)
        assertEquals(24, batch.moves.size)
        assertFalse(batch.overflow)
        assertEquals(21, batch.misses)
        assertEquals(answers, batch.moves.take(3).map { (it.input as Input.Submit).target })
        assertEquals(OptionKey(8, 0), batch.moves.first().key)
        assertEquals(false, batch.moves.first().right)
        assertEquals(24, batch.moves.distinctBy { it.input }.size)
        for (move in batch.moves.drop(3)) {
            val rows = ((move.input as Input.Submit).target as SetOf).items
            assertTrue(columns.all { column -> rows.count { it in column } == 1 })
        }
    }

    @Test fun missingRowsAndOverlappingColumnsFailClosed() {
        val robot = plan(listOf(tie, SetOf(columns[0].take(2))))
        assertEquals(1, robot.lists(columns).unavailable)
        assertTrue(robot.lists(columns.map { it.drop(1) }).moves.isEmpty())
        assertTrue(robot.lists(columns + listOf(columns[0])).moves.isEmpty())
    }

    @Test fun largeBindingSetsReportTruncationWithoutLosingPriority() {
        val answers = columns[0].flatMap { a -> columns[1].flatMap { b ->
            columns[2].map { c -> SetOf(listOf(a, b, c)) }
        } }
        val batch = plan(answers).lists(columns)
        assertTrue(batch.overflow)
        assertEquals(answers.take(24), batch.moves.map { (it.input as Input.Submit).target })
        assertEquals(0, batch.misses)
    }

    @Test fun viewCoinIsStableAndExploresBothBranches() {
        val results = (1L..32L).map { seed ->
            val robot = plan(listOf(tie), seed)
            val first = robot.openWhileViewing()
            robot.lists(columns)
            assertEquals(first, robot.openWhileViewing())
            first
        }
        assertEquals(setOf(true, false), results.toSet())
    }

    @Test fun aliasesCannotCrowdOutAnotherAnswerAtTheMoveLimit() {
        val aliases = columns[0].flatMap { a -> columns[1].flatMap { b ->
            columns[2].map { c -> SetOf(listOf(a, b, c)) }
        } }.take(24)
        val options = listOf(
            OptionDef("ties", result = ChoiceResult.WRONG, targets = aliases),
            OptionDef("empty", result = ChoiceResult.RIGHT, targets = listOf(EmptyAnswer)),
        )
        val question = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null, options)
        val batch = ForensicMoves(8, question, emptySet(), Rng(7L)) { selected ->
            options.indexOfFirst { it.targets.any { bound -> bound.matches(selected) } }.takeIf { it >= 0 }
        }.lists(columns)
        assertEquals(24, batch.moves.size)
        assertTrue(batch.overflow)
        assertEquals(0, batch.unavailable)
        assertEquals(0, batch.misses)
        assertEquals(setOf(0, 1), batch.moves.mapNotNull { it.key?.option }.toSet())
        assertEquals(Input.Submit(8, EmptyAnswer), batch.moves.single { it.right == true }.input)
    }

    @Test fun listOnlyChoicesRequireAUsableViewAndShareTheBudgetWithAliases() {
        val aliases = columns[0].flatMap { a -> columns[1].flatMap { b ->
            columns[2].map { c -> SetOf(listOf(a, b, c)) }
        } }.take(24)
        val options = listOf(
            OptionDef("ties", targets = aliases),
            OptionDef("skip", result = ChoiceResult.WRONG),
            OptionDef("other", result = ChoiceResult.RIGHT),
        )
        val question = InteractionDef(Presentation.TOOL, null, Resolution.COMMIT, "", null, options)
        val robot = ForensicMoves(8, question, emptySet(), Rng(7L), mapOf(1 to "listed", 2 to "listed")) {
            if (it in aliases) 0 else null
        }
        val valid = robot.lists(columns)
        assertEquals(24, valid.moves.size)
        assertTrue(valid.overflow)
        val choices = valid.moves.map { it.input }.filterIsInstance<Input.Choose>()
        assertEquals(listOf(Input.Choose(8, 1), Input.Choose(8, 2)), choices)
        for (blocked in listOf(robot.lists(columns + listOf(columns.first())), robot.lanes(dots + StoryInstant(1440L)))) {
            assertTrue(blocked.moves.isEmpty())
            assertEquals(26, blocked.unavailable)
        }
    }
}
