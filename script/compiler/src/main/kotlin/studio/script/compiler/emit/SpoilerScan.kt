package studio.script.compiler.emit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.io.path.invariantSeparatorsPathString

/** Author-only text lives for one pass. Diagnostics contain just the pack name and author location. */
internal object SpoilerScan {
    private const val MIN_LENGTH = 24

    fun check(
        source: TitleSource,
        seasons: List<CheckedSeason>,
        files: Map<String, ByteArray>,
        release: Boolean,
        authorRules: Path? = null,
    ): List<Problem> {
        val blocked = mutableMapOf<String, SourceRef>()

        fun remember(
            text: String,
            ref: SourceRef,
        ) {
            val key = Fold.normalize(text)
            if (key.length >= MIN_LENGTH) blocked.putIfAbsent(key, ref)
        }
        val branches = mutableMapOf<String, SourceRef>()
        val prompts = mutableSetOf<String>()
        return try {
            for (season in seasons) {
                for (episode in season.tree.episodes) {
                    val items = episode.ast?.items.orEmpty()
                    collect(items, release, ::remember)
                    items.filterIsInstance<Item.Choice>().mapTo(prompts) { it.prompt }
                    for (branch in items.filterIsInstance<Item.BranchOpen>()) {
                        val key = Fold.normalize(branch.description)
                        if (key.length >= MIN_LENGTH) branches.putIfAbsent(key, branch.ref)
                    }
                }
            }
            builderLines(source.titleDir, source.titleDir.resolve("builders"), ::remember)
            val inputs = listOfNotNull(source.titleDir, source.titleDir.resolve("builders"), authorRules)
            inputs.filter { Files.isDirectory(it, NOFOLLOW_LINKS) }.forEach { ruleLines(it, ::remember) }
            files.flatMap { (name, bytes) -> scan(name, bytes, blocked, branches, prompts) }.distinct()
        } catch (_: IOException) {
            listOf(error("Cannot complete private source scan"))
        }
    }

    private fun collect(
        items: List<Item>,
        release: Boolean,
        remember: (String, SourceRef) -> Unit,
    ) {
        for (item in items) {
            when (item) {
                is Item.Note -> if (!item.isArt || release) remember(item.text.removePrefix("ART:").trim(), item.ref)
                else -> Unit
            }
        }
    }

    private fun builderLines(
        root: Path,
        dir: Path,
        remember: (String, SourceRef) -> Unit,
    ) {
        if (!Files.isDirectory(dir, NOFOLLOW_LINKS)) return
        Files.newDirectoryStream(dir).use { entries ->
            for (path in entries.sorted()) {
                if (Files.isDirectory(path, NOFOLLOW_LINKS)) builderLines(root, path, remember)
                if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) continue
                val file = root.relativize(path).invariantSeparatorsPathString
                Files.newBufferedReader(path).useLines { lines ->
                    lines.forEachIndexed { i, text -> remember(text, SourceRef(file, i.inc())) }
                }
            }
        }
    }

    private fun ruleLines(
        dir: Path,
        remember: (String, SourceRef) -> Unit,
    ) {
        for (type in listOf("clues", "guards")) {
            val file = "$type.toml"
            val path = dir.resolve(file)
            if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) continue
            val toml = TomlSource.read(path).getOrNull() ?: throw IOException("Invalid private rules")
            ruleRows(toml, type, remember)
        }
    }

    private fun ruleRows(
        toml: TomlSource,
        type: String,
        remember: (String, SourceRef) -> Unit,
    ) {
        val file = "$type.toml"
        val entries = toml.data[type] as? JsonArray ?: return
        entries.forEachIndexed { i, row ->
            val table = row as? JsonObject ?: return@forEachIndexed
            for ((name, value) in table) {
                if (type == "clues" && name != "label") continue
                val ref = SourceRef(file, toml.line("$type[$i].$name"))
                strings(value).forEach { remember(it, ref) }
                if (value is JsonArray) remember(strings(value).joinToString(" "), ref)
            }
        }
    }

    private fun scan(
        name: String,
        bytes: ByteArray,
        blocked: Map<String, SourceRef>,
        branches: Map<String, SourceRef>,
        prompts: Set<String>,
    ): List<Problem> {
        val tree =
            if (name == "title.pack") {
                TitlePack.decode(bytes).getOrNull()?.let { Json.encodeToJsonElement(TitlePack.serializer(), it) }
            } else {
                PackCodec.V1
                    .decode(bytes)
                    .getOrNull()
                    ?.let { Json.parseToJsonElement(it.encode().decodeToString()) }
            }
        if (tree == null) return listOf(error("Cannot verify $name"))
        val contents = Fold.normalize(strings(tree).joinToString(" "))
        // An author can reuse part of a choice prompt in a private branch label.
        // Exclude only the verbatim player prompt field, only for branch labels.
        val other = Fold.normalize(branchStrings(tree, prompts).joinToString(" "))
        val hits = blocked.filterKeys { it in contents }.values + branches.filterKeys { it in other }.values
        return hits.map { error("Private text detected in $name", it) }
    }

    private fun branchStrings(
        node: JsonElement,
        prompts: Set<String>,
    ): List<String> =
        when (node) {
            is JsonObject -> {
                node.entries.flatMap { (key, value) ->
                    if (key == "prompt" && value is JsonPrimitive && value.content in prompts) {
                        listOf(key)
                    } else {
                        listOf(key) + branchStrings(value, prompts)
                    }
                }
            }

            is JsonArray -> {
                node.flatMap { branchStrings(it, prompts) }
            }

            is JsonPrimitive -> {
                strings(node)
            }
        }

    private fun strings(node: JsonElement): List<String> =
        when (node) {
            is JsonArray -> node.flatMap(::strings)
            is JsonObject -> node.entries.flatMap { (key, value) -> listOf(key) + strings(value) }
            is JsonPrimitive -> if (node.isString) listOf(node.content) else emptyList()
        }

    private fun error(
        message: String,
        ref: SourceRef? = null,
    ) = Problem(ProblemCode.PACK_PRIVATE_TEXT, Severity.ERROR, message, ref)
}
