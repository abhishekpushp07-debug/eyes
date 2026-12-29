package studio.script.compiler.bind

import studio.script.compiler.bind.ForeseenBinding.Invalid
import studio.script.model.ir.EpisodePack

/** Use validated choice blocks from the same compilation as the pack. */
internal fun ForeseenBinding.fromChoices(
    pack: EpisodePack,
    choices: List<BindingBlock>,
    publication: String,
): ForeseenBinding.Result {
    val rules = mutableListOf<AnsweredBy>()
    for (choice in choices) {
        for (option in choice.children("option")) {
            val expression = option["answeredBy"] ?: continue
            val cause = AnswerExpression(expression).parse() ?: return Invalid("BIND_FORESEEN_EXPRESSION")
            val later = choice["at"].orEmpty()
            if (later.isBlank()) return Invalid("BIND_ANCHOR_NOT_FOUND")
            // Never reinterpret a qualified source anchor as an unqualified pack prefix.
            if (choice["nth"] != null || choice["thread"] != null) return Invalid("BIND_FORESEEN_QUALIFIER")
            val matches = pack.interactions.filter { it.prompt.startsWith(later) }
            if (matches.isEmpty()) return Invalid("BIND_ANCHOR_NOT_FOUND")
            val target = matches.singleOrNull() ?: return Invalid("BIND_ANCHOR_AMBIGUOUS")
            val label = option["at"].orEmpty()
            if (label.isBlank()) return Invalid("BIND_FORESEEN_OPTION")
            val index = target.options.indices.singleOrNull { target.options[it].label.startsWith(label) }
                ?: return Invalid("BIND_FORESEEN_OPTION")
            rules.add(AnsweredBy(cause.first, cause.second, later, index))
        }
    }
    return lower(pack, rules, publication)
}

// TOML has already decoded the outer string. Only quotes and backslashes are escaped inside it.
private class AnswerExpression(private val value: String) {
    private var cursor = 0

    fun parse(): Pair<String, String>? {
        if (!take("option") || !take("(")) return null
        val prompt = literal() ?: return null
        if (!take(",")) return null
        val label = literal() ?: return null
        if (!take(")")) return null
        spaces()
        return if (cursor == value.length) prompt to label else null
    }

    private fun spaces() {
        while (cursor < value.length && value[cursor] in " \t") cursor++
    }

    private fun take(token: String): Boolean {
        spaces()
        if (!value.startsWith(token, cursor)) return false
        cursor += token.length
        return true
    }

    private fun literal(): String? {
        if (!take("\"")) return null
        val text = StringBuilder()
        while (cursor < value.length) {
            when (val c = value[cursor++]) {
                '"' -> return text.toString().takeUnless { it.isBlank() }
                '\\' -> {
                    val escaped = value.getOrNull(cursor++) ?: return null
                    if (escaped != '"' && escaped != '\\') return null
                    text.append(escaped)
                }
                else -> if (c.isISOControl()) return null else text.append(c)
            }
        }
        return null
    }
}
