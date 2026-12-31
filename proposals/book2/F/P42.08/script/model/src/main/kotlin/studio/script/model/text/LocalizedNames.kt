package studio.script.model.text

import java.text.Collator
import java.util.Locale
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId

/** Equal labels never merge contact identities. Resolve each label before sorting. */
internal fun sortedContacts(locale: Locale, labels: Map<ContactId, String>): List<ContactId> {
    val collator = Collator.getInstance(locale)
    return labels.keys.sortedWith(compareBy<ContactId, String>(collator) { labels.getValue(it) }.thenBy { it.value })
}

/** Verify once per mounted edition. Never let a rejected lookup consume a fallback warning. */
internal class NameIndex private constructor(private val slots: Map<String, String>) {
    fun accepts(id: ContactId, key: String): Boolean =
        ContactId.of(id.value).getOrNull() != null &&
            key.startsWith("PERSON.v1.") && slots["shared/person/${id.value}"] == key

    fun accepts(id: AppId, key: String): Boolean =
        AppId.of(id.value).getOrNull() != null &&
            key.startsWith("APP.v1.") && slots["shared/app/${id.value}"] == key

    fun accepts(id: ThreadId, key: String): Boolean =
        ThreadId.of(id.value).getOrNull() != null &&
            key.startsWith("GROUP.v1.") && slots["shared/group/${id.value}"] == key

    companion object {
        /** expectedIndexHash must come from the trusted outer manifest, independently of the section. */
        fun verified(
            sourceLocale: String,
            addressToKey: Map<String, String>,
            memberHashes: Map<String, String>,
            expectedIndexHash: String,
        ): NameIndex? {
            val slots = addressToKey.toMap()
            if (slots.size != addressToKey.size || slots.values.toSet().size != slots.size) return null
            if (textIndexHash(sourceLocale, slots, memberHashes) != expectedIndexHash) return null
            return NameIndex(slots)
        }
    }
}
