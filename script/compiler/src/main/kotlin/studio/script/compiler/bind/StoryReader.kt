package studio.script.compiler.bind

import kotlinx.serialization.KSerializer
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
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.read.fits
import studio.script.model.nearestKey
import studio.script.model.story.StoryLine
import studio.script.model.story.WriterOnly

/** One table entry as the checks see it, with everything the writer wrote, and as the pack keeps it. */
internal class StoryEntry<T>(
    val value: T,
    val packed: JsonElement,
)

/**
 * Reads TOML against the type it is meant for and names every fault at its own line: a key nobody knows, a missing one, a
 * wrong value, a pin, flag, thread, person or app this title does not have, and words that match no line of the script.
 */
internal class StoryReader(
    private val names: StoryNames,
    private val ref: (String) -> SourceRef,
    private val line: (String, SourceRef) -> Outcome<StoryLine>,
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
            value is JsonObject && type.kind == StructureKind.CLASS -> fields(path, value, type)
            value is JsonObject && type.kind == StructureKind.MAP -> entries(path, value, type)
            value is JsonArray && type.kind == StructureKind.LIST -> list(path, value, type.getElementDescriptor(FIRST))
            value is JsonPrimitive -> scalar(path, value, type)
            else -> value.also { reject(path, "Expected ${type.words()}") }
        }

    private fun list(
        path: String,
        value: JsonArray,
        type: SerialDescriptor,
    ): JsonArray = JsonArray(value.mapIndexed { index, child -> element("$path[$index]", child, type) })

    private fun entries(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ): JsonObject {
        value.keys.forEach { scalar("$path.$it", JsonPrimitive(it), type.getElementDescriptor(FIRST)) }
        val item = type.getElementDescriptor(MAP_VALUE)
        return JsonObject(value.mapValues { (name, child) -> element("$path.$name", child, item) })
    }

    private fun fields(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ): JsonObject {
        val known = type.elementNames.toList()
        for (key in value.keys - known.toSet()) {
            reject("$path.$key", "Unknown key '$key'. Did you mean '${nearestKey(key, known)}'?")
        }
        known.forEachIndexed { index, key ->
            if (type.isElementOptional(index)) return@forEachIndexed
            if (type.writerOnly(index)) reject(path, "'$key' never reaches the player, so its type needs a default")
            if (key !in value) reject(path, "Missing '$key'")
        }
        return JsonObject(
            value.filterKeys(known::contains).mapValues { (key, child) ->
                element("$path.$key", child, type.getElementDescriptor(type.getElementIndex(key)))
            },
        )
    }

    private fun scalar(
        path: String,
        value: JsonPrimitive,
        type: SerialDescriptor,
    ): JsonPrimitive {
        val name = type.serialName.removeSuffix("?")
        if (value.isString && name == LINE) {
            return line(value.content, ref(path)).orReport { JsonPrimitive("${it.episode}:${it.pc}") } ?: value
        }
        if (value.isString && name == INSTANT) {
            return instant(value.content).orReport(path) { JsonPrimitive(it.epochMinute) } ?: value
        }
        val fault = if (value.fits(type)) names.unknown(name, value.content) else "Expected ${type.words()}"
        if (fault != null) reject(path, fault)
        return value
    }

    private fun <T, R> Outcome<T>.orReport(
        path: String? = null,
        read: (T) -> R,
    ): R? {
        problems.addAll(problemsOrEmpty().map { if (path == null) it else it.copy(ref = ref(path)) })
        return getOrNull()?.let(read)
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
        const val INSTANT = "studio.kernel.StoryInstant"

        // Defaults stay out, so a field added to a type later leaves the packs of older titles as they are.
        val format = Json { encodeDefaults = false }
    }
}

private fun instant(text: String): Outcome<StoryInstant> =
    StoryDate
        .parse(
            text.substringBefore(',').trim(),
        ).zip(StoryClock.parse(text.substringAfter(',', "").trim())) { day, time ->
            StoryInstant(day, time)
        }

private fun SerialDescriptor.writerOnly(index: Int): Boolean = getElementAnnotations(index).any { it is WriterOnly }

private fun JsonElement.packed(type: SerialDescriptor): JsonElement =
    when {
        type.isInline -> {
            packed(type.getElementDescriptor(type.elementsCount.dec()))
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

/** What the writer should have typed. */
private fun SerialDescriptor.words(): String =
    when (kind) {
        PrimitiveKind.INT, PrimitiveKind.LONG -> "a whole number"
        PrimitiveKind.DOUBLE -> "a number"
        PrimitiveKind.BOOLEAN -> "true or false"
        SerialKind.ENUM -> "one of " + elementNames.joinToString()
        StructureKind.LIST -> "a list"
        StructureKind.CLASS, StructureKind.MAP -> "a table"
        else -> "text in quotes"
    }
