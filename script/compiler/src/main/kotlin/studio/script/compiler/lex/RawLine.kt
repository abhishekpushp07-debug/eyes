package studio.script.compiler.lex

/** Source line numbers survive blank lines. The text starts just after the matched prefix. */
public sealed interface RawLine {
    public val line: Int
    public val text: String

    public data class Header(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Thread(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Note(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Event(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Pin(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Prompt(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Option(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Ledger(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Notif(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class BranchOpen(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class BranchClose(
        override val line: Int,
        override val text: String,
    ) : RawLine

    public data class Candidate(
        override val line: Int,
        override val text: String,
    ) : RawLine
}
