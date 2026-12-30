package studio.script.compiler.read

import studio.kernel.Graphemes
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.nio.file.Path
import java.text.Normalizer
import java.util.regex.Pattern
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString

/** Validate original bytes. No repair, line-ending conversion or normalization is written to the title. */
public object TextRules {
    private val textTypes = setOf("story", "txt", "toml", "json", "jsonl", "md", "csv", "tsv", "srt", "vtt", "svg")

    public fun check(titleDir: Path): List<Problem> = scan(titleDir) { _, _ -> }

    /** Share decoding and line numbers with reports. A malformed line cannot hide later findings. */
    internal fun scan(
        titleDir: Path,
        visit: (SourceRef, String) -> Unit,
    ): List<Problem> =
        buildList {
            for (path in TitleWalker.files(titleDir)) {
                if (path.extension !in textTypes) continue
                val relative = titleDir.relativize(path).invariantSeparatorsPathString
                addAll(TextInspection(relative, visit).inspect(Files.readAllBytes(path)))
            }
        }
}

internal class TextInspection(
    private val file: String,
    private val visit: (SourceRef, String) -> Unit,
) {
    private val findings = mutableListOf<Problem>()
    private val decoder = Charsets.UTF_8.newDecoder()
    private val script = file.endsWith(".txt") || file.endsWith(".story")

    fun inspect(bytes: ByteArray): List<Problem> {
        var start = START
        var line = FIRST_LINE
        var warned = false
        for (index in bytes.indices) {
            if (bytes[index] != LF) continue
            val ref = SourceRef(file, line)
            val crlf = index > start && bytes[index.dec()] == CR
            if (crlf && !warned) {
                findings.add(Problem(ProblemCode.PARSE_TEXT_CRLF, Severity.WARNING, "Use LF line endings", ref))
                warned = true
            }
            inspectLine(ref, bytes, start, if (crlf) index.dec() else index)
            start = index.inc()
            line++
        }
        if (start < bytes.size) inspectLine(SourceRef(file, line), bytes, start, bytes.size)
        return findings
    }

    private fun inspectLine(
        ref: SourceRef,
        bytes: ByteArray,
        start: Int,
        end: Int,
    ) {
        val raw =
            try {
                decoder.decode(ByteBuffer.wrap(bytes, start, end - start)).toString()
            } catch (_: CharacterCodingException) {
                errorAt(ref, ProblemCode.PARSE_TEXT_UTF8, "Invalid UTF-8")
                return
            }
        val bom = ref.line == FIRST_LINE && raw.startsWith(BOM)
        if (bom) errorAt(ref, ProblemCode.PARSE_TEXT_BOM, "Remove the UTF-8 byte-order mark")
        val text = if (bom) raw.removePrefix(BOM) else raw
        checkText(ref, text)
        visit(ref, text)
    }

    private fun checkText(
        ref: SourceRef,
        text: String,
    ) {
        if (!Normalizer.isNormalized(text, Normalizer.Form.NFC)) {
            errorAt(ref, ProblemCode.PARSE_TEXT_NFC, "Use Unicode NFC")
        }
        if (script && '\t' in text) errorAt(ref, ProblemCode.PARSE_TEXT_TAB, "Use spaces in scripts")
        if (text.any { it.isISOControl() && !(script && it == '\t') }) {
            errorAt(ref, ProblemCode.PARSE_TEXT_CONTROL, "Remove the control character")
        }
        if (hasStrayFormat(text)) errorAt(ref, ProblemCode.PARSE_TEXT_ZERO_WIDTH, NOBODY_SEES)
        if (text.codePointCount(START, text.length) > MAX_LINE) {
            errorAt(ref, ProblemCode.PARSE_TEXT_LINE_LENGTH, "Line exceeds $MAX_LINE characters")
        }
    }

    private fun hasStrayFormat(text: String): Boolean {
        if (text.codePoints().noneMatch(::invisible)) return false
        val clusters = cluster.matcher(text)
        while (clusters.find()) {
            val grapheme = clusters.group()
            if (grapheme.codePoints().anyMatch(::invisible) && !Graphemes.isEmojiOnly(grapheme)) return true
        }
        return false
    }

    private fun invisible(point: Int): Boolean =
        Character.getType(point).toByte() == Character.FORMAT || point in FIRST_SELECTOR..LAST_SELECTOR

    private fun errorAt(
        ref: SourceRef,
        code: ProblemCode,
        message: String,
    ) {
        findings.add(Problem(code, Severity.ERROR, message, ref))
    }

    private companion object {
        const val NOBODY_SEES = "Copied text brought a sign here that nobody sees. Type this line again."
        const val START = 0
        const val FIRST_LINE = 1
        const val MAX_LINE = 4000
        const val FIRST_SELECTOR = 0xFE00
        const val LAST_SELECTOR = 0xFE0F
        const val BOM = "\uFEFF"
        const val CR: Byte = 13
        const val LF: Byte = 10
        val cluster: Pattern = Pattern.compile("""\X""")
    }
}
