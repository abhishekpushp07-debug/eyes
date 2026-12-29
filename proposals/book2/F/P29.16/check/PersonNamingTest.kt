package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.apps.chat.info.PersonPage.Person
import studio.apps.chat.info.PersonPage.Visible
import studio.apps.chat.skin.SenderKind
import studio.engine.world.Naming
import studio.kernel.ContactId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.ir.SysEvent

class PersonNamingTest {
    @Test fun unsavedPeerCanGainANameWithoutRewritingTheOldPage() {
        val me = ContactId("me")
        val peer = ContactId("peer")
        val owner = Identity(displayName = "O", kind = ContactKind.ME)
        val identity = Identity(NumberId("••17"), "group-only", false, ContactKind.UNKNOWN_NUMBER)
        val initial = assertNotNull(Naming.start(mapOf(me to owner, peer to identity)))
        fun person(naming: Naming): Person {
            val stamp = assertNotNull(naming[peer])
            return Person(stamp.identity, SenderKind.UNKNOWN, stamp.revealedName)
        }
        val cast = mutableMapOf(me to Person(owner, SenderKind.PERSON), peer to person(initial))
        val before = Visible(cast)
        val named = initial.reveal(SysEvent("contact.named", mapOf("number" to "••17", "name" to "Now")))
        cast[peer] = person(named)
        val after = Visible(cast)
        cast[peer] = cast.getValue(peer).copy(kind = SenderKind.SERVICE)
        assertNull(Visible(cast).page(peer) { it.masked })
        val masked = assertNotNull(before.page(peer) { it.masked })
        val revealed = assertNotNull(after.page(peer) { it.masked })
        assertEquals("••17", masked.heading)
        assertEquals("Now", revealed.heading)
        assertEquals(masked.contact, revealed.contact)
    }
}
