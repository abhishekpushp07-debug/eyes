package studio.script.compiler.check

/** Call once per resolved binding. The caller attaches its own source location to a finding. */
internal object TextInImages {
    enum class Binding { PHOTO, SCAN, CAPTURE }

    data class Finding(val fatal: Boolean) {
        val message: String = "probably a paper"
    }

    fun check(
        binding: Binding,
        release: Boolean,
        brief: String? = null,
        pinDescription: String? = null,
        plainPhoto: Boolean = false,
        reason: String? = null,
    ): Finding? {
        if (binding != Binding.PHOTO) return null
        if (plainPhoto && reasonWord.containsMatchIn(reason.orEmpty())) return null
        if (!hasPassage(brief.orEmpty()) && !hasPassage(pinDescription.orEmpty())) return null
        return Finding(fatal = release)
    }

    // Provisional lower bound from the forty-word fixture.
    private const val MIN_WORDS = 40
    private val reasonWord = Regex("""[\p{L}\p{Nd}&&[^\u115f\u1160\u3164\uffa0]]""")
    private val token = Regex(
        """[\p{L}\p{Nd}][\p{L}\p{M}\p{Nd}]*(?:['’-][\p{L}\p{Nd}][\p{L}\p{M}\p{Nd}]*)*+|["'“”‘’«»‹›「」『』]""",
    )
    private val closing = mapOf(
        '"' to '"', '\'' to '\'', '“' to '”', '‘' to '’', '«' to '»',
        '‹' to '›', '「' to '」', '『' to '』',
    )

    private fun hasPassage(text: String): Boolean {
        // Track each delimiter independently so an inner quotation still counts toward the outer one.
        val starts = mutableMapOf<Char, ArrayDeque<Int>>()
        var words = 0
        var wordEnd = -1
        for (match in token.findAll(text)) {
            val first = text[match.range.first]
            val start = starts[first]?.removeLastOrNull()
            val end = closing[first]
            when {
                start != null -> if (words - start >= MIN_WORDS) return true
                first == '\'' && match.range.first == wordEnd -> continue
                end != null -> starts.getOrPut(end) { ArrayDeque() }.addLast(words)
                first !in closing.values -> {
                    words++
                    wordEnd = match.range.last + 1
                }
            }
        }
        return false
    }
}
