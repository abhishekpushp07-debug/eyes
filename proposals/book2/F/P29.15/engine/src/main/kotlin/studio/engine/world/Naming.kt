package studio.engine.world

import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Identity
import studio.script.model.NumberDirectory
import studio.script.model.NumberId
import studio.script.model.ir.SysEvent

/** Retain this value on each revealed message and notice. Current surfaces read a fresh value. */
internal data class SenderStamp(val identity: Identity, val revealedName: String? = null) {
    fun label(group: Boolean, marker: String, format: (NumberId) -> String): String? =
        if (!group && revealedName != null) revealedName else identity.label(group, marker, format)
}

/** Immutable projection for one cast. Apply events in reveal order, never in preload order. */
internal class Naming private constructor(
    private val directory: NumberDirectory,
    private val senders: Map<ContactId, SenderStamp>,
) {
    operator fun get(id: ContactId): SenderStamp? = senders[id]

    fun reveal(event: SysEvent): Naming {
        if (event.kind != "contact.named") return this
        val number = event.fields["number"] ?: return this
        val contact = directory.resolve(NumberId(number)) ?: return this
        val name = event.fields["name"] ?: return this
        if (name.isBlank() || name.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) return this
        val previous = senders.getValue(contact)
        val saved = when (event.fields["saved"]) {
            null -> previous.identity.saved
            "true" -> true
            "false" -> false
            else -> return this
        }
        val updated = SenderStamp(previous.identity.copy(displayName = name, saved = saved), name)
        if (updated == previous) return this
        return Naming(directory, senders + (contact to updated))
    }

    /** Only search private threads the caller has already revealed. */
    fun search(query: String, visible: Map<ThreadId, ContactId>): List<ThreadId> {
        if (query.isBlank()) return emptyList()
        val digitsOnly = query.all { it.isDigit() }
        return visible.keys.filter { thread ->
            val sender = senders[visible.getValue(thread)] ?: return@filter false
            val name = sender.label(false, "") { it.masked }
            val masked = sender.identity.number?.masked
            name?.contains(query, ignoreCase = true) == true || masked?.contains(query) == true ||
                (digitsOnly && masked != null && masked.filterNot { it.isWhitespace() || it == '-' }.contains(query))
        }
    }

    companion object {
        fun start(cast: Map<ContactId, Identity>): Naming? {
            val directory = NumberDirectory.build(cast, emptyMap()) ?: return null
            return Naming(directory, cast.mapValues { SenderStamp(it.value) })
        }
    }
}
