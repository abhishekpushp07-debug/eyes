package studio.script.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@ConsistentCopyVisibility
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class Vocab private constructor(
    val me: String = "ME",
    @Serializable(with = FrozenMapSerializer::class)
    val tools: Map<String, String> = emptyMap(),
    val unknownToken: String? = null,
    val groupPrefix: String = "GROUP",
    val smsPrefix: String = "SMS",
    val archivePrefix: String = "ARCHIVE",
    @Serializable(with = FrozenSetSerializer::class)
    val replyPrompts: Set<String> = emptySet(),
    @Serializable(with = FrozenSetSerializer::class)
    val saidWords: Set<String> = emptySet(),
    @Serializable(with = FrozenSetSerializer::class)
    val actionWords: Set<String> = emptySet(),
    @Serializable(with = FrozenSetSerializer::class)
    val appNames: Set<String> = emptySet(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val callPrefix: String = "CALL",
) {
    public constructor(
        me: String = "ME",
        tools: Map<String, String> = emptyMap(),
        unknownToken: String? = null,
        groupPrefix: String = "GROUP",
        smsPrefix: String = "SMS",
        archivePrefix: String = "ARCHIVE",
        replyPrompts: Collection<String> = emptySet(),
        saidWords: Collection<String> = emptySet(),
        actionWords: Collection<String> = emptySet(),
        appNames: Collection<String> = emptySet(),
        callPrefix: String = "CALL",
    ) : this(
        me,
        tools.frozenMap(),
        unknownToken,
        groupPrefix,
        smsPrefix,
        archivePrefix,
        replyPrompts.frozenSet(),
        saidWords.frozenSet(),
        actionWords.frozenSet(),
        appNames.frozenSet(),
        callPrefix,
    )

    /** A keyword counts only when it begins the prompt and ends at the exact script delimiter. */
    public fun toolFor(prompt: String): String? {
        val keyword = prompt.substringBefore(" · ", missingDelimiterValue = "")
        return if (keyword.isEmpty()) null else tools[keyword]
    }
}
