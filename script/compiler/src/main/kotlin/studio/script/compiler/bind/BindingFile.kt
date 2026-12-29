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
        private const val INITIAL_REVEAL = 0L

        public val keys: Map<String, Set<String>> =
            mapOf(
                "choice" to
                    setOf(
                        "at",
                        "nth",
                        "present",
                        "resolve",
                        "route",
                        "weight",
                        "hints",
                        "until",
                        "tool",
                        "missLimit",
                        "missLine",
                        "missCost",
                        "optionPolicy",
                        "optionDelayMs",
                        "deadline",
                        "seconds",
                        "option",
                        "thread",
                        "draft",
                        "compare",
                        "artifact",
                        "form",
                        "earlier",
                        "later",
                        "tapOn",
                        "reference",
                        "kinds",
                        "claim",
                    ),
                "choice.claim" to setOf("id", "from"),
                "choice.option" to setOf("at", "say", "targets", "onTimeout", "glyph"),
                "model" to
                    setOf(
                        "pin",
                        "asset",
                        "alt",
                        "rig",
                        "yaw",
                        "pitch",
                        "distance",
                        "nearest",
                        "farthest",
                        "bottom",
                        "top",
                        "idleTurn",
                        "hotspots",
                        "stills",
                    ),
                "model.hotspots" to setOf("node", "region", "radiusMm", "altLabel"),
                "model.stills" to setOf("asset", "alt", "regions"),
                "model.stills.regions" to setOf("id", "shape", "coords", "altLabel"),
                "pin" to setOf("id", "grant", "source", "card", "model", "alt"),
                "art" to setOf("at", "assets", "depth", "aspect", "alt", "taken", "sent", "device", "regions"),
                "art.regions" to setOf("id", "shape", "coords", "altLabel"),
                "stage" to
                    setOf("at", "hold", "pause", "typing", "cue", "tension", "ambient", "lockKeeps", "forwardedCount") +
                    RealtimeSpan.FIELD,
                "doc" to setOf("id", "template", "pages", "pin"),
                "info" to
                    setOf(
                        "thread",
                        "created",
                        "pinned",
                        "members",
                        "pin",
                        "text",
                        "createdBy",
                        "createdOn",
                        "description",
                        "visibleFrom",
                        "pinnedEntries",
                        "pastMembers",
                    ),
                "info.members" to setOf("row", "name", "added", "removed"),
                "info.pinnedEntries" to setOf("row", "text", "pin"),
                "info.pastMembers" to setOf("row", "member", "added", "removed"),
                "log" to setOf("id", "rows", "columns"),
                "log.rows" to setOf("time", "text", "cells"),
                "page" to setOf("index", "bank"),
            )

        public fun read(path: Path): Outcome<BindingFile> = read(path, false)

        /** The standalone page reader accepts files that contain unrelated tables. */
        internal fun infoBlocks(path: Path): Outcome<List<BindingBlock>> = read(path, true).map { it.blocks("info") }

        private fun read(
            path: Path,
            infoOnly: Boolean,
        ): Outcome<BindingFile> =
            TomlSource.read(path).flatMap { source ->
                val name = path.fileName.toString()
                val problems = mutableListOf<Problem>()
                val tables = if (infoOnly) source.data.filterKeys { it == "info" } else source.data
                val entries =
                    tables.mapValues { (kind, value) ->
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
            if (kind == "choice" && rules.count(block.data::containsKey) > ONE_RULE) {
                problems.add(invalid(block.ref, "Choose just one list rule per question"))
            }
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
                } else if (!clockValue(key, block.data.getValue(key)) { validValue(key, it) }) {
                    problems.add(invalid(block.ref, "Check the TOML value type for $child"))
                }
            }
        }

        private fun validValue(
            key: String,
            raw: JsonElement,
        ): Boolean =
            when (key) {
                "visibleFrom" -> {
                    revealIndex(raw)
                }

                "description" -> {
                    raw is JsonPrimitive && raw.isString
                }

                "onTimeout", "lockKeeps", "idleTurn" -> {
                    boolean(raw)
                }

                "coords" -> {
                    raw is JsonArray && raw.all(::number)
                }

                "hints", "targets", "assets", "pages", "pinned", "bank", "compare", "kinds", "columns", "cells" -> {
                    raw is JsonArray &&
                        raw.all(::text)
                }

                else -> {
                    scalar(key, raw)
                }
            }

        private fun scalar(
            key: String,
            raw: JsonElement,
        ): Boolean =
            when (key) {
                "say" -> {
                    text(raw) || boolean(raw)
                }

                "yaw", "pitch", "distance", "nearest", "farthest", "bottom", "top", "radiusMm",
                "hold", "pause", "tension",
                -> {
                    number(raw)
                }

                "typing" -> {
                    number(raw) || raw == JsonPrimitive("none")
                }

                "missCost", "optionPolicy", "optionDelayMs" -> {
                    choiceRule(key, raw)
                }

                "missLimit", "deadline", "seconds", "nth", "forwardedCount" -> {
                    positiveInteger(raw)
                }

                "index" -> {
                    integer(raw)
                }

                else -> {
                    text(raw)
                }
            }

        private fun choiceRule(
            key: String,
            raw: JsonElement,
        ): Boolean =
            when (key) {
                "optionPolicy" -> raw == JsonPrimitive("always") || raw == JsonPrimitive("never")
                "missCost" -> number(raw) && (raw as JsonPrimitive).intOrNull?.let { it >= ZERO } == true
                else -> positiveInteger(raw)
            }

        private fun revealIndex(raw: JsonElement): Boolean =
            raw is JsonPrimitive && !raw.isString && raw.longOrNull?.let { it >= INITIAL_REVEAL } == true

        private val rules = listOf("missLimit", "optionPolicy", "optionDelayMs")
        private const val ONE_RULE = 1
        private const val ZERO = 0

        private fun integer(raw: JsonElement) = number(raw) && (raw as JsonPrimitive).intOrNull != null

        private fun positiveInteger(raw: JsonElement) = number(raw) && ((raw as JsonPrimitive).intOrNull ?: ZERO) > ZERO

        private fun text(value: JsonElement) = value is JsonPrimitive && value.isString && value.content.isNotBlank()

        private fun number(value: JsonElement) =
            value is JsonPrimitive && !value.isString && value.doubleOrNull?.isFinite() == true

        private fun boolean(value: JsonElement) =
            value is JsonPrimitive && !value.isString && value.booleanOrNull != null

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
