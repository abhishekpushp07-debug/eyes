package studio.script.compiler.lex

public object Lexer {
    public fun lines(text: String): List<RawLine> =
        text.lineSequence().mapIndexedNotNull { index, raw -> lex(raw, index.inc()) }.toList()

    public fun lex(
        text: String,
        line: Int,
    ): RawLine? {
        val source = text.trim()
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
            source.startsWith("- [") -> RawLine.Option(line, source.removePrefix("- ["))
            source.startsWith("K | ") -> RawLine.Ledger(line, source.removePrefix("K | "))
            source.startsWith("! ") -> RawLine.Notif(line, source.removePrefix("! "))
            source.startsWith("% IF ") -> RawLine.BranchOpen(line, source.removePrefix("% IF "))
            source.startsWith("% END") -> RawLine.BranchClose(line, source.removePrefix("% END"))
            else -> RawLine.Candidate(line, source)
        }
}
