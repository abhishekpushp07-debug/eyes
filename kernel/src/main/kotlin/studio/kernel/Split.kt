package studio.kernel

public object Split {
    private const val START = 0

    // Most keyboards bend the quotes.
    private const val QUOTES = "\"“”„‟"

    /** Quotes are retained. An empty separator treats the entire input as a single part. */
    public fun outsideQuotes(
        text: String,
        separator: String = " · ",
    ): Checked<List<String>> {
        var quoted = false
        val parts =
            buildList<String> {
                var start = START
                for ((index, character) in text.withIndex()) {
                    if (!quoted && index >= start && separator.isNotEmpty() && text.startsWith(separator, index)) {
                        addPart(text, start, index)
                        start = index + separator.length
                    }
                    if (character in QUOTES) quoted = !quoted
                }
                addPart(text, start, text.length)
            }
        return Checked(parts, if (quoted) listOf(unbalancedQuote) else emptyList())
    }

    private fun MutableList<String>.addPart(
        text: String,
        start: Int,
        end: Int,
    ) {
        val part = text.substring(start, end).trim()
        if (part.isNotEmpty()) add(part)
    }

    private val unbalancedQuote =
        Problem(ProblemCode.PARSE_QUOTE_UNBALANCED, Severity.WARNING, "Missing a closing double quote")
}
