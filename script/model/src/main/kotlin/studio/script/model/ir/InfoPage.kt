@file:UseSerializers(
    ThreadIdSerializer::class,
    ContactIdSerializer::class,
    InstantSerializer::class,
    PinSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList

@Serializable
public data class PinnedEntry(
    val row: String,
    val text: String,
    val pin: PinId? = null,
)

/** True flags describe dates authored without a clock. */
@Serializable
@OptIn(ExperimentalSerializationApi::class)
public data class MemberDatePrecision(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val added: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val removed: Boolean = false,
)

private val timedMemberDates = MemberDatePrecision()

@Serializable
@OptIn(ExperimentalSerializationApi::class)
public data class PastMember(
    val row: String,
    val member: ContactId,
    val added: StoryInstant?,
    val removed: StoryInstant,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val precision: MemberDatePrecision = timedMemberDates,
) {
    public val addedDated: Boolean get() = precision.added
    public val removedDated: Boolean get() = precision.removed
}

@Serializable
@SerialName("info")
public data class InfoTarget(
    val thread: ThreadId,
    val row: String,
) : Target

/** Authored information is immutable. Only a projection at the current reveal index may reach a screen. */
@Serializable
@OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
@ConsistentCopyVisibility
@Suppress("LongParameterList")
public data class InfoPage private constructor(
    val thread: ThreadId,
    val createdBy: ContactId,
    val createdOn: StoryInstant,
    val description: String,
    @Serializable(with = FrozenListSerializer::class)
    val pinnedEntries: List<PinnedEntry>,
    @Serializable(with = FrozenListSerializer::class)
    val pastMembers: List<PastMember>,
    val visibleFrom: Long,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val createdDated: Boolean = false,
) {
    public constructor(
        thread: ThreadId,
        createdBy: ContactId,
        createdOn: StoryInstant,
        description: String,
        pinnedEntries: Collection<PinnedEntry>,
        pastMembers: Collection<PastMember>,
        visibleFrom: Long,
        @IntroducedAt("1.1")
        createdDated: Boolean = false,
    ) : this(
        thread,
        createdBy,
        createdOn,
        description,
        pinnedEntries.frozenList(),
        pastMembers.frozenList(),
        visibleFrom,
        createdDated,
    )

    public fun target(
        row: String,
        through: Long,
    ): InfoTarget? {
        if (through < visibleFrom) return null
        val exists =
            row == "created" || (row == "description" && description.isNotBlank()) ||
                pinnedEntries.any { it.row == row } || pastMembers.any { it.row == row }
        return if (exists) InfoTarget(thread, row) else null
    }
}
