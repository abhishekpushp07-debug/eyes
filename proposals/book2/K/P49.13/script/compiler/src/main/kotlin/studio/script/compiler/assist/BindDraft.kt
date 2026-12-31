package studio.script.compiler.assist

/** Suggestions only. No guessed binding can change the level-zero episode. */
public object BindDraft {
    public enum class Kind { PROMPT, OPTION, PICTURE, VOICE, PAPER, CALL }
    public enum class Confidence { SURE, GUESS }

    public data class Visible(public val line: Int, public val text: String)

    /** Supply only parsed tag, challenge/option quote, art note and rows visible at this site. */
    public data class Site(
        public val line: Int,
        public val kind: Kind,
        public val tag: String? = null,
        public val quote: String? = null,
        public val note: String? = null,
        public val visible: List<Visible> = emptyList(),
    )

    public data class Suggestion(
        public val line: Int,
        public val kind: Kind,
        public val confidence: Confidence,
        public val proposal: String,
    )

    public fun suggest(sites: List<Site>, instruments: Map<String, String>): List<Suggestion> = buildList {
        for (site in sites) {
            require(site.line > 0)
            fun addHint(proposal: String, confidence: Confidence = Confidence.GUESS) {
                add(Suggestion(site.line, site.kind, confidence, proposal))
            }
            val quote = site.quote?.takeUnless { it.isBlank() }
            when (site.kind) {
                Kind.PROMPT -> {
                    val tag = site.tag?.takeUnless { it.isBlank() }
                    // A caller's map comparator may treat unlisted spellings as equal.
                    val instrument = instruments.entries.singleOrNull { it.key == tag }
                        ?.value?.takeUnless { it.isBlank() }
                    if (instrument != null) addHint("instrument $instrument from tag $tag", Confidence.SURE)
                    else addHint("? instrument")
                    if (quote != null) addHint("proof for challenge $quote")
                }
                Kind.OPTION -> {
                    val target = quote?.let { uniqueLine(it, site.visible) }
                    if (target == null) addHint("? target")
                    else addHint("target line $target from quote $quote", Confidence.SURE)
                }
                Kind.PICTURE -> {
                    val note = site.note?.takeUnless { it.isBlank() }
                    if (note == null) addHint("art | ? brief")
                    else addHint("art | brief $note", Confidence.SURE)
                }
                Kind.VOICE, Kind.PAPER, Kind.CALL -> addHint("? stub")
            }
        }
    }

    private fun uniqueLine(quote: String, rows: List<Visible>): Int? {
        var result: Int? = null
        for (row in rows) {
            require(row.line > 0)
            val index = row.text.indexOf(quote)
            if (index < 0) continue
            if (result != null || row.text.indexOf(quote, index + 1) >= 0) return null
            result = row.line
        }
        return result
    }

    /** Render review comments only. The production schema and binder own active keys. */
    public fun render(suggestions: List<Suggestion>): String = buildString {
        for (hint in suggestions) {
            append("# line ${hint.line} | ${hint.kind.name.lowercase()} | ${hint.confidence.name.lowercase()} | ")
            // Preserve the exact quote without introducing new TOML lines or ambiguous escapes.
            for (ch in hint.proposal) when {
                ch == '\\' -> append("\\\\")
                ch.isISOControl() || (ch != ' ' && ch.isWhitespace()) ->
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                else -> append(ch)
            }
            append('\n')
        }
    }
}
