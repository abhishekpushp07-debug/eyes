package studio.script.compiler.read

import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.TitleId
import studio.kernel.ValidationScope
import studio.script.model.nearestKey

/** Follow the same schema as the serializer, but collect every bad key and value before decoding. */
internal class ManifestSchema(
    private val file: String,
    private val source: TomlSource,
    private val problems: ValidationScope,
) {
    fun check(root: SerialDescriptor) {
        inspect("", source.data, root)
    }

    private fun inspect(
        path: String,
        value: JsonElement,
        type: SerialDescriptor,
    ) {
        when {
            type.kind == StructureKind.CLASS && value is JsonObject -> {
                fields(path, value, type)
            }

            type.kind == StructureKind.MAP && value is JsonObject -> {
                val item = type.getElementDescriptor(MAP_VALUE)
                value.forEach { (key, child) -> inspect("$path.$key", child, item) }
            }

            type.kind == StructureKind.LIST && value is JsonArray -> {
                val item = type.getElementDescriptor(LIST_VALUE)
                value.forEachIndexed { index, child -> inspect("$path[$index]", child, item) }
            }

            value is JsonPrimitive -> {
                scalar(path, value, type)
            }

            else -> {
                reject(path, type)
            }
        }
    }

    private fun reject(
        path: String,
        type: SerialDescriptor,
    ) {
        problems.check(false, ProblemCode.PARSE_VALUE_INVALID, ref(path)) {
            "Expected ${type.serialName} for $path"
        }
    }

    private fun fields(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ) {
        val names = type.elementNames.toList()
        val unknown = (value.keys - names.toSet()).associateWith { nearestKey(it, names) }
        for ((key, nearest) in unknown) {
            problems.warn(false, ProblemCode.PARSE_KEY_UNKNOWN, ref(field(path, key))) {
                "Unknown key '$key'. Did you mean '$nearest'?"
            }
        }
        names.forEachIndexed { index, key ->
            val child = value[key]
            if (child != null) {
                inspect(field(path, key), child, type.getElementDescriptor(index))
            } else if (!type.isElementOptional(index)) {
                val typo = unknown.entries.firstOrNull { it.value == key }?.key
                val location = if (typo == null) path else field(path, typo)
                problems.check(false, ProblemCode.PARSE_KEY_MISSING, ref(location)) {
                    "Missing required key '${field(path, key)}'"
                }
            }
        }
    }

    private fun matches(
        value: JsonPrimitive,
        type: SerialDescriptor,
    ): Boolean {
        if (value.isString) {
            return type.kind == PrimitiveKind.STRING ||
                (type.kind == SerialKind.ENUM && value.content in type.elementNames)
        }
        return when (type.kind) {
            PrimitiveKind.INT -> value.intOrNull != null
            PrimitiveKind.LONG -> value.longOrNull != null
            PrimitiveKind.DOUBLE -> value.doubleOrNull?.isFinite() == true
            PrimitiveKind.BOOLEAN -> value.booleanOrNull != null
            else -> false
        }
    }

    private fun scalar(
        path: String,
        value: JsonPrimitive,
        type: SerialDescriptor,
    ) {
        if (!matches(value, type)) return reject(path, type)
        // Every kernel ID used in these two manifests has the same lowercase slug contract.
        if (type.serialName.startsWith("studio.kernel.") && type.serialName.removeSuffix("?").endsWith("Id")) {
            val valid = TitleId.of(value.content).getOrNull() != null
            problems.check(valid, ProblemCode.ID_INVALID, ref(path)) { "Invalid identifier for $path" }
        }
    }

    private fun ref(path: String): SourceRef = SourceRef(file, source.line(path))

    private fun field(
        path: String,
        key: String,
    ): String = if (path.isEmpty()) key else "$path.$key"

    private companion object {
        const val MAP_VALUE = 1
        const val LIST_VALUE = 0
    }
}
