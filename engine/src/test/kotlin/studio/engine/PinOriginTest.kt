package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.evidenceId
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.grant
import studio.engine.world.save
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class PinOriginTest {
    private val fixture = sample()
    private val pin =
        fixture.second.pins
            .first()
            .id
    private val thread = ThreadId("nell")
    private val line = Item.Bubble(FIRST, StoryInstant(MIDNIGHT), ContactId("nell"), Body.Text("Map of the desk"))
    private val drop = Item.PinDrop(GRANTED, null, pin)

    @Test
    fun lookupRequiresBothTheDisplayedGrantAndItsUniqueEarlierMessage() {
        val states = MutableStateFlow(state(FIRST, line, drop))
        val selectors = Selectors(states)
        assertNull(selectors.pinOrigin(pin))
        states.value = state(GRANTED, line, drop)
        val origin = assertNotNull(selectors.pinOrigin(pin))
        assertEquals(thread, origin.thread)
        assertEquals(FIRST, origin.seq)
        assertNull(origin.image)
        states.value = state(GRANTED, line, line.copy(seq = SECOND), drop)
        assertNull(selectors.pinOrigin(pin))
        states.value = state(GRANTED, drop, line.copy(seq = FUTURE))
        assertNull(selectors.pinOrigin(pin))
        states.value = state(FIRST, line, drop)
        assertNull(selectors.pinOrigin(pin))
    }

    @Test
    fun anonymousSourcesStayAnonymousInBothInventories() {
        val initial = state(GRANTED, line, drop)
        val visible = initial.view.raw
        val number = "+1 202 555 0150"
        val peer = Contact(line.from, number, kind = ContactKind.UNKNOWN_NUMBER)
        val original = visible.cast.threads.single { it.id == thread }
        val direct = ThreadDef(thread, "test", ThreadKind.CHAT, number, original.host, listOf(peer.id))
        val cast = Cast(listOf(peer), listOf(direct))
        val bookmark = PlayerPin(thread, FIRST, visible.episode.episode)
        val other = bookmark.copy(episode = bookmark.episode.inc())
        val world = visible.copy(cast = cast, inventory = visible.inventory.save(bookmark).save(other))
        val states = MutableStateFlow(initial)
        val selectors = Selectors(states)
        val saved = bookmark.evidenceId
        assertNull(selectors.pinOrigin(saved))
        states.value = initial.copy(view = RevealedWorld(world, GRANTED, fixture.second))
        assertEquals("••••", selectors.pinOrigin(pin)?.label)
        assertEquals("••••", selectors.pinOrigin(saved)?.label)
        assertNull(selectors.pinOrigin(other.evidenceId))
        states.value = initial.copy(view = RevealedWorld(world, HIDDEN, fixture.second))
        assertNull(selectors.pinOrigin(saved))
        assertNull(selectors.pinOrigin(pin))
    }

    private fun state(
        through: Int,
        vararg rows: Item,
    ): SessionState {
        val (title, pack) = fixture
        val base = World.start(title, pack)
        val world =
            base.copy(
                seq = rows.last().seq,
                threads = persistentMapOf(thread to ThreadState(rows.toList().toPersistentList())),
                inventory = base.inventory.grant(pin, GRANTED, "message(nell, 00:00, \"Map\")"),
            )
        return SessionState(
            RevealedWorld(world, through, pack),
            DirectorState(revealed = through),
            SessionStatus.PLAYING,
        )
    }

    private companion object {
        const val HIDDEN = 0
        const val FIRST = 1
        const val SECOND = 2
        const val GRANTED = 3
        const val FUTURE = 4
        const val MIDNIGHT = 0L
    }
}
