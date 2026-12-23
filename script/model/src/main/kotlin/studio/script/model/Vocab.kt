package studio.script.model

import kotlinx.serialization.Serializable

@Serializable
@ConsistentCopyVisibility
public data class Vocab private constructor(
    val groupPrefix: String = "GROUP",
    val smsPrefix: String = "SMS",
    val archivePrefix: String = "ARCHIVE",
    @Serializable(with = FrozenSetSerializer::class)
    val appNames: Set<String> = emptySet(),
) {
    public constructor(
        groupPrefix: String = "GROUP",
        smsPrefix: String = "SMS",
        archivePrefix: String = "ARCHIVE",
        appNames: Collection<String> = emptySet(),
    ) : this(
        groupPrefix,
        smsPrefix,
        archivePrefix,
        appNames.frozenSet(),
    )
}
