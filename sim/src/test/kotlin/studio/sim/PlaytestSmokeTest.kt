package studio.sim

import org.junit.Test
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PlaytestSmokeTest {
    @Test
    fun actualCommandLoadsCompiledMiniAndReplaysFiveSelections() {
        val studio = SimStudio(Fixtures.repoRoot())
        val report = Fixtures.repoRoot().resolve("sim/build/playtest-smoke")
        val result = studio.run(SimRequest("mini", RUNS, SEED, null), report)
        assertTrue(result.successful)
        assertEquals(LINES, result.lines().size)
        assertTrue(Files.size(report.resolve("index.json")) > ZERO)
        assertTrue(Files.size(report.resolve("index.md")) > ZERO)
        val journal = mutableListOf<String>()
        repeat(MOVES) {
            val step = checkNotNull(studio.step("mini", FIRST, journal))
            val next = step.moves.firstOrNull() ?: return@repeat
            journal.add(next)
        }
        assertTrue(journal.isNotEmpty())
        val current = checkNotNull(studio.step("mini", FIRST, journal))
        val duplicate = checkNotNull(studio.step("mini", FIRST, journal))
        assertTrue(current.dump == duplicate.dump && current.delivery == duplicate.delivery)
        assertEquals(null, studio.step("mini", FIRST, listOf("invalid")))
    }

    private companion object {
        const val RUNS = 50
        const val SEED = 1L
        const val LINES = 6
        const val ZERO = 0L
        const val FIRST = 1
        const val MOVES = 5
    }
}
