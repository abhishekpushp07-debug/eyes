package studio.kernel

import studio.logging.MissingKeyLog

/** A snapshot of the supplied templates. Values are inserted literally, never interpreted as further templates. */
public class Lexicon(
    entries: Map<String, String>,
) {
    private val entries = entries.toMap()
    private val missing = MissingKeyLog()

    public fun snapshot(): Map<String, String> = entries.toMap()

    public fun text(
        key: String,
        vararg args: Pair<String, String>,
    ): String {
        val template = entries[key]
        if (template == null) {
            missing.report(key)
            return "<$key>"
        }
        if (args.isEmpty() || '{' !in template) return template
        return placeholder.replace(template) { match ->
            val name = match.value.removeSurrounding("{", "}")
            args.lastOrNull { it.first == name }?.second ?: match.value
        }
    }

    public companion object {
        private val placeholder = Regex("""\{[^{}]+\}""")

        public fun layered(
            base: Lexicon,
            overrides: Lexicon,
        ): Lexicon = Lexicon(base.entries + overrides.entries)
    }
}
