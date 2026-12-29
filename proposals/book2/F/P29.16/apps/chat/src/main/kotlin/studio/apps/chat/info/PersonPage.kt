package studio.apps.chat.info

import studio.apps.chat.skin.SenderKind
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId

/** Render one reveal snapshot. A tap must go through the page that is current at dispatch. */
internal class PersonPage private constructor(val contact: ContactId, val heading: String, val rows: List<Row>) {
    sealed interface Route {
        val app: AppId

        data class Conversation(override val app: AppId, val thread: ThreadId) : Route
        data class LogRow(override val app: AppId, val callId: String) : Route
        data class Media(override val app: AppId, val thread: ThreadId, val episode: Int, val seq: Int) : Route
    }

    class Row(val label: String, val route: Route)

    fun open(row: Row, navigate: (Route) -> Unit) {
        if (row in rows) navigate(row.route)
    }

    data class Person(val identity: Identity, val kind: SenderKind)
    /** Only stamps with an explicit name reveal belong here. Keep the original mask for the host join. */
    data class Named(val identity: Identity, val revealedName: String)
    data class Thread(
        val app: AppId,
        val label: String,
        val peer: ContactId?,
        val members: Set<ContactId> = emptySet(),
    )
    data class Call(val peer: ContactId, val id: String, val label: String)
    data class Media(
        val sender: ContactId,
        val thread: ThreadId,
        val episode: Int,
        val seq: Int,
        val label: String,
        val opened: Boolean,
    )

    /** Only visible peers, hosted threads, individual calls and media from the current branch belong here. */
    class Visible(
        people: Map<ContactId, Person>,
        threads: Map<ThreadId, Thread> = emptyMap(),
        private val callsApp: AppId? = null,
        calls: List<Call> = emptyList(),
        media: List<Media> = emptyList(),
        named: Map<ContactId, Named> = emptyMap(),
    ) {
        // Hosts may reuse their collections for the next reveal, including group membership sets.
        private val people = people.toMap()
        private val names = named.filter { (id, stamp) ->
            val original = this.people[id]?.identity
            original?.number != null && stamp.identity.number == original.number &&
                stamp.identity.kind == original.kind && stamp.revealedName.isNotBlank() &&
                stamp.revealedName == stamp.identity.displayName
        }
        private val threads = threads.mapValues { (_, thread) ->
            if (thread.peer == null) thread.copy(members = thread.members.toSet()) else thread
        }
        // Resolve collisions across all visible contacts before filtering by the requested peer.
        private val calls = calls.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
        private val media = media.filter { item ->
            val source = this.threads[item.thread]
            item.opened && source != null &&
                (source.peer == item.sender || (source.peer == null && item.sender in source.members))
        }.groupBy { Triple(it.thread, it.episode, it.seq) }.values.mapNotNull { it.singleOrNull() }
        private val ownerId = this.people.entries.singleOrNull { it.value.identity.kind == ContactKind.ME }?.key

        fun owner(format: (NumberId) -> String): PersonPage? = ownerId?.let { page(it, format) }

        fun page(id: ContactId, format: (NumberId) -> String): PersonPage? {
            val person = people[id] ?: return null
            if (person.kind == SenderKind.SERVICE || person.identity.kind == ContactKind.SYSTEM) return null
            val name = names[id]?.revealedName ?: person.identity.label(false, "", format)
            if (name.isNullOrBlank()) return null
            val owner = ownerId ?: return null
            val shared = threads.filterValues { it.peer == null && id in it.members && owner in it.members }
            val direct = threads.filterValues { it.peer == id }
            val rows = buildList {
                for ((thread, item) in direct) add(Row(item.label, Route.Conversation(item.app, thread)))
                if (callsApp != null) {
                    for (call in calls) {
                        if (call.peer != id || call.id.isBlank()) continue
                        add(Row(call.label, Route.LogRow(callsApp, call.id)))
                    }
                }
                for (item in media) {
                    if (item.sender != id) continue
                    val chat = direct[item.thread] ?: shared[item.thread] ?: continue
                    add(Row(item.label, Route.Media(chat.app, item.thread, item.episode, item.seq)))
                }
                for ((thread, item) in shared) add(Row(item.label, Route.Conversation(item.app, thread)))
            }
            return PersonPage(id, name, rows)
        }
    }
}
