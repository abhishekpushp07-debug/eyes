package studio.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.save.SaveFile
import studio.engine.session.PackSource
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class NextEpisodeRetryTest {
    @Test
    fun retryAfterAMissingEpisodeWaitsForASlowReadAndKeepsTheFinishedEpisode() =
        runTest {
            val packs = TestPacks()
            val source = SlowRetry(packs)
            val graph = TestGraph(TestDispatchers(testScheduler).dispatchers, source).graph
            val result = EpisodeResult(Carry(), Stats())
            val slot = graph.store(MINI_ID)
            val save = SaveFile(MINI_ID, packs.installed(MINI_ID).manifest.version, SeasonState().record(result))
            assertNotNull(slot.save(save).getOrNull())
            val owner = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            val host = RootHost(graph, owner, null, solo = MINI_ID)
            try {
                host.start(null)
                val failure = assertIs<RootState.Hub>(host.state.first { it !is RootState.Booting })
                assertEquals(BootResult.Failure.PackMissing.message, failure.message)
                source.available = true
                host.open(assertNotNull(failure.failedTitle))
                val playing = assertIs<RootState.InTitle>(host.state.first { it !is RootState.Booting })
                assertEquals(SECOND, playing.session.state.value.episode.episode)
                val disk = assertNotNull(slot.load().getOrNull())
                assertEquals(SECOND, disk.current?.key?.episode)
                assertEquals(result, disk.season.results.single())
            } finally {
                host.destroy()
                owner.coroutineContext.job.join()
            }
        }
}

private class SlowRetry(
    private val packs: TestPacks,
) : PackSource by packs {
    var available = false

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        if (key.episode == SECOND) {
            if (!available) return unavailable()
            delay(SLOW_READ_MS)
        }
        return packs.episode(key)
    }
}

private const val SECOND = 2
private const val SLOW_READ_MS = 6_500L
