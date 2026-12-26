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
    ): ByteArray = encode(serializer, value, DEFAULT_CAPACITY)

    internal fun <T> encode(
        serializer: SerializationStrategy<T>,
        value: T,
        capacity: Int,
    ): ByteArray {
        val tree = format.encodeToJsonElement(serializer, value)
        return buildString(capacity) { write(tree, serializer.descriptor, Fields()) }.encodeToByteArray()
    }

    // Cache one field order per object size within this document. Equal sizes alone do not imply equal keys.
    private class Fields {
        val quoted = mutableMapOf<String, String>()
        private val orders = mutableMapOf<Int, Array<String>>()

        fun sorted(node: JsonObject): Array<String> {
            val previous = orders[node.size]
            if (previous != null && previous.all { it in node }) return previous
            val keys = node.keys.toTypedArray()
            keys.sort()
            orders[node.size] = keys
            return keys
        }
    }

    private fun StringBuilder.write(
        node: JsonElement,
        type: SerialDescriptor?,
        fields: Fields,
    ) {
        when (node) {
            is JsonObject -> {
                append('{')
                fields.sorted(node).forEachIndexed { index, key ->
                    if (index != FIRST) append(',')
                    append(fields.quoted.getOrPut(key) { JsonPrimitive(key).toString() }).append(':')
                    write(node.getValue(key), type?.valueType(key), fields)
                }
                append('}')
            }

            is JsonArray -> {
                writeArray(node, type, fields)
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
        fields: Fields,
    ) {
        val itemType = type?.takeIf { it.kind == StructureKind.LIST }?.getElementDescriptor(FIRST)
        append('[')
        if (type?.serialName?.removeSuffix("?") == setName) {
            val values = node.map { item -> buildString { write(item, itemType, fields) } }
            values.sorted().joinTo(this, separator = ",")
        } else {
            node.forEachIndexed { index, item ->
                if (index != FIRST) append(',')
                write(item, itemType, fields)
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

    private const val DEFAULT_CAPACITY = 16
    private const val ZERO = 0
}
