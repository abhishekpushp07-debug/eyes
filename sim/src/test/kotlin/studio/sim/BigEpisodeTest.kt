package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import kotlin.test.assertEquals

/** The made-up episode as large as the largest chapter, played by the robot. */
internal class BigEpisodeTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun fourHundredRunsEndWithoutAStuckState() {
        val season = LocalPacks.big
        val title = SimStudio(Fixtures.repoRoot())
        val request = SimRequest("big", RUNS, SEED, null)
        assertEquals(
            SimSummary(season.size, RUNS, NONE, NONE),
            title.run(request, temporary.root.toPath()),
        )
    }

    private companion object {
        const val RUNS = 400
        const val SEED = 1L
        const val NONE = 0
    }
}
