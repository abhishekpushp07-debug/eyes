package studio.apps.chat.info

import studio.apps.chat.skin.Sender
import studio.apps.chat.skin.SenderKind
import studio.apps.chat.skin.SenderThread
import studio.apps.chat.skin.SenderThreadKind

/** Member and direct peers use the same resolved cast ID. The masked number is display data. */
internal class UnsavedContact private constructor(
    private val player: String,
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
        val direct = threads.singleOrNull { (id, kind, members) ->
            id.isNotBlank() && id in visibleIds && kind != SenderThreadKind.GROUP &&
                peer in members && members.all { it == peer || it == player }
        }
        if (direct != null) return Message.Open(direct.id)
        return Message.Line(noConversation().takeWhile { it !in "\n\r\u000B\u000C\u0085\u2028\u2029" })
    }

    fun call(unwrittenCall: (String) -> Unit) = unwrittenCall(peer)

    companion object {
        /** The host supplies the title's marker including spacing, and only revealed profile fields. */
        fun fromGroup(
            player: Sender,
            member: Sender,
            saved: Boolean,
            maskedNumber: String?,
            marker: String,
            groupsInCommon: List<String>,
            lastSeen: String? = null,
            photo: String? = null,
            about: String? = null,
        ): UnsavedContact? {
            if (player.kind != SenderKind.ME || player.id.isBlank() || player.id == member.id) return null
            if (member.kind != SenderKind.PERSON && member.kind != SenderKind.UNKNOWN) return null
            if (saved || member.id.isBlank() || maskedNumber.isNullOrBlank()) return null
            return UnsavedContact(
                player.id, member.id, marker + member.name, maskedNumber,
                groupsInCommon.toList(), lastSeen, photo, about,
            )
        }
    }
}
