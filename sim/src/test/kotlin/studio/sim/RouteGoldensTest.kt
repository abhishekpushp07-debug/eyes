package studio.sim

import org.junit.Test
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class RouteGoldensTest {
    @Test
    fun everyLocalEpisodeMatchesAllThreeRecordedRoutes() {
        assertEquals(MINI_COUNT, compare("mini", LocalSimulation.mini))
        assertEquals(REFERENCE_COUNT, compare("reference", LocalSimulation.reference))
    }

    private fun compare(
        prefix: String,
        inputs: CompiledInputs,
    ): Int {
        val directory = Fixtures.repoRoot().resolve("sim/src/test/golden")
        val canonical = CanonicalWalk(inputs)
        var recorded = ZERO
        for (route in CanonicalRoute.entries) {
            val episodes = canonical.transcripts(route)
            for ((index, actual) in episodes.withIndex()) {
                val file = "$prefix-${route.name.lowercase()}-${index.inc()}.txt"
                val expected = Files.readString(directory.resolve(file))
                assertTrue(actual.isNotBlank())
                val line = firstDifference(expected, actual)
                assertEquals(null, line, "A delivery changed in $file at line $line")
                recorded++
            }
        }
        return recorded
    }

    private fun firstDifference(
        expected: String,
        actual: String,
    ): Int? {
        if (actual == expected) return null
        val before = expected.lines()
        val after = actual.lines()
        val firstChange =
            (ZERO until maxOf(before.size, after.size)).firstOrNull { index ->
                before.getOrNull(index) != after.getOrNull(index)
            }
        return firstChange?.inc() ?: ONE
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val MINI_COUNT = 6
        const val REFERENCE_COUNT = 18
    }
}
