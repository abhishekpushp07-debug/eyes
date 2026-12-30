package studio.script.compiler.bind

private const val TOP = 0
private const val ONE = 1

/** The lines of a TOML text: where one ends, what stands around it, and which notes belong to it. */
internal class TomlLines(
    private val text: String,
) {
    /** How the writer ends the line at [at]. The last line of a file may have no end, then the first one tells. */
    fun feed(at: Int): String {
        val end = text.indexOf('\n', at).takeIf { it >= TOP } ?: text.indexOf('\n')
        return if (end > TOP && text[end.dec()] == '\r') "\r\n" else "\n"
    }

    /** Whether what stands from [from] until [until] has its lines for itself, but for a note. */
    fun alone(
        from: Int,
        until: Int,
    ): Boolean {
        val behind = text.substring(until, end(until)).trim()
        return text.substring(start(from), from).isBlank() && (behind.isEmpty() || behind.startsWith('#'))
    }

    fun start(at: Int): Int = text.lastIndexOf('\n', at.dec()).inc()

    fun end(at: Int): Int {
        val feed = text.indexOf('\n', at)
        if (feed < TOP) return text.length
        return if (feed > at && text[feed.dec()] == '\r') feed.dec() else feed
    }

    fun indent(at: Int): String = text.substring(start(at)).takeWhile { it == ' ' || it == '\t' }

    /** Whether the line above this header, or above the notes on it, is empty. */
    fun airy(header: Int): Boolean {
        val above = text.substring(TOP, start(header)).lines().dropLast(ONE)
        val line = above.lastOrNull { !it.trim().startsWith('#') } ?: return true
        return line.isBlank()
    }

    /** The end of the line at [at] with the notes under it, unless they belong to what stands directly below them. */
    fun behind(at: Int): Int {
        val line = end(at)
        val next = text.indexOf('\n', line).inc()
        return if (next == TOP) line else notes(next, line, false)
    }

    /** Behind the notes at the top of the file. */
    fun top(): Int = notes(TOP, TOP, true)

    /** The end of the last note from line [start] on with nothing directly under it. A blank line ends the search unless [all]. */
    private fun notes(
        start: Int,
        otherwise: Int,
        all: Boolean,
    ): Int {
        var found = otherwise
        var note = otherwise
        var line = start
        while (true) {
            val stop = end(line)
            val words = text.substring(line, stop).trim()
            if (words.startsWith('#')) {
                note = stop
            } else {
                if (words.isNotEmpty()) return found
                found = note
                if (!all) return found
            }
            line = text.indexOf('\n', stop).inc()
            if (line == TOP) return note
        }
    }
}
