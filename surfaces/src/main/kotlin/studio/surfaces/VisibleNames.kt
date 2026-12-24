package studio.surfaces

import studio.engine.query.ThreadRow
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber

/** Use the same anonymous-number policy as the active chat, including ordinary chats with an anonymous member. */
internal fun Cast.anonymousThreads(): Set<ThreadId> {
    val people = contacts.mapNotNullTo(mutableSetOf()) { if (it.kind == ContactKind.UNKNOWN_NUMBER) it.id else null }
    return threads.filter { it.isAnonymousNumber(people) }.mapTo(mutableSetOf()) { it.id }
}

internal fun ThreadRow.forSearch(anonymous: Set<ThreadId>): ThreadRow =
    when {
        kind == ThreadKind.ARCHIVE -> {
            this
        }

        kind == ThreadKind.UNKNOWN_NUMBER || id in anonymous -> {
            copy(title = maskedNumber(title), kind = ThreadKind.UNKNOWN_NUMBER)
        }

        else -> {
            this
        }
    }

internal fun Contact?.clockLabel(you: String): String =
    when (this?.kind) {
        null -> maskedNumber("")
        ContactKind.UNKNOWN_NUMBER -> maskedNumber(name)
        ContactKind.ME -> you
        ContactKind.PERSON, ContactKind.SYSTEM -> name
    }
