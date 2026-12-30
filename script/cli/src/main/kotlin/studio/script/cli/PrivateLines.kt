package studio.script.cli

import kotlinx.serialization.json.JsonPrimitive
import org.tomlj.Toml
import org.tomlj.TomlArray
import org.tomlj.TomlTable
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

/** Read private material only on the release machine. Nothing is copied into the CLI distribution. */
internal fun privateLines(root: Path): Sequence<String> =
    sequence {
        for (directory in listOf("titles", "docs", "build/reports/titles")) {
            val folder = root.resolve(directory)
            if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) continue
            Files.walk(folder).use { paths ->
                for (path in paths.iterator()) {
                    if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) continue
                    yieldAll(readLines(folder.relativize(path), path, directory == "titles"))
                }
            }
        }
    }.flatMap(::literalForms)

private fun readLines(
    relative: Path,
    path: Path,
    title: Boolean,
): List<String> {
    val parts = relative.map { it.toString() }
    val name = parts.last()
    return when {
        parts.any { it.equals("builders", ignoreCase = true) } -> Files.readAllLines(path)
        privateDocument.matches(name) -> reportLines(path)
        !title || "seasons" !in parts -> emptyList()
        name.endsWith(".txt") || name.endsWith(".story") -> notes(path)
        name.endsWith(".bind.toml") -> bindings(path)
        else -> emptyList()
    }
}

/** Generated reports quote every cell. Directions and art descriptions are private, transcripts are public. */
private fun reportLines(path: Path): List<String> {
    val lines = Files.readAllLines(path)
    val name = path.fileName.toString()
    if (!name.endsWith(".csv", ignoreCase = true)) return lines
    val headers =
        lines
            .firstOrNull()
            ?.removeSurrounding("\"")
            ?.split("\",\"")
            .orEmpty()
    val fields = headers.indices.filter { headers[it] in setOf("description", "direction", "brief") }
    val rows = lines.drop(HEADER_LINES).joinToString("\n")
    val source = if (voiceReport.matches(name)) reportSource(lines, headers, rows) else lines
    if (source == null) {
        // A broken row loses column alignment. Keep raw lines and recover individually quoted cells.
        val cells = reportCell.findAll(rows) + isolatedCell.findAll(rows)
        return lines + cells.flatMap(::cellLines)
    }
    if (fields.isEmpty()) return lines
    return source +
        reportCell
            .findAll(rows)
            .filterIndexed { index, _ -> index % headers.size in fields }
            .flatMap(::cellLines)
}

// writeBriefCsv quotes every cell, doubles embedded quotes and preserves line breaks.
private val reportCell = Regex(""""((?:[^"]|"")*+)"""")

private val isolatedCell = Regex("""(?m)(?:^|,)${reportCell.pattern}(?=,|$)""")

private fun cellLines(cell: MatchResult) = cell.groupValues[CELL_CONTENT].replace("\"\"", "\"").lineSequence()

private val voiceReport = Regex("""(?i)voice[-_]brief(?:[-_].*)?\.csv""")
private val voiceColumns = setOf("asset", "episode", "speaker", "seconds", "transcript", "direction", "warning")
private const val START = 0

/** Exclude transcript text only after accounting for every cell of every quoted row. */
private fun reportSource(
    lines: List<String>,
    headers: List<String>,
    rows: String,
): List<String>? {
    if ("transcript" !in headers || "direction" !in headers) return null
    if (headers.distinct() != headers || headers.any { it !in voiceColumns }) return null
    if (lines.first() != headers.joinToString(",") { "\"$it\"" }) return null
    val cells = headers.joinToString(",") { reportCell.pattern }
    val row = Regex("""$cells(?:\n|\z)""")
    val transcript = headers.indexOf("transcript").inc()
    val source = StringBuilder(lines.first()).append('\n')
    var start = START
    while (start < rows.length) {
        val match = row.matchAt(rows, start) ?: return null
        val text = requireNotNull(match.groups[transcript]).range
        val end = match.range.last.inc()
        source.append(rows, start, text.first).append(rows, text.last.inc(), end)
        start = end
    }
    return source.toString().lines()
}

/** Match JSON-escaped text in the canonical, decoded pack as well as the source line. */
private fun literalForms(line: String): Sequence<String> {
    if (line.none { it < ' ' || it == '"' || it == '\\' }) return sequenceOf(line)
    val quoted = JsonPrimitive(line).toString().removeSurrounding("\"")
    val source = spaces.replace(line.trim(), " ")
    return if (source.codePoints().count() >= MIN_SOURCE) sequenceOf(line, quoted) else sequenceOf(line)
}

private fun notes(path: Path): List<String> =
    Lexer
        .lines(Files.readString(path))
        .filterIsInstance<RawLine.Note>()
        .map { it.text.removePrefix("ART:").trim() }

private fun bindings(path: Path): List<String> {
    val document = Toml.parse(Files.readString(path))
    require(!document.hasErrors())
    return buildList { collectLabels(document, this) }
}

/** A public accessibility description is player text. An author's region label is not. */
private fun collectLabels(
    source: Any,
    output: MutableList<String>,
) {
    when (source) {
        is TomlArray -> {
            source.toList().forEach { collectLabels(it, output) }
        }

        is TomlTable -> {
            for (key in source.keySet()) {
                val value = source.get(listOf(key)) ?: continue
                if (key == "regions" || key == "hotspots") {
                    readRegionLabels(value, output)
                }
                collectLabels(value, output)
            }
        }
    }
}

private val privateDocument =
    Regex(
        """(?i)(?:ledger-s\d+|days-s\d+-e\d+|(?:season[-_]map|(?:art|voice|model)[-_]brief)(?:[-_].*)?)\.(?:md|txt|csv|tsv|toml)""",
    )

private fun readRegionLabels(
    value: Any,
    output: MutableList<String>,
) {
    (value as? TomlArray)?.toList()?.filterIsInstance<TomlTable>()?.forEach { region ->
        region.getString("label")?.let(output::add)
        if (!region.contains("altLabel")) region.getString("id")?.let(output::add)
    }
}

private const val CELL_CONTENT = 1
private const val HEADER_LINES = 1
private const val MIN_SOURCE = 24
private val spaces = Regex("""[\p{javaWhitespace}\p{Z}]+""")
