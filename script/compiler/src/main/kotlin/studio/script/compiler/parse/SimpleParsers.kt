package studio.script.compiler.parse

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.RawLine

public data class RawPin(
    val id: String,
    val title: String,
    val desc: String,
)

public data class RawLedger(
    val text: String,
    val answers: List<String>,
)

public data class RawNote(
    val text: String,
    val isArt: Boolean,
)

public object SimpleParsers {
    private const val PIN_PARTS = 3
    private val answer = Regex("""\[([^\]]+)]""")

    public fun pin(
        line: RawLine.Pin,
        file: String,
    ): Outcome<RawPin> {
        val parts = line.text.split('|', limit = PIN_PARTS).map(String::trim)
        if (parts.size != PIN_PARTS) {
            return parseFailure(
                ProblemCode.PARSE_PIN,
                SourceRef(file, line.line),
                "Expected + id | title | description",
            )
        }
        val (id, title, desc) = parts
        return Outcome.Ok(RawPin(id, title, desc))
    }

    public fun ledger(line: RawLine.Ledger): RawLedger =
        RawLedger(line.text, answer.findAll(line.text).map { it.groupValues.last() }.toList())

    public fun note(line: RawLine.Note): RawNote = RawNote(line.text, line.text.startsWith("ART:"))

    public fun notification(line: RawLine.Notif): String = line.text

    public fun event(line: RawLine.Event): String = line.text
}
