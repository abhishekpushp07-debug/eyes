package studio.script.cli.story

import studio.kernel.Slug

/**
 * What a row of a binding calls a line by: the first words of a question, an answer, an event or a message. It finds that
 * line in the text of a chapter, as the compiler does in what it has read.
 */
internal class Bound private constructor(
    private val kind: Regex,
    private val words: String,
    private val thread: String? = null,
    private val minute: String = "",
    /** Of several questions alike it is this one. */
    val nth: Int? = null,
) {
    /** The lines of [chapter] that begin with the words, counted from 1. With another person the same words are another message. */
    fun lines(chapter: List<String>): List<Int> {
        val all = chapter.indices.filter { said(chapter[it])?.startsWith(words) == true }
        val here = all.filter { thread == null || chapter.thread(it).belongsTo(thread) }
        return here.ifEmpty { all }.map { it.inc() }
    }

    /** The one of these [lines] that the row means. */
    fun its(lines: List<Int>): Int? = if (nth == null) lines.firstOrNull() else lines.getOrNull(nth.dec())

    /** What stands in [line] behind its mark or its name. The answer to an option is not what the option is. */
    fun said(line: String): String? {
        val mark = kind.matchAt(line, START) ?: return null
        val at = mark.groupValues.last().padStart(MINUTE, '0')
        return if (at.endsWith(minute)) line.substring(mark.range.last.inc()).substringBefore(REPLY) else null
    }

    private fun List<String>.thread(line: Int) = Slug.of(take(line).lastOrNull { it.startsWith("@") }.orEmpty())

    /** Of two phones each has its own conversation with her: `tess-nora`, and in the chapter it is only hers. */
    private fun String.belongsTo(thread: String) =
        this == thread || thread.endsWith("-$this") || endsWith("-$thread") || startsWith("$thread-")

    companion object {
        private const val START = 0
        private const val MINUTE = 5
        private const val REPLY = "=>"
        private const val CLOCK = """\d{1,2}:\d\d"""
        private const val DATE = """\d{1,2} [A-Z][a-z]{2} \d{4}"""
        private val question = Regex("""\s*\?\s*()""")
        private val answer = Regex("""\s*-\s*\[[^]]*]\s*()""")
        private val event = Regex("""\s*\*\s*(?:$CLOCK\s*·\s*)?()""")
        private val message = Regex("""\s*($CLOCK|$DATE) .+?:\s*""")

        private val messages = Regex("""message\(\s*([^,]+),\s*(?:(\d{1,2}[.:]\d\d),\s*)?"(.*?)"\s*\)""")
        private val events = Regex("""event\("(?:$CLOCK\s*·\s*)?(.*?)"\)""")
        private val place = Regex("""^\s*(?:at|until)\s*=\s*(["'])(.+)\1""")
        private val room = Regex("""^\s*thread\s*=\s*"([^"]+)"""")
        private val order = Regex("""^\s*nth\s*=\s*(\d+)""")
        private val elsewhere = Regex("""(["'])(?:([a-z0-9-]+)\s+)?e(\d+)\s+(.+?)\1(?=\s*(?:[],}#]|$))""")
        private val episode = Regex("""\bepisode\s*=\s*(\d+)""")

        /** Every line that the [binding] of a chapter names. */
        fun of(binding: List<String>): List<Bound> {
            var head = START
            return binding.flatMapIndexed { index, row ->
                if (isNote(row)) return@flatMapIndexed emptyList()
                if (row.startsWith("[")) head = index
                val words =
                    place
                        .find(row)
                        ?.groupValues
                        ?.last()
                        ?.plain()
                val block = binding.drop(head.inc()).takeWhile { !it.startsWith("[") }
                val kind = if (".option]" in binding[head]) answer else question
                named(row).ifEmpty {
                    listOfNotNull(words?.let { Bound(kind, it, block.first(room), nth = block.first(order)?.toInt()) })
                }
            }
        }

        /** What another [file] says of chapter [number]: `'e1 message(rue, "The key")'`, or an anchor beside `episode = 1`. */
        fun of(
            file: List<String>,
            season: String,
            number: Int,
        ): List<Bound> =
            file.filterNot(::isNote).flatMap { row ->
                val said =
                    elsewhere.findAll(row).map { it.groupValues }.filter { (_, _, id, chapter) ->
                        chapter.toInt() == number && (id.isEmpty() || id == season)
                    }
                val beside =
                    episode
                        .find(row)
                        ?.groupValues
                        ?.last()
                        ?.toInt() == number
                said.map { it.last() }.toList().flatMap { named(it).ifEmpty { listOf(Bound(question, it.plain())) } } +
                    if (beside) named(row) else emptyList()
            }

        private fun isNote(row: String) = row.trimStart().startsWith("#")

        private fun named(row: String): List<Bound> {
            val text = row.plain()
            val said =
                messages.findAll(text).map { found ->
                    val (thread, minute, words) = found.destructured
                    val padded = minute.replace('.', ':').let { if (it.isEmpty()) it else it.padStart(MINUTE, '0') }
                    Bound(message, words, thread.trim(), padded)
                }
            return (said + events.findAll(text).map { Bound(event, it.groupValues.last()) }).toList()
        }

        private fun List<String>.first(key: Regex) = firstNotNullOfOrNull { key.find(it) }?.groupValues?.last()

        private fun String.plain() = replace("\\\"", "\"")
    }
}
