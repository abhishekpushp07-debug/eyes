package studio.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class RootHostRestoreTest {
    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun backDuringCatalogLoadingCannotCreateAHiddenReader() =
        runTest {
            val source = DelayedCatalog(TestPacks())
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, source)
            val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            val root = RootHost(fixture.graph, scope, MINI_ID.value)
            try {
                root.start(null)
                source.requested.await()
                assertEquals(RootState.Booting(MINI_ID), root.state.value)
                val closed = CompletableDeferred<Unit>()
                root.exit { closed.complete(Unit) }
                closed.await()
                source.resume.complete(Unit)
                root.startup.first { it != null }
                testScheduler.runCurrent()
                assertIs<RootState.Hub>(root.state.value)
                assertNull(root.title.value)
                assertEquals(ZERO, source.episodeReads)
            } finally {
                source.resume.complete(Unit)
                root.destroy()
                scope.coroutineContext.job.join()
            }
        }
}

private class DelayedCatalog(
    private val source: PackSource,
) : PackSource by source {
    val requested = CompletableDeferred<Unit>()
    val resume = CompletableDeferred<Unit>()
    var episodeReads = ZERO
        private set

    override suspend fun titles(): List<TitleId> {
        requested.complete(Unit)
        resume.await()
        return source.titles()
    }

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        episodeReads++
        return source.episode(key)
    }
}

private const val ZERO = 0
