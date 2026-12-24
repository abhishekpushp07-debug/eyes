package studio.script.compiler.bind

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.model.ir.Target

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

internal fun BindingBlock.checkArgument(
    targets: Map<Int, List<Target>>,
    anchors: Anchors,
): Problem? {
    val claims = mutableMapOf<String, String>()
    val source = anchors.items.mapNotNull(Item::claimSource)
    for (entry in children("claim")) {
        val id = entry["id"] ?: return invalid(ref, "Claim id required")
        if (id in claims) return invalid(ref, "Duplicate claim", ProblemCode.BIND_DUPLICATE_KEY)
        claims[id] = entry.quote(anchors).orEmpty()
    }
    val options =
        targets.toSortedMap().values.flatten().map { target ->
            val against = target as? Target.Against
            val evidence = against?.target ?: target
            val sequence = evidence as? Target.Sequence
            if (!evidence.validEvidence()) return invalid(ref, "Check argument evidence")
            CrossOption(against?.claim?.value, sequence?.items, sequence?.openTail == true)
        }
    val issue = validateCross(claims, source, options, Target::equals) ?: return null
    val code =
        when (issue) {
            CrossIssue.BIND_CLAIM_NOT_IN_SCRIPT -> ProblemCode.BIND_CLAIM_NOT_IN_SCRIPT
            CrossIssue.BIND_SEQUENCE_SHADOWED -> ProblemCode.BIND_SEQUENCE_SHADOWED
            else -> ProblemCode.BIND_INVALID
        }
    return invalid(ref, "Check argument: " + issue.name, code)
}

private fun Target.validEvidence(): Boolean =
    when (this) {
        is Target.Against -> false
        is Target.Sequence -> items.size >= MIN_SEQUENCE && items.all(Target::validEvidence)
        else -> true
    }

private fun BindingBlock.quote(anchors: Anchors): String? {
    val from = this["from"] ?: return null
    return when {
        from.startsWith("message(") -> (anchors.at(from, ref).getOrNull() as? Item.Message)?.text
        from.startsWith("text(\"") && from.endsWith("\")") -> from.removePrefix("text(\"").removeSuffix("\")")
        else -> null
    }
}

private fun Item.claimSource(): String? =
    when (this) {
        is Item.Message -> text
        is Item.Event -> text
        is Item.Pin -> description
        is Item.Choice -> prompt
        is Item.Notif -> text
        else -> null
    }
