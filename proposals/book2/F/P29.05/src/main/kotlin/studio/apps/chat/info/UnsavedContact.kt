package studio.apps.chat.info

import studio.apps.chat.skin.Sender
import studio.apps.chat.skin.SenderKind
import studio.apps.chat.skin.SenderThread

/** Member and direct peers use the same resolved cast ID. The masked number is display data. */
internal class UnsavedContact private constructor(
    private val peer: String,
    val groupName: String,
    val maskedNumber: String,
    val groupsInCommon: List<String>,
    val lastSeen: String?,
    val photo: String?,
    val about: String?,
) {
    sealed interface Message {
        data class Open(val thread: String) : Message
        data class Line(val text: String) : Message
    }

    /** Resolve on every tap. A declared destination alone cannot reveal a future conversation. */
    fun message(threads: Iterable<SenderThread>, visibleIds: Set<String>, noConversation: () -> String): Message {
        val direct = threads.singleOrNull { it.directPeer == peer && it.id in visibleIds }
        if (direct != null) return Message.Open(direct.id)
        return Message.Line(noConversation().takeWhile { it !in "\n\r\u0085\u2028\u2029" })
    }

    fun call(unwrittenCall: (String) -> Unit) = unwrittenCall(peer)

    companion object {
        /** The host supplies the title's marker including spacing, and only revealed profile fields. */
        fun fromGroup(
            member: Sender,
            saved: Boolean,
            maskedNumber: String?,
            marker: String,
            groupsInCommon: List<String>,
            lastSeen: String? = null,
            photo: String? = null,
            about: String? = null,
        ): UnsavedContact? {
            if (saved || member.kind == SenderKind.SERVICE || member.id.isBlank() || maskedNumber.isNullOrBlank()) {
                return null
            }
            return UnsavedContact(
                member.id, marker + member.name, maskedNumber, groupsInCommon.toList(), lastSeen, photo, about,
            )
        }
    }
}
