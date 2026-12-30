package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagExpr

/**
 * What a writer can point at as a moment: a line of the script, `'e2 message(anna, 14.05, "Here")'`, or the moment from
 * which his choices make a condition hold, `"flag KEPT-LEFT"`.
 */
@Serializable(with = MomentSerializer::class)
public data class Moment(
    val line: StoryLine? = null,
    val flags: FlagExpr? = null,
) {
    init {
        require((line == null) != (flags == null)) { "Name a line of the script or a flag" }
    }

    public companion object {
        /** Stands before a condition. */
        public const val FLAG: String = "flag "
    }
}

internal object MomentSerializer : KSerializer<Moment> {
    override val descriptor = PrimitiveSerialDescriptor("studio.story.Moment", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: Moment,
    ) {
        val line = value.line
        if (line ==
            null
        ) {
            encoder.encodeString("${Moment.FLAG}${value.flags}")
        } else {
            encoder.encodeSerializableValue(StoryLineSerializer, line)
        }
    }

    override fun deserialize(decoder: Decoder): Moment {
        val raw = decoder.decodeString()
        if (!raw.startsWith(
                Moment.FLAG,
            )
        ) {
            return Moment(Json.decodeFromJsonElement(StoryLineSerializer, JsonPrimitive(raw)))
        }
        val flags = FlagExpr.parse(raw.removePrefix(Moment.FLAG)).getOrNull()
        return Moment(flags = flags ?: throw SerializationException("Expected a condition, as in 'flag KEPT-LEFT'"))
    }
}
