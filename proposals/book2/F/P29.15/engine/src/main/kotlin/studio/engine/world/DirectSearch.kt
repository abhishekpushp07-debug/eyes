package studio.engine.world

import studio.engine.query.ThreadBirth
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

/** Resolve only revealed direct conversations. A small group is still a group. */
internal fun Naming.searchDirect(query: String, visible: Collection<ThreadDef>, player: ContactId): List<ThreadId> {
    val peers = linkedMapOf<ThreadId, ContactId>()
    val seen = mutableSetOf<ThreadId>()
    for (thread in visible) {
        if (!seen.add(thread.id)) {
            peers.remove(thread.id)
            continue
        }
        when (thread.kind) {
            ThreadKind.CHAT, ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER -> {
                val peer = thread.members.filterNot { it == player }.singleOrNull() ?: continue
                peers[thread.id] = peer
            }
            else -> continue
        }
    }
    return search(query, peers)
}

/** Resolve membership at the same reveal cursor as the settled inbox. Missing projections stay hidden. */
internal fun Naming.searchInbox(
    query: String,
    inbox: ThreadBirth,
    player: ContactId,
    current: (ThreadBirth.Row) -> ThreadDef?,
): List<ThreadId> {
    if (query.isBlank()) return emptyList()
    val visible = inbox.rows.mapNotNull { row -> current(row)?.takeIf { it.id == row.id } }
    return searchDirect(query, visible, player)
}

/** Keep one immutable search snapshot per accepted reveal, including threadless name events. */
internal class RevealedInbox private constructor(
    val naming: Naming,
    private val inbox: ThreadBirth,
    private val members: Map<ThreadId, ThreadDef>,
) {
    fun advance(
        item: ThreadBirth.Reveal,
        destination: ThreadDef?,
        event: studio.script.model.ir.SysEvent? = null,
    ): RevealedInbox? {
        val id = item.destination
        if (destination != null && destination.id != id) return null
        val next = inbox.reveal(item).getOrNull()?.next ?: return null
        val visible = when {
            id == null -> members
            destination == null -> members - id
            else -> members + (id to destination)
        }
        return RevealedInbox(event?.let(naming::reveal) ?: naming, next, visible)
    }

    fun search(query: String, player: ContactId): List<ThreadId> =
        naming.searchInbox(query, inbox, player) { members[it.id] }

    data class Step(
        val item: ThreadBirth.Reveal,
        val destination: ThreadDef?,
        val event: studio.script.model.ir.SysEvent? = null,
    )

    companion object {
        fun start(initial: Naming): RevealedInbox? = resume(initial, emptyList())

        /** Replay the already revealed prefix only. History may be grouped by thread and include seed rows. */
        fun resume(initial: Naming, prefix: Iterable<Step>): RevealedInbox? {
            val ordered = prefix.sortedBy { it.item.at }
            val inbox = ThreadBirth.resume(ordered.map { it.item }).getOrNull() ?: return null
            val members = mutableMapOf<ThreadId, ThreadDef>()
            var naming = initial
            for ((item, destination, event) in ordered) {
                val id = item.destination
                if (destination != null && destination.id != id) return null
                if (id != null) {
                    if (destination == null) members.remove(id) else members[id] = destination
                }
                if (event != null) naming = naming.reveal(event)
            }
            return RevealedInbox(naming, inbox, members)
        }
    }
}
