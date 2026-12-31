package studio.script.compiler.read

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.tomlj.Toml
import org.tomlj.TomlArray
import org.tomlj.TomlTable
import org.tomlj.TomlVersion
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.sem.plain
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

private const val FIRST_LINE = 1
private const val BOM = '\uFEFF'
private const val BOM_FOUND = "An invisible mark stands before the first line. Save the file as UTF-8 without it"

/** The quotes a word processor bends, as they are and as the reader of the file names them. */
private val BENT = "“”„‟‘’".flatMap { listOf("$it", "\\u%04x".format(it.code), "\\u%04X".format(it.code)) }
private const val STRAIGHT = "Only straight quotes count here, and a word processor bends them"

/** A typed value tree with one-based positions for fields and array items, e.g. seasons[0].id. */
internal interface TomlSource {
    val data: JsonObject
    val lines: Map<String, Int>
    val keys: Set<String> get() = data.keys

    fun line(key: String): Int = lines[key] ?: FIRST_LINE

    fun string(key: String): String? = (data[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    companion object {
        fun read(path: Path): Outcome<TomlSource> {
            val name = path.fileName.toString()
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                return Outcome.Err(listOf(failure("Missing regular file '$name'", SourceRef(name, FIRST_LINE))))
            }
            val text =
                try {
                    Files.readString(path)
                } catch (error: IOException) {
                    return Outcome.Err(
                        listOf(failure("Cannot read $name. ${error.message}", SourceRef(name, FIRST_LINE))),
                    )
                }
            return parse(name, text)
        }

        fun parse(
            name: String,
            text: String,
        ): Outcome<TomlSource> {
            if (text.startsWith(BOM)) {
                val mark = Problem(ProblemCode.PARSE_TEXT_BOM, Severity.ERROR, BOM_FOUND, SourceRef(name, FIRST_LINE))
                return Outcome.Err(listOf(mark))
            }
            val result = Toml.parse(text, TomlVersion.V1_0_0)
            if (result.hasErrors()) {
                val issues =
                    result.errors().map { error ->
                        val at = error.position()
                        val line = text.lines().getOrNull(at.line().dec()).orEmpty()
                        val bent = if (BENT.any(error.message.orEmpty()::contains)) ". $STRAIGHT" else ""
                        val told = copied(line) ?: (error.message.orEmpty() + bent)
                        failure(told, SourceRef(name, at.line(), at.column()))
                    }
                return Outcome.Err(issues)
            }
            return Outcome.Ok(ParsedToml(result))
        }

        /** Text from a word processor brings its own quotes and spaces, and the reader of the file calls them by number. */
        private fun copied(line: String): String? {
            val rest = line.replace(strings, "").substringBefore('#')
            return when {
                bent in rest -> "This line has bent quotes from a word processor. Type straight ones: \"\""
                rest != rest.plain() -> "This line has a copied space that only looks like one. Type it again"
                else -> null
            }
        }

        private val strings = Regex("\"[^\"]*\"|'[^']*'")
        private val bent = Regex("[“”„‟‘’‚‛]")

        private fun failure(
            message: String,
            ref: SourceRef,
        ): Problem = Problem(ProblemCode.PARSE_TOML, Severity.ERROR, message, ref)
    }
}

private class ParsedToml(
    root: TomlTable,
) : TomlSource {
    override val lines = mutableMapOf<String, Int>()
    override val data = table(root, "")

    private fun table(
        source: TomlTable,
        prefix: String,
    ): JsonObject =
        JsonObject(
            source.keySet().associateWith { key ->
                // Pass a single path component so quoted keys containing dots remain literal.
                val literal = listOf(key)
                val path = if (prefix.isEmpty()) key else "$prefix.$key"
                lines[path] = source.inputPositionOf(literal)?.line() ?: FIRST_LINE
                value(source.get(literal), path)
            },
        )

    private fun array(
        source: TomlArray,
        prefix: String,
    ): JsonArray =
        JsonArray(
            List(source.size()) { index ->
                val path = "$prefix[$index]"
                lines[path] = source.inputPositionOf(index)?.line() ?: FIRST_LINE
                value(source.get(index), path)
            },
        )

    private fun value(
        raw: Any?,
        path: String,
    ): JsonElement =
        when (raw) {
            is TomlTable -> table(raw, path)
            is TomlArray -> array(raw, path)
            is String -> JsonPrimitive(raw)
            is Boolean -> JsonPrimitive(raw)
            is Number -> JsonPrimitive(raw)
            else -> JsonNull // Dates and times have no implicit conversion to manifest strings.
        }
}
