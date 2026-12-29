package studio.kernel

/** Test templates only. Reject unknown keys or arguments. */
class Lexicon(private val entries: Map<String, String>) {
    fun text(key: String, vararg args: Pair<String, String>): String =
        args.fold(entries.getValue(key)) { text, (name, value) ->
            require("{$name}" in text)
            text.replace("{$name}", value)
        }
}
