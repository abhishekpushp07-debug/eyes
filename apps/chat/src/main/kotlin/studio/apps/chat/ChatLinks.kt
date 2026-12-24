package studio.apps.chat

import studio.engine.director.RevealedWorld
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.PhoneNavigator

private const val FIRST_INDEX = 0

internal data class ChatDestination(
    val app: AppId,
    val route: ChatRoute.Thread,
) {
    fun asRoute(): AppRoute = AppRoute(app, route.threadId, route.at)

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

/** Sequence reads stay lazy for ordinary list taps. No allocation proportional to the thread length. */
internal fun ThreadDef.chatLinks(view: RevealedWorld?): ChatLinks =
    ChatLinks(mapOf(id to host)) { thread ->
        val rows = view?.items(OpContext.InThread(thread)).orEmpty()
        object : AbstractList<Long>() {
            override val size: Int get() = rows.size

            override fun get(index: Int): Long = rows[index].seq.toLong()

            override fun contains(element: Long): Boolean =
                rows.binarySearchBy(element) { it.seq.toLong() } >= FIRST_INDEX
        }
    }
