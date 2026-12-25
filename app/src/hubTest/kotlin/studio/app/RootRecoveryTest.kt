package studio.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.testkit.TestDispatchers
import studio.ui.hub.HubState
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Keep the same shelf and reader owner through failure, retry, exit and a fresh boot. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class RootRecoveryTest {
    @Test
    fun backDuringRestoreStillDrawsTheLibraryWhenTheCatalogWinsTheRace() =
        runTest {
            val disk = QueuedDisk()
            val dispatchers = TestDispatchers(testScheduler).dispatchers.copy(io = disk)
            val fixture = TestGraph(dispatchers, TestPacks())
            val owner = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
            val host = RootHost(fixture.graph, owner, MINI_ID.value)
            try {
                host.start(null)
                testScheduler.runCurrent()
                host.exit()
                testScheduler.runCurrent()
                // Complete startup first, while the exit's disk write is still pending.
                val closing = disk.jobs.removeLast()
                disk.drain { testScheduler.runCurrent() }
                assertNotNull(host.startup.value)
                closing.run()
                disk.drain { testScheduler.runCurrent() }
                assertIs<RootState.Hub>(host.state.value)
                assertIs<HubState.Ready>(assertNotNull(host.library).state.value)
            } finally {
                host.destroy()
                disk.drain { testScheduler.runCurrent() }
                owner.coroutineContext.job.join()
            }
        }

    @Test
    fun aDamagedPackCanBeRetriedFromTheSameShelf() =
        inLibrary(ProblemPacks()) { host, _, source ->
            val library = assertNotNull(host.library)
            assertIs<HubState.Ready>(library.state.value)
            library.open(MINI_ID)
            library.open(MINI_ID)
            settle()
            val failed = assertIs<RootState.Hub>(host.state.value)
            assertEquals(MINI_ID, failed.failedTitle)
            assertEquals(BootResult.Failure.PackDamaged.message, failed.message)
            assertNull(host.title.value)
            source.fault = false
            library.open(MINI_ID)
            settle()
            assertIs<RootState.InTitle>(host.state.value)
        }

    @Test
    fun afterAStoryFaultThePlayerCanStepBackOrLeave() =
        inLibrary(ProblemPacks(fault = true)) { host, _, _ ->
            val library = assertNotNull(host.library)
            library.open(MINI_ID)
            settle()
            val session = assertIs<RootState.InTitle>(host.state.value).session
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .single(),
                ),
            )
            settle()
            assertNotNull(session.state.value.director.ready)
            session.setAutoSend(true)
            settle()
            assertEquals(SessionStatus.FAULTED, session.state.value.status)
            assertEquals("OP_INVALID", session.state.value.faultCode())
            session.intent(Intent.RetryStep)
            session.setAutoSend(false)
            settle()
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertNotNull(session.state.value.director.ready)
            session.setAutoSend(true)
            settle()
            assertEquals(SessionStatus.FAULTED, session.state.value.status)
            host.exit()
            settle()
            assertIs<RootState.Hub>(host.state.value)
            assertIs<HubState.Ready>(library.state.value)
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
        }

    @Test
    fun aRepairedBackupNotifiesOnlyOnTheFirstOpen() =
        inLibrary(ProblemPacks(fault = false)) { host, fixture, source ->
            val files = fixture.files(MINI_ID)
            val save =
                SaveFile(
                    MINI_ID,
                    source.packs
                        .installed(MINI_ID)
                        .manifest.version,
                )
            val slot = AtomicStore(files)
            assertIs<Outcome.Ok<Unit>>(slot.save(save))
            assertIs<Outcome.Ok<Unit>>(slot.save(save))
            files.writeTemp(AtomicStore.MAIN, byteArrayOf())
            val library = assertNotNull(host.library)
            library.open(MINI_ID)
            settle()
            val session = assertIs<RootState.InTitle>(host.state.value).session
            assertEquals(SessionNotice.RESTORED_FROM_BACKUP, session.state.value.notice)
            session.intent(Intent.AcknowledgeNotice)
            settle()
            assertNull(session.state.value.notice)
            host.exit()
            settle()
            library.open(MINI_ID)
            settle()
            assertNull(
                assertIs<RootState.InTitle>(host.state.value)
                    .session.state.value.notice,
            )
        }

    private fun inLibrary(
        source: ProblemPacks,
        verify: RootChecks.(RootHost, TestGraph, ProblemPacks) -> Unit,
    ) = runTest {
        val fixture = TestGraph(TestDispatchers(testScheduler), source)
        val owner = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext.job))
        val host = RootHost(fixture.graph, owner, null)
        try {
            host.start(null)
            host.onStart()
            testScheduler.advanceUntilIdle()
            RootChecks { testScheduler.advanceUntilIdle() }.verify(host, fixture, source)
        } finally {
            host.destroy()
            owner.coroutineContext.job.join()
        }
    }
}

private class QueuedDisk : CoroutineDispatcher() {
    val jobs = ArrayDeque<Runnable>()

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        jobs.addLast(block)
    }

    fun drain(runMain: () -> Unit) {
        runMain()
        while (jobs.isNotEmpty()) {
            jobs.removeFirst().run()
            runMain()
        }
    }
}

private class RootChecks(
    val settle: () -> Unit,
)

private class ProblemPacks(
    var fault: Boolean? = null,
    val packs: TestPacks = TestPacks(),
) : PackSource by packs {
    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
        val title = packs.installed(key.title)
        return when (fault) {
            null -> {
                PackReader.read(byteArrayOf(), PackExpectation(key.title, key.season, key.episode, title.cast))
            }

            false -> {
                packs.episode(key)
            }

            true -> {
                val base = checkNotNull(packs.episode(key).getOrNull())
                val me = title.cast.contacts.first { it.kind == ContactKind.ME }
                val chat =
                    OpContext.InThread(
                        title.cast.threads
                            .first()
                            .id,
                    )
                val ops = listOf(Op.Enter(chat), Op.Say(me.id, Body.Text("Send")), Op.Ask(MISSING))
                Outcome.Ok(EpisodePack(base.header, ops).withHashes())
            }
        }
    }

    private companion object {
        const val MISSING = 2
    }
}
