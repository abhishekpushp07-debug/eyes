package studio.script.model

import kotlinx.serialization.Serializable
import studio.kernel.ContactId

@Serializable
public data class NumberId(val masked: String)

@Serializable
public data class Identity(
    val number: NumberId? = null,
    val displayName: String? = null,
    val saved: Boolean = true,
    val kind: ContactKind = ContactKind.PERSON,
) {
    /** The title supplies all spacing, the country prefix and the group marker. */
    public fun label(group: Boolean, marker: String, format: (NumberId) -> String): String? {
        val name = displayName?.takeIf { it.isNotBlank() }
        if (!saved && group && name != null) return marker + name
        if (saved && name != null) return name
        return number?.let(format)
    }
}

/** Cast aliases are explicit. Neither formatting nor a shared suffix establishes identity. */
public class NumberDirectory private constructor(
    private val speakers: Map<String, ContactId>,
    private val numbers: Map<NumberId, ContactId>,
) {
    public fun resolve(token: String): ContactId? = speakers[token]
    public fun resolve(number: NumberId): ContactId? = numbers[number]

    public companion object {
        public fun build(
            identities: Map<ContactId, Identity>,
            abbreviations: Map<ContactId, Collection<String>>,
        ): NumberDirectory? {
            val numbers = mutableMapOf<NumberId, ContactId>()
            val speakers = mutableMapOf<String, ContactId>()
            if (abbreviations.keys.any { identities[it]?.number == null }) return null
            for ((id, identity) in identities) {
                val number = identity.number ?: continue
                numbers[number] = id
                for (token in listOf(number.masked) + abbreviations[id].orEmpty()) {
                    if (token.isBlank()) return null
                    val previous = speakers.put(token, id)
                    if (previous != null && previous != id) return null
                }
            }
            return NumberDirectory(speakers, numbers)
        }
    }
}
