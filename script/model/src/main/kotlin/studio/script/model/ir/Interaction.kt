@file:UseSerializers(FlagSerializer::class, PinSerializer::class, MeterIdSerializer::class, ThreadIdSerializer::class)

package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.MeterIdSerializer
import studio.script.model.ThreadIdSerializer

@Serializable public enum class Presentation { CARD, REPLY, PROOF, TOOL }

@Serializable public enum class Resolution { COMMIT, RETRY, PATIENCE }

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
public data class InteractionDef(
    val present: Presentation,
    val tool: String?,
    val resolve: Resolution,
    val prompt: String,
    val anchor: Anchor?,
    val options: List<OptionDef>,
    val closesAt: Int? = null,
)

@Serializable
@Suppress("LongParameterList")
public data class OptionDef(
    val label: String,
    val say: String? = null,
    val result: ChoiceResult = ChoiceResult.RIGHT,
    val pins: List<PinId> = emptyList(),
    val targets: List<Target> = emptyList(),
    val flags: List<FlagId> = emptyList(),
    val meters: List<MeterChange> = emptyList(),
    val outcome: List<Op> = emptyList(),
)

@Serializable public data class MeterChange(
    val meter: MeterId,
    val delta: Int,
)
