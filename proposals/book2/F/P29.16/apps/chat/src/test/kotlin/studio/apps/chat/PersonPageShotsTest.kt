package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.apps.chat.info.PersonPage.Person
import studio.apps.chat.info.PersonPage.Visible
import studio.apps.chat.skin.SenderKind
import studio.kernel.ContactId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId

/** Heading arguments for the two pending Android shots. */
class PersonPageShotsTest {
    @Test fun savedContactAndUnsavedNumber() {
        val peer = ContactId("peer")
        val me = ContactId("owner")
        val owner = Person(Identity(displayName = "O", kind = ContactKind.ME), SenderKind.PERSON)
        fun heading(saved: Boolean): String? {
            val identity = Identity(NumberId("•• 01"), "P", saved)
            val view = Visible(mapOf(me to owner, peer to Person(identity, SenderKind.PERSON)))
            return view.page(peer) { "+0 " + it.masked }?.heading
        }
        assertEquals("P", heading(true))
        assertEquals("+0 •• 01", heading(false))
    }
}
