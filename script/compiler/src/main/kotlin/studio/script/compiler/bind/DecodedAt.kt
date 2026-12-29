package studio.script.compiler.bind

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SealedSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The value, or where in the file its type refused it and why. */
internal class DecodedAt<T>(
    val value: T?,
    val fault: Pair<String, String>? = null,
)

/** Decodes [source] and knows, when a value or a row breaks a rule of its own type, which one it was. */
internal fun <T : Any> decodeAt(
    type: KSerializer<T>,
    source: JsonElement,
    path: String,
): DecodedAt<T> =
    try {
        DecodedAt(Json.decodeFromJsonElement(Located(type, path, source), source))
    } catch (refused: Refused) {
        DecodedAt(null, refused.path to refused.reason)
    }

private class Refused(
    val path: String,
    val reason: String,
    cause: Exception,
) : IllegalArgumentException(reason, cause)

/** The decoder of the library with a trail beside it. The innermost part that fails is the one that is named. */
@OptIn(ExperimentalSerializationApi::class)
private class Located<T>(
    private val type: DeserializationStrategy<T>,
    private val path: String,
    private val source: JsonElement?,
) : DeserializationStrategy<T> {
    override val descriptor: SerialDescriptor get() = type.descriptor

    override fun deserialize(decoder: Decoder): T =
        try {
            type.deserialize(Trail(decoder, path, source))
        } catch (error: Refused) {
            throw error
        } catch (error: IllegalArgumentException) {
            throw refused(error)
        } catch (error: IllegalStateException) {
            throw refused(error)
        }

    private fun refused(error: Exception): Refused {
        val reason = error.message?.lineSequence()?.firstOrNull { it.isNotBlank() }
        return Refused(path, reason ?: "This row breaks a rule of its type", error)
    }
}

@OptIn(SealedSerializationApi::class, ExperimentalSerializationApi::class)
private class Trail(
    private val inner: Decoder,
    private val path: String,
    private val source: JsonElement?,
) : Decoder by inner {
    override fun beginStructure(descriptor: SerialDescriptor): CompositeDecoder =
        Steps(inner.beginStructure(descriptor), path, source)

    // An answer is chosen by its name inside, which only the decoder of the library can read.
    override fun <T> decodeSerializableValue(deserializer: DeserializationStrategy<T>): T =
        if (deserializer.descriptor.kind is PolymorphicKind) {
            inner.decodeSerializableValue(deserializer)
        } else {
            deserializer.deserialize(this)
        }
}

@OptIn(SealedSerializationApi::class, ExperimentalSerializationApi::class)
private class Steps(
    private val inner: CompositeDecoder,
    private val path: String,
    private val source: JsonElement?,
) : CompositeDecoder by inner {
    override fun <T> decodeSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T>,
        previousValue: T?,
    ): T = inner.decodeSerializableElement(descriptor, index, deserializer.at(descriptor, index), previousValue)

    override fun <T : Any> decodeNullableSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T?>,
        previousValue: T?,
    ): T? =
        inner.decodeNullableSerializableElement(descriptor, index, deserializer.at(descriptor, index), previousValue)

    private fun <T> DeserializationStrategy<T>.at(
        parent: SerialDescriptor,
        index: Int,
    ): DeserializationStrategy<T> {
        if (descriptor.kind is PolymorphicKind) return this
        val (step, child) =
            when (parent.kind) {
                StructureKind.LIST -> {
                    "$path[$index]" to (source as? JsonArray)?.getOrNull(index)
                }

                StructureKind.MAP -> {
                    val entry = (source as? JsonObject)?.entries?.elementAtOrNull(index / KEY_AND_VALUE)
                    path.key(entry?.key.orEmpty()) to entry?.value
                }

                else -> {
                    val name = parent.getElementName(index)
                    path.key(name) to (source as? JsonObject)?.get(name)
                }
            }
        return Located(this, step, child)
    }

    private companion object {
        const val KEY_AND_VALUE = 2
    }
}
