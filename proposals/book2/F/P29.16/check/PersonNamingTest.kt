package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.chat.ChatRoute
import studio.apps.chat.info.PersonPage.Call
import studio.apps.chat.info.PersonPage.Host
import studio.apps.chat.info.PersonPage.Named
import studio.apps.chat.info.PersonPage.Person
import studio.apps.chat.info.PersonPage.Receiver
import studio.apps.chat.info.PersonPage.Thread
import studio.apps.chat.info.PersonPage.Visible
import studio.apps.chat.live.StrangerStrip
import studio.apps.chat.skin.SenderKind
import studio.engine.world.Naming
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.StrangerPolicy
import studio.script.model.ir.SysEvent

class PersonNamingTest {
    private val me = ContactId("me")
    private val peer = ContactId("peer")
    private val owner = Identity(displayName = "O", kind = ContactKind.ME)
    private val identity = Identity(NumberId("••17"), "group-only", false, ContactKind.UNKNOWN_NUMBER)
    private val cast = mapOf(me to Person(owner, SenderKind.PERSON), peer to Person(identity, SenderKind.UNKNOWN))
    private val initial = assertNotNull(Naming.start(cast.mapValues { it.value.identity }))
    private val chat = ThreadId("chat")
    private val sms = ThreadId("sms")
    private val direct = mapOf(chat to Thread(AppId("a"), "A", peer), sms to Thread(AppId("b"), "B", peer))
    private val policy = assertNotNull(StrangerPolicy.Refused.from("local"))

    // Synthetic title pattern. Pass its decoded captures to the same event reducer as the engine.
    private fun decode(line: String): Named? {
        val match = Regex("""(?<number>[^|]+)\|(?<name>[^|]+)\|(?<saved>[^|]+)""").matchEntire(line) ?: return null
        val fields = listOf("number", "name", "saved").associateWith { match.groups[it]!!.value }
        val stamp = initial.reveal(SysEvent("contact.named", fields))[peer] ?: return null
        return Named(stamp.identity, stamp.revealedName ?: return null)
    }

    private fun testHost(navigate: (AppId, ChatRoute) -> Unit) =
        Host({ Receiver(this, 2, AppId("a"), ChatRoute.List, emptyList()) { _, requested -> requested } }, navigate)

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
        val navigator = testHost { app, route -> taps.add(app to route) }
        val old = assertNotNull(navigator.show(before) { true })
        val visit = assertNotNull(navigator.show(current) { true })
        old.open(before.rows.single())
        visit.open(before.rows.single())
        visit.open(current.rows.single())
        assertEquals(listOf<Pair<AppId, ChatRoute>>(host to ChatRoute.Thread(source)), taps)
    }

    @Test fun namingRevokesBothStrangerDialogsEvenIfUnsavedOrVisuallyUnchanged() {
        val host = testHost { _, _ -> error("stale navigation") }
        val before = Visible(cast, direct)
        for (button in StrangerStrip.Button.entries) {
            for (line in listOf("••17|Now|false", "••17|••17|true")) {
                val previous = assertNotNull(host.show(before.conversation(chat) { it.masked }, policy) { true })
                val strip = assertNotNull(previous.strip)
                val queued = strip::press
                queued(button)
                val stale = assertNotNull(strip.overlay)
                val stamp = assertNotNull(decode(line))
                val after = Visible(cast, direct, named = mapOf(peer to stamp))
                val current = assertNotNull(host.show(after.conversation(chat) { it.masked }, policy) { true })
                assertEquals(stamp.revealedName, current.page.heading)
                assertEquals(current.page.heading, after.conversation(sms) { it.masked }?.heading)
                assertEquals(current.page.heading, after.page(peer) { it.masked }?.heading)
                assertNull(current.strip)
                assertTrue(strip.buttons.isEmpty())
                assertNull(strip.overlay)
                if (stale is StrangerStrip.ConfirmBlock) strip.confirm(stale)
                strip.close(stale)
                queued(button)
                previous.open(previous.page.rows.first())
                assertNull(strip.overlay)
                assertEquals("••17", previous.page.heading)
                val rewind = assertNotNull(host.show(before.conversation(sms) { it.masked }, policy) { true })
                val fresh = assertNotNull(rewind.strip)
                previous.close()
                current.close()
                fresh.press(button)
                val shown = assertNotNull(fresh.overlay)
                fresh.close(stale)
                assertSame(shown, fresh.overlay)
                rewind.close()
                assertNull(fresh.overlay)
                assertFalse(fresh.enabled)
            }
        }
    }

    @Test fun onlyRevealedDirectUnknownPeersCanPresentControls() {
        val host = testHost { _, _ -> error("unexpected navigation") }
        val group = ThreadId("group")
        val view = Visible(cast, direct + (group to Thread(AppId("a"), "G", null, setOf(me, peer))))
        assertNull(view.conversation(group) { it.masked })
        assertNull(view.conversation(ThreadId("hidden")) { it.masked })
        assertNull(assertNotNull(host.show(view.page(peer) { it.masked }, policy) { true }).strip)
        val page = assertNotNull(view.conversation(chat) { it.masked })
        assertFalse(assertNotNull(host.show(page) { true }?.strip).enabled)
        assertTrue(assertNotNull(host.show(page, StrangerPolicy.Hidden) { true }?.strip).buttons.isEmpty())
        val strip = assertNotNull(host.show(page, policy) { true }?.strip)
        strip.press(StrangerStrip.Button.ADD)
        assertEquals(identity.number, assertIs<StrangerStrip.ReadOnlyContact>(strip.overlay).number)
        val service = Visible(cast + (peer to Person(identity, SenderKind.SERVICE)), direct)
        assertNull(host.show(service.conversation(chat) { it.masked }, policy) { true })
        assertNull(strip.overlay)
        assertFalse(strip.enabled)
        val saved = Visible(cast + (peer to Person(identity.copy(saved = true), SenderKind.UNKNOWN)), direct)
        assertNull(assertNotNull(host.show(saved.conversation(sms) { it.masked }, policy) { true }).strip)
    }

    @Test fun dispatchDetachesTheStripBeforeNavigationButRejectedTapsKeepIt() {
        val page = assertNotNull(Visible(cast, direct).conversation(chat) { it.masked })
        lateinit var strip: StrangerStrip
        val taps = mutableListOf<Pair<AppId, ChatRoute>>()
        val host = testHost { app, route ->
            assertNull(strip.overlay)
            assertFalse(strip.enabled)
            taps.add(app to route)
        }
        val visit = assertNotNull(host.show(page, policy) { it.app == AppId("b") })
        strip = assertNotNull(visit.strip)
        visit.open(page.rows.first())
        assertTrue(strip.enabled)
        visit.open(page.rows.last())
        visit.open(page.rows.last())
        assertEquals(listOf<Pair<AppId, ChatRoute>>(AppId("b") to ChatRoute.Thread(sms)), taps)
    }

    @Test fun navigationCanReopenTheSamePageBeforeTheFirstTapReturns() {
        val view = Visible(cast, direct, AppId("calls"), listOf(Call(peer, "one", "C")))
        val page = assertNotNull(view.conversation(chat) { it.masked })
        val taps = mutableListOf<Pair<AppId, ChatRoute>>()
        lateinit var host: Host
        lateinit var previous: Host.Visit
        lateinit var current: Host.Visit
        host = testHost { app, route ->
            taps.add(app to route)
            if (taps.size == 1) {
                assertTrue(assertNotNull(previous.strip).buttons.isEmpty())
                current = assertNotNull(host.show(page, policy) { true })
            }
        }
        previous = assertNotNull(host.show(page, policy) {
            assertEquals(AppId("b"), it.app)
            true
        })
        previous.open(page.rows.last()) // A held call cannot consume the visit or reach validation.
        previous.open(page.rows[1])
        previous.close()
        previous.open(page.rows.first())
        val fresh = assertNotNull(current.strip)
        assertTrue(fresh.enabled)
        current.open(page.rows.first())
        assertFalse(fresh.enabled)
        assertEquals(listOf<Pair<AppId, ChatRoute>>(
            AppId("b") to ChatRoute.Thread(sms),
            AppId("a") to ChatRoute.Thread(chat),
        ), taps)
    }

    @Test fun replacementDuringAcceptanceOwnsItsStripAndTheNewTargetEvenWithTheSameLabels() {
        val before = assertNotNull(Visible(cast, direct - sms).conversation(chat) { it.masked })
        val changed = mapOf(sms to direct.getValue(sms).copy(label = before.rows.single().label))
        val after = assertNotNull(Visible(cast, changed).conversation(sms) { it.masked })
        assertEquals(before.heading, after.heading)
        for (accepted in listOf(true, false)) {
            val taps = mutableListOf<Pair<AppId, ChatRoute>>()
            val host = testHost { app, route -> taps.add(app to route) }
            lateinit var current: Host.Visit
            val old = assertNotNull(host.show(before, policy) {
                current = assertNotNull(host.show(after, policy) { true })
                assertNotNull(current.strip).press(StrangerStrip.Button.ADD)
                accepted
            })
            val retired = assertNotNull(old.strip)
            retired.press(StrangerStrip.Button.BLOCK)
            val prompt = assertIs<StrangerStrip.ConfirmBlock>(retired.overlay)
            old.open(before.rows.single())
            old.close()
            retired.confirm(prompt)
            assertNull(retired.overlay)
            assertFalse(retired.enabled)
            current.open(before.rows.single())
            val fresh = assertNotNull(current.strip)
            assertIs<StrangerStrip.ReadOnlyContact>(fresh.overlay)
            assertTrue(taps.isEmpty())
            current.open(after.rows.single())
            current.open(after.rows.single())
            assertNull(fresh.overlay)
            assertEquals(listOf<Pair<AppId, ChatRoute>>(AppId("b") to ChatRoute.Thread(sms)), taps)
        }
    }
}
