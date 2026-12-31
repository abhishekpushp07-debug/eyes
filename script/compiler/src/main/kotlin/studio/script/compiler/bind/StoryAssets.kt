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

/** Something a binding file or a file of the title names in the story table [table], and the line that names it. */
internal data class NamedAsset(
    val id: String,
    val kind: String,
    val ref: SourceRef,
    val table: String,
    private val use: Use = Use(),
) {
    /** Whether an answer names it. A clip in an answer may also be a recording, since both have frames. */
    val answer: Boolean get() = use.answer

    /** What is to be seen on it, for whoever hears the screen. */
    val alt: String? get() = use.alt

    data class Use(
        val answer: Boolean = false,
        val alt: String? = null,
    )
}

/** Every file of `assets/` that a binding file names in its tables and in the answers of its questions. */
internal fun StoryToml.assets(): List<NamedAsset> = named().files()

/** The same with the papers and things of `files.toml`. */
internal fun StoryToml.named(): List<NamedAsset> =
    tables.episode.flatMap { table ->
        table.written(source.data)?.let { (data, path) -> table.named(file, source, data, path) }.orEmpty()
    } +
        source.data.filterKeys { it !in tables.keys }.flatMap { (key, value) ->
            value.answers(key, false).map { (id, kind, at) ->
                NamedAsset(id, kind, SourceRef(file, source.line(at)), key, NamedAsset.Use(answer = true))
            }
        }

internal fun WriterTable<*>.assets(
    file: String,
    source: TomlSource,
): List<NamedAsset> = named(file, source).files()

internal fun WriterTable<*>.named(
    file: String,
    source: TomlSource,
    data: JsonElement = source.data,
    path: String = "",
): List<NamedAsset> =
    AssetWalk { id, kind, at, answer ->
        NamedAsset(id, kind, SourceRef(file, source.line(at)), table.name, NamedAsset.Use(answer))
    }.of(data, table.format.descriptor, path)

/** The sign of an open microphone is drawn by the phone itself. */
private fun List<NamedAsset>.files() = filter { it.kind != Shows.PAPER && it.id != StatusIndicator.microphone.value }

/** The clips and files in one written answer, `sequence(moment(gate, 310), file(receipt))` for one. Spoken words stay out. */
private fun String.answer(): List<Pair<String, String>> =
    ANSWER
        .findAll(replace(SPOKEN, ""))
        .map { it.groupValues }
        .map { (_, head, id) ->
            id to if (head == "detail") Shows.PAPER else CLIP
        }.toList()

private const val CLIP = "clip"
private val SPOKEN = Regex("\"[^\"]*\"")
private val ANSWER = Regex("""\b(moment|stretch|thing|detail)\(\s*(?:clip\(\s*)?([\w-]+)""")

/** The keys of the older blocks under which an answer stands. "Which thing(s) did he move?" is a hint and names no file. */
private val ANSWERING = setOf("targets", "source")

private fun JsonElement.answers(
    path: String,
    answering: Boolean,
): List<Triple<String, String, String>> =
    when (this) {
        is JsonPrimitive -> {
            if (answering) {
                content.answer().map { (id, kind) ->
                    Triple(id, kind, path)
                }
            } else {
                emptyList()
            }
        }

        is JsonArray -> {
            flatMapIndexed { index, child -> child.answers("$path[$index]", answering) }
        }

        is JsonObject -> {
            flatMap { (key, child) -> child.answers(path.key(key), key in ANSWERING) }
        }
    }

/** Follows what is written along its type. What does not fit the type is reported by [StoryReader] and passed over here. */
private class AssetWalk(
    private val named: (id: String, kind: String, path: String, answer: Boolean) -> NamedAsset,
) {
    fun of(
        value: JsonElement,
        type: SerialDescriptor,
        path: String,
        kind: String? = null,
    ): List<NamedAsset> =
        when {
            value is JsonPrimitive -> {
                word(value.content, type, path, kind)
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

    private fun word(
        text: String,
        type: SerialDescriptor,
        path: String,
        kind: String?,
    ): List<NamedAsset> {
        val answers = if (type.serialName == ANSWERS) text.answer() else emptyList()
        return listOfNotNull(kind?.let { named(text, it, path, false) }) +
            answers.map { (id, answered) -> named(id, answered, path, true) }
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
        const val ANSWERS = "studio.script.model.ir.Target"
    }
}

@OptIn(ExperimentalSerializationApi::class)
internal fun SerialDescriptor.shows(index: Int): String? =
    getElementAnnotations(index).filterIsInstance<Shows>().firstOrNull()?.kind
