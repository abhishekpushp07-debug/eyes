package studio.engine.save

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonPrimitive
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId

internal class SavedList<T>(
    element: KSerializer<T>,
) : KSerializer<PersistentList<T>> {
    private val items = ListSerializer(element)
    override val descriptor = items.descriptor

    override fun serialize(
        encoder: Encoder,
        value: PersistentList<T>,
    ) = items.serialize(encoder, value)

    override fun deserialize(decoder: Decoder) = items.deserialize(decoder).toPersistentList()
}

internal class SavedSet<T>(
    element: KSerializer<T>,
) : KSerializer<PersistentSet<T>> {
    private val items = SetSerializer(element)
    override val descriptor = items.descriptor

    override fun serialize(
        encoder: Encoder,
        value: PersistentSet<T>,
    ) = items.serialize(encoder, value)

    override fun deserialize(decoder: Decoder) = items.deserialize(decoder).toPersistentSet()
}

internal class SavedMap<K, V>(
    key: KSerializer<K>,
    value: KSerializer<V>,
) : KSerializer<PersistentMap<K, V>> {
    private val items = MapSerializer(key, value)
    override val descriptor = items.descriptor

    override fun serialize(
        encoder: Encoder,
        value: PersistentMap<K, V>,
    ) = items.serialize(encoder, value)

    override fun deserialize(decoder: Decoder) = items.deserialize(decoder).toPersistentMap()
}

private class SavedId<T>(
    name: String,
    val parse: (String) -> Outcome<T>,
    val raw: (T) -> String,
) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("save.$name", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: T,
    ) = encoder.encodeString(raw(value))

    override fun deserialize(decoder: Decoder): T =
        parse(decoder.decodeString()).getOrNull() ?: throw SerializationException("Invalid saved identifier")
}

/** Lock and preview text is looked up again in the installed pack. */
internal object OmittedText : KSerializer<String> {
    override val descriptor = PrimitiveSerialDescriptor("save.text", PrimitiveKind.STRING)

    override fun serialize(
        encoder: Encoder,
        value: String,
    ) = encoder.encodeString("")

    override fun deserialize(decoder: Decoder): String =
        decoder.decodeString().takeIf { it.isEmpty() }
            ?: throw SerializationException("Unexpected saved story text")
}

internal object SavedTitleId : KSerializer<TitleId> by SavedId(
    "TitleId",
    TitleId.Companion::of,
    TitleId::value,
)

internal object SavedThreadId : KSerializer<ThreadId> by SavedId(
    "ThreadId",
    ThreadId.Companion::of,
    ThreadId::value,
)

internal object SavedPhoneId : KSerializer<PhoneId> by SavedId(
    "PhoneId",
    PhoneId.Companion::of,
    PhoneId::value,
)

internal object SavedContactId : KSerializer<ContactId> by SavedId(
    "ContactId",
    ContactId.Companion::of,
    ContactId::value,
)

internal object SavedSeasonId : KSerializer<SeasonId> by SavedId(
    "SeasonId",
    SeasonId.Companion::of,
    SeasonId::value,
)

internal object SavedPinId : KSerializer<PinId> by studio.engine.vm.JournalPin

internal object SavedFlagId : KSerializer<FlagId> by SavedId(
    "FlagId",
    FlagId.Companion::of,
    FlagId::value,
)

internal object SavedPlaceId : KSerializer<PlaceId> by SavedId(
    "PlaceId",
    PlaceId.Companion::of,
    PlaceId::value,
)

internal object SavedMeterId : KSerializer<MeterId> by SavedId(
    "MeterId",
    MeterId.Companion::of,
    MeterId::value,
)

internal object SavedCardId : KSerializer<CardId> by SavedId(
    "CardId",
    CardId.Companion::of,
    CardId::value,
)

/** Read the original integer token so oversized JSON indices cannot wrap to a valid page or blank. */
internal object SavedDraftIndex : KSerializer<Int> by Int.serializer() {
    override fun deserialize(decoder: Decoder): Int {
        if (decoder !is JsonDecoder) return decoder.decodeInt()
        val token = decoder.decodeJsonElement().jsonPrimitive
        require(!token.isString)
        val index = token.content.toInt()
        require(token.content == index.toString() || token.content == "-0")
        return index
    }
}
