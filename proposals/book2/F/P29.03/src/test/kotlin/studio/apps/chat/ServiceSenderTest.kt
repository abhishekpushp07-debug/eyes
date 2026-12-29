package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.chat.skin.Sender
import studio.apps.chat.skin.SenderHost
import studio.apps.chat.skin.SenderIssue
import studio.apps.chat.skin.SenderKind
import studio.apps.chat.skin.SenderLoad
import studio.apps.chat.skin.SenderThread
import studio.apps.chat.skin.SenderThreadKind
import studio.apps.chat.skin.ServiceSender
import studio.apps.chat.skin.Speech
import studio.apps.chat.skin.loadSenders

internal class ServiceSenderTest {
    private val player = Sender("me", "Self", SenderKind.ME)
    private val service = Sender("a", "A100", SenderKind.SERVICE)
    private val person = Sender("p", "A100")
    private val unknown = Sender("u", "U7", SenderKind.UNKNOWN)
    private val contacts = listOf(service, person, unknown, player)
    private val threads =
        listOf(
            SenderThread("inbox", SenderThreadKind.SMS, listOf("me", "a")),
            SenderThread("direct", SenderThreadKind.CHAT, listOf("me", "p")),
            SenderThread("number", SenderThreadKind.UNKNOWN_NUMBER, listOf("me", "u")),
            SenderThread("group", SenderThreadKind.GROUP, listOf("me", "p")),
        )

    @Test
    fun seededServiceHasItsOwnGlyphNameAndNoticeWithNoReplyCallOrContactRoute() {
        val seeds = listOf(Speech("inbox", "a"), Speech("inbox", "a"))
        val ready = loadSenders(contacts, threads, seeds, emptyList()) as SenderLoad.Ready
        val model = checkNotNull(ready.service("inbox") { "fixture notice" })
        assertEquals("A100", model.name)
        assertSame(ServiceSender.GenericGlyph, model.glyph)
        assertEquals("fixture notice", model.notice)
        assertFalse(ServiceSender.Action.COMPOSE in model.actions)
        assertFalse(ServiceSender.Action.CALL in model.actions)
        assertFalse(ServiceSender.Action.CONTACT_PAGE in model.actions)
    }

    @Test
    fun rebindingRevokesOldActionsEvenWhenReturningToTheSamePerson() {
        val ready = loadSenders(contacts, threads, listOf(Speech("inbox", "a")), emptyList()) as SenderLoad.Ready
        val host = SenderHost()
        val hits = mutableListOf<ServiceSender.Action>()
        val offered = ServiceSender.Action.entries.associateWith { action -> { hits += action } }
        val person = checkNotNull(host.bind(ready, "direct", offered) { error("unnecessary lookup") })
        val saved = offered.keys.map { checkNotNull(person[it]) }
        val inbox = checkNotNull(host.bind(ready, "inbox", offered) { "fixture" })
        assertEquals("fixture", inbox.service?.notice)
        for (action in offered.keys) assertNull(inbox[action])
        saved.forEach { it() }
        val call = ServiceSender.Action.CALL
        val back = checkNotNull(host.bind(ready, "direct", mapOf(call to offered.getValue(call))) { null })
        saved.forEach { it() }
        assertNull(back[ServiceSender.Action.COMPOSE])
        val invoke = checkNotNull(back[call])
        invoke()
        host.clear()
        invoke()
        assertEquals(listOf(call), hits)
    }

    @Test
    fun missingOrInvalidNoticeNeverRestoresTheComposerOrAnEarlierBinding() {
        val ready = loadSenders(contacts, threads, emptyList(), emptyList()) as SenderLoad.Ready
        val host = SenderHost()
        val compose = ServiceSender.Action.COMPOSE
        val offered = mapOf(compose to { error("stale composer") })
        for (notice in listOf(null, "", "a\nb", "a\u000Bb", "a\u000Cb")) {
            val saved = checkNotNull(host.bind(ready, "direct", offered) { null }?.get(compose))
            assertNull(host.bind(ready, "inbox", offered) { notice })
            saved()
        }
    }

    @Test
    fun staleThreadIdCannotAcquireOrdinaryActions() {
        val ready = loadSenders(contacts, threads, emptyList(), emptyList()) as SenderLoad.Ready
        val host = SenderHost()
        val call = ServiceSender.Action.CALL
        val offered = mapOf(call to { error("stale call") })
        val saved = checkNotNull(host.bind(ready, "direct", offered) { null }?.get(call))
        assertNull(host.bind(ready, "missing", offered) { error("unnecessary lookup") })
        saved()
    }

    @Test
    fun twoServicesAndOnePersonRemainDistinctEvenWithIdenticalDisplayNames() {
        val second = Sender("b", "B29", SenderKind.SERVICE)
        val rooms = threads + SenderThread("other", SenderThreadKind.SMS, listOf("me", "b"))
        val seeds = listOf(Speech("other", "b"), Speech("inbox", "a"), Speech("direct", "p"))
        val ready = loadSenders(contacts + second, rooms, seeds, emptyList()) as SenderLoad.Ready
        var lookups = 0
        val rows =
            listOf("inbox", "direct", "other").map {
                ready.service(it) {
                    lookups++
                    "fixture"
                }?.name
            }
        assertEquals(listOf("A100", null, "B29"), rows)
        assertEquals(2, lookups)
    }

    @Test
    fun ordinaryTitlesNeverNeedAServiceLexiconEntry() {
        val rooms = threads.filterNot { it.id == "inbox" }
        val seeds = listOf(Speech("group", "p"), Speech("number", "u"))
        val ready = loadSenders(listOf(person, unknown, player), rooms, seeds, emptyList()) as SenderLoad.Ready
        for (room in rooms) assertNull(ready.service(room.id) { error("unnecessary lookup") })
    }

    @Test
    fun bothHistorySourcesRejectAServiceSpeakingInAnyGroup() {
        val valid = listOf(Speech("direct", "p"), Speech("inbox", "a"))
        val invalid = valid + Speech("group", "a")
        val issue = SenderLoad.Rejected(SenderIssue.SEMANTIC_SERVICE_IN_GROUP, "a", "group")
        assertEquals(issue, loadSenders(contacts, threads, invalid, valid))
        assertEquals(issue, loadSenders(contacts, threads, valid, invalid))
    }

    @Test
    fun groupWithOnlyAServicePeerIsStillAGroupAndSilentMembershipIsAllowed() {
        val group = SenderThread("g", SenderThreadKind.GROUP, listOf("a", "me"))
        val silent = listOf(Speech("g", "me"))
        val ready = loadSenders(contacts, listOf(group), silent, emptyList()) as SenderLoad.Ready
        assertNull(ready.service("g") { error("group mistaken for direct service") })
        val speech = listOf(Speech("g", "a"))
        val issue = SenderLoad.Rejected(SenderIssue.SEMANTIC_SERVICE_IN_GROUP, "a", "g")
        assertEquals(issue, loadSenders(contacts, listOf(group), speech, silent))
        assertEquals(issue, loadSenders(contacts, listOf(group), silent, speech))
    }

    @Test
    fun directServiceBindingUsesMemberIdentityInEitherOrderAndKeepsThePlayer() {
        val rows = listOf(Speech("s", "me"), Speech("s", "a"))
        for (members in listOf(listOf("a"), listOf("a", "me"), listOf("me", "a"))) {
            val rooms = listOf(SenderThread("s", SenderThreadKind.SMS, members))
            val ready = loadSenders(contacts, rooms, rows, emptyList()) as SenderLoad.Ready
            assertEquals("A100", ready.service("s") { "fixture" }?.name)
            val other = listOf(Speech("s", "p"))
            val issue = SenderLoad.Rejected(SenderIssue.INVALID_THREAD, "p", "s")
            assertEquals(issue, loadSenders(contacts, rooms, other, rows))
            assertEquals(issue, loadSenders(contacts, rooms, rows, other))
        }
    }

    @Test
    fun mixedPeersNeverTurnAServiceIntoAnOrdinaryDirectThreadEvenWithoutHistory() {
        val issue = SenderLoad.Rejected(SenderIssue.INVALID_THREAD, null, "s")
        for (members in listOf(listOf("p", "me", "a"), listOf("a", "p"), listOf("u", "a"))) {
            val rooms = listOf(SenderThread("s", SenderThreadKind.CHAT, members))
            assertEquals(issue, loadSenders(contacts, rooms, emptyList(), emptyList()))
        }
        val empty = listOf(SenderThread("s", SenderThreadKind.SMS))
        val mismatch = SenderLoad.Rejected(SenderIssue.INVALID_THREAD, "a", "s")
        assertEquals(mismatch, loadSenders(contacts, empty, listOf(Speech("s", "a")), emptyList()))
    }

    @Test
    fun systemIsNeverAssumedToBeAServiceAndExactlyOnePlayerIsRequired() {
        val system = Sender("sys", "SYS1", SenderKind.SYSTEM)
        val rooms = listOf(SenderThread("s", SenderThreadKind.SMS, listOf("sys", "me")))
        val ready = loadSenders(contacts + system, rooms, listOf(Speech("s", "sys")), emptyList()) as SenderLoad.Ready
        assertNull(ready.service("s") { error("system mistaken for service") })
        val issue = SenderLoad.Rejected(SenderIssue.SEMANTIC_CAST_ME, null, null)
        for (cast in listOf(contacts - player, contacts + player.copy(id = "extra"))) {
            assertEquals(issue, loadSenders(cast, threads, emptyList(), emptyList()))
        }
    }

    @Test
    fun aMisaddressedServiceCannotAcquireAReplyCapableThread() {
        val issue = SenderLoad.Rejected(SenderIssue.INVALID_THREAD, "a", "direct")
        assertEquals(issue, loadSenders(contacts, threads, emptyList(), listOf(Speech("direct", "a"))))
    }

    @Test
    fun duplicateDeclarationsAndUnresolvedReferencesCannotBypassValidation() {
        val badContact = SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, "a", null)
        val badThread = SenderLoad.Rejected(SenderIssue.INVALID_THREAD, null, "group")
        val changed = contacts + service.copy(kind = SenderKind.PERSON)
        assertEquals(badContact, loadSenders(changed, threads, emptyList(), emptyList()))
        val replaced = threads + SenderThread("group", SenderThreadKind.CHAT, listOf("me", "a"))
        assertEquals(badThread, loadSenders(contacts, replaced, emptyList(), emptyList()))
        assertEquals(
            SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, "missing", "group"),
            loadSenders(contacts, threads, listOf(Speech("group", "missing")), emptyList()),
        )
        assertEquals(
            SenderLoad.Rejected(SenderIssue.INVALID_THREAD, "a", "missing"),
            loadSenders(contacts, threads, emptyList(), listOf(Speech("missing", "a"))),
        )
        val missingPeer = SenderThread("inbox", SenderThreadKind.SMS, listOf("me", "missing"))
        assertEquals(
            SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, "missing", "inbox"),
            loadSenders(contacts, listOf(missingPeer), emptyList(), emptyList()),
        )
    }

    @Test
    fun serviceNamesMustBeAlphanumericAtBothEntryPoints() {
        for (name in listOf("", "X 1", "X-1", "X\n1", "x!")) {
            val malformed = listOf(service.copy(name = name))
            assertEquals(
                SenderLoad.Rejected(SenderIssue.INVALID_SERVICE_NAME, "a", null),
                loadSenders(malformed, emptyList(), emptyList(), emptyList()),
            )
            assertThrows(IllegalArgumentException::class.java) { ServiceSender(name, "fixture") }
        }
    }

    @Test
    fun noticeComesFromCurrentLexiconAndMustOccupyOneLine() {
        val ready = loadSenders(contacts, threads, emptyList(), emptyList()) as SenderLoad.Ready
        for (notice in listOf("first", "second")) {
            assertEquals(notice, ready.service("inbox") { notice }?.notice)
        }
        for (notice in listOf(" ", "one\ntwo", "one\rtwo", "one\u2028two")) {
            assertThrows(IllegalArgumentException::class.java) { ready.service("inbox") { notice } }
        }
    }
}
