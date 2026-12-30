package studio.script.compiler.bind

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import studio.script.model.StatusIndicator
import studio.script.model.story.Shows

/** A file of `assets/` that the story table [table] names, and the line that names it. */
internal data class NamedAsset(
    val id: String,
    val kind: String,
    val ref: SourceRef,
    val table: String,
    val alt: String? = null,
)

/** Every file the tables of a binding file name. */
internal fun StoryToml.assets(): List<NamedAsset> =
    tables.episode.flatMap { table ->
        table.written(source.data)?.let { (data, path) -> table.assets(file, source, data, path) }.orEmpty()
    }

internal fun WriterTable<*>.assets(
    file: String,
    source: TomlSource,
    data: JsonElement = source.data,
    path: String = "",
): List<NamedAsset> =
    AssetWalk { id, kind, at -> NamedAsset(id, kind, SourceRef(file, source.line(at)), table.name) }
        .of(data, table.format.descriptor, path)
        .filter { it.kind != Shows.PAPER && it.id != StatusIndicator.microphone.value }

/** Follows what is written along its type. What does not fit the type is reported by [StoryReader] and passed over here. */
private class AssetWalk(
    private val named: (id: String, kind: String, path: String) -> NamedAsset,
) {
    fun of(
        value: JsonElement,
        type: SerialDescriptor,
        path: String,
        kind: String? = null,
    ): List<NamedAsset> =
        when {
            value is JsonPrimitive -> {
                listOfNotNull(kind?.let { named(value.content, it, path) })
            }

            value is JsonArray && type.kind == StructureKind.LIST -> {
                val item = type.getElementDescriptor(ITEM)
                value.flatMapIndexed { index, child -> of(child, item, "$path[$index]", kind) }
            }

            value is JsonObject && type.kind == StructureKind.MAP -> {
                val item = type.getElementDescriptor(MAP_VALUE)
                value.flatMap { (key, child) -> of(child, item, path.key(key), kind) }
            }

            value is JsonObject && type.kind == StructureKind.CLASS -> {
                fields(value, type, path)
            }

            else -> {
                emptyList()
            }
        }

    private fun fields(
        value: JsonObject,
        type: SerialDescriptor,
        path: String,
    ): List<NamedAsset> =
        value.flatMap { (key, child) ->
            val index = type.getElementIndex(key)
            if (index < ITEM) return@flatMap emptyList()
            of(child, type.getElementDescriptor(index), path.key(key), type.shows(index))
        }

    private companion object {
        const val ITEM = 0
        const val MAP_VALUE = 1
    }
}

@OptIn(ExperimentalSerializationApi::class)
internal fun SerialDescriptor.shows(index: Int): String? =
    getElementAnnotations(index).filterIsInstance<Shows>().firstOrNull()?.kind
