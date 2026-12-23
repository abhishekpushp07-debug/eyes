@file:UseSerializers(FlagSerializer::class, PinSerializer::class, MeterIdSerializer::class, ThreadIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.FrozenListSerializer
import studio.script.model.MeterIdSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList

@Serializable public enum class Presentation { CARD, REPLY, PROOF, TOOL, ACTION, DIALOG }

@Serializable public enum class Resolution { COMMIT, RETRY, PATIENCE, OPTIONAL }

@Serializable public enum class ChoiceResult { RIGHT, PARTIAL, WRONG }

@Serializable
public sealed interface Anchor {
    @Serializable
    @SerialName("text")
    public data class ByText(
        val thread: ThreadId,
        val fragment: String,
    ) : Anchor

    @Serializable
    @SerialName("last")
    public data class LastFromContact(
        val thread: ThreadId,
    ) : Anchor
}

@Serializable
@Suppress("LongParameterList")
@ConsistentCopyVisibility
public data class InteractionDef private constructor(
    val present: Presentation,
    val tool: String?,
    val resolve: Resolution,
    val prompt: String,
    val anchor: Anchor?,
    @Serializable(with = FrozenListSerializer::class)
    val options: List<OptionDef>,
    val closesAt: Int? = null,
) {
    public constructor(
        present: Presentation,
        tool: String?,
        resolve: Resolution,
        prompt: String,
        anchor: Anchor?,
        options: Collection<OptionDef>,
        closesAt: Int? = null,
    ) : this(present, tool, resolve, prompt, anchor, options.frozenList(), closesAt)
}

@Serializable
@Suppress("LongParameterList")
@ConsistentCopyVisibility
public data class OptionDef private constructor(
    val label: String,
    val say: String? = null,
    val result: ChoiceResult = ChoiceResult.RIGHT,
    @Serializable(with = FrozenListSerializer::class)
    val pins: List<PinId> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val targets: List<Target> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val flags: List<FlagId> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val meters: List<MeterChange> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val outcome: List<Op> = emptyList(),
) {
    public constructor(
        label: String,
        say: String? = null,
        result: ChoiceResult = ChoiceResult.RIGHT,
        pins: Collection<PinId> = emptyList(),
        targets: Collection<Target> = emptyList(),
        flags: Collection<FlagId> = emptyList(),
        meters: Collection<MeterChange> = emptyList(),
        outcome: Collection<Op> = emptyList(),
    ) : this(
        label,
        say,
        result,
        pins.frozenList(),
        targets.frozenList(),
        flags.frozenList(),
        meters.frozenList(),
        outcome.frozenList(),
    )
}

@Serializable public data class MeterChange(
    val meter: MeterId,
    val delta: Int,
)
