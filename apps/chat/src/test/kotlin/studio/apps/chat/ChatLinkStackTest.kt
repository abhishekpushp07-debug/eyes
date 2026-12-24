package studio.apps.chat

import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // The requested key is deliberately past the latest visible item.
internal class ChatLinkStackTest {
    @Test
    fun installListBeforeThreadAndNeverOpenAnUnknownHost() {
        val sms = ThreadId("sms")
        val app = AppId("messages")
        val links = ChatLinks(mapOf(sms to app)) { listOf(1L, 4L, 8L) }
        val log = Stack()
        links.open(log, ThreadId("missing"))
        assertTrue(log.routes.isEmpty())
        links.open(log, sms, 9L)
        assertEquals(app, log.app)
        assertEquals(listOf<ChatRoute>(ChatRoute.List, ChatRoute.Thread(sms, 8L)), log.routes)
        log.back()
        assertEquals(listOf<ChatRoute>(ChatRoute.List), log.routes)
    }

    private class Stack : PhoneNavigator<ChatRoute, String> {
        val routes = mutableListOf<ChatRoute>()
        var app: AppId? = null

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) {
            this.app = app
            routes.clear()
            routes.add(route)
        }

        override fun push(route: ChatRoute) {
            routes.add(route)
        }

        override fun back() {
            check(routes.isNotEmpty())
            routes.removeAt(routes.lastIndex)
        }

        override fun home() = error("Unexpected home")

        override fun showSurface(request: String) = error("Unexpected surface")
    }
}
