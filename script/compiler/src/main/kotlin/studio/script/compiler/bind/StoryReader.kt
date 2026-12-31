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
import studio.kernel.FlagExpr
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
import studio.script.model.story.Moment
import studio.script.model.story.StoryLine
import studio.script.model.story.WriterOnly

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

    /** Null when anything in it is wrong. */
    fun <T : Any> read(
        type: KSerializer<T>,
        source: JsonElement,
        path: String,
    ): T? {
        val before = problems.size
        val clean = element(path, source, type.descriptor)
        if (problems.size > before) return null
        val read = decodeAt(type, clean, path)
        read.fault?.let { (at, message) -> reject(at, message) }
        return read.value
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
            else -> value.also { reject(path, "Expected ${type.words()}${type.listed(path)}") }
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
        val word = type.getElementDescriptor(FIRST)
        val item = type.getElementDescriptor(MAP_VALUE)
        return JsonObject(
            value.entries.associate { (name, child) ->
                val key = scalar(path.key(name), name.asKey(word), word)
                (key as? JsonPrimitive)?.content.orEmpty() to element(path.key(name), child, item)
            },
        )
    }

    private fun fields(
        path: String,
        value: JsonObject,
        type: SerialDescriptor,
    ): JsonObject {
        val known = type.elementNames.toList()
        for (key in value.keys - known.toSet()) {
            val home = known.find { name -> type.getElementDescriptor(type.getElementIndex(name)).holds(key) }
            val way =
                if (home == null) {
                    "Did you mean '${nearestKey(key, known)}'?"
                } else {
                    "It belongs further down, under '[${path.key(home).replace(row, "")}]'."
                }
            reject(path.key(key), "Unknown key '$key'. $way")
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
        val fault =
            when {
                name == INSTANT -> StoryForms.MOMENT
                value.fits(type) -> StoryForms.fault(name, value.content) ?: names.unknown(name, value.content)
                type.kind == StructureKind.LIST -> "Expected ${type.words()}: [$value]"
                else -> "Expected ${type.words()}"
            }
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
            LINE -> words.line(text.trim(), ref).map { format.encodeToJsonElement(it) }
            TARGET -> words.target(text.trim(), ref).map { format.encodeToJsonElement<Target>(it) }
            MOMENT -> moment(text.trim(), ref)
            INSTANT -> instant(text, ref).map { JsonPrimitive(it.epochMinute) }
            else -> null
        }

    /** A line, or a condition behind the word `flag`. */
    private fun moment(
        text: String,
        ref: SourceRef,
    ): Outcome<JsonElement> {
        if (!text.startsWith(Moment.FLAG)) return words.line(text, ref).map { format.encodeToJsonElement(it) }
        val fault = names.unknown(FLAGS, text.removePrefix(Moment.FLAG))
        return if (fault == null) Outcome.Ok(JsonPrimitive(text)) else Outcome.Err(listOf(invalid(ref, fault)))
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
        const val MOMENT = "studio.story.Moment"
        const val FLAGS = "studio.kernel.FlagExpr"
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
    return if (read is Outcome.Ok) {
        read
    } else {
        Outcome.Err(
            read.problemsOrEmpty().map {
                it.copy(message = StoryForms.MOMENT, ref = ref)
            },
        )
    }
}

private fun SerialDescriptor.writerOnly(index: Int): Boolean = getElementAnnotations(index).any { it is WriterOnly }

/** TOML writes every key as text. A number among the keys of a map is one all the same. */
private fun String.asKey(type: SerialDescriptor): JsonPrimitive =
    if (type.kind == PrimitiveKind.INT || type.kind == PrimitiveKind.LONG) {
        toLongOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(this)
    } else {
        JsonPrimitive(this)
    }

/** The path of a key as `TomlSource` numbers its lines. A file of the whole title starts with an empty one. */
internal fun String.key(name: String) = if (isEmpty()) name else "$this.$name"

private val row = Regex("""\[\d+]""")

/** Whether a table of this form has such a key itself. */
@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.holds(key: String): Boolean = kind == StructureKind.CLASS && key in elementNames

/** Whoever has only one row forgets the second pair of brackets. */
@OptIn(ExperimentalSerializationApi::class)
private fun SerialDescriptor.listed(path: String): String =
    if (kind == StructureKind.LIST &&
        path.isNotEmpty()
    ) {
        ". Above each row of it stands '[[${path.replace(row, "")}]]'"
    } else {
        ""
    }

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
