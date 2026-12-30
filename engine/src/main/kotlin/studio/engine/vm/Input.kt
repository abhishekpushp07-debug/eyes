@file:UseSerializers(JournalPin::class, JournalThread::class)

package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.intOrNull
import studio.engine.save.SavedList
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Target

/** Prefer delivered message references so a journal need not duplicate story text. */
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
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class Present(
        val interaction: Int,
        val pin: PinId,
        /** The option it fell to, or [UNANSWERED]. Only a journal says it, and then [pin] is what it passed for. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val option: Int? = null,
        /** How much patience was left after it. Null when it cost none. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val left: Int? = null,
    ) : Input {
        public constructor(interaction: Int, pin: PlayerPin) : this(interaction, pin.evidenceId)
    }

    /** A message can be selected by thread and sequence, without sending a copy of the text. */
    @Serializable
    @SerialName("submit")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    @Suppress("LongParameterList")
    public data class Submit(
        val interaction: Int,
        @Serializable(with = JournalTarget::class)
        val target: Target,
        val seq: Int? = null,
        val saved: Boolean = false,
        val episode: Int? = null,
        /** The option that took it, or [UNANSWERED]. Only a journal says it, and then nothing is looked up again. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val option: Int? = null,
    ) : Input {
        public constructor(interaction: Int, pin: PlayerPin) :
            this(interaction, Target.Message(pin.thread, ""), pin.seq, saved = true, episode = pin.episode)
        public constructor(interaction: Int, target: Int) : this(interaction, Target.Pick(target))
        public constructor(
            interaction: Int,
            thread: ThreadId,
            seq: Int,
        ) : this(interaction, Target.Message(thread, ""), seq)
    }

    @Serializable
    @SerialName("fill")
    @ConsistentCopyVisibility
    @OptIn(ExperimentalSerializationApi::class)
    public data class Fill private constructor(
        val page: Int,
        @Serializable(with = BankValues::class)
        val values: PersistentList<Int>,
        /** What a journal keeps in place of [values]: his words, blank by blank. An empty one was right. */
        @Serializable(with = SavedList::class)
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        internal val signed: PersistentList<String>? = null,
    ) : Input {
        public constructor(page: Int, values: List<Int>) : this(page, values.toPersistentList(), null)

        internal companion object {
            fun signed(
                page: Int,
                words: List<String>,
            ): Fill = Fill(page, persistentListOf(), words.toPersistentList())
        }
    }

    @Serializable
    @SerialName("pin")
    public data class PinIt(
        val pin: PinId,
    ) : Input

    @Serializable
    @SerialName("save")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class SavePin(
        val thread: ThreadId,
        val seq: Int,
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val part: Target? = null,
        /** The earlier episode that brought the row. Null for one of the running episode. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val episode: Int? = null,
        /** The story's own pin for a row of an earlier episode. The session writes it from its archive and believes nobody else. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val evidence: PinId? = null,
    ) : Input

    @Serializable
    @SerialName("drop")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class DropPin(
        val thread: ThreadId,
        val seq: Int,
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val part: Target? = null,
        /** The earlier episode that brought the row. Null for one of the running episode. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val episode: Int? = null,
    ) : Input {
        public companion object {
            /** Takes back exactly the pin that carries this id, its part included. Null for a pin of the story. */
            public fun of(pin: PinId): DropPin? = playerEvidence(pin.value)?.run { DropPin(thread, seq, part) }
        }
    }

    @Serializable
    @SerialName("act")
    public data class Act(
        @Serializable(with = JournalTarget::class)
        val target: Target,
    ) : Input {
        public constructor(target: Int) : this(Target.Pick(target))
    }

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

    /**
     * The time of a question is over. [option] is what came of it: an option, or a number below zero when the question closed
     * without one. Only the session knows and writes it, for the replay. Null asks the pack, as a journal without it does.
     */
    @Serializable
    @SerialName("timeout")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class Timeout(
        val interaction: Int,
        /** The option that silence took, or [UNANSWERED] for none. Only a journal says it. */
        @IntroducedAt("1.1")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val option: Int? = null,
    ) : Input

    public companion object {
        internal const val UNANSWERED: Int = -1
    }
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

internal object JournalPin : KSerializer<PinId> {
    override val descriptor = PrimitiveSerialDescriptor("journal.pin", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: PinId,
    ) = encoder.encodeString(value.value)

    override fun deserialize(decoder: Decoder): PinId {
        val raw = decoder.decodeString()
        return PinId.of(raw).getOrNull() ?: playerEvidence(raw)?.evidenceId
            ?: throw SerializationException("Invalid pin id")
    }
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

/** Numeric targets from older journals retain their flattened, option-major numbering. */
private object JournalTarget : JsonTransformingSerializer<Target>(Target.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement {
        val number = (element as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull ?: return element
        return Json.encodeToJsonElement(Target.serializer(), Target.Pick(number))
    }
}
