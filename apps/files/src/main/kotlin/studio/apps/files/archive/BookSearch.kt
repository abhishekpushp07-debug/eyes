package studio.apps.files.archive

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import studio.kernel.Fold
import kotlin.coroutines.CoroutineContext

/** One place where the words stand: a line, counted from one, and the glyphs of it. */
internal class BookMark(
    val line: Int,
    val glyphs: IntRange,
)

/** Everything one question found. The stated number, the marks in the text and the jumps are this one list. */
internal class BookFinds(
    val words: String = "",
    val marks: List<BookMark> = emptyList(),
    private val at: Int = FIRST,
    val stepped: Boolean = false,
) {
    private val byLine = marks.groupBy { it.line }
    val current: BookMark? get() = marks.getOrNull(at)

    /** Counted from one, as the reader counts. */
    val position: Int get() = at.inc()
    val empty: Boolean get() = marks.isEmpty() && words.isNotBlank()

    fun on(line: Int): List<BookMark> = byLine[line].orEmpty()

    fun step(by: Int): BookFinds =
        if (marks.isEmpty()) this else BookFinds(words, marks, (at + by).mod(marks.size), stepped = true)
}

/**
 * The search of one text. [lines] are folded once, on the first question, away from the main thread. Each text has a search
 * of its own, so an answer that comes late can only land where it was asked.
 */
internal class BookSearch(
    lines: List<String>,
    private val background: CoroutineContext,
) {
    private val folded by lazy { lines.map(::FoldedLine) }
    private val shown = MutableStateFlow(BookFinds())
    private var asked = ""
    val finds: StateFlow<BookFinds> = shown.asStateFlow()

    /** The first find is the next one from the line the reader looks at. A blank question only warms the search up. */
    suspend fun ask(
        words: String,
        from: Int = FIRST,
    ) {
        asked = words
        val answer =
            withContext(background) {
                val terms = Fold.tokens(words)
                val marks = mutableListOf<BookMark>()
                folded.forEachIndexed { index, line ->
                    ensureActive()
                    line.find(terms) { marks.add(BookMark(index.inc(), it)) }
                }
                BookFinds(words, marks, marks.indexOfFirst { it.line >= from }.coerceAtLeast(FIRST))
            }
        if (asked == words) shown.value = answer
    }

    fun clear() {
        asked = ""
        shown.value = BookFinds()
    }

    fun step(by: Int) {
        shown.value = shown.value.step(by)
    }
}

/** Words as the whole phone folds them, each with the glyphs it came from. */
private class FoldedLine(
    text: String,
) {
    private val words = mutableListOf<String>()
    private val glyphs = mutableListOf<IntRange>()

    init {
        for (part in piece.findAll(text)) {
            for (word in Fold.tokens(part.value)) {
                words.add(word)
                glyphs.add(part.range)
            }
        }
    }

    /** The words in their order, the last one perhaps not finished. Two finds never share a glyph. */
    fun find(
        terms: List<String>,
        found: (IntRange) -> Unit,
    ) {
        if (terms.isEmpty()) return
        var at = FIRST
        while (at + terms.size <= words.size) {
            if (!stands(terms, at)) {
                at++
                continue
            }
            val end = glyphs[at + terms.lastIndex]
            found(glyphs[at].first..end.last)
            at += terms.size
            while (at < words.size && glyphs[at] == end) at++
        }
    }

    private fun stands(
        terms: List<String>,
        at: Int,
    ): Boolean =
        words[at + terms.lastIndex].startsWith(terms.last()) &&
            (FIRST until terms.lastIndex).all { words[at + it] == terms[it] }
}

/** What Fold keeps together: a word with its apostrophe, a time with its point, an emoji. Never the punctuation around it. */
private val piece =
    Regex(
        """(?:[^\s\p{Z}\p{P}]|(?<=[\p{L}\p{N}\p{M}])['‘’](?=[\p{L}\p{N}])""" +
            """|(?<=\p{Nd})[.:](?=\p{Nd})|[#*](?=\uFE0F?\u20E3))+""",
    )

private const val FIRST = 0
