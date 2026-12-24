package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.DirectorSnapshot
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.Loader
import studio.engine.session.PackSource
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.EngineDriver
import studio.testkit.VirtualDirector
import java.io.InputStream
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.measureTimedValue

internal class LoaderTest {
    @Test
    fun aFreshSlotAndAnEndedEpisodeOpenInTheirRespectiveStates() {
        val (title, pack) = sample()
        val slot = AtomicStore(MemoryFileSpace())
        SaveRig(slot).use { rig ->
            val first = rig.open()
            assertEquals(SessionStatus.PLAYING, first.state.value.status)
            assertTrue(first.journal.inputs.isEmpty())
            rig.close(first)
            val result = World.start(title, pack).finish()
            val file = SaveFile(title.manifest.id, title.manifest.version, SeasonState().record(result))
            assertIs<Outcome.Ok<Unit>>(slot.save(file))
            val finished = rig.open()
            assertEquals(SessionStatus.EPISODE_ENDED, finished.state.value.status)
            assertEquals(result, finished.world.result)
            rig.close(finished)
        }
    }

    @Test
    fun aLateFirstEpisodeResumesUnderTheMedianBudget() {
        val (title, pack) = sample(referenceId)
        val journal = lateJournal()
        val step = assertIs<ReplayResult.Finished>(Replayer.replay(pack, World.start(title, pack), journal)).step
        val point = DirectorSnapshot(revealed = step.world.seq, completedEmits = step.emits.size, locked = false)
        val header = pack.header
        val current =
            CurrentEpisode(
                step.world.episode,
                header.contentHash,
                header.structureHash,
                journal = journal,
                director = point,
            )
        val slot = AtomicStore(MemoryFileSpace())
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        assertIs<Outcome.Ok<Unit>>(slot.save(file))
        SaveRig(slot, title.manifest.id).use { rig ->
            val samples =
                List(SAMPLES) {
                    val (session, duration) = measureTimedValue { rig.open() }
                    assertEquals(SessionStatus.PLAYING, session.state.value.status)
                    assertEquals(point.revealed, session.state.value.view.revealed)
                    assertEquals(journal.inputs.size, session.journal.inputs.size)
                    rig.close(session)
                    duration.inWholeMicroseconds
                }
            val median = samples.sorted()[SAMPLES / HALF]
            System.out.appendLine("Episode 1 late load median $median us")
            assertTrue(median < MAX_US)
        }
    }

    private fun lateJournal(): Journal {
        var log = Journal()
        var prior = log
        var previous: World? = null
        val route =
            EngineDriver.forTitle(referenceId) { step, input ->
                if (input != null) {
                    prior = log
                    log = log.append(input, checkNotNull(previous), step)
                }
                previous = step.world
            }
        route.start(FIRST)
        route.runPolicy(FirstRight)
        return prior
    }

    private companion object {
        const val FIRST = 1
        const val SAMPLES = 11
        const val HALF = 2
        const val MAX_US = 40_000L
    }
}

internal class SamplePacks(
    private val installed: (String, Int) -> EngineFixture = ::sample,
) : PackSource {
    override suspend fun titles(): List<TitleId> = listOf(sample().first.manifest.id)

    override suspend fun title(id: TitleId): Outcome<TitlePack> = Outcome.Ok(installed(id.value, FIRST).first)

    override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
        Outcome.Ok(installed(key.title.value, key.episode).second)

    override fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream> = error("No asset expected during a load")

    private companion object {
        const val FIRST = 1
    }
}

internal class SaveRig(
    val store: AtomicStore,
    private val id: TitleId = sample().first.manifest.id,
    source: PackSource = SamplePacks(),
    debug: Boolean = false,
) : AutoCloseable {
    val time =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                Loader(scope, source, { store }, clock, dispatcher, dispatcher, debug = debug)
            },
            { MutableStateFlow(Unit) },
        )

    fun open(): TitleSession {
        var loaded: Outcome<TitleSession>? = null
        time.scope.launch { loaded = time.director.open(id) }
        time.advance(NOW)
        return assertIs<Outcome.Ok<TitleSession>>(assertNotNull(loaded)).value
    }

    fun close(session: TitleSession) {
        session.intent(Intent.Close)
        time.advance(NOW)
        assertEquals(SessionStatus.CLOSED, session.state.value.status)
    }

    override fun close() {
        time.close()
    }

    private companion object {
        const val NOW = 0L
    }
}
