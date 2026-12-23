package studio.script.model.ir

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant

private class TextCodec<T>(
    name: String,
    private val read: (String) -> Outcome<T>,
    private val write: (T) -> String,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.$name", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): T =
        read(decoder.decodeString()).getOrNull() ?: throw SerializationException("Invalid ${descriptor.serialName}")

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) = encoder.encodeString(write(value))
}

internal object PlaceSerializer : KSerializer<PlaceId> by TextCodec("PlaceId", PlaceId.Companion::of, PlaceId::value)

internal object PinSerializer : KSerializer<PinId> by TextCodec("PinId", PinId.Companion::of, PinId::value)

internal object FlagSerializer : KSerializer<FlagId> by TextCodec("FlagId", FlagId.Companion::of, FlagId::value)

internal object FlagExprSerializer : KSerializer<FlagExpr> by TextCodec(
    "FlagExpr",
    FlagExpr.Companion::parse,
    FlagExpr::toString,
)

internal object DateSerializer : KSerializer<StoryDate> by TextCodec(
    "StoryDate",
    StoryDate.Companion::parse,
    StoryDate::format,
)

internal object ClockSerializer : KSerializer<StoryClock> by TextCodec(
    "StoryClock",
    StoryClock.Companion::parse,
    StoryClock::format,
)

internal object InstantSerializer : KSerializer<StoryInstant> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.StoryInstant", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): StoryInstant = StoryInstant(decoder.decodeLong())

    override fun serialize(
        encoder: Encoder,
        value: StoryInstant,
    ) = encoder.encodeLong(value.epochMinute)
}
