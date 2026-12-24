package studio.engine

import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.SeasonState
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class SessionRecoveryTest {
    private val disk = MemoryFileSpace()
    private val store = AtomicStore(disk)
    private val title = sample().first

    @Test
    fun aRecoveredBackupIsRepairedAndAcknowledgedOnlyOnce() {
        val file = SaveFile(title.manifest.id, title.manifest.version)
        repeat(TWO) { assertIs<Outcome.Ok<Unit>>(store.save(file)) }
        disk.files[AtomicStore.MAIN] = byteArrayOf()
        SaveRig(store).use { rig ->
            val session = rig.open()
            assertEquals(SessionNotice.RESTORED_FROM_BACKUP, session.state.value.notice)
            session.intent(Intent.AcknowledgeNotice)
            rig.time.advance(NOW)
            assertNull(session.state.value.notice)
            rig.close(session)
            val next = rig.open()
            assertNull(next.state.value.notice)
            rig.close(next)
        }
    }

    @Test
    fun aFinishedBackupStaysCompactedAndDoesNotRepeatTheNotice() {
        val result = World.start(title, sample().second).finish()
        val season = SeasonState().record(result)
        val file = SaveFile(title.manifest.id, title.manifest.version, season)
        assertIs<Outcome.Ok<Unit>>(store.save(file))
        assertTrue(disk.rename(AtomicStore.MAIN, AtomicStore.BACKUP))
        SaveRig(store).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            assertEquals(SessionNotice.RESTORED_FROM_BACKUP, session.state.value.notice)
            session.intent(Intent.AcknowledgeNotice)
            rig.close(session)
            val repaired = assertNotNull(store.load().getOrNull())
            assertNull(repaired.current)
            assertEquals(season, repaired.season)
            val reopened = rig.open()
            assertNull(reopened.state.value.notice)
            assertEquals(SessionStatus.EPISODE_ENDED, reopened.state.value.status)
            rig.close(reopened)
        }
    }

    @Test
    fun aReplayThatAcceptsTheLastInputButFaultsRestartsInsteadOfOpeningTheFault() {
        val script = brokenEpisode()
        val start = World.start(title, script)
        val journal = Journal().append(Input.Send)
        val replay = assertIs<ReplayResult.Finished>(Replayer.replay(script, start, journal))
        assertEquals(Status.FAULTED, replay.step.world.status)
        val header = script.header
        val current = CurrentEpisode(start.episode, header.contentHash, header.structureHash, journal = journal)
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current)
        assertIs<Outcome.Ok<Unit>>(store.save(file))
        SaveRig(store, source = SamplePacks { _, _ -> title to script }).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, session.state.value.notice)
            assertTrue(session.journal.inputs.isEmpty())
        }
    }

    @Test
    fun aBrokenSendNeverReachesTheJournalOrLoopsAutomatically() {
        val script = brokenEpisode()
        SaveRig(store, source = SamplePacks { _, _ -> title to script }).use { rig ->
            val session = rig.open()
            val before = session.world
            val notice =
                session.state.value.director.notices
                    .single()
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.setAutoSend(true)
            session.intent(Intent.Unlock(notice))
            rig.time.advance(NOW)
            assertEquals(SessionStatus.FAULTED, session.state.value.status)
            val issue = assertNotNull(session.state.value.lastRejection)
            assertEquals(ProblemCode.ENGINE_OP_INVALID, issue.code)
            session.intent(Intent.Play(Input.Send))
            session.intent(Intent.Pause)
            session.intent(Intent.Resume)
            rig.time.advance(NOW)
            assertEquals(SessionStatus.FAULTED, session.state.value.status)
            session.intent(Intent.RetryStep)
            rig.time.advance(RETRY)
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertNull(session.state.value.lastRejection)
            assertNotNull(session.state.value.director.ready)
            assertSame(before, session.world)
            session.intent(Intent.Play(Input.Send))
            rig.time.advance(NOW)
            assertEquals(SessionStatus.FAULTED, session.state.value.status)
            assertTrue(session.journal.inputs.isEmpty())
            rig.close(session)
            assertTrue(assertNotNull(store.load().getOrNull()?.current).journal.inputs.isEmpty())
            val reopened = rig.open()
            assertEquals(SessionStatus.PLAYING, reopened.state.value.status)
            assertNull(reopened.state.value.notice)
            rig.close(reopened)
        }
    }

    private fun brokenEpisode(): EpisodePack {
        val player = title.cast.contacts.first { it.kind == ContactKind.ME }
        val context =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val line = Op.Say(player.id, Body.Text("Send"))
        return EpisodePack(sample().second.header, listOf(Op.Enter(context), line, Op.Ask(TWO))).withHashes()
    }

    private companion object {
        const val TWO = 2
        const val NOW = 0L
        const val RETRY = 5_000L
    }
}
