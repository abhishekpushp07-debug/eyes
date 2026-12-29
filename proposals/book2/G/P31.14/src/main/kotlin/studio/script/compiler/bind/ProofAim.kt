package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.script.compiler.bind.AimBinding as B

internal data class ProofSite(val pc: Int, val defaultMessage: B.Card)

/** Resolve with the same block identity and qualifiers as the normal proof lowering. */
internal fun BindingFile.proofAims(
    order: DeliveryOrder,
    cards: List<B.Card>,
    resolveExtra: ((ProofSite, String) -> B.Result?)? = null,
    proofAt: (BindingBlock) -> ProofSite?,
): Outcome<Map<Int, B.Bound>> {
    val results = mutableMapOf<Int, B.Bound>()
    for (choice in blocks("choice")) {
        fun fail(code: String) = Outcome.Err(listOf(invalid(choice.ref, code)))
        val text = choice["aim"]
        val site = proofAt(choice)
        if (site == null) {
            if (text != null) return fail("BIND_AIM_NOT_PROOF")
            continue
        }
        if (site.pc in results) return fail("BIND_AIM_AMBIGUOUS")
        val aim = text?.let(::parseAim)
        val bound = if (text != null && aim == null) {
            val selector = text.trim(' ', '\t')
            if (!selector.startsWith("pin(") || resolveExtra == null) return fail("BIND_AIM_SYNTAX")
            val primary = B.bind(order, site.pc, site.defaultMessage, cards, null)
            if (primary is B.Invalid) return fail(primary.code)
            resolveExtra(site, selector) ?: return fail("BIND_AIM_SYNTAX")
        } else {
            B.bind(order, site.pc, site.defaultMessage, cards, aim)
        }
        when (bound) {
            is B.Invalid -> return fail(bound.code)
            is B.Bound -> results[site.pc] = bound
        }
    }
    return Outcome.Ok(results.toMap())
}

/** TOML has decoded the outer string. Preserve literal punctuation and internal whitespace. */
private fun parseAim(raw: String): B.Aim? {
    val call = raw.trim(' ', '\t')
    val open = call.indexOf('(')
    if (open < 0 || !call.endsWith(')')) return null
    val kind = when (call.substring(0, open).trimEnd(' ', '\t')) {
        "event" -> B.Kind.EVENT
        "message" -> B.Kind.MESSAGE
        else -> return null
    }
    val arg = call.substring(open + 1, call.lastIndex).trim(' ', '\t')
    if (arg.length < 3 || arg.first() != '"' || arg.last() != '"') return null
    val name = StringBuilder()
    var i = 1
    while (i < arg.lastIndex) {
        val c = arg[i++]
        when {
            c == '\\' -> {
                if (i == arg.lastIndex || arg[i] !in "\\\"") return null
                name.append(arg[i++])
            }
            c == '"' || c.isISOControl() -> return null
            else -> name.append(c)
        }
    }
    return if (name.isBlank()) null else B.Aim(kind, name.toString())
}
