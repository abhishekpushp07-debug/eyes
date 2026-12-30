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

internal enum class CrossIssue(
    val text: String,
) {
    BIND_CLAIM_NOT_IN_SCRIPT("A [[choice.claim]] has to quote the script of this episode word for word."),
    UNKNOWN_CLAIM("An option names a sentence that no [[choice.claim]] of this question gives."),
    SEQUENCE_TOO_SHORT("A sequence needs two things or more."),
    BIND_SEQUENCE_SHADOWED("An option above takes every sequence that this one waits for."),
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

/** Word for word, and not in the middle of a word. */
internal fun String.includesQuote(quote: String): Boolean {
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

/** At a table in a [room] the record is quoted, as the engine reads it: any words of a line, and an answer is a line too. */
internal fun BindingBlock.checkArgument(
    targets: Map<Int, List<Target>>,
    anchors: Anchors,
    room: Boolean = false,
): Problem? {
    val claims = mutableMapOf<String, String>()
    val source = anchors.script(room)
    for (entry in children("claim")) {
        val id = entry["id"] ?: return invalid(ref, "Claim id required")
        if (id in claims) return invalid(ref, "Duplicate claim", ProblemCode.BIND_DUPLICATE_KEY)
        claims[id] = entry.quote(anchors, room).orEmpty()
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
    return invalid(ref, issue.text, code)
}

private fun Target.validEvidence(): Boolean =
    when (this) {
        is Target.Against -> false
        is Target.Sequence -> items.size >= MIN_SEQUENCE && items.all(Target::validEvidence)
        else -> true
    }

private fun BindingBlock.quote(
    anchors: Anchors,
    room: Boolean,
): String? {
    val from = this["from"] ?: return null
    val words = from.substringAfter('"', "").substringBeforeLast('"')
    return when {
        room -> words
        from.startsWith("message(") -> (anchors.at(from, ref).getOrNull() as? Item.Message)?.text
        from.startsWith("text(\"") && from.endsWith("\")") -> from.removePrefix("text(\"").removeSuffix("\")")
        else -> null
    }
}

private fun Anchors.script(room: Boolean): List<String> {
    val said = items.filterIsInstance<Item.Choice>().flatMap { it.options }.map { it.outcome }
    return items.mapNotNull(Item::claimSource) + said.takeIf { room }.orEmpty()
}

private fun Item.claimSource(): String? =
    when (this) {
        is Item.Message -> text
        is Item.Event -> text
        is Item.Pin -> description
        is Item.Choice -> options.joinToString("\n", prompt + "\n") { it.label }
        is Item.Notif -> text
        else -> null
    }
