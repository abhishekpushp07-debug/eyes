package studio.script.model

import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Include defaults and order object keys and sets deterministically. Lists retain their authored order. */
public object CanonicalJson {
    private const val FIRST = 0
    private const val MAP_VALUE = 1
    private val format = Json { encodeDefaults = true }
    private val setName = SetSerializer(String.serializer()).descriptor.serialName

    public fun <T> encode(
        serializer: SerializationStrategy<T>,
        value: T,
    ): ByteArray {
        val tree = format.encodeToJsonElement(serializer, value)
        // Repeated fields share their escaped JSON spelling only within this document.
        val keys = mutableMapOf<String, String>()
        return buildString { write(tree, serializer.descriptor, keys) }.encodeToByteArray()
    }

    private fun StringBuilder.write(
        node: JsonElement,
        type: SerialDescriptor?,
        keys: MutableMap<String, String>,
    ) {
        when (node) {
            is JsonObject -> {
                append('{')
                node.keys.sorted().forEachIndexed { index, key ->
                    if (index != FIRST) append(',')
                    append(keys.getOrPut(key) { JsonPrimitive(key).toString() }).append(':')
                    write(node.getValue(key), type?.valueType(key), keys)
                }
                append('}')
            }

            is JsonArray -> {
                writeArray(node, type, keys)
            }

            is JsonPrimitive -> {
                // Avoid a temporary quoted string for text that needs no JSON escaping.
                if (node.isString && node.content.none { it < ' ' || it == '"' || it == '\\' }) {
                    append('"').append(node.content).append('"')
                } else {
                    append(literal(node))
                }
            }
        }
    }

    private fun SerialDescriptor.valueType(key: String): SerialDescriptor? =
        when (kind) {
            StructureKind.CLASS -> getElementIndex(key).takeIf { it >= FIRST }?.let(::getElementDescriptor)
            StructureKind.MAP -> getElementDescriptor(MAP_VALUE)
            else -> null
        }

    private fun StringBuilder.writeArray(
        node: JsonArray,
        type: SerialDescriptor?,
        keys: MutableMap<String, String>,
    ) {
        val itemType = type?.takeIf { it.kind == StructureKind.LIST }?.getElementDescriptor(FIRST)
        append('[')
        if (type?.serialName?.removeSuffix("?") == setName) {
            val values = node.map { item -> buildString { write(item, itemType, keys) } }
            values.sorted().joinTo(this, separator = ",")
        } else {
            node.forEachIndexed { index, item ->
                if (index != FIRST) append(',')
                write(item, itemType, keys)
            }
        }
        append(']')
    }

    private fun literal(value: JsonPrimitive): String {
        if (value.isString || value === JsonNull || value.booleanOrNull != null) return value.toString()
        val raw = value.content
        if ('.' !in raw && !raw.contains('e', ignoreCase = true)) return raw
        val decimal = raw.toBigDecimal().stripTrailingZeros()
        // Decimal conversion drops the sign of zero, which is significant to Kotlin data class equality.
        if (decimal.signum() == ZERO && raw.startsWith('-')) return "-0.0"
        return decimal.toPlainString()
    }

    private const val ZERO = 0
}
