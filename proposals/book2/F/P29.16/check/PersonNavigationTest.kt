package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import studio.apps.chat.ChatKind
import studio.apps.chat.ChatPlugin
import studio.apps.chat.ChatRoute
import studio.apps.chat.info.PersonPage.Host
import studio.apps.chat.info.PersonPage.Media
import studio.apps.chat.info.PersonPage.Person
import studio.apps.chat.info.PersonPage.Receiver
import studio.apps.chat.info.PersonPage.Thread
import studio.apps.chat.info.PersonPage.Visible
import studio.apps.chat.skin.SenderKind
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.StrangerPolicy
import studio.ui.phone.shell.AttachedNavigator
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneRoute
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellController
import studio.ui.phone.shell.ShellNavigator

class PersonNavigationTest {
    private val me = ContactId("me")
    private val peer = ContactId("peer")
    private val chat = AppId("chat")
    private val messages = AppId("messages")
    private val first = ThreadId("first")
    private val second = ThreadId("second")
    private val owners = mapOf(first to chat, second to messages)
    private val plugins = mapOf(
        chat to ChatPlugin(chat, ChatKind.CHAT, owners),
        messages to ChatPlugin(messages, ChatKind.MESSAGES, owners),
    )
    private val people = mapOf(
        me to Person(Identity(displayName = "O", kind = ContactKind.ME), SenderKind.ME),
        peer to Person(Identity(NumberId("••17"), saved = false, kind = ContactKind.UNKNOWN_NUMBER),
            SenderKind.UNKNOWN),
    )
    private val item = Media(peer, first, 1, 0, "M", opened = true)
    private var receiving = listOf(item)
    private val policy = assertNotNull(StrangerPolicy.Refused.from("local"))
    private val saved = mutableListOf<PhoneRoute<ChatRoute>>()
    private val controller = ShellController(PhoneUiState<ChatRoute>(locked = false), {}, {}) {
        if (!it.locked) saved.add(it.routes.last())
    }
    private val shell = ShellNavigator<ChatRoute, Unit>(controller::dispatch, { controller.back() }, {})
    private var attached = true
    private val nav = AttachedNavigator(shell) { attached }
    private val source = ChatRoute.Thread(first)
    private val target = ChatRoute.Thread(second)
    private val host = Host(::receiver, nav::open)

    private fun receiver(): Receiver? {
        if (!attached) return null
        val token = controller.pageVisit.value ?: return null
        val state = controller.state
        val top = state.current as? PhoneRoute.App ?: return null
        return Receiver(token, state.stack.size, top.app, top.route, receiving) { app, requested ->
            plugins[app]?.route(requested)
        }
    }

    private fun bind(thread: ThreadId, items: List<Media> = listOf(item)): Host.Visit {
        val view = Visible(people, owners.mapValues { Thread(it.value, "same", peer) }, media = items)
        val page = assertNotNull(view.conversation(thread) { it.masked })
        return assertNotNull(host.show(page, policy) { true })
    }

    @Test fun openingTheSameTopOfADeeperStackStillCommits() {
        nav.open(chat, ChatRoute.List)
        nav.push(source)
        val deep = bind(first)
        assertEquals(3, controller.state.stack.size)
        val token = controller.pageVisit.value
        deep.open(deep.page.rows.first())
        assertEquals(2, controller.state.stack.size)
        assertEquals(PhoneRoute.App(chat, source), controller.state.current)
        assertTrue(token !== controller.pageVisit.value)
        assertFalse(assertNotNull(deep.strip).enabled)
        assertEquals(3, saved.size)
    }

    @Test fun reusedSequenceMustResolveToOneOpenedRowOfTheSameSenderAndEpisode() {
        nav.open(messages, target)
        val next = item.copy(episode = 2)
        val visit = bind(second, listOf(item, next))
        val old = visit.page.rows[2]
        val fresh = visit.page.rows[3]
        assertEquals(old.route.destination, fresh.route.destination)
        val strip = assertNotNull(visit.strip)
        for (rows in listOf(emptyList(), listOf(item), listOf(item, next), listOf(next, next),
            listOf(next.copy(opened = false)), listOf(next.copy(sender = me)), listOf(next.copy(seq = -1)))) {
            receiving = rows
            visit.open(fresh)
            assertTrue(strip.enabled)
            assertEquals(1, saved.size)
        }
        receiving = listOf(next)
        visit.open(old)
        assertTrue(strip.enabled)
        assertEquals(1, saved.size)
        visit.open(fresh)
        visit.open(fresh)
        assertFalse(strip.enabled)
        assertEquals(PhoneRoute.App(chat, ChatRoute.Media(first, 0)), controller.state.current)
        assertEquals(2, saved.size)
    }

    @Test fun sameStackAndBackgroundTapsKeepTheVisitUntilTheOtherMessengerCommits() {
        nav.open(chat, source)
        val old = bind(first)
        val strip = assertNotNull(old.strip)
        val token = controller.pageVisit.value
        old.open(old.page.rows.first()) // Reopening this stack does not create a new shell visit.
        assertTrue(strip.enabled)
        assertTrue(controller.pageVisit.value === token)
        assertEquals(1, saved.size)
        controller.dispatch(PhoneAction.Lock)
        old.open(old.page.rows[1])
        controller.dispatch(PhoneAction.Unlock)
        attached = false
        old.open(old.page.rows[1])
        assertTrue(strip.enabled)
        attached = true
        old.open(old.page.rows[1])
        assertFalse(strip.enabled)
        assertEquals(PhoneRoute.App(messages, target), controller.state.current)
        val stale = bind(second)
        nav.open(chat, source)
        nav.open(messages, target)
        stale.open(stale.page.rows.last())
        assertEquals(PhoneRoute.App(messages, target), controller.state.current)
        val fresh = bind(second)
        stale.close()
        fresh.open(fresh.page.rows.last())
        val media = PhoneRoute.App(chat, ChatRoute.Media(first, 0))
        assertEquals(media, controller.state.current)
        assertEquals(media, saved.last())
        assertEquals(6, saved.size)
    }
}
