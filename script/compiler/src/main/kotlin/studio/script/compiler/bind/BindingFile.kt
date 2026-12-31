package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.RealtimeSpan
import studio.script.model.nearestKey
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

public class BindingBlock internal constructor(
    internal val data: JsonObject,
    public val ref: SourceRef,
    private val line: (String) -> Int = { ref.line },
) {
    public operator fun get(key: String): String? = (data[key] as? JsonPrimitive)?.content

    /** The line of one key, for whoever has to mend it. */
    internal fun at(key: String): SourceRef = ref.copy(line = line(key))

    public fun strings(key: String): List<String> =
        (data[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }

    public fun children(key: String): List<BindingBlock> =
        (data[key] as? JsonArray).orEmpty().withIndex().mapNotNull { (index, child) ->
            val at = "$key[$index]"
            (child as? JsonObject)?.let { BindingBlock(it, ref.copy(line = line(at))) { inner -> line("$at.$inner") } }
        }
}

public class BindingFile private constructor(
    private val entries: Map<String, List<BindingBlock>>,
    public val questions: List<String>,
    internal val story: StoryToml?,
) {
    public fun blocks(kind: String): List<BindingBlock> = entries[kind].orEmpty()

    public companion object {
        public val keys: Map<String, Set<String>> get() = bindingKeys

        /** Of an episode without a file. */
        internal val none: BindingFile = BindingFile(emptyMap(), emptyList(), null)

        public fun read(path: Path): Outcome<BindingFile> = read(path, StoryTables.all)

        internal fun read(
            path: Path,
            tables: StoryTables,
        ): Outcome<BindingFile> = read(path, tables, false)

        /** A file as an editor holds it. */
        internal fun parse(
            name: String,
            text: String,
        ): Outcome<BindingFile> = TomlSource.parse(name, text).flatMap { of(name, it, StoryTables.all, false) }

        /** The standalone page reader accepts files that contain unrelated tables. */
        internal fun infoBlocks(path: Path): Outcome<List<BindingBlock>> =
            read(path, StoryTables.all, true).map { it.blocks("info") }

        private fun read(
            path: Path,
            story: StoryTables,
            infoOnly: Boolean,
        ): Outcome<BindingFile> =
            TomlSource.read(path).flatMap { source ->
                of(
                    path.fileName.toString(),
                    source,
                    story,
                    infoOnly,
                ).map { BindingFile(it.entries, header(path), it.story) }
            }

        private fun of(
            name: String,
            source: TomlSource,
            story: StoryTables,
            infoOnly: Boolean,
        ): Outcome<BindingFile> {
            val problems = mutableListOf<Problem>()
            val tables = if (infoOnly) source.data.filterKeys { it == "info" } else source.data
            val typed = story.keys
            val entries =
                tables.mapValues { (kind, value) ->
                    val ref = SourceRef(name, source.line(kind))
                    val fault = if (kind in typed) null else blockFault(kind, value, typed)
                    fault?.let { problems.add(invalid(ref, it)) }
                    (value as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapIndexed { i, data ->
                        val at = "$kind[$i]"
                        val block = BindingBlock(data, SourceRef(name, source.line(at))) { source.line("$at.$it") }
                        if (kind !in typed && kind in keys) validate(kind, block, problems)
                        block
                    }
                }
            val file = BindingFile(entries, emptyList(), StoryToml(name, source, story))
            return if (problems.isEmpty()) Outcome.Ok(file) else Outcome.Err(problems)
        }

        /** Null for `[[choice]]` and every other block that is known here and stands in two brackets. */
        private fun blockFault(
            kind: String,
            value: JsonElement,
            typed: Set<String>,
        ): String? {
            val known = keys.keys.filter { '.' !in it } + typed
            return when {
                kind !in keys -> "No block here is called '$kind'. Did you mean [[${nearestKey(kind, known)}]]?"

                value !is JsonArray ||
                    value.any {
                        it !is JsonObject
                    }
                -> "Write [[$kind]] with two brackets, one for each"

                else -> null
            }
        }

        /** In TOML a line belongs to the last table above it, so a hint below the first option is lost on that option. */
        private fun rightPlace(
            kind: String,
            key: String,
        ): String {
            val above = kind.substringBeforeLast('.', "")
            val inner = keys.keys.find { it.substringBeforeLast('.', "") == kind && key in keys.getValue(it) }
            return when {
                key in keys[above].orEmpty() -> "It belongs to its [[$above]], above the first [[$kind]]"
                inner != null -> "It belongs below a [[$inner]]"
                else -> "Did you mean '${nearestKey(key, keys[kind].orEmpty())}'?"
            }
        }

        private fun validate(
            kind: String,
            block: BindingBlock,
            problems: MutableList<Problem>,
        ) {
            if (kind == "choice" && rules.count(block.data::containsKey) > ONE_RULE) {
                problems.add(invalid(block.ref, "Choose just one list rule per question"))
            }
            for (key in block.data.keys) {
                val child = "$kind.$key"
                if (key !in keys[kind].orEmpty()) {
                    problems.add(invalid(block.at(key), "Unknown key $child. ${rightPlace(kind, key)}"))
                    continue
                }
                if (child in keys) {
                    val raw = block.data[key]
                    if (raw !is JsonArray ||
                        raw.any { it !is JsonObject }
                    ) {
                        problems.add(invalid(block.ref, "Expected tables for $child"))
                    }
                    block.children(key).forEach { validate(child, it, problems) }
                } else if (!clockValue(key, block.data.getValue(key)) { validValue(key, it) }) {
                    val message = "This cannot be read. $child is written like ${example(key)}"
                    problems.add(invalid(block.at(key), message))
                }
            }
        }

        private val rules = listOf("missLimit", "optionPolicy", "optionDelayMs")
        private const val ONE_RULE = 1

        private fun header(path: Path): List<String> =
            try {
                Files.newBufferedReader(path).useLines { lines ->
                    lines
                        .map { it.trim() }
                        .takeWhile { it.isEmpty() || it.startsWith("#") }
                        .map { it.removePrefix("#").trim() }
                        .filter { it.isNotBlank() }
                        .toList()
                }
            } catch (_: IOException) {
                emptyList()
            }
    }
}

internal fun invalid(
    ref: SourceRef,
    message: String,
    code: ProblemCode = ProblemCode.BIND_INVALID,
): Problem = Problem(code, Severity.ERROR, message, ref)
