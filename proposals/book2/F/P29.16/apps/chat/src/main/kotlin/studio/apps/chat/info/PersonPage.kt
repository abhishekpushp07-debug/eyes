package studio.apps.chat.info

import studio.apps.chat.ChatRoute
import studio.apps.chat.live.StrangerStrip
import studio.apps.chat.skin.SenderKind
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.Identity
import studio.script.model.NumberId
import studio.script.model.StrangerPolicy

/** Render one reveal snapshot. A tap must go through the page that is current at dispatch. */
internal class PersonPage private constructor(
    val contact: ContactId,
    val heading: String,
    val rows: List<Row>,
    private val stranger: NumberId?,
) {
    sealed interface Route {
        val app: AppId

        /** The foreground guard must compare exactly the destination the navigator will receive. */
        val destination: ChatRoute?
            get() = when (this) {
                is Conversation -> ChatRoute.Thread(thread)
                is Media -> ChatRoute.Media(thread, seq.toLong())
                is LogRow -> null // LOG_ROW is held.
            }

        data class Conversation(override val app: AppId, val thread: ThreadId) : Route
        data class LogRow(override val app: AppId, val callId: String) : Route
        data class Media(override val app: AppId, val thread: ThreadId, val episode: Int, val seq: Int) : Route
    }

    class Row(val label: String, val route: Route)

    /** Read from the foreground shell and receiving app together on the UI thread. */
    class Receiver(
        val visit: Any,
        private val depth: Int,
        private val app: AppId,
        private val current: ChatRoute,
        private val media: List<Media>,
        private val resolve: (AppId, ChatRoute) -> ChatRoute?,
    ) {
        fun accepts(contact: ContactId, route: Route, destination: ChatRoute): Boolean {
            // OpenApp replaces the stack with Home + target. A deeper stack really does move.
            if (depth == 2 && app == route.app && current == destination) return false
            if (resolve(route.app, destination) != destination) return false
            if (route !is Route.Media) return true
            // ChatRoute.Media drops the episode. Resolve exactly one row before projecting it.
            val item = media.singleOrNull { it.thread == route.thread && it.seq == route.seq } ?: return false
            return item.opened && item.sender == contact && item.episode == route.episode
        }
    }

    /** One per phone host. Install and revoke visits on the same UI thread as navigator.open. */
    class Host(
        private val receiver: () -> Receiver?,
        private val navigate: (AppId, ChatRoute) -> Unit,
    ) {
        private var current: Visit? = null

        fun show(
            page: PersonPage?,
            policy: StrangerPolicy = StrangerPolicy.Disabled,
            accepts: (Route) -> Boolean,
        ): Visit? {
            current?.close()
            current = page?.let { Visit(it, policy, receiver()?.visit ?: return null, accepts) }
            return current
        }

        inner class Visit internal constructor(
            val page: PersonPage,
            policy: StrangerPolicy,
            private val token: Any,
            private val accepts: (Route) -> Boolean,
        ) {
            val strip = page.stranger?.let { StrangerStrip(it, policy) }
            private var checking = false

            fun close() {
                if (current !== this) return
                strip?.detach()
                current = null
            }

            fun open(row: Row) {
                if (current !== this || checking || row !in page.rows) return
                val route = row.route
                val destination = route.destination ?: return
                // The foreground check can deliver another tap or replace this visit synchronously.
                checking = true
                try {
                    if (!accepts(route) || current !== this) return
                    val target = receiver() ?: return
                    if (target.visit !== token || !target.accepts(page.contact, route, destination)) return
                    if (current !== this) return
                } finally {
                    checking = false
                }
                close()
                navigate(route.app, destination)
            }
        }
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
            // Episodes start at one. Seed history can use negative sequence numbers.
            item.opened && item.episode > 0 && source != null &&
                (source.peer == item.sender || (source.peer == null && item.sender in source.members))
        }.groupBy { Triple(it.thread, it.episode, it.seq) }.values.mapNotNull { it.singleOrNull() }
        private val ownerId = this.people.entries.singleOrNull { it.value.identity.kind == ContactKind.ME }?.key

        fun owner(format: (NumberId) -> String): PersonPage? = ownerId?.let { page(it, format) }

        fun page(id: ContactId, format: (NumberId) -> String): PersonPage? = project(id, false, format)

        /** Only a revealed direct thread can present the strip. The standalone person page stays read-only. */
        fun conversation(thread: ThreadId, format: (NumberId) -> String): PersonPage? =
            threads[thread]?.peer?.let { project(it, true, format) }

        private fun project(id: ContactId, directVisit: Boolean, format: (NumberId) -> String): PersonPage? {
            val person = people[id] ?: return null
            if (person.kind == SenderKind.SERVICE || person.kind == SenderKind.SYSTEM ||
                person.identity.kind == ContactKind.SYSTEM) return null
            val owner = ownerId ?: return null
            val revealed = if (id == owner) null else names[id]?.revealedName
            val name = revealed ?: person.identity.label(false, "", format)
            if (name.isNullOrBlank()) return null
            val stranger = person.identity.number?.takeIf {
                directVisit && id != owner && person.kind == SenderKind.UNKNOWN && !person.identity.saved &&
                    revealed == null
            }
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
            return PersonPage(id, name, rows, stranger)
        }
    }
}
