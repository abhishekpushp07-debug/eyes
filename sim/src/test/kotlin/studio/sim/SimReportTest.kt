package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.testkit.Fixtures
import java.nio.file.Files
import java.util.BitSet
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SimReportTest {
    @get:Rule val reports = TemporaryFolder()

    @Test
    fun miniReportCoversBothEpisodesAndContainsNoNineWordScriptExcerpt() {
        val request = SimRequest("mini", RUNS, SEED, null)
        val folder = reports.root.toPath()
        val outcome = SimStudio(Fixtures.repoRoot()).run(request, folder)
        assertTrue(outcome.successful)
        val report = Files.readString(folder.resolve("index.md"))
        val episodes = report.split("## Episode ").drop(ONE)
        assertEquals(EPISODES, episodes.size)
        assertTrue("Shortest 1.30, typical 1.39, longest 1.49 minutes (259 to 297 words)" in episodes.first())
        assertTrue("60/60 instructions, 4/4 branch sides, 13/13 options" in episodes.first())
        assertTrue("Shortest 0.40, typical 0.47, longest 0.52 minutes (79 to 104 words)" in episodes.last())
        assertTrue("30/30 instructions, 10/10 branch sides, 5/5 options" in episodes.last())
        for ((index, page) in episodes.withIndex()) {
            assertTrue(page.startsWith(index.inc().toString()))
            assertTrue("**$RUNS runs** $RUNS ended, 0 faults, 0 soft locks, 0 hit the input limit" in page)
            assertTrue("Shortest " in page && "typical " in page && "longest " in page)
            assertTrue("First choices above 80%" in page)
            assertTrue("Proofs most routes could not win" in page)
            assertTrue("Lines never reached" in page)
            assertTrue("Flags never set" in page)
            assertTrue("Ending rules" in page)
            val text = Fixtures.read("titles/_fixtures/mini/seasons/s1/e${index.inc()}.story")
            val excerpts = words(text).windowed(TOO_MANY).toSet()
            assertTrue(excerpts.isNotEmpty())
            report.lineSequence().forEach { line ->
                assertTrue(words(line).windowed(TOO_MANY).none { it in excerpts })
            }
        }
    }

    @Test
    fun proofsCountUnavailableEvidenceAndFirstChoicesIgnoreOtherPoliciesAndRetries() {
        val episode = LocalPacks.mini.first()
        val pack = episode.pack
        val start = World.start(LocalSimulation.mini.title, pack)
        val writer = WriterMetrics(episode)
        val first = pack.interactions.indexOfFirst { it.options.size > ONE }
        val proof = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        val visits = BitSet()
        for ((pc, op) in pack.ops.withIndex()) {
            if (op is Op.Ask && (op.interaction == first || op.interaction == proof)) visits.set(pc)
        }
        val left = OptionKey(first, ZERO)
        val right = OptionKey(first, ONE)
        for (random in listOf(true, false)) {
            val picks = if (random) mapOf(left to ONE, right to ONE) else mapOf(right to ONE)
            val counts = ExecutionCounts(visits, picks, emptyMap())
            writer.record(RunTrace(emptyList(), start, counts, Stop.ENDED, RouteEvidence(pack, random)))
        }
        val notes = writer.notes(Coverage(episode, emptySet()).report(), emptyList())
        assertTrue("option 1 first for 1 of 1" in notes.choices.single())
        assertTrue("2 of 2 routes" in notes.proofs.single())
        assertTrue("line " in notes.proofs.single())
        assertTrue(notes.flags.isNotEmpty())
    }

    @Test
    fun eightyPercentIsNotAWarningAndRulesApplyOnlyAtTheirEpisode() {
        assertFalse(dominates(FOUR, FIVE))
        assertTrue(dominates(FIVE, FIVE))
        val rule = EndingRule.AlwaysBy(EPISODES, FlagId("TEST"))
        val checks = listOf(rule)
        val stops = mapOf(Stop.ENDED to RUNS)
        val failures = listOf(RuleFailure(SEED, EPISODES, ZERO))
        assertTrue(ruleResults(ONE, checks, failures, stops).isEmpty())
        assertTrue("first seed $SEED" in ruleResults(EPISODES, checks, failures, stops).single())
        assertTrue("passed for $RUNS endings" in ruleResults(EPISODES, checks, emptyList(), stops).single())
    }

    private fun words(text: String) = WORD.findAll(text.lowercase()).map { it.value }.toList()

    private companion object {
        val WORD = Regex("[\\p{L}\\p{M}\\p{N}]+")
        const val RUNS = 50
        const val SEED = 1L
        const val ZERO = 0
        const val ONE = 1
        const val EPISODES = 2
        const val FOUR = 4
        const val FIVE = 5
        const val TOO_MANY = 9
    }
}
