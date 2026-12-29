package studio.script.compiler.bind

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.read.fits
import studio.script.model.ir.Target
import studio.script.model.nearestKey
import studio.script.model.story.StoryLine
import studio.script.model.story.WriterOnly

/** One table entry as the checks see it, with everything the writer wrote, and as the pack keeps it. */
internal class StoryEntry<T>(
    val value: T,
    val packed: JsonElement,
)

/** What words of the script stand for. A fault comes back with the line of the file that holds the words. */
internal interface ScriptWords {
    fun line(
        words: String,
        ref: SourceRef,
    ): Outcome<StoryLine>

    /** An answer, `message(anna, 14.05, "Where")` or any other head a question's options can name. */
    fun target(
        words: String,
        ref: SourceRef,
    ): Outcome<Target>
}

/**
 * Reads TOML against the type it is meant for and names every fault at its own line: a key nobody knows, a missing one, a
 * wrong value, a pin, flag, thread, person or app this title does not have, and words that match no line of the script.
 */
internal class StoryReader(
    private val names: StoryNames,
    private val words: ScriptWords,
    private val ref: (String) -> SourceRef,
) {
    val problems = mutableListOf<Problem>()

    fun <T> read(
        type: KSerializer<T>,
        source: JsonElement,
        path: String,
    ): StoryEntry<T>? {
        val before = problems.size
        val clean = element(path, source, type.descriptor)
        if (problems.size > before) return null
        return try {
            val value = format.decodeFromJsonElement(type, clean)
            StoryEntry(value, format.encodeToJsonElement(type, value).packed(type.descriptor))
        } catch (error: IllegalArgumentException) {
            reject(
                path,
                error.message
                    .orEmpty()
                    .lineSequence()
                    .first(),
            )
            null
        }
    }

    private fun element(
        path: String,
        value: JsonElement,
        type: SerialDescriptor,
    ): JsonElement =
        when {
            type.isInline -> element(path, value, type.getElementDescriptor(FIRST))
            value is JsonPrimitive -> scalar(path, value, type)
            value is JsonArray && type.kind == StructureKind.LIST -> list(path, value, type.getElementDescriptor(FIRST))
            value is JsonObject && type.kind in tables -> table(path, value, type)
            else -> value.also { reject(path, "Expected ${type.words()}") }
        }

    private fun table(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ): JsonObject = if (type.kind == StructureKind.MAP) entries(path, value, type) else fields(path, value, type)

    private fun list(
        path: String,
        value: JsonArray,
        type: SerialDescriptor,
    ): JsonArray {
        val ids = mutableSetOf<JsonElement>()
        return JsonArray(
            value.mapIndexed { index, child ->
                val id = (child as? JsonObject)?.get("id")
                if (id != null && !ids.add(id)) {
                    val message = "Two rows of ${path.substringAfterLast('.')} have the same id"
                    problems.add(invalid(ref("$path[$index]"), message, ProblemCode.BIND_DUPLICATE_KEY))
                }
                element("$path[$index]", child, type)
            },
        )
    }

    private fun entries(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ): JsonObject {
        value.keys.forEach { scalar(path.key(it), JsonPrimitive(it), type.getElementDescriptor(FIRST)) }
        val item = type.getElementDescriptor(MAP_VALUE)
        return JsonObject(value.mapValues { (name, child) -> element(path.key(name), child, item) })
    }

    private fun fields(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ): JsonObject {
        val known = type.elementNames.toList()
        for (key in value.keys - known.toSet()) {
            reject(path.key(key), "Unknown key '$key'. Did you mean '${nearestKey(key, known)}'?")
        }
        known.forEachIndexed { index, key ->
            if (type.isElementOptional(index)) return@forEachIndexed
            if (type.writerOnly(index)) reject(path, "'$key' never reaches the player, so its type needs a default")
            if (key !in value) reject(path, "Missing '$key'")
        }
        return JsonObject(
            value.filterKeys(known::contains).mapValues { (key, child) ->
                element(path.key(key), child, type.getElementDescriptor(type.getElementIndex(key)))
            },
        )
    }

    private fun scalar(
        path: String,
        value: JsonPrimitive,
        type: SerialDescriptor,
    ): JsonElement {
        val name = type.serialName.removeSuffix("?")
        val meant = if (value.isString) meaning(name, value.content, ref(path)) else null
        if (meant != null) {
            problems.addAll(meant.problemsOrEmpty())
            return meant.getOrNull() ?: value
        }
        val fault = if (value.fits(type)) names.unknown(name, value.content) else "Expected ${type.words()}"
        if (fault != null) reject(path, fault)
        return value
    }

    /** What a writer says in words of the story. Null for a type that he types as it is. */
    private fun meaning(
        type: String,
        text: String,
        ref: SourceRef,
    ): Outcome<JsonElement>? =
        when (type) {
            LINE -> words.line(text, ref).map { format.encodeToJsonElement(it) }
            TARGET -> words.target(text, ref).map { format.encodeToJsonElement<Target>(it) }
            INSTANT -> instant(text, ref).map { JsonPrimitive(it.epochMinute) }
            else -> null
        }

    private fun reject(
        path: String,
        message: String,
    ) {
        problems.add(invalid(ref(path), message))
    }

    private companion object {
        const val FIRST = 0
        const val MAP_VALUE = 1
        const val LINE = "studio.story.StoryLine"
        const val TARGET = "studio.script.model.ir.Target"
        const val INSTANT = "studio.kernel.StoryInstant"
        val tables = setOf(StructureKind.CLASS, StructureKind.MAP)

        // Defaults stay out, so a field added to a type later leaves the packs of older titles as they are.
        val format = Json { encodeDefaults = false }
    }
}

internal fun instant(
    text: String,
    ref: SourceRef,
): Outcome<StoryInstant> {
    val day = StoryDate.parse(text.substringBefore(',').trim())
    val time = StoryClock.parse(text.substringAfter(',', "").trim())
    val read = day.zip(time, ::StoryInstant)
    return if (read is Outcome.Ok) read else Outcome.Err(read.problemsOrEmpty().map { it.copy(ref = ref) })
}

private fun SerialDescriptor.writerOnly(index: Int): Boolean = getElementAnnotations(index).any { it is WriterOnly }

@OptIn(ExperimentalSerializationApi::class)
private fun JsonElement.packed(type: SerialDescriptor): JsonElement =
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

/** The path of a key as `TomlSource` numbers its lines. A file of the whole title starts with an empty one. */
internal fun String.key(name: String) = if (isEmpty()) name else "$this.$name"

/** What the writer should have typed. */
@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.words(): String =
    when (kind) {
        PrimitiveKind.INT, PrimitiveKind.LONG -> "a whole number"
        PrimitiveKind.DOUBLE -> "a number"
        PrimitiveKind.BOOLEAN -> "true or false"
        PolymorphicKind.SEALED -> "an answer, as in message(..)"
        SerialKind.ENUM -> "one of " + elementNames.joinToString()
        StructureKind.LIST -> "a list"
        StructureKind.CLASS, StructureKind.MAP -> "a table"
        else -> "text in quotes"
    }
