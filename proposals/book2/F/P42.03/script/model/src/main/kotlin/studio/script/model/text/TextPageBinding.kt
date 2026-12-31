package studio.script.model.text

import kotlinx.serialization.Serializable
import studio.script.model.CanonicalJson
import studio.script.model.pack.PackEnvelope

/** The original page has no parent. Each translation names the exact compressed original. */
@Serializable
private data class PageIdentity(
    val sourceLocale: String,
    val addressToKey: Map<String, String>,
    val sourceMemberHash: String?,
)

/** Bind the ordered relationship, independent of map insertion order. No second table decode. */
internal fun textPageBinding(
    sourceLocale: String,
    addressToKey: Map<String, String>,
    sourceMemberHash: String?,
): String {
    val identity = PageIdentity(sourceLocale, addressToKey, sourceMemberHash)
    return PackEnvelope.hash(CanonicalJson.encode(PageIdentity.serializer(), identity))
}

@Serializable
private data class TextIndex(
    val sourceLocale: String,
    val addressToKey: Map<String, String>,
    val memberHashes: Map<String, String>,
)

/** Pin at build time in the outer edition. At read time compare before choosing a language. */
internal fun textIndexHash(
    sourceLocale: String,
    addressToKey: Map<String, String>,
    memberHashes: Map<String, String>,
): String {
    val index = TextIndex(sourceLocale, addressToKey, memberHashes)
    return PackEnvelope.hash(CanonicalJson.encode(TextIndex.serializer(), index))
}
