package studio.sim

import org.junit.Test
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class EndingCampaignTest {
    @Test
    fun allFourThousandSeasonRunsSatisfyTheEndingRule() {
        val data = LocalSimulation.reference
        val rulesFile =
            Fixtures
                .repoRoot()
                .resolve(
                    "titles",
                ).resolve(data.title.manifest.id.value)
                .resolve("rules.toml")
        val rules = checkNotNull(EndingRules.read(rulesFile).getOrNull())
        assertTrue(rules.any { it is EndingRule.ExactlyOneOf })
        val season = Playtest(data.title, LocalPacks.season, rules)
        val runs = season.run(RUNS, SEED)
        val outcomes = runs.report.stops
        assertEquals(RUNS, outcomes[ENDING_EPISODE.dec()][Stop.ENDED])
        outcomes.forEach { assertEquals(RUNS, it[Stop.ENDED]) }
        assertEquals(ZERO, runs.failures.rules)
        assertEquals(ZERO, runs.failures.invariants)
    }

    private companion object {
        const val ZERO = 0
        const val SEED = 1L
        const val ENDING_EPISODE = 5
        const val RUNS = 4000
    }
}
