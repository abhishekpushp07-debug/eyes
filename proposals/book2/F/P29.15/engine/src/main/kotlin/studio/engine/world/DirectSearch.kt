package studio.engine.world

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
