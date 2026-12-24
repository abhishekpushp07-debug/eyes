package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.FlagId
import studio.testkit.Fixtures
import java.nio.file.Files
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
