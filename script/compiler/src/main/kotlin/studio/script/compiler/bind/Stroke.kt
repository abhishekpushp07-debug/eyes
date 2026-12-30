package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.SourceRef

/**
 * One change to a file: below [above] stood [old] and now stands [new]. It refuses a text that reads otherwise up to
 * there, or whose changed line no longer ends in [rest]: a hand may have typed on behind the change.
 */
public class Stroke internal constructor(
    private val above: String,
    public val old: String,
    public val new: String,
    private val rest: String,
) {
    /** Where the change begins. */
    public val at: Int get() = above.length

    /** The text with the change. */
    public fun on(text: String): Outcome<String> = swap(text, old, new)

    /** The text as it was before, byte for byte. What was typed on the lines below since then stays. */
    public fun undo(text: String): Outcome<String> = swap(text, new, old)

    private fun swap(
        text: String,
        from: String,
        to: String,
    ): Outcome<String> {
        if (reads(text, above + from)) return Outcome.Ok(text.replaceRange(at, at + from.length, to))
        val ref = SourceRef("bind.toml", above.count { it == '\n' }.inc())
        return Outcome.Err(listOf(invalid(ref, "The file has changed here or above since. Nothing was written")))
    }

    /** A change that ends with its line leaves the next one free. */
    private fun reads(
        text: String,
        upTo: String,
    ): Boolean {
        if (upTo.isEmpty() || upTo.endsWith('\n')) return text.startsWith(upTo)
        val line = upTo + rest
        return text.startsWith(line) && (text.length == line.length || text[line.length] in LINE_END)
    }

    internal companion object {
        private const val LINE_END = "\r\n"

        fun between(
            old: String,
            new: String,
        ): Stroke {
            val above = old.commonPrefixWith(new)
            val was = old.drop(above.length)
            val now = new.drop(above.length)
            val below = was.commonSuffixWith(now)
            return Stroke(above, was.removeSuffix(below), now.removeSuffix(below), below.takeWhile { it !in LINE_END })
        }
    }
}
