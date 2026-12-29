package studio.script.compiler.bind

/** The title rule proposes an exclusive UTF-16 end before any trailing whitespace. */
internal object VoiceMarksBinding {
    sealed interface Result
    data class Bound(val sentences: List<String>, val marksMs: List<Long>?) : Result
    data class Invalid(val code: String) : Result

    private val pairs = mapOf('"' to '"', '“' to '”', '«' to '»', '‘' to '’', '\'' to '\'', '「' to '」', '『' to '』')

    fun bind(text: String, marksMs: List<Long>? = null, ends: (String, Int) -> Boolean): Result {
        if (text.isBlank()) return Invalid("BIND_VOICE_TRANSCRIPT")
        val sentences = buildList {
            val close = ArrayDeque<Char>()
            var start = 0
            var at = 0
            while (at < text.length) {
                val ch = text[at++]
                val before = text.getOrNull(at - 2)
                val after = text.getOrNull(at)
                val word = before?.isLetterOrDigit() == true
                val apostrophe = ch in "'’" && word && after?.isLetterOrDigit() == true
                if (!apostrophe) {
                    if (ch == close.lastOrNull()) close.removeLast()
                    else if (ch != '\'' || !word) pairs[ch]?.let(close::addLast)
                }
                if (close.isNotEmpty() || ch.isWhitespace() || ch.isHighSurrogate()) continue
                if (ch == '…' || ch == '.' && (before == '.' || after == '.')) continue
                if (!ends(text, at)) continue
                while (at < text.length && text[at].isWhitespace()) at++
                add(text.substring(start, at))
                start = at
            }
            if (start < text.length) add(text.substring(start))
        }
        val marks = marksMs?.let { buildList { addAll(it) } }
        if (marks != null) {
            if (marks.size != sentences.size) return Invalid("BIND_VOICE_MARKS_COUNT")
            if (marks.first() < 0 || (1 until marks.size).any { marks[it] <= marks[it - 1] }) {
                return Invalid("BIND_VOICE_MARKS_ORDER")
            }
        }
        return Bound(sentences, marks)
    }
}
