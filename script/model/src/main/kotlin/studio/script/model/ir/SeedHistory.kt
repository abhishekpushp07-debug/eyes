@file:UseSerializers(ThreadIdSerializer::class, ContactIdSerializer::class, InstantSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList
import studio.script.model.frozenMap

/** A history entry never shares a sequence number with a live arrival. */
@Serializable
public data class SeedEntry(
    val seq: Long,
    val thread: ThreadId,
    val at: StoryInstant,
    val sender: ContactId,
    val text: String,
)

/** Counts refer to older, unexpandable history. They do not stand for hidden messages. */
@Serializable
@ConsistentCopyVisibility
public data class SeedHistory private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val entries: List<SeedEntry>,
    @Serializable(with = FrozenMapSerializer::class)
    val earlier: Map<ThreadId, Int>,
) {
    public constructor(
        entries: Collection<SeedEntry>,
        earlier: Map<ThreadId, Int> = emptyMap(),
    ) : this(entries.frozenList(), earlier.frozenMap())
}
