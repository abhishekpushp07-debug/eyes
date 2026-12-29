package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
        fun project(naming: Naming): String? {
            val stamp = assertNotNull(naming[peer])
            val person = Person(stamp.identity, SenderKind.UNKNOWN, stamp.revealedName)
            val view = Visible(mapOf(me to Person(owner, SenderKind.PERSON), peer to person))
            return view.page(peer) { it.masked }?.heading
        }
        val named = initial.reveal(SysEvent("contact.named", mapOf("number" to "••17", "name" to "Now")))
        assertEquals("••17", project(initial))
        assertEquals("Now", project(named))
        assertEquals("••17", project(initial))
    }
}
