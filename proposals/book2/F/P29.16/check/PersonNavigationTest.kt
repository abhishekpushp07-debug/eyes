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
import studio.apps.chat.info.PersonPage.Route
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
    @Test fun sameStackAndBackgroundTapsKeepTheVisitUntilTheOtherMessengerCommits() {
        val me = ContactId("me")
        val peer = ContactId("peer")
        val chat = AppId("chat")
        val messages = AppId("messages")
        val first = ThreadId("first")
        val second = ThreadId("second")
        val owners = mapOf(first to chat, second to messages)
        val plugins = mapOf(
            chat to ChatPlugin(chat, ChatKind.CHAT, owners),
            messages to ChatPlugin(messages, ChatKind.MESSAGES, owners),
        )
        val people = mapOf(
            me to Person(Identity(displayName = "O", kind = ContactKind.ME), SenderKind.ME),
            peer to Person(Identity(NumberId("••17"), saved = false, kind = ContactKind.UNKNOWN_NUMBER),
                SenderKind.UNKNOWN),
        )
        val view = Visible(people, owners.mapValues { Thread(it.value, "same", peer) },
            media = listOf(Media(peer, first, 1, 0, "M", opened = true)))
        val policy = assertNotNull(StrangerPolicy.Refused.from("local"))
        val saved = mutableListOf<PhoneRoute<ChatRoute>>()
        val controller = ShellController(PhoneUiState<ChatRoute>(locked = false), {}, {}) {
            if (!it.locked) saved.add(it.routes.last())
        }
        val shell = ShellNavigator<ChatRoute, Unit>(controller::dispatch, { controller.back() }, {})
        var attached = true
        val nav = AttachedNavigator(shell) { attached }
        val host = Host(nav::open)
        fun bind(thread: ThreadId): Host.Visit {
            val token = assertNotNull(controller.pageVisit.value)
            val page = assertNotNull(view.conversation(thread) { it.masked })
            return assertNotNull(host.show(page, policy) { route ->
                if (!attached || controller.pageVisit.value !== token) return@show false
                val destination = route.destination ?: return@show false
                if (plugins[route.app]?.route(destination) != destination) return@show false
                val target = PhoneRoute.App(route.app, destination)
                if (controller.state.stack.size == 2 && controller.state.current == target) return@show false
                route !is Route.Media || route == Route.Media(chat, first, 1, 0)
            })
        }

        val source = ChatRoute.Thread(first)
        val target = ChatRoute.Thread(second)
        nav.open(chat, source)
        val old = bind(first)
        val strip = assertNotNull(old.strip)
        old.open(old.page.rows.first()) // Reopening this stack does not create a new shell visit.
        assertTrue(strip.enabled)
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
