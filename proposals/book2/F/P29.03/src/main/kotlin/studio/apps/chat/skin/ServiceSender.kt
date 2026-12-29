package studio.apps.chat.skin

/** Keep the player and system identities distinct. Only SERVICE opts in. */
internal enum class SenderKind { ME, PERSON, SYSTEM, UNKNOWN, SERVICE }

internal data class Sender(
    val id: String,
    val name: String,
    val kind: SenderKind = SenderKind.PERSON,
)

/** Project only messenger threads. Group size never determines the thread kind. */
internal enum class SenderThreadKind { CHAT, GROUP, SMS, UNKNOWN_NUMBER }

internal data class SenderThread(
    val id: String,
    val kind: SenderThreadKind,
    val members: List<String> = emptyList(),
)

internal data class Speech(
    val thread: String,
    val speaker: String,
)

internal enum class SenderIssue {
    INVALID_CONTACT,
    SEMANTIC_CAST_ME,
    INVALID_THREAD,
    INVALID_SERVICE_NAME,
    SEMANTIC_SERVICE_IN_GROUP,
}

internal sealed interface SenderLoad {
    data class Rejected(
        val issue: SenderIssue,
        val sender: String?,
        val thread: String?,
    ) : SenderLoad

    class Ready(private val threads: Map<String, String?>) : SenderLoad {
        operator fun contains(thread: String): Boolean = thread in threads

        /** A null result leaves the ordinary thread skin and all existing actions untouched. */
        inline fun service(thread: String, noReplies: () -> String): ServiceSender? {
            val name = threads[thread] ?: return null
            return ServiceSender(name, noReplies())
        }
    }
}

private fun isServiceName(value: String): Boolean =
    value.isNotEmpty() && value.codePoints().allMatch(Character::isLetterOrDigit)

private fun isNotice(value: String): Boolean =
    value.isNotBlank() && value.none { it in "\n\r\u000B\u000C\u0085\u2028\u2029" }

/** A service has no contact route or avatar reference, even when history is empty. */
internal class ServiceSender(
    val name: String,
    val notice: String,
) {
    init {
        require(isServiceName(name))
        require(isNotice(notice))
    }

    enum class Action { COMPOSE, CALL, CONTACT_PAGE }

    data object GenericGlyph

    val glyph: GenericGlyph = GenericGlyph
    val actions: Set<Action> = emptySet()
}

/** One per conversation surface. Rebinding also revokes any callbacks retained by a recycled view. */
internal class SenderHost {
    private var current: Any? = null

    class Binding(
        val service: ServiceSender?,
        private val actions: Map<ServiceSender.Action, () -> Unit>,
    ) {
        operator fun get(action: ServiceSender.Action): (() -> Unit)? = actions[action]
    }

    fun bind(
        senders: SenderLoad.Ready,
        thread: String,
        actions: Map<ServiceSender.Action, () -> Unit>,
        noReplies: () -> String?,
    ): Binding? {
        val visit = Any()
        current = visit
        if (thread !in senders) return null
        val service = senders.service(thread) { noReplies()?.takeIf(::isNotice) ?: return null }
        if (current !== visit) return null
        if (service != null) return Binding(service, emptyMap())
        return Binding(null, actions.mapValues { (_, perform) -> { if (current === visit) perform() } })
    }

    fun clear() {
        current = null
    }
}

/** Validate both kinds of history before exposing any thread. Keep the thread IDs and service names. */
internal fun loadSenders(
    contacts: Iterable<Sender>,
    threads: Iterable<SenderThread>,
    seeds: Iterable<Speech>,
    scripted: Iterable<Speech>,
): SenderLoad {
    val cast = mutableMapOf<String, Sender>()
    for (sender in contacts) {
        if (sender.id.isBlank() || cast.put(sender.id, sender) != null) {
            return SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, sender.id, null)
        }
        if (sender.kind == SenderKind.SERVICE && !isServiceName(sender.name)) {
            return SenderLoad.Rejected(SenderIssue.INVALID_SERVICE_NAME, sender.id, null)
        }
    }

    if (cast.values.count { it.kind == SenderKind.ME } != 1) {
        return SenderLoad.Rejected(SenderIssue.SEMANTIC_CAST_ME, null, null)
    }

    val peers = mutableMapOf<String, Sender?>()
    val groups = mutableSetOf<String>()
    for ((id, kind, members) in threads) {
        if (id.isBlank() || id in peers) return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, null, id)
        val group = kind == SenderThreadKind.GROUP
        if (group) groups += id
        var peer: Sender? = null
        for (member in members) {
            val contact = cast[member] ?: return SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, member, id)
            if (group || contact.kind == SenderKind.ME) continue
            if (peer != null && peer.id != member &&
                (contact.kind == SenderKind.SERVICE || peer.kind == SenderKind.SERVICE)
            ) {
                return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, null, id)
            }
            peer = contact
        }
        peers[id] = peer?.takeIf { it.kind == SenderKind.SERVICE }
    }

    for (history in listOf(seeds, scripted)) {
        for ((thread, speaker) in history) {
            val sender = cast[speaker] ?: return SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, speaker, thread)
            if (thread !in peers) return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, speaker, thread)
            if (sender.kind == SenderKind.SERVICE && thread in groups) {
                return SenderLoad.Rejected(SenderIssue.SEMANTIC_SERVICE_IN_GROUP, speaker, thread)
            }
            val service = peers[thread]
            if (sender.kind == SenderKind.ME) continue
            if ((service != null || sender.kind == SenderKind.SERVICE) && service?.id != speaker) {
                return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, speaker, thread)
            }
        }
    }
    return SenderLoad.Ready(peers.mapValues { (_, service) -> service?.name })
}
