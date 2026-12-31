package studio.script.compiler.lex

import studio.script.compiler.sem.plain
import studio.script.compiler.sem.plainAroundSpeech

public object Lexer {
    private const val SPACE = """\p{Z}"""
    private const val HOUR = "[0-9]{1,2}:[0-9]{2}"
    private const val AT = "(?:$HOUR$SPACE·$SPACE)?"
    private const val WHO = "(?:[^:]*:$SPACE)?"
    private const val DATE = "[0-9]{1,2}$SPACE[A-Z][a-z]{2}$SPACE[0-9]{4}"

    /** Up to where the words of the writer begin. A heading is a name to its end. */
    private val head =
        Regex(
            """^(?:@$SPACE.*|[#+?=-]$SPACE|\*$SPACE$AT|!$SPACE$AT$WHO|K$SPACE\|$SPACE|""" +
                """%${SPACE}IF$SPACE|%${SPACE}END|(?:$HOUR|$DATE)$SPACE$WHO)""",
        )

    public fun lines(text: String): List<RawLine> =
        text.lineSequence().mapIndexedNotNull { index, raw -> lex(raw, index.inc()) }.toList()

    public fun lex(
        text: String,
        line: Int,
    ): RawLine? {
        val source = text.trim().replace(head) { it.value.plain() }
        return when {
            source.isEmpty() -> null
            source.startsWith("= EP") -> RawLine.Header(line, source.removePrefix("= EP"))
            source.startsWith("@ ") -> RawLine.Thread(line, source.removePrefix("@ "))
            source.startsWith("# ") -> RawLine.Note(line, source.removePrefix("# "))
            source.startsWith("* ") -> RawLine.Event(line, source.removePrefix("* "))
            source.startsWith("+ ") -> RawLine.Pin(line, source.removePrefix("+ "))
            source.startsWith("? ") -> RawLine.Prompt(line, source.removePrefix("? "))
            else -> continuation(source, line)
        }
    }

    private fun continuation(
        source: String,
        line: Int,
    ): RawLine =
        when {
            source.startsWith("- [") -> RawLine.Option(line, source.removePrefix("- [").plainAroundSpeech())
            source.startsWith("K | ") -> RawLine.Ledger(line, source.removePrefix("K | "))
            source.startsWith("! ") -> RawLine.Notif(line, source.removePrefix("! "))
            source.startsWith("% IF ") -> RawLine.BranchOpen(line, source.removePrefix("% IF "))
            source.startsWith("% END") -> RawLine.BranchClose(line, source.removePrefix("% END"))
            else -> RawLine.Candidate(line, source)
        }
}
