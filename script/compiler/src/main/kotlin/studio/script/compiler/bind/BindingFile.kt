package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

public class BindingBlock internal constructor(
    internal val data: JsonObject,
    public val ref: SourceRef,
) {
    public operator fun get(key: String): String? = (data[key] as? JsonPrimitive)?.content

    public fun strings(key: String): List<String> =
        (data[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }

    public fun children(key: String): List<BindingBlock> =
        (data[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().map { BindingBlock(it, ref) }
}

public class BindingFile private constructor(
    private val entries: Map<String, List<BindingBlock>>,
    public val questions: List<String>,
) {
    public fun blocks(kind: String): List<BindingBlock> = entries[kind].orEmpty()

    public companion object {
        public val keys: Map<String, Set<String>> =
            mapOf(
                "choice" to
                    setOf(
                        "at",
                        "present",
                        "resolve",
                        "route",
                        "weight",
                        "hints",
                        "until",
                        "tool",
                        "option",
                        "thread",
                        "draft",
                    ),
                "choice.option" to setOf("at", "say", "targets"),
                "pin" to setOf("id", "grant", "source", "card", "model", "alt"),
                "art" to setOf("at", "assets", "depth", "aspect", "alt", "taken", "sent", "device", "regions"),
                "art.regions" to setOf("id", "shape", "coords", "altLabel"),
                "stage" to setOf("at", "hold", "pause", "typing", "cue", "tension", "ambient"),
                "doc" to setOf("id", "template", "pages", "pin"),
                "info" to setOf("thread", "created", "pinned", "members", "pin", "text"),
                "info.members" to setOf("name", "removed"),
                "log" to setOf("id", "rows"),
                "log.rows" to setOf("time", "text"),
                "page" to setOf("index", "bank"),
            )

        public fun read(path: Path): Outcome<BindingFile> =
            TomlSource.read(path).flatMap { source ->
                val name = path.fileName.toString()
                val problems = mutableListOf<Problem>()
                val entries =
                    source.data.mapValues { (kind, value) ->
                        val ref = SourceRef(name, source.line(kind))
                        if (kind !in keys || value !is JsonArray || value.any { it !is JsonObject }) {
                            problems.add(invalid(ref, "Expected a known array of binding blocks for $kind"))
                        }
                        (value as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapIndexed { i, data ->
                            val block = BindingBlock(data, SourceRef(name, source.line("$kind[$i]")))
                            validate(kind, block, problems)
                            block
                        }
                    }
                if (problems.isEmpty()) Outcome.Ok(BindingFile(entries, header(path))) else Outcome.Err(problems)
            }

        private fun validate(
            kind: String,
            block: BindingBlock,
            problems: MutableList<Problem>,
        ) {
            for (key in block.data.keys) {
                if (key !in keys[kind].orEmpty()) problems.add(invalid(block.ref, "Unknown key $kind.$key"))
                val child = "$kind.$key"
                if (child in keys) {
                    val raw = block.data[key]
                    if (raw !is JsonArray ||
                        raw.any { it !is JsonObject }
                    ) {
                        problems.add(invalid(block.ref, "Expected tables for $child"))
                    }
                    block.children(key).forEach { validate(child, it, problems) }
                }
            }
        }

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
