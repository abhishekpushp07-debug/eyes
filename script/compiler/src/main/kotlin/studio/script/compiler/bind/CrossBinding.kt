package studio.script.compiler.bind

/** Quotes are checked only against the resolver's script text, never against binding metadata. */
internal data class CrossOption<C, T>(
    val claim: C?,
    val sequence: List<T>? = null,
    val openTail: Boolean = false,
)

internal enum class CrossIssue {
    BIND_CLAIM_NOT_IN_SCRIPT,
    UNKNOWN_CLAIM,
    SEQUENCE_TOO_SHORT,
    BIND_SEQUENCE_SHADOWED,
}

private const val MIN_SEQUENCE = 2

internal fun <C, T> validateCross(
    claims: Map<C, String>,
    scriptLines: List<String>,
    options: List<CrossOption<C, T>>,
    same: (T, T) -> Boolean,
): CrossIssue? {
    if (claims.values.any { quote -> quote.isBlank() || scriptLines.none { it.includesQuote(quote) } }) {
        return CrossIssue.BIND_CLAIM_NOT_IN_SCRIPT
    }
    for ((index, option) in options.withIndex()) {
        if (option.claim != null && option.claim !in claims) return CrossIssue.UNKNOWN_CLAIM
        val words = option.sequence ?: continue
        if (words.size < MIN_SEQUENCE) return CrossIssue.SEQUENCE_TOO_SHORT
        if (options.take(index).any { it.shadows(option, same) }) return CrossIssue.BIND_SEQUENCE_SHADOWED
    }
    return null
}

private fun <C, T> CrossOption<C, T>.shadows(
    later: CrossOption<C, T>,
    same: (T, T) -> Boolean,
): Boolean {
    val prefix = sequence ?: return false
    val items = later.sequence ?: return false
    if (!openTail || claim != later.claim || prefix.size > items.size) return false
    return prefix.indices.all { same(prefix[it], items[it]) }
}

private fun String.includesQuote(quote: String): Boolean {
    var start = indexOf(quote)
    while (start in indices) {
        val before = getOrNull(start.dec())
        val after = getOrNull(start + quote.length)
        val embeddedLeft = before?.isLetterOrDigit() == true && quote.first().isLetterOrDigit()
        val embeddedRight = after?.isLetterOrDigit() == true && quote.last().isLetterOrDigit()
        if (!embeddedLeft && !embeddedRight) return true
        start = indexOf(quote, start.inc())
    }
    return false
}
