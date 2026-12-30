package studio.script.compiler.book

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource

/** One file of a title's `book` folder. What is wrong is said once, at its line, with what to write instead. */
internal class BookPage(
    private val source: TomlSource,
    private val name: String,
    private val code: ProblemCode,
) {
    val problems = mutableListOf<Problem>()
    val top = BookRow(this, "", source.data)

    fun ref(path: String): SourceRef {
        var known = path
        while (known !in source.lines && '.' in known) known = known.substringBeforeLast('.')
        return SourceRef(name, source.line(known))
    }

    fun say(
        path: String,
        message: String,
    ): Nothing? = say(ref(path), message)

    fun say(
        ref: SourceRef,
        message: String,
    ): Nothing? {
        problems.add(Problem(code, Severity.ERROR, message, ref))
        return null
    }
}

/** One table of the file. A reader that finds nothing usable has already said why and gives null. */
internal class BookRow(
    private val page: BookPage,
    private val path: String,
    private val data: JsonObject,
) {
    val ref: SourceRef get() = page.ref(path)
    val keys: Set<String> get() = data.keys

    fun ref(key: String): SourceRef = page.ref(at(key))

    operator fun contains(key: String): Boolean = key in data

    fun say(
        key: String,
        message: String,
    ): Nothing? = page.say(at(key), message)

    /** Reports a word nobody reads, so that a slip of the pen is not a silent loss. */
    fun only(known: Set<String>): BookRow {
        for (key in data.keys - known) say(key, "\"$key\" means nothing here. Write one of ${known.joinToString()}")
        return this
    }

    /** What stands there, without a word about what is missing. Somebody else has told that. */
    fun glimpse(key: String): String? = data[key]?.text()

    fun text(
        key: String,
        example: String,
    ): String? = glimpse(key) ?: say(key, "Write $key = \"$example\"")

    /** A word that may be left out, but not left empty. */
    fun textOrNull(
        key: String,
        example: String,
    ): String? = if (key in data) text(key, example) else null

    /** Something that is so when the line is there, and not so without it. */
    fun flag(key: String): Boolean {
        if (key !in this) return false
        val yes = (data[key] as? JsonPrimitive)?.booleanOrNull == true
        if (!yes) say(key, "Write $key = true, or take the line away")
        return yes
    }

    fun minutes(
        key: String,
        least: Int,
        most: Int = Int.MAX_VALUE,
    ): Int? {
        val number = (data[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        val bounds = if (most == Int.MAX_VALUE) "$least or more" else "$least to $most"
        return number?.takeIf { it in least..most } ?: say(key, "Write whole minutes, $bounds: $key = $EXAMPLE")
    }

    fun rows(
        key: String,
        known: Set<String>,
    ): List<BookRow> {
        val raw = data[key] ?: return emptyList()
        val tables = (raw as? JsonArray)?.filterIsInstance<JsonObject>()
        if (tables == null || tables.size != raw.size) {
            say(key, "Write a list of tables for $key")
            return emptyList()
        }
        return tables.mapIndexed { index, table -> BookRow(page, at("$key[$index]"), table).only(known) }
    }

    /** A small dictionary of the writer's, such as the place of each tower. */
    fun words(key: String): BookRow? {
        val raw = data[key] ?: return null
        return if (raw is JsonObject) BookRow(page, at(key), raw) else say(key, "Write $key = { \"Name\" = \"name\" }")
    }

    private fun at(key: String) = if (path.isEmpty()) key else "$path.$key"

    private fun JsonElement.text(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content?.trim()

    private companion object {
        const val EXAMPLE = 7
    }
}
