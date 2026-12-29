package studio.script.model.story

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Without the fields that are [WriterOnly], at every depth. */
@OptIn(ExperimentalSerializationApi::class)
internal fun JsonElement.packed(type: SerialDescriptor): JsonElement =
    when {
        type.isInline -> {
            packed(type.getElementDescriptor(type.elementsCount.dec()))
        }

        type.kind is PolymorphicKind -> {
            this
        }

        this is JsonArray -> {
            JsonArray(map { it.packed(type.getElementDescriptor(type.elementsCount.dec())) })
        }

        this is JsonObject && type.kind == StructureKind.MAP -> {
            JsonObject(mapValues { it.value.packed(type.getElementDescriptor(type.elementsCount.dec())) })
        }

        this is JsonObject -> {
            JsonObject(
                filterKeys { !type.writerOnly(type.getElementIndex(it)) }.mapValues { (key, child) ->
                    child.packed(type.getElementDescriptor(type.getElementIndex(key)))
                },
            )
        }

        else -> {
            this
        }
    }

@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.writerOnly(index: Int): Boolean = getElementAnnotations(index).any { it is WriterOnly }
