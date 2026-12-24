package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.RevealedWorld
import studio.engine.query.IncomingCursor
import studio.engine.query.incomingMessages
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

// Concrete prefixes exercise a gap, rewind, same-episode replay and replacement branch.
@Suppress("MagicNumber")
internal class IncomingCursorTest {
    private val mini = sample()
    private val base = World.start(mini.first, mini.second)
    private val id =
        base.cast.threads
            .first { it.kind == ThreadKind.CHAT }
            .id
    private val peer =
        base.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    private val cursor = IncomingCursor()

    private fun branch(received: Boolean): World {
        val sender = if (received) peer else base.player
        val thread =
            ThreadState(
                persistentListOf(
                    Item.Bubble(1, null, sender, Body.Text("First")),
                    Item.Bubble(2, null, base.player, Body.Text("Sent")),
                    Item.Bubble(3, null, peer, Body.Text("Third")),
                ),
            )
        return base.copy(threads = persistentMapOf(id to thread), seq = 3)
    }

    @Test
    fun forwardUpdatesReuseIdsAndRewindsAreExact() {
        val world = branch(true)
        val first = RevealedWorld(world, 1)
        val remembered = cursor.advance(first, 1L)
        assertSame(remembered, cursor.advance(first, 1L))
        val last = RevealedWorld(world, 3)
        assertEquals(listOf(1, 3), cursor.advance(last, 1L).getValue(id))
        assertEquals(listOf(1), remembered.getValue(id))
        val rewind = RevealedWorld(world, 2)
        assertEquals(rewind.incomingMessages(), cursor.advance(rewind, 1L))
        assertEquals(last.incomingMessages(), cursor.advance(last, 2L))
    }

    @Test
    fun equalSequenceAndPlaybackCannotAuthorizeAnotherWorldsRows() {
        val previous = RevealedWorld(branch(true), 3)
        val current = RevealedWorld(branch(false), 3)
        assertEquals(listOf(1, 3), cursor.advance(previous, 7L).getValue(id))
        assertEquals(listOf(3), cursor.advance(current, 7L).getValue(id))
        assertEquals(previous.incomingMessages(), cursor.advance(previous, 7L))
    }
}
