package studio.script.compiler.report

import studio.kernel.EmojiTable
import studio.kernel.Graphemes
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TextInspection
import studio.script.compiler.read.TextRules
import java.nio.file.Files
import java.nio.file.Path
import java.util.regex.Pattern

public data class EmojiUse(
    val glyph: String,
    val version: Int,
    val count: Int,
    val first: SourceRef,
)

/** One row per visible emoji, including multi-code-point flags, modifiers and joined sequences. */
public object EmojiAudit {
    private const val SUPPORTED = 12
    private const val START = 0
    private const val ONE = 1
    private const val FIRST_SYMBOL = 0xA9
    private val clusters = Pattern.compile("""\X""")

    /** [reportRoot] is the shared build/reports/titles folder. The manifest supplies the validated title id. */
    public fun write(
        titleDir: Path,
        reportRoot: Path,
    ): Outcome<List<EmojiUse>> =
        ManifestReader.readManifest(titleDir).flatMap { manifest ->
            val uses = linkedMapOf<String, EmojiUse>()
            val problems = TextRules.scan(titleDir) { ref, line -> collect(line, ref, uses) }
            if (problems.any { it.severity == Severity.ERROR }) {
                Outcome.Err(problems)
            } else {
                val rows = uses.values.sortedBy { it.glyph }
                val warnings = rows.filter { it.version > SUPPORTED }.map(::warning)
                val directory = Files.createDirectories(reportRoot.resolve(manifest.id.value))
                Files.writeString(directory.resolve("emoji.md"), render(rows))
                Outcome.Ok(rows, problems + warnings)
            }
        }

    /** Run the same byte and emoji checks on one draft without writing a report. */
    public fun inspectScript(
        file: String,
        bytes: ByteArray,
        visit: (SourceRef, String) -> Unit,
    ): List<Problem> {
        val uses = linkedMapOf<String, EmojiUse>()
        val inspection =
            TextInspection(file) { ref, line ->
                visit(ref, line)
                collect(line, ref, uses)
            }
        return inspection.inspect(bytes) + uses.values.filter { it.version > SUPPORTED }.map(::warning)
    }

    private fun collect(
        line: String,
        ref: SourceRef,
        uses: MutableMap<String, EmojiUse>,
    ) {
        if (line.trimStart().startsWith("# ")) return
        val matcher = clusters.matcher(line)
        while (matcher.find()) {
            val head = line.codePointAt(matcher.start())
            if (!isEmojiCandidate(head, matcher.end() - matcher.start())) continue
            val glyph = matcher.group()
            if (!Graphemes.isEmojiOnly(glyph)) continue
            val old = uses[glyph]
            uses[glyph] = old?.copy(count = old.count.inc()) ?: EmojiUse(glyph, version(glyph), ONE, ref)
        }
    }

    private fun isEmojiCandidate(
        head: Int,
        length: Int,
    ): Boolean = (head >= FIRST_SYMBOL || length > ONE) && EmojiTable.unicodeVersion(head) != null

    private fun version(glyph: String): Int =
        glyph
            .codePoints()
            .map { EmojiTable.unicodeVersion(it) ?: START }
            .max()
            .orElse(START)

    private fun warning(use: EmojiUse): Problem =
        Problem(
            ProblemCode.SEMANTIC_EMOJI_VERSION,
            Severity.WARNING,
            "${use.glyph} needs Emoji ${use.version}. Supply a newer font or choose an earlier emoji.",
            use.first,
        )

    private fun render(rows: List<EmojiUse>): String =
        buildString {
            appendLine("# Emoji audit")
            appendLine()
            appendLine("${rows.size} distinct emoji, ${rows.sumOf { it.count }} occurrences.")
            appendLine()
            appendLine("The version is the newest Emoji major among each glyph’s code points.")
            appendLine("For versions above $SUPPORTED, supply a newer font or choose an earlier emoji.")
            appendLine()
            appendLine("| Emoji | Version | Count | Font review |")
            appendLine("| --- | ---: | ---: | --- |")
            for (row in rows) {
                val age = if (row.version == START) "0.x" else row.version.toString()
                val review = if (row.version > SUPPORTED) "Recommended" else "—"
                appendLine("| ${row.glyph} | $age | ${row.count} | $review |")
            }
        }
}
