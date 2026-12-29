package studio.script.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.EndingId
import studio.kernel.EpisodeId
import studio.kernel.FactId
import studio.kernel.MeterId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId

// Keep serialization out of the kernel. IDs are single checked strings on the wire.
private class IdCodec<T>(
    private val name: String,
    private val parse: (String) -> Outcome<T>,
    private val text: (T) -> String,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.$name", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) {
        encoder.encodeString(text(value))
    }

    override fun deserialize(decoder: Decoder): T =
        parse(decoder.decodeString()).getOrNull() ?: throw SerializationException("Invalid $name")
}

internal object TitleIdSerializer : KSerializer<TitleId> by IdCodec(
    "TitleId",
    TitleId.Companion::of,
    TitleId::value,
)

internal object SeasonIdSerializer : KSerializer<SeasonId> by IdCodec(
    "SeasonId",
    SeasonId.Companion::of,
    SeasonId::value,
)

internal object EpisodeIdSerializer : KSerializer<EpisodeId> by IdCodec(
    "EpisodeId",
    EpisodeId.Companion::of,
    EpisodeId::value,
)

internal object AssetIdSerializer : KSerializer<AssetId> by IdCodec(
    "AssetId",
    AssetId.Companion::of,
    AssetId::value,
)

internal object ContactIdSerializer : KSerializer<ContactId> by IdCodec(
    "ContactId",
    ContactId.Companion::of,
    ContactId::value,
)

internal object ThreadIdSerializer : KSerializer<ThreadId> by IdCodec(
    "ThreadId",
    ThreadId.Companion::of,
    ThreadId::value,
)

internal object AppIdSerializer : KSerializer<AppId> by IdCodec(
    "AppId",
    AppId.Companion::of,
    AppId::value,
)

internal object MeterIdSerializer : KSerializer<MeterId> by IdCodec(
    "MeterId",
    MeterId.Companion::of,
    MeterId::value,
)

internal object CardIdSerializer : KSerializer<CardId> by IdCodec(
    "CardId",
    CardId.Companion::of,
    CardId::value,
)

internal object EndingIdSerializer : KSerializer<EndingId> by IdCodec(
    "EndingId",
    EndingId.Companion::of,
    EndingId::value,
)

internal object FactIdSerializer : KSerializer<FactId> by IdCodec(
    "FactId",
    FactId.Companion::of,
    FactId::value,
)

internal object PhoneIdSerializer : KSerializer<PhoneId> by IdCodec(
    "PhoneId",
    PhoneId.Companion::of,
    PhoneId::value,
)
