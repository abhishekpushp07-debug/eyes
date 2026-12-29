package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.apps.chat.ChatRoute
import studio.apps.chat.info.PersonPage.Host
import studio.apps.chat.info.PersonPage.Named
import studio.apps.chat.info.PersonPage.Person
import studio.apps.chat.info.PersonPage.Thread
import studio.apps.chat.info.PersonPage.Visible
import studio.apps.chat.skin.SenderKind
import studio.engine.world.Naming
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.ir.SysEvent

class PersonNamingTest {
    private val me = ContactId("me")
    private val peer = ContactId("peer")
    private val owner = Identity(displayName = "O", kind = ContactKind.ME)
    private val identity = Identity(NumberId("••17"), "group-only", false, ContactKind.UNKNOWN_NUMBER)
    private val cast = mapOf(me to Person(owner, SenderKind.PERSON), peer to Person(identity, SenderKind.UNKNOWN))
    private val initial = assertNotNull(Naming.start(cast.mapValues { it.value.identity }))

    // Synthetic title pattern. Pass its decoded captures to the same event reducer as the engine.
    private fun decode(line: String): Named? {
        val match = Regex("""(?<number>[^|]+)\|(?<name>[^|]+)\|(?<saved>[^|]+)""").matchEntire(line) ?: return null
        val fields = listOf("number", "name", "saved").associateWith { match.groups[it]!!.value }
        val stamp = initial.reveal(SysEvent("contact.named", fields))[peer] ?: return null
        return Named(stamp.identity, stamp.revealedName ?: return null)
    }

    @Test fun unsavedPeerCanGainANameWithoutRewritingTheOldPage() {
        val before = Visible(cast)
        val stamp = assertNotNull(decode("••17|Now|false"))
        val names = mutableMapOf(peer to stamp)
        val after = Visible(cast, named = names)
        names.clear()
        val service = cast + (peer to Person(identity, SenderKind.SERVICE))
        assertNull(Visible(service, named = mapOf(peer to stamp)).page(peer) { it.masked })
        val masked = assertNotNull(before.page(peer) { it.masked })
        val revealed = assertNotNull(after.page(peer) { it.masked })
        assertEquals("••17", masked.heading)
        assertEquals("Now", revealed.heading)
        assertEquals(masked.contact, revealed.contact)
        assertEquals(masked.heading, Visible(cast, named = names).page(peer) { it.masked }?.heading)
    }

    @Test fun decodedNameRequiresExactCastIdentityAndMask() {
        assertNull(decode("• •17|Now|true"))
        assertNull(decode("••17|Now|0"))
        val stamp = assertNotNull(decode("••17|Now|true"))
        val other = ContactId("other")
        val contacts = cast + (other to Person(identity.copy(number = NumberId("• •17")), SenderKind.UNKNOWN))
        val names = mapOf(peer to stamp.copy(revealedName = "wrong"), other to stamp)
        val visible = Visible(contacts, named = names)
        assertEquals("••17", visible.page(peer) { it.masked }?.heading)
        assertEquals("• •17", visible.page(other) { it.masked }?.heading)
    }

    @Test fun nameAndHostChangeKeepTheCastKeyAndDiscardThePriorTap() {
        val source = ThreadId("first")
        val thread = Thread(AppId("old"), "unchanged", peer)
        val before = assertNotNull(Visible(cast, mapOf(source to thread)).page(peer) { it.masked })
        val host = AppId("replacement")
        val names = mapOf(peer to assertNotNull(decode("••17|Now|true")))
        val visible = Visible(cast, mapOf(source to thread.copy(app = host)), named = names)
        val current = assertNotNull(visible.page(before.contact) { it.masked })
        assertEquals("Now", current.heading)
        val taps = mutableListOf<Pair<AppId, ChatRoute>>()
        val navigator = Host { app, route -> taps.add(app to route) }
        val old = assertNotNull(navigator.show(before) { true })
        val visit = assertNotNull(navigator.show(current) { true })
        old.open(before.rows.single())
        visit.open(before.rows.single())
        visit.open(current.rows.single())
        assertEquals(listOf<Pair<AppId, ChatRoute>>(host to ChatRoute.Thread(source)), taps)
    }
}
