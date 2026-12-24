package studio.apps.chat

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ChatPluginTest {
    private val chat = AppId("chat")
    private val messages = AppId("messages")
    private val one = ThreadId("one")
    private val group = ThreadId("group")
    private val sms = ThreadId("sms")
    private val hosts = mapOf(one to chat, group to chat, sms to messages)

    @Test
    fun listAndAllDeepLinksRespectHost() {
        val definitions =
            listOf(
                ThreadDef(one, "One", ThreadKind.CHAT, "One", chat),
                ThreadDef(group, "Group", ThreadKind.GROUP, "Group", chat),
                ThreadDef(sms, "SMS", ThreadKind.SMS, "SMS", messages),
            )
        val first = ChatPlugin.fromManifest(chat, ChatKind.CHAT, definitions)
        val second = ChatPlugin.fromManifest(messages, ChatKind.MESSAGES, definitions)
        assertEquals(setOf(one, group), first.threads)
        assertEquals(setOf(sms), second.threads)
        val foreign = listOf(ChatRoute.Thread(sms, 7L), ChatRoute.Info(sms), ChatRoute.Media(sms, 8L))
        for (request in foreign) {
            assertEquals(ChatRoute.List, first.route(request))
            assertEquals(request, second.route(request))
        }
        assertEquals(ChatRoute.List, second.route(ChatRoute.Thread(ThreadId("missing"))))
    }

    @Test
    fun badgeIgnoresOtherAppAndReplayedCounts() =
        runBlocking {
            val first = ChatPlugin(chat, ChatKind.CHAT, hosts)
            val initial = mapOf(one to 2, group to 1, sms to 4)
            val updates = flowOf(initial, initial + (sms to 8), initial + (group to 0))
            assertEquals(listOf(3, 2), first.badges(updates).toList())
        }
}
