package studio.engine.find

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import studio.script.model.story.Excerpt
import studio.script.model.story.Spelling

/** Searching inside one paper: where a word stands, how often, and that it stands nowhere. */
public object Finds {
    /** Characters [start] until [end] of the one-based [line], in the words as they are written. */
    public data class Span(
        val line: Int,
        val start: Int,
        val end: Int,
    )

    /** One place. It has a second span only where the words run over the end of a line. */
    public data class Place(
        val spans: ImmutableList<Span>,
    ) {
        val line: Int get() = spans.first().line
    }

    /**
     * [places] are on the pages the phone shows. [count] is the number for the whole paper, or null when the phone cannot know it because it holds
     * only a part and nobody stated a number. Zero is an answer; null is not.
     */
    public data class Found(
        val places: ImmutableList<Place>,
        val count: Int?,
        val pages: Int?,
    ) {
        /** A shown place always wins over a stated zero, which the compiler refuses. */
        val nowhere: Boolean get() = count == NONE && places.isEmpty()

        /** The first place at or after a line, for a reader who stands somewhere; past the last one it begins again. */
        public fun from(line: Int): Int = places.indexOfFirst { it.line >= line }.coerceAtLeast(NONE)
    }

    /** One paper of so many [lines], read once for any number of searches. Build it off the main thread. */
    public class Paper internal constructor(
        public val lines: Int,
        private val words: List<Word>,
        private val flows: Boolean,
        private val excerpt: Excerpt?,
    ) {
        /** Null for no words at all: an empty field has not found nothing. The last word may still be growing. */
        public fun find(text: String): Found? {
            val terms = Spelling.tokens(text).ifEmpty { return null }
            val places = ArrayList<Place>()
            var at = NONE
            while (at + terms.size <= words.size) {
                if (stands(terms, at)) {
                    places += place(at, terms.size)
                    at += terms.size
                } else {
                    at++
                }
            }
            val count = if (excerpt == null) places.size else excerpt.count(text)
            return Found(places.toPersistentList(), count, excerpt?.pages)
        }

        private fun stands(
            terms: List<String>,
            at: Int,
        ): Boolean {
            val last = terms.lastIndex
            if (!words[at + last].text.startsWith(terms[last])) return false
            if (!flows && words[at].span.line != words[at + last].span.line) return false
            return (NONE until last).all { words[at + it].text == terms[it] }
        }

        private fun place(
            at: Int,
            size: Int,
        ): Place =
            Place(
                words
                    .subList(at, at + size)
                    .groupBy { it.span.line }
                    .map { (line, parts) -> Span(line, parts.first().span.start, parts.last().span.end) }
                    .toImmutableList(),
            )
    }

    /**
     * [lines] as the reader numbers them, across all pages. Words may run over the end of a line in a paper that [flows]; the rows of a log do not.
     * [excerpt] is given when the phone holds only a part of the paper.
     */
    public fun paper(
        lines: List<String>,
        flows: Boolean = true,
        excerpt: Excerpt? = null,
    ): Paper = Paper(lines.size, lines.flatMapIndexed { index, line -> line.words(index.inc()) }, flows, excerpt)

    private const val NONE = 0
}
