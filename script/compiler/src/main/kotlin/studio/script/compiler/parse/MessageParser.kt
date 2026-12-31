package studio.script.compiler.parse

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.RawLine
import studio.script.model.Vocab

public data class RawMessage(
    val time: String,
    val who: String,
    val text: String,
    val me: Boolean,
    val line: Int,
)

public object MessageParser {
    private const val PREVIEW = 80
    private val stuck = Regex("^[@#*+?!%][\\p{L}\\p{N}]")

    // Trimming in the lexer leaves a bare final colon for an empty message.
    private val syntax = Regex("""(\d{1,2}:\d{2}|\d{1,2} [A-Z][a-z]{2} \d{4}) (.+?):(?: (.*))?""")

    public fun parse(
        line: RawLine.Candidate,
        file: String,
        vocab: Vocab,
    ): Outcome<RawMessage> {
        val match = syntax.matchEntire(line.text)
        if (match == null) {
            val preview =
                line.text
                    .codePoints()
                    .limit(PREVIEW.toLong())
                    .toArray()
            val detail = String(preview, preview.indices.first, preview.size)
            val apart = if (stuck.containsMatchIn(line.text)) ". Put a space behind its first sign" else ""
            val ref = SourceRef(file, line.line)
            return parseFailure(ProblemCode.PARSE_LINE, ref, "Unrecognized script line $detail$apart")
        }
        val (time, who, text) = match.destructured
        return Outcome.Ok(RawMessage(time, who, text, who == vocab.me, line.line))
    }
}
