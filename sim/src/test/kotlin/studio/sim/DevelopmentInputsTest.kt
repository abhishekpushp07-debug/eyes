package studio.sim

import org.junit.Test
import studio.script.compiler.lower.LoweredEpisode
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Keep private fields and diagnostics out of assertion messages. */
internal object LocalPacks {
    val mini by lazy { read("titles/_fixtures/mini") }
    val big by lazy { read("titles/_fixtures/big") }
    val calls by lazy { read("titles/_fixtures/p64") }
    val field by lazy { read("titles/_fixtures/p65") }
    val season by lazy {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        read("titles/$id")
    }

    private fun read(path: String): List<LoweredEpisode> {
        val result = DevelopmentInputs.read(Fixtures.repoRoot().resolve(path))
        return requireNotNull(result.getOrNull()) {
            result
                .problemsOrEmpty()
                .groupingBy { it.code }
                .eachCount()
                .toString()
        }
    }
}

internal class DevelopmentInputsTest {
    @Test
    fun allLocalDevelopmentPacksHaveVerifiedOperationsAndSourceMaps() {
        assertEquals(SHORT_SEASON, LocalPacks.mini.size)
        assertEquals(FULL_SEASON, LocalPacks.season.size)
        for (episode in LocalPacks.mini + LocalPacks.season) {
            assertTrue(episode.pack.ops.isNotEmpty())
            assertEquals(episode.pack.ops.size, episode.sources.refs.size)
        }
    }

    private companion object {
        const val SHORT_SEASON = 2
        const val FULL_SEASON = 6
    }
}
