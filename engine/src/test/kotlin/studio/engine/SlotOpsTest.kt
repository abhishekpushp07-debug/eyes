package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import studio.engine.director.DirectorSnapshot
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.PinId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SlotOpsTest {
    private val title = sample().first
    private val pack = sample().second
    private val carry: Carry =
        Carry(
            flags = persistentSetOf(FlagId("BEFORE")),
            inventory = Inventory(pins = persistentMapOf(PinId("P77") to PinState(NONE))),
            meters = World.start(title, pack).meters,
        )
    private val start = Vm.run(pack, World.start(title, pack, carry))
    private val input = assertNotNull(FirstRight(title to pack, start))
    private val step = assertNotNull(Vm.apply(pack, start.world, input).getOrNull())
    private val current =
        CurrentEpisode(
            step.world.episode,
            pack.header.contentHash,
            pack.header.structureHash,
            carry,
            journal = Journal().append(input, start.world, step),
            director = DirectorSnapshot(step.world.seq, completedEmits = step.emits.size),
        )

    @Test
    fun startEpisodeCannotReplaceAnActiveJournalOrReplayAFinishedEpisode() {
        val store = saved()
        SaveRig(store).use { rig ->
            val active = rig.open()
            for (number in FIRST..SECOND) {
                active.intent(Intent.StartEpisode(number))
                rig.time.advance(NOW)
                assertNotNull(active.state.value.lastRejection)
                assertEquals(current.journal, active.journal)
                assertEquals(step.world, active.world)
            }
            rig.close(active)
            val compact = finishedEpisode(title.manifest.id.value, NOW).after
            assertIs<Outcome.Ok<Unit>>(store.save(compact))
            val finished = rig.open()
            finished.intent(Intent.StartEpisode(FIRST))
            rig.time.advance(NOW)
            assertNotNull(finished.state.value.lastRejection)
            assertEquals(SessionStatus.EPISODE_ENDED, finished.state.value.status)
            assertEquals(compact, store.load().getOrNull())
        }
    }

    @Test
    fun onlyTheTitlePageMayRestartAndResetRequiresConfirmation() {
        val slot = saved()
        SaveRig(slot).use { rig ->
            val session = rig.open()
            session.intent(Intent.RestartEpisode)
            rig.time.advance(NOW)
            assertNotNull(session.state.value.lastRejection)
            assertEquals(current.journal, session.journal)
            session.intent(Intent.View(ViewState(route = "title")))
            session.intent(Intent.RestartEpisode)
            rig.time.advance(NOW)
            assertTrue(session.journal.inputs.isEmpty())
            assertEquals(start.world, session.world)
            session.intent(Intent.ResetTitle(false))
            rig.time.advance(NOW)
            assertTrue(slot.exists())
            assertNotNull(session.state.value.lastRejection)
            session.intent(Intent.ResetTitle(true))
            rig.time.advanceUntilIdle()
            assertEquals(SessionStatus.CLOSED, session.state.value.status)
            assertTrue(slot.files.list().isEmpty())
        }
    }

    @Test
    fun debugExportAndImportRestoreTheSameBoundaryWithoutAliasingBytes() {
        val bytes =
            SaveRig(saved(), debug = true).use { rig ->
                val session = rig.open()
                val value = assertIs<Outcome.Ok<ByteArray>>(rig.export(session)).value
                assertNotNull(session.debugHash())
                rig.close(session)
                value
            }
        SaveRig(AtomicStore(MemoryFileSpace()), debug = true).use { rig ->
            val session = rig.open()
            session.intent(Intent.ImportSave(bytes))
            bytes.fill(NONE.toByte())
            rig.time.advance(NOW)
            assertNull(session.state.value.lastRejection)
            assertEquals(current.director.revealed, session.state.value.view.revealed)
            assertEquals(current.journal, session.journal)
            assertEquals(step.world, session.world)
            rig.close(session)
        }
    }

    @Test
    fun normalSessionsRejectDebugOperations() {
        SaveRig(saved()).use { rig ->
            val session = rig.open()
            assertNull(session.debugHash())
            assertIs<Outcome.Err>(rig.export(session))
            session.intent(Intent.ImportSave(byteArrayOf()))
            rig.time.advance(NOW)
            assertNotNull(session.state.value.lastRejection)
            assertEquals(step.world, session.world)
            rig.close(session)
        }
    }

    private fun SaveRig.export(session: TitleSession): Outcome<ByteArray> {
        var result: Outcome<ByteArray>? = null
        time.scope.launch {
            val reply = CompletableDeferred<Outcome<ByteArray>>()
            session.intent(Intent.ExportSave(reply))
            result = reply.await()
        }
        time.advance(NOW)
        return assertNotNull(result)
    }

    private fun saved(): AtomicStore {
        val store = AtomicStore(MemoryFileSpace())
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        assertIs<Outcome.Ok<Unit>>(store.save(file))
        return store
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val SECOND = 2
        const val NOW = 0L
    }
}
