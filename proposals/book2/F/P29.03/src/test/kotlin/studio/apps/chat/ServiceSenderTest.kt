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
import studio.apps.chat.skin.ServiceSender
import studio.apps.chat.skin.Speech
import studio.apps.chat.skin.loadSenders

internal class ServiceSenderTest {
    private val service = Sender("a", "A100", SenderKind.SERVICE)
    private val person = Sender("p", "A100")
    private val unknown = Sender("u", "U7", SenderKind.UNKNOWN)
    private val contacts = listOf(service, person, unknown)
    private val threads =
        listOf(
            SenderThread("inbox", "a"),
            SenderThread("direct", "p"),
            SenderThread("number", "u"),
            SenderThread("group"),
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
        val rooms = threads + SenderThread("other", "b")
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
        val ready = loadSenders(listOf(person, unknown), rooms, seeds, emptyList()) as SenderLoad.Ready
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
        val replaced = threads + SenderThread("group", "a")
        assertEquals(badThread, loadSenders(contacts, replaced, emptyList(), emptyList()))
        assertEquals(
            SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, "missing", "group"),
            loadSenders(contacts, threads, listOf(Speech("group", "missing")), emptyList()),
        )
        assertEquals(
            SenderLoad.Rejected(SenderIssue.INVALID_THREAD, "a", "missing"),
            loadSenders(contacts, threads, emptyList(), listOf(Speech("missing", "a"))),
        )
        assertEquals(
            SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, "missing", "inbox"),
            loadSenders(contacts, listOf(SenderThread("inbox", "missing")), emptyList(), emptyList()),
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
