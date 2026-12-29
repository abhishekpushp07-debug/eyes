package studio.apps.chat.skin

/** A projection from the cast. Existing player identity stays with the host. */
internal enum class SenderKind { PERSON, SERVICE, UNKNOWN }

internal data class Sender(
    val id: String,
    val name: String,
    val kind: SenderKind = SenderKind.PERSON,
)

/** Only direct threads have a peer. Group identity comes from the cast, never from a message. */
internal data class SenderThread(
    val id: String,
    val directPeer: String? = null,
)

internal data class Speech(
    val thread: String,
    val speaker: String,
)

internal enum class SenderIssue {
    INVALID_CONTACT,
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

    val conversations = mutableMapOf<String, SenderThread>()
    val serviceNames = mutableMapOf<String, String?>()
    for (thread in threads) {
        if (thread.id.isBlank() || conversations.put(thread.id, thread) != null) {
            return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, null, thread.id)
        }
        serviceNames[thread.id] = null
        val peer = thread.directPeer ?: continue
        val sender = cast[peer] ?: return SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, peer, thread.id)
        if (sender.kind == SenderKind.SERVICE) serviceNames[thread.id] = sender.name
    }

    for (history in listOf(seeds, scripted)) {
        for ((thread, speaker) in history) {
            val sender = cast[speaker] ?: return SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, speaker, thread)
            val room = conversations[thread] ?: return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, speaker, thread)
            if (sender.kind != SenderKind.SERVICE) continue
            if (room.directPeer == null) {
                return SenderLoad.Rejected(SenderIssue.SEMANTIC_SERVICE_IN_GROUP, speaker, thread)
            }
            if (room.directPeer != speaker) return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, speaker, thread)
        }
    }
    return SenderLoad.Ready(serviceNames)
}
