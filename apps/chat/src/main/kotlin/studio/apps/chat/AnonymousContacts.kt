package studio.apps.chat

import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind

internal fun Cast.anonymousContacts(): Set<ContactId> =
    contacts.mapNotNullTo(mutableSetOf()) { if (it.kind == ContactKind.UNKNOWN_NUMBER) it.id else null }
