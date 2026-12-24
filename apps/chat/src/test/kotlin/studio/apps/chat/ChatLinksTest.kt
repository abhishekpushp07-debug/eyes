package studio.apps.chat

import studio.kernel.AppId
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ChatLinksTest {
    @Test
    fun hostAndFallbackUseOnlyRevealedSequences() {
        val thread = ThreadId("text")
        val messages = AppId("messages")
        val links = ChatLinks(mapOf(thread to messages)) { listOf(-1L, 6L, 2L) }
        val target = assertNotNull(links.route(thread, 7L))
        assertEquals(messages, target.app)
        assertEquals(ChatRoute.Thread(thread, 6L), target.route)
        assertEquals(listOf<ChatRoute>(ChatRoute.List, target.route), target.stack)
        assertEquals(-1L, links.route(thread, -1L)?.route?.at)
        assertNull(links.route(thread)?.route?.at)
        assertNull(links.route(ThreadId("unknown")))
        val empty = ChatLinks(mapOf(thread to messages)) { emptyList() }
        assertNull(empty.route(thread, 5L)?.route?.at)
    }
}
