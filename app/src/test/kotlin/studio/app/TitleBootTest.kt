package studio.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.director.DirectorMode
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.world.EpisodeKey
import studio.kernel.EngineApi
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SaveFormat
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.TestDispatchers
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

internal class TitleBootTest {
    @Test
    fun newerSaveRequiresAnUpdateAndStaysUntouched() =
        runTest {
            val packs = TestPacks()
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, packs)
            val version = packs.installed(MINI_ID).manifest.version
            val file = SaveFile(MINI_ID, version, formatVersion = SaveFormat.CURRENT.inc())
            val bytes = SaveCodec.encode(file)
            val slot = fixture.files(MINI_ID)
            slot.writeTemp(AtomicStore.MAIN, bytes)
            assertEquals(BootResult.Failure.NeedsNewerApp, TitleBoot(fixture.graph).open(this, MINI_ID))
            assertContentEquals(bytes, slot.read(AtomicStore.MAIN))
        }

    @Test
    fun failedWriteRoutesToTheStorageAction() =
        runTest {
            val source =
                object : PackSource by TestPacks() {
                    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
                        Outcome.Err(listOf(Problem(ProblemCode.SAVE_WRITE_FAILED, Severity.ERROR, "Write failed")))
                }
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, source)
            assertEquals(BootResult.Failure.Storage, TitleBoot(fixture.graph).open(this, MINI_ID))
        }

    @Test
    fun verifiedPackStartsPlayingWithDirectorPaused() =
        runTest {
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks())
            val boot = assertIs<BootResult.Ready>(TitleBoot(fixture.graph).open(this, MINI_ID))
            try {
                val session = boot.session
                assertEquals(SessionStatus.PLAYING, session.state.value.status)
                assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
                val opening = RootState.Booting(MINI_ID)
                val active = assertIs<RootState.InTitle>(opening.next(RootEvent.Ready(MINI_ID, session)))
                assertEquals(opening, RootState.restore(active.savedId))
                assertSame(active, active.next(RootEvent.Open(MINI_ID)))
                assertSame(active, active.next(RootEvent.Ready(MINI_ID, session)))
                assertSame(active, active.next(RootEvent.Failed(MINI_ID, "Unavailable")))
                assertEquals(RootState.Hub(), active.next(RootEvent.Exit))
            } finally {
                boot.session.intent(Intent.Close)
                boot.session.state.first { it.status == SessionStatus.CLOSED }
            }
        }

    @Test
    fun aSecondReaderCanRetryOnceTheFirstCloses() =
        runTest {
            val graph = TestGraph(TestDispatchers(testScheduler).dispatchers, TestPacks()).graph
            val reader = TitleBoot(graph)
            val other = TitleBoot(graph)
            val first = assertIs<BootResult.Ready>(reader.open(this, MINI_ID))
            try {
                assertEquals(BootResult.Failure.AlreadyOpen, other.open(this, MINI_ID))
                assertEquals(SessionStatus.PLAYING, first.session.state.value.status)
            } finally {
                first.session.intent(Intent.Close)
                first.session.state.first { it.status == SessionStatus.CLOSED }
            }
            val retry = assertIs<BootResult.Ready>(other.open(this, MINI_ID))
            retry.session.intent(Intent.Close)
            retry.session.state.first { it.status == SessionStatus.CLOSED }
        }

    @Test
    fun absentEpisodeGivesAnActionableFailure() =
        runTest {
            val source =
                object : PackSource by TestPacks() {
                    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> = unavailable()
                }
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, source)
            assertEquals(BootResult.Failure.PackMissing, TitleBoot(fixture.graph).open(this, MINI_ID))
        }

    @Test
    fun aNewerApiStopsBeforeEpisodeDecoding() =
        runTest {
            val installed = TestPacks()
            val source =
                object : PackSource by installed {
                    override suspend fun title(id: TitleId): Outcome<TitlePack> =
                        installed.title(id).map { pack ->
                            val old = pack.manifest
                            val newer =
                                TitleManifest(
                                    old.id,
                                    old.name,
                                    old.version,
                                    EngineApi.CURRENT.inc(),
                                    seasons = old.seasons,
                                )
                            pack.copy(manifest = newer)
                        }

                    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
                        error("Unexpected episode read")
                }
            val fixture = TestGraph(TestDispatchers(testScheduler).dispatchers, source)
            assertEquals(BootResult.Failure.NeedsNewerApp, TitleBoot(fixture.graph).open(this, MINI_ID))
        }
}
