package studio.engine

import studio.engine.query.CallLog.Way
import studio.engine.query.Selectors
import studio.engine.query.incomingMessages
import studio.engine.save.AtomicStore
import studio.engine.session.call
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a call leaves behind on the phone. */
internal class CallLogTest : TwoEvenings() {
    @Test
    fun fiveKindsOfCallAreReadInStoryOrderAcrossTwoEveningsAndARestore() {
        val store = AtomicStore(MemoryFileSpace())
        val before =
            rig(store).use { rig ->
                rig.open().also { rig.twoEvenings(it) }.let { rig.log(it).also { _ -> rig.close(it) } }
            }
        assertEquals(
            listOf(Way.Missed, Way.Answered, Way.Declined, Way.Placed, Way.NoAnswer),
            before.calls.map { it.way },
        )
        assertEquals(listOf(FIRST, FIRST, NEXT, NEXT, NEXT), before.calls.map { it.episode })
        assertEquals(listOf(null, TAKEN, null, KEPT, null), before.calls.map { it.seconds })
        assertEquals(listOf(null, null, null, line.id, null), before.calls.map { it.kept })
        assertEquals(setOf(peer.id), before.calls.map { it.contact }.toSet())
        val missed = before.calls.first()
        assertEquals(listOf(GROUP, EVENING), listOf(missed.times, missed.at))
        assertEquals(FIRST, before.unseen)
        val after = evening(store, seen = FIRST) { }
        assertEquals(before.copy(unseen = NONE), after)
    }

    @Test
    fun aCallIsNoConversationAndNothingInItIsUnread() {
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            rig.play(session)
            val state = session.state.value
            var listed = emptyList<ThreadId>()
            rig.time.observe(Selectors(session.state).threadRows) { rows -> listed = rows.map { it.id } }
            assertTrue(chat.id in listed && line.id !in listed)
            assertEquals(
                emptyList(),
                state.view
                    .incomingMessages()
                    .getValue(line.id)
                    .toList(),
            )
            rig.close(session)
        }
    }
}
