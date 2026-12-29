package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource

private const val FIRST = 1

/** A row is left out after its first fault, and the rows after it are still read. */
private class RowFault : RuntimeException(null, null, false, false)

/** The tables of one file in `book/`. Every complaint stands in [problems] with its line. */
internal class BookRows(
    private val source: TomlSource,
    private val file: String,
    kinds: Set<String>,
) {
    val problems = mutableListOf<Problem>()

    init {
        for (key in source.keys - kinds) complain(key, "This file has no [[$key]]", ProblemCode.PARSE_KEY_UNKNOWN)
    }

    /** A word that nobody reads would be a silent mistake of the writer, so each one is named. */
    fun <T : Any> rows(
        kind: String,
        words: Set<String>,
        read: BookRow.() -> T,
    ): List<T> {
        val raw = source.data[kind] ?: return emptyList()
        val tables = (raw as? JsonArray)?.takeIf { all -> all.all { it is JsonObject } }
        if (tables == null) complain(kind, "Write this as [[$kind]]", ProblemCode.PARSE_VALUE_INVALID)
        return tables.orEmpty().filterIsInstance<JsonObject>().mapIndexedNotNull { index, data ->
            val path = "$kind[$index]"
            for (word in data.keys - words) {
                complain("$path.$word", "[[$kind]] has no word '$word'", ProblemCode.PARSE_KEY_UNKNOWN)
            }
            try {
                BookRow(this, path, data).read()
            } catch (_: RowFault) {
                null
            }
        }
    }

    fun ref(path: String): SourceRef =
        SourceRef(file, source.line(if (path in source.lines) path else path.substringBeforeLast('.')))

    fun complain(
        path: String,
        message: String,
        code: ProblemCode,
    ) {
        problems.add(invalid(ref(path), message, code))
    }
}

/** One table of the file. A value that cannot be used ends the reading of its row. */
internal class BookRow(
    private val book: BookRows,
    private val path: String,
    private val data: JsonObject,
) {
    val ref: SourceRef get() = book.ref(path)

    operator fun contains(key: String): Boolean = key in data

    fun ref(key: String): SourceRef = book.ref("$path.$key")

    fun fault(
        key: String,
        message: String,
        code: ProblemCode = ProblemCode.PARSE_VALUE_INVALID,
    ): Nothing {
        book.complain("$path.$key", message, code)
        throw RowFault()
    }

    /** The value, or the end of this row with the problems that came instead of it. */
    fun <T : Any> take(outcome: Outcome<T>): T {
        book.problems.addAll(outcome.problemsOrEmpty())
        return outcome.getOrNull() ?: throw RowFault()
    }

    fun need(key: String): String {
        val raw = data[key] ?: fault(key, "Missing '$key'", ProblemCode.PARSE_KEY_MISSING)
        return raw.words() ?: fault(key, "Write '$key' as words between quotation marks")
    }

    /** One value or several of them, as the writer likes. */
    fun list(key: String): List<String> {
        val raw = data[key] as? JsonArray ?: return listOf(need(key))
        val all = raw.mapNotNull { it.words() }
        return all.takeIf { it.isNotEmpty() && it.size == raw.size }
            ?: fault(key, "Write '$key' as a list of words between quotation marks")
    }

    fun yes(key: String): Boolean {
        val raw = data[key] ?: return false
        return (raw as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
            ?: fault(key, "Write '$key' as true or false")
    }

    /** Counts and lines of a paper begin at one. */
    fun whole(key: String): Int {
        val raw = data[key] ?: fault(key, "Missing '$key'", ProblemCode.PARSE_KEY_MISSING)
        return raw.count() ?: fault(key, "Write '$key' as a whole number above zero")
    }

    fun wholes(key: String): Set<Int> {
        val raw = data[key] as? JsonArray ?: return if (key in data) setOf(whole(key)) else emptySet()
        return raw.mapTo(mutableSetOf()) { it.count() ?: fault(key, "Write '$key' as a list of whole numbers") }
    }

    private fun JsonElement.count(): Int? =
        (this as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it >= FIRST }

    private fun JsonElement.words(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content?.trim()
}
