package studio.apps.chat

import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.shell.PhoneNavigator

internal data class ChatDestination(
    val app: AppId,
    val route: ChatRoute.Thread,
) {
    val stack: List<ChatRoute> get() = listOf(ChatRoute.List, route)
}

internal class ChatLinks(
    hosts: Map<ThreadId, AppId>,
    private val revealed: (ThreadId) -> Collection<Long>,
) {
    private val owners = hosts.toMap()

    /** Use the same list-first stack for a shade tap and an external jump. */
    fun open(
        navigator: PhoneNavigator<ChatRoute, *>,
        threadId: ThreadId,
        seq: Long? = null,
    ) {
        val destination = route(threadId, seq) ?: return
        navigator.open(destination.app, ChatRoute.List)
        navigator.push(destination.route)
    }

    fun route(
        threadId: ThreadId,
        seq: Long? = null,
    ): ChatDestination? {
        val app = owners[threadId] ?: return null
        val at =
            seq?.let { requested ->
                val visible = revealed(threadId)
                if (requested in visible) requested else visible.maxOrNull()
            }
        return ChatDestination(app, ChatRoute.Thread(threadId, at))
    }
}
