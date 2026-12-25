package studio.engine

import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.engine.world.Status
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class EndingBookmarkTest {
    private val title = sample().first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val save = Input.SavePin(chat.id, VISIBLE)
    private val pin = PlayerPin(chat.id, VISIBLE, EPISODE)

    @Test
    fun theLastReplyCanBeSavedBeforeTheLockAndSurvivesReloadAndCompaction() {
        val store = AtomicStore(MemoryFileSpace())
        val packs = SamplePacks { _, _ -> ending() }
        SaveRig(store, source = packs).use { rig ->
            saveAndCloseDuringEnding(rig)
            val session = rig.open()
            assertNull(session.state.value.notice)
            assertEquals(VISIBLE, session.state.value.director.revealed)
            assertEquals(setOf(pin), session.world.inventory.playerPins)
            session.intent(Intent.Play(Input.SavePin(chat.id, LAST)))
            rig.time.advance(NOW)
            assertNotNull(session.state.value.lastRejection)
            session.intent(Intent.Play(Input.DropPin(chat.id, VISIBLE)))
            rig.time.advance(NOW)
            assertEquals(emptySet(), session.world.inventory.playerPins)
            session.intent(Intent.Play(save))
            rig.time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            assertEquals(LAST, session.state.value.director.revealed)
            val file = assertNotNull(store.load().getOrNull())
            val end = file.season.results.single()
            assertEquals(setOf(pin), end.carry.inventory.playerPins)
            var rows = NONE
            rig.time.scope.launch { rows = session.history(chat.id).size }
            rig.time.advance(NOW)
            assertEquals(LAST, rows)
            session.intent(Intent.Play(Input.DropPin(chat.id, VISIBLE)))
            rig.time.advance(NOW)
            assertNotNull(session.state.value.lastRejection)
            assertEquals(setOf(pin), session.world.inventory.playerPins)
            rig.close(session)
        }
    }

    private fun saveAndCloseDuringEnding(rig: SaveRig) {
        val session = rig.open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(chat))
        rig.time.advanceUntilIdle()
        var requested = false
        rig.time.observe(session.state) { state ->
            if (!requested && state.director.revealed == VISIBLE) {
                requested = true
                assertEquals(Status.ENDED, session.world.status)
                session.intent(Intent.Play(save))
                session.intent(Intent.Close)
            }
        }
        session.intent(Intent.Play(Input.Send))
        rig.time.advanceUntilIdle()
        assertTrue(requested)
        val journal = session.journal
        assertEquals(listOf(Input.Send, save), journal.inputs.toList())
        assertEquals(SessionStatus.CLOSED, session.state.value.status)
    }

    private fun ending(): EngineFixture {
        val contacts = title.cast.contacts
        val me = contacts.first { it.kind == ContactKind.ME }.id
        val sender = contacts.first { it.kind == ContactKind.PERSON }.id
        val send = Op.Say(me, Body.Text("Ready"))
        val reply = Op.Say(sender, Body.Text("Here"))
        val ops = listOf(Op.Enter(chat), send, reply, Op.Hold(MINUTES), reply, Op.Lock("End", true))
        return title to EpisodePack(sample().second.header, ops).withHashes()
    }

    private companion object {
        const val NOW = 0L
        const val NONE = 0
        const val EPISODE = 1
        const val VISIBLE = 2
        const val LAST = 3
        const val MINUTES = 3
    }
}
