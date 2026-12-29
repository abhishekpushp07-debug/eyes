package studio.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.TestDispatchers
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class RootHostRestoreTest {
    @Test
    fun trimReachesOnlyTheCurrentPhoneAndStopsAfterDisposal() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks())
            val root = RootHost(fixture.graph, backgroundScope, MINI_ID.value)
            val calls = mutableListOf<String>()
            root.onTrim()
            val first = root.watchImageTrim { calls.add("first") }
            root.onTrim()
            val current = root.watchImageTrim { calls.add("current") }
            first.close()
            root.onTrim()
            current.close()
            root.onTrim()
            assertEquals(listOf("first", "current"), calls)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun continueClosesTheCompletedSessionAndOpensItsTitleDetails() =
        runTest {
            val packs = TestPacks()
            val source =
                object : PackSource by packs {
                    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
                        packs.episode(key).map { base ->
                            val ops = listOf(Op.Enter(OpContext.InScene), Op.Lock("Done", true))
                            EpisodePack(base.header, ops).withHashes()
                        }
                }
            val fixture = TestGraph(TestDispatchers(testScheduler), source)
            val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            val root = RootHost(fixture.graph, scope, MINI_ID.value, solo = null)
            try {
                root.start(null)
                root.onStart()
                testScheduler.advanceUntilIdle()
                val session = assertIs<RootState.InTitle>(root.state.value).session
                session.intent(Intent.Unlock())
                testScheduler.advanceUntilIdle()
                assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
                val refusing = mutableListOf<Boolean>()
                val screen = UnconfinedTestDispatcher(testScheduler)
                backgroundScope.launch(screen) {
                    root.state.collect { if (it is RootState.Hub) refusing.add(root.exiting) }
                }
                root.leaveTitle { error("The library must remain open") }
                testScheduler.advanceUntilIdle()
                assertEquals(listOf(false), refusing, "the library refuses nothing from its first moment on")
                assertEquals(SessionStatus.CLOSED, session.state.value.status)
                assertIs<RootState.Hub>(root.state.value)
                assertEquals(MINI_ID, root.detail.value)
            } finally {
                root.destroy()
                scope.coroutineContext.job.join()
            }
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun replacementWaitsForTheOutgoingWriter() =
        runTest {
            val writer = PausableWriter(StandardTestDispatcher(testScheduler))
            val dispatchers = TestDispatchers(testScheduler).dispatchers.copy(default = writer)
            val fixture = TestGraph(dispatchers, TestPacks())

            fun host(): RootHost {
                val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
                return RootHost(fixture.graph, scope, MINI_ID.value)
            }

            val first = host()
            first.start(null)
            val original = assertIs<RootState.InTitle>(first.state.first { it is RootState.InTitle }).session
            testScheduler.runCurrent()
            writer.pause = true
            first.destroy()
            val next = host()
            try {
                val reads = fixture.accesses.get()
                next.start(null)
                testScheduler.runCurrent()
                assertEquals(SessionStatus.PLAYING, original.state.value.status)
                assertEquals(reads, fixture.accesses.get())
                assertNull(next.startup.value)
                writer.resume.complete(Unit)
                testScheduler.runCurrent()
                assertEquals(SessionStatus.CLOSED, original.state.value.status)
                val restored = assertIs<RootState.InTitle>(next.state.value)
                assertEquals(MINI_ID, restored.titleId)
                assertNotSame(original, restored.session)
            } finally {
                writer.resume.complete(Unit)
                next.destroy()
                next.scope.coroutineContext.job
                    .join()
            }
        }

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

/** Delay the real session actor's Close command while startup and storage remain runnable. */
private class PausableWriter(
    private val delegate: CoroutineDispatcher,
) : CoroutineDispatcher() {
    var pause = false
    val resume = CompletableDeferred<Unit>()

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        if (pause && !resume.isCompleted) {
            resume.invokeOnCompletion { delegate.dispatch(context, block) }
        } else {
            delegate.dispatch(context, block)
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
