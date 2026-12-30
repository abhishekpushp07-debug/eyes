package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.Pace
import studio.engine.query.visiblePins
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.pinName
import studio.engine.vm.Input
import studio.engine.vm.evidenceId
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What he calls a line he kept is his own work. It is still there after the phone went dark, and goes only with the line. */
internal class KeptNameTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)

    @Test
    fun aNameOutlivesTheProcess() =
        evening { rig, session, seq ->
            val pin = session.keep(rig, seq)
            session.tell(rig, Intent.NamePin(pin, "  He was not at home  "))
            assertEquals(mapOf(pin.value to "He was not at home"), session.names())
            rig.close(session)
            val again = rig.open()
            assertEquals(mapOf(pin.value to "He was not at home"), again.names())
            again.tell(rig, Intent.NamePin(pin, "He lied"))
            assertEquals(mapOf(pin.value to "He lied"), again.names())
            rig.close(again)
        }

    @Test
    fun anotherSaveOfTheSameMessageNeverInheritsAnOldName() =
        evening { rig, session, seq ->
            val pin = session.keep(rig, seq)
            session.tell(rig, Intent.NamePin(pin, "River"))
            session.tell(rig, Intent.Play(Input.DropPin(thread.id, seq)))
            assertEquals(emptyMap(), session.names())
            assertEquals(pin, session.keep(rig, seq))
            assertEquals(emptyMap(), session.names(), "it is another find")
            rig.close(session)
        }

    @Test
    fun onlyALineHeHoldsHasAName() =
        evening { rig, session, seq ->
            session.tell(rig, Intent.NamePin(PinId("P01"), "River"))
            assertEquals(emptyMap(), session.names())
            val pin = session.keep(rig, seq)
            for (name in listOf("", "   ", "two\nlines", "x".repeat(LONGEST.inc()))) {
                assertNull(pinName(name))
                session.tell(rig, Intent.NamePin(pin, name))
                assertEquals(emptyMap(), session.names())
            }
            for (sign in listOf(
                "🗝",
                "कि",
            )) {
                assertEquals(sign.repeat(LONGEST), pinName(sign.repeat(LONGEST)), "one sign")
            }
            rig.close(session)
        }

    /** An update may take a line away, and its pin with it. The save is as good as before. */
    @Test
    fun aNameWithoutItsLineIsNoDamage() =
        evening { rig, session, seq ->
            session.keep(rig, seq)
            rig.close(session)
            val file = assertNotNull(rig.store.load().getOrNull())
            val player = file.view.player.copy(names = persistentMapOf("saved:gone:7:1" to "River"))
            assertNotNull(rig.store.save(file.copy(view = file.view.copy(player = player))).getOrNull())
            val again = rig.open()
            again.tell(rig, Intent.Focus(null))
            assertEquals(emptyMap(), again.names())
            assertTrue(
                again.state.value.view.raw.inventory.playerPins
                    .isNotEmpty(),
            )
            rig.close(again)
        }

    private fun TitleSession.names(): Map<String, String> = state.value.visiblePins().names

    private fun TitleSession.tell(
        rig: SaveRig,
        intent: Intent,
    ) {
        intent(intent)
        rig.time.advanceUntilIdle()
    }

    private fun TitleSession.keep(
        rig: SaveRig,
        seq: Int,
    ): PinId {
        tell(rig, Intent.Play(Input.SavePin(thread.id, seq)))
        return state.value.view.raw.inventory.playerPins
            .single()
            .evidenceId
    }

    private fun evening(look: (SaveRig, TitleSession, Int) -> Unit) {
        val source =
            SamplePacks { id, number ->
                val said = Op.Say(thread.members.last(), Body.Text("Before the rain"))
                val waits = Op.Say(thread.members.first { it != thread.members.last() }, Body.Text("I am awake"))
                val header = sample(id, number).second.header
                val ops = listOf(Op.Enter(chat), said, waits, Op.Lock("End", true))
                fixture.first to EpisodePack(header, ops).withHashes()
            }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val session = rig.open()
            session.tell(rig, Intent.SetPace(Pace.INSTANT))
            session.tell(rig, Intent.Unlock())
            session.tell(rig, Intent.Focus(chat))
            val row =
                session.state.value.view
                    .items(chat)
                    .last { it is Item.Bubble }
            look(rig, session, row.seq)
        }
    }

    private companion object {
        const val LONGEST = 48
    }
}
