package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.FlagExpr
import studio.kernel.MeterId
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.model.MeterDef
import studio.sim.SeasonCampaign.End
import studio.sim.SeasonCampaign.Episode
import studio.sim.SeasonCampaign.Pack
import studio.sim.SeasonCampaign.Policy
import studio.sim.SeasonCampaign.Season

class CampaignBranchesTest {
    private fun ref(line: Int) = SourceRef("fixture", line)
    private fun branch(line: Int, condition: String) = listOf(
        Item.BranchOpen(checkNotNull(FlagExpr.parse(condition).getOrNull()), "", ref(line)),
        Item.Event("", ref(line + 1)),
        Item.BranchClose(ref(line + 2)),
    )
    private val choice = Item.Choice("", listOf(
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "", "", listOf("A"), ref(2)),
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "", "", listOf("B"), ref(3)),
    ), ref(1))
    private val compiled = (1..6).map { n ->
        val prefix = if (n == 1) listOf(choice) else emptyList()
        val items = prefix + branch(4, "A-B") + branch(7, "-A+B") + branch(10, "-A+B")
        "p$n" to EpisodeAst(n, "", StoryDate(2025, 1, n), "", items)
    }
    private val conditions = mapOf("4" to "A-B", "7" to "-A+B", "10" to "-A+B")
    private val packs = (1..6).map { Pack("p$it", conditions) }
    private fun last(items: List<Item>) = compiled.take(5) + ("p6" to compiled.last().second.copy(items = items))
    private fun rejects(block: () -> Unit) = assertThrows(IllegalArgumentException::class.java, block)

    @Test fun compilerMapsDriveTheReducerAndKeepRepeatedMissesSeparate() {
        val mutable = conditions.toMutableMap()
        val plan = verifiedPacks(compiled, emptyList(), packs.take(5) + Pack("p6", mutable))
        mutable.clear()
        val seeds = (0L until 24_000L).toList()
        val observations = (1..6).map { n ->
            Episode("p$n", true, Policy.entries.toSet(), "k${n - 1}", "k$n", setOf("4"),
                End.LAST_LINE, 0, if (n == 5) "x" else null)
        }
        var tick = 0L
        val report = SeasonCampaign.measure(seeds, plan, setOf("x", "y", "z"), "k0", { tick++ }) { emit ->
            for (seed in seeds) emit(Season(seed, true, observations))
        }
        assertEquals(6, report.episodes.size)
        for (episode in report.episodes) assertEquals(mapOf("7" to "-A+B", "10" to "-A+B"), episode.unreached)
    }

    @Test fun rejectsMissingExtraAndSubstitutedBlocksEvenWhenNeverHit() {
        for (map in listOf(conditions - "7", conditions + ("13" to "A"), conditions - "7" + ("8" to "-A+B"))) {
            rejects { verifiedPacks(compiled, emptyList(), packs.take(5) + Pack("p6", map)) }
        }
    }

    @Test fun rejectsBlankUnknownAndPolarityChangedConditions() {
        for (condition in listOf(" ", "UNKNOWN", "A+B", "-A", "-A+B+C")) {
            val changed = Pack("p1", conditions + ("10" to condition))
            rejects { verifiedPacks(compiled, emptyList(), listOf(changed) + packs.drop(1)) }
        }
    }

    @Test fun rejectsUnknownCompilerFlagsAndMeterControlsMasqueradingAsFlags() {
        val unknown = last(branch(4, "UNKNOWN"))
        rejects { verifiedPacks(unknown, emptyList(), packs.take(5) + Pack("p6", mapOf("4" to "UNKNOWN"))) }
        val meter = MeterDef(MeterId("m"), "A", "DOWN", 0, -1, 1)
        rejects { verifiedPacks(compiled, listOf(meter), packs) }
    }

    @Test fun rejectsFutureAssignments() {
        val before = branch(4, "A")
        val later = choice.copy(ref = ref(7), options = choice.options.map { it.copy(ref = ref(it.ref.line + 6)) })
        val first = "p1" to compiled.first().second.copy(items = before + later)
        val plan = listOf(Pack("p1", mapOf("4" to "A"))) + packs.drop(1)
        rejects { verifiedPacks(listOf(first) + compiled.drop(1), emptyList(), plan) }
    }

    @Test fun refusesUnknownOrContradictoryCompilerExpressions() {
        val empty = FlagExpr(emptyList())
        val term = checkNotNull(FlagExpr.parse("A").getOrNull()).terms.single()
        for (expr in listOf(empty, FlagExpr(listOf(term, term.copy(negated = true))))) {
            val items = listOf(Item.BranchOpen(expr, "", ref(4)), Item.BranchClose(ref(5)))
            val plan = packs.take(5) + Pack("p6", mapOf("4" to expr.toString()))
            rejects { verifiedPacks(last(items), emptyList(), plan) }
        }
    }

    @Test fun rejectsLostDelimitersAndAmbiguousSourceLines() {
        val block = branch(4, "A")
        val plan = packs.take(5) + Pack("p6", mapOf("4" to "A"))
        val nested = listOf(block.first()) + block
        for (items in listOf(block + block, block + block.first(), block + block.last(), nested)) {
            rejects { verifiedPacks(last(items), emptyList(), plan) }
        }
        rejects { verifiedPacks(last(branch(0, "A")), emptyList(), packs.take(5) + Pack("p6", mapOf("0" to "A"))) }
    }

    @Test fun requiresExactlySixOrderedDistinctPackIdentities() {
        rejects { verifiedPacks(compiled.dropLast(1), emptyList(), packs) }
        rejects { verifiedPacks(compiled, emptyList(), packs.take(5)) }
        rejects { verifiedPacks(compiled, emptyList(), packs.reversed()) }
        rejects { verifiedPacks(compiled.reversed(), emptyList(), packs.reversed()) }
        for (id in listOf("p1", "")) {
            val duplicate = compiled.take(5) + (id to compiled.last().second)
            rejects { verifiedPacks(duplicate, emptyList(), packs.take(5) + Pack(id, conditions)) }
        }
    }

    @Test fun permitsACompilerConfirmedBranchlessEpisodeOnly() {
        val plan = packs.take(5) + Pack("p6", emptyMap())
        assertTrue(verifiedPacks(last(emptyList()), emptyList(), plan).last().conditions.isEmpty())
        rejects { verifiedPacks(compiled, emptyList(), plan) }
        val empty = compiled.map { (id, ast) -> id to ast.copy(items = emptyList()) }
        rejects { verifiedPacks(empty, emptyList(), packs.map { it.copy(conditions = emptyMap()) }) }
    }
}
