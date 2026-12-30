package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.world.Naming
import studio.engine.world.SenderStamp
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.ir.SysEvent

internal class NamingTest {
    private val id = ContactId("member")
    private val thread = ThreadId("direct")
    private val visible = mapOf(thread to id)
    private val label = "7•• 12"
    private val identity = Identity(NumberId(label), "Member", false)
    private val start = assertNotNull(Naming.start(mapOf(id to identity)))
    private fun event(vararg fields: Pair<String, String>) =
        SysEvent("contact.named", mapOf("number" to label, "name" to "Blue", *fields))
    private fun SenderStamp.text(group: Boolean = false) = label(group, "~ ") { "+0 " + it.masked }

    @Test fun unsavedRevealChangesCurrentSurfacesWithoutRewritingOldRows() {
        val earlier = assertNotNull(start[id])
        val after = start.reveal(event())
        val current = assertNotNull(after[id])
        assertEquals("+0 7•• 12", earlier.text())
        assertEquals("~ Member", earlier.text(true))
        assertEquals("Blue", current.text())
        assertEquals("~ Blue", current.text(true))
        assertFalse(current.identity.saved)
        assertSame(after, after.reveal(event()))
    }

    @Test fun searchUsesOnlyVisibleThreadsAndRevealedNames() {
        assertTrue(start.search("Member", visible).isEmpty())
        assertTrue(start.search("Blue", visible).isEmpty())
        val after = start.reveal(event())
        for (query in listOf("bLuE", label, "•• 12")) assertEquals(listOf(thread), after.search(query, visible))
        assertTrue(after.search("Blue", emptyMap()).isEmpty())
        assertTrue(after.search("700 12", visible).isEmpty())
        assertTrue(after.search("", visible).isEmpty())
    }

    @Test fun visibleDigitsCanCrossFormattingButNeverAMask() {
        val number = "7•• 12-34 56"
        val before = assertNotNull(Naming.start(mapOf(id to identity.copy(number = NumberId(number)))))
        val after = before.reveal(event("number" to number))
        for (view in listOf(before, after)) {
            assertEquals(listOf(thread), view.search("123456", visible))
            assertTrue(view.search("712", visible).isEmpty())
            assertTrue(view.search("123456", emptyMap()).isEmpty())
        }
        assertEquals(listOf(thread), after.search("Blue", visible))
        assertSame(before, before.reveal(event("number" to "7••123456")))
    }

    @Test fun repeatedNamingPreservesEachNoticeAndExplicitSavedState() {
        val first = start.reveal(event("saved" to "true"))
        val second = first.reveal(event("name" to "Green"))
        val third = second.reveal(event("saved" to "false"))
        assertEquals("Blue", first[id]?.text(true))
        assertEquals("Green", second[id]?.text(true))
        assertEquals("~ Blue", third[id]?.text(true))
        assertTrue(second.search("Blue", visible).isEmpty())
    }

    @Test fun invalidEventsNeverGuessOrPartiallyApply() {
        for (bad in listOf(event("number" to "12"), event("number" to "7••12"), event("name" to " "),
            event("name" to "A\nB"), event("saved" to "yes"), SysEvent("other", event().fields))) {
            assertSame(start, start.reveal(bad))
        }
        assertNull(Naming.start(mapOf(id to identity, ContactId("duplicate") to identity)))
    }
}
