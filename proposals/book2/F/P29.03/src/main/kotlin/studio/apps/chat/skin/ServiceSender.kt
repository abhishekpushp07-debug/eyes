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

    class Ready(private val services: Map<String, String>) : SenderLoad {
        /** A null result leaves the ordinary thread skin and all existing actions untouched. */
        fun service(thread: String, noReplies: () -> String): ServiceSender? {
            val name = services[thread] ?: return null
            return ServiceSender(name, noReplies())
        }
    }
}

private fun isServiceName(value: String): Boolean =
    value.isNotEmpty() && value.codePoints().allMatch(Character::isLetterOrDigit)

/** A service has no contact route or avatar reference, even when history is empty. */
internal class ServiceSender(
    val name: String,
    val notice: String,
) {
    init {
        require(isServiceName(name))
        require(notice.isNotBlank() && notice.none { it in "\n\r\u0085\u2028\u2029" })
    }

    enum class Action { COMPOSE, CALL, CONTACT_PAGE }

    data object GenericGlyph

    val glyph: GenericGlyph = GenericGlyph
    val actions: Set<Action> = emptySet()
}

/** Validate both kinds of history before exposing any thread. Retain only service names. */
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
    val services = mutableMapOf<String, String>()
    for (thread in threads) {
        if (thread.id.isBlank() || conversations.put(thread.id, thread) != null) {
            return SenderLoad.Rejected(SenderIssue.INVALID_THREAD, null, thread.id)
        }
        val peer = thread.directPeer ?: continue
        val sender = cast[peer] ?: return SenderLoad.Rejected(SenderIssue.INVALID_CONTACT, peer, thread.id)
        if (sender.kind == SenderKind.SERVICE) services[thread.id] = sender.name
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
    return SenderLoad.Ready(services)
}
