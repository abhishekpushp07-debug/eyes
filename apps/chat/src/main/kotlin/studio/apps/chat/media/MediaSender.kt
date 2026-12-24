package studio.apps.chat.media

import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.ui.phone.plugin.maskedNumber

/** The VM knows the cast identity even when the current chat must conceal it. */
internal fun Cast.mediaSender(
    thread: ThreadId,
    id: ContactId?,
): String? {
    val chat = threads.singleOrNull { it.id == thread } ?: return null
    val contact = contacts.singleOrNull { it.id == id } ?: return null
    return when {
        contact.kind == ContactKind.ME -> contact.name
        chat.kind == ThreadKind.UNKNOWN_NUMBER -> maskedNumber(chat.title)
        contact.kind == ContactKind.UNKNOWN_NUMBER -> maskedNumber(contact.name)
        else -> contact.name
    }
}
