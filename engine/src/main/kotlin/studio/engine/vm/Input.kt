@file:UseSerializers(JournalPin::class, JournalThread::class)

package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.PinId
import studio.kernel.ThreadId

/** Compact references into the pack. No player-visible text is stored in a journal. */
@Serializable
public sealed interface Input {
    @Serializable
    @SerialName("send")
    public data object Send : Input

    @Serializable
    @SerialName("choose")
    public data class Choose(
        val interaction: Int,
        val option: Int,
    ) : Input

    @Serializable
    @SerialName("present")
    public data class Present(
        val interaction: Int,
        val pin: PinId,
    ) : Input

    /** Targets are numbered in option order, then in target order within each option. */
    @Serializable
    @SerialName("submit")
    public data class Submit(
        val interaction: Int,
        val target: Int,
    ) : Input

    @Serializable
    @SerialName("fill")
    @ConsistentCopyVisibility
    public data class Fill private constructor(
        val page: Int,
        @Serializable(with = BankValues::class)
        val values: PersistentList<Int>,
    ) : Input {
        public constructor(page: Int, values: List<Int>) : this(page, values.toPersistentList())
    }

    @Serializable
    @SerialName("pin")
    public data class PinIt(
        val pin: PinId,
    ) : Input

    @Serializable
    @SerialName("save")
    public data class SavePin(
        val thread: ThreadId,
        val seq: Int,
    ) : Input

    @Serializable
    @SerialName("drop")
    public data class DropPin(
        val thread: ThreadId,
        val seq: Int,
    ) : Input

    @Serializable
    @SerialName("act")
    public data class Act(
        val target: Int,
    ) : Input

    @Serializable
    @SerialName("dismiss")
    public data class Dismiss(
        val interaction: Int,
    ) : Input

    @Serializable
    @SerialName("hint")
    public data class Hint(
        val interaction: Int,
    ) : Input

    @Serializable
    @SerialName("timeout")
    public data class Timeout(
        val interaction: Int,
    ) : Input
}

private object BankValues : KSerializer<PersistentList<Int>> {
    private val list = ListSerializer(Int.serializer())
    override val descriptor = list.descriptor

    override fun serialize(
        encoder: Encoder,
        value: PersistentList<Int>,
    ) = list.serialize(encoder, value)

    override fun deserialize(decoder: Decoder) = list.deserialize(decoder).toPersistentList()
}

private object JournalPin : KSerializer<PinId> {
    override val descriptor = PrimitiveSerialDescriptor("journal.pin", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: PinId,
    ) = encoder.encodeString(value.value)

    override fun deserialize(decoder: Decoder) =
        PinId.of(decoder.decodeString()).getOrNull() ?: throw SerializationException("Invalid pin id")
}

private object JournalThread : KSerializer<ThreadId> {
    override val descriptor = PrimitiveSerialDescriptor("journal.thread", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: ThreadId,
    ) = encoder.encodeString(value.value)

    override fun deserialize(decoder: Decoder) =
        ThreadId.of(decoder.decodeString()).getOrNull() ?: throw SerializationException("Invalid thread id")
}
