package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.earlierMessageGrant
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class EarlierMessageGrantTest {
    private val pack = sample(referenceId).second
    private val index = pack.interactions.indexOfFirst { it.present == Presentation.ACTION }
    private val before = episodeOneAt { index in it.world.pending.optional }.world
    private val target =
        pack.interactions[index]
            .options
            .first()
            .targets
            .filterIsInstance<Target.Thread>()
            .single()
    private val thread = target.id
    private val opened = validStep(pack, before, Input.Act(target)).world
    private val pin =
        opened.pending.offers.keys
            .single()

    @Test
    fun anActionAndItsNarrationAreNotEarlierMessageHistory() {
        assertNull(frame(before).earlierMessageGrant(thread))
        val visible = frame(opened)
        val rows = visible.view.items(OpContext.InThread(thread))
        assertEquals(listOf(Item.PlayerAction::class, Item.Narration::class), rows.map { it::class })
        assertEquals(pin, visible.earlierMessageGrant(thread))
        assertNull(visible.earlierMessageGrant(ThreadId("other")))
        val screen = visible.director
        val waiting = visible.copy(director = screen.copy(mode = DirectorMode.WAITING_FOCUS))
        assertEquals(pin, waiting.earlierMessageGrant(thread))
        val typing = visible.copy(director = screen.copy(mode = DirectorMode.REVEALING))
        assertNull(typing.earlierMessageGrant(thread))
        assertNull(visible.copy(director = screen.copy(focus = null)).earlierMessageGrant(thread))
        assertNull(visible.copy(director = screen.copy(locked = true)).earlierMessageGrant(thread))
        assertNull(visible.copy(director = screen.copy(mode = DirectorMode.PAUSED)).earlierMessageGrant(thread))
        val saved = validStep(pack, opened, Input.PinIt(pin)).world
        assertNull(frame(saved).earlierMessageGrant(thread))
    }

    @Test
    fun aSeedOrAnAmbiguousExpiredOrUnrelatedOfferCannotStandInForTheSource() {
        val chat = opened.threads.getValue(thread)
        val seed = Item.Bubble(SEED, opened.clock, chat.members.first(), Body.Text("Earlier"))
        val populated = opened.threads.putting(thread, chat.copy(items = persistentListOf(seed)))
        assertNull(frame(opened.copy(threads = populated)).earlierMessageGrant(thread))
        val pending = opened.pending
        val offers = pending.offers
        val source = offers.getValue(pin)
        val ambiguous = offers.putting(PinId("other"), source)
        val timedOut = offers.putting(pin, source.copy(until = opened.cursor.pc))
        val unrelated = offers.putting(pin, source.copy(source = "message(other, 00:00, \"Map\")"))
        for (invalid in listOf(ambiguous, timedOut, unrelated)) {
            val changed = opened.copy(pending = pending.copy(offers = invalid))
            assertNull(frame(changed).earlierMessageGrant(thread))
        }
        val skipped = pending.copy(attempts = before.pending.attempts)
        assertNull(frame(opened.copy(pending = skipped)).earlierMessageGrant(thread))
    }

    private fun frame(world: World): SessionState {
        val screen = DirectorState(revealed = world.seq, focus = OpContext.InThread(thread), locked = false)
        return SessionState(RevealedWorld(world, world.seq, pack), screen, SessionStatus.PLAYING)
    }

    private companion object {
        const val SEED = -1
    }
}
