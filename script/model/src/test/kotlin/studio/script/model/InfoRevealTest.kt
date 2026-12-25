package studio.script.model

import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Membership
import studio.script.model.ir.PastMember
import studio.script.model.ir.PinnedEntry
import studio.script.model.ir.reveal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Small fixed times and sequence numbers model membership replay.
@Suppress("MagicNumber")
internal class InfoRevealTest {
    private val thread = ThreadId("example")
    private val member = ContactId("b")
    private val instant = StoryInstant(0)
    private val entries = mutableListOf(PinnedEntry("rules", "Group rules"))
    private val former = mutableListOf(PastMember("earlier", member, instant, StoryInstant(1)))
    private val page = InfoPage(thread, ContactId("a"), instant, "", entries, former, 2)

    @Test
    fun pageAndRosterDefensivelyCopyTheirInputsAndHideEmptyTargets() {
        entries.clear()
        former.clear()
        val initial = mutableMapOf(member to instant)
        assertNull(page.reveal(1, initial, emptyList()))
        val result = assertNotNull(page.reveal(2, initial, emptyList()))
        initial.clear()
        assertEquals(instant, result.members[member])
        assertEquals("earlier", result.previous.single().row)
        assertEquals(InfoTarget(thread, "rules"), result.target("rules"))
        assertNull(result.target("description"))
        assertNull(result.target("other"))
    }

    @Test
    fun laterRejoinsDoNotRewriteEarlierTimestamps() {
        val add = Membership(thread, member, StoryInstant(2), 3, true)
        val repeated = add.copy(seq = 4, at = StoryInstant(3))
        val exit = add.copy(seq = 5, at = StoryInstant(4), joined = false)
        val back = add.copy(seq = 6, at = StoryInstant(5))
        val shuffled = listOf(back, exit, repeated, add, exit)
        val left = assertNotNull(page.reveal(5, emptyMap(), shuffled))
        assertFalse(member in left.members)
        assertEquals(add.at, left.previous.last().added)
        assertEquals(exit.at, left.previous.last().removed)
        assertEquals(InfoTarget(thread, "event-5"), left.target("event-5"))
        val current = assertNotNull(page.reveal(6, emptyMap(), shuffled))
        assertEquals(back.at, current.members[member])
        assertEquals(left.previous, current.previous)
        assertEquals(listOf(add, repeated, exit, back), current.changes)
    }

    @Test
    fun removalWithoutRecordedJoinCannotInventAnEarlierTime() {
        val exit = Membership(thread, member, StoryInstant(8), 3, false)
        val result = assertNotNull(page.reveal(3, mapOf(member to null), listOf(exit)))
        assertTrue(result.members.isEmpty())
        assertEquals(former + PastMember("event-3", member, null, exit.at), result.previous)
        assertEquals(InfoTarget(thread, "event-3"), result.target("event-3"))
        val stranger = assertNotNull(page.reveal(3, emptyMap(), listOf(exit)))
        assertEquals(former, stranger.previous)
        assertEquals(listOf(exit), result.changes)
    }
}
