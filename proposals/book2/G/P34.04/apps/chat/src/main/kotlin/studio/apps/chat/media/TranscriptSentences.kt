package studio.apps.chat.media

import studio.ui.phone.pick.WordPickerState

/** Use a stable message key including its transcript revision. All indices are zero-based. */
internal class TranscriptSentences<M : Any>(
    val message: M,
    sentences: List<String>,
    marksMs: List<Long>? = null,
) {
    data class Pin<M : Any>(val message: M, val sentence: Int)
    data class Position(val sentence: Int, val startMs: Long?)
    data class Phrase<M : Any>(val message: M, val words: String)

    val sentences = buildList { addAll(sentences) }
    val marksMs = marksMs?.let { buildList { addAll(it) } }

    init {
        require(this.sentences.isNotEmpty() && this.sentences.none(String::isBlank))
        this.marksMs?.let { marks ->
            require(marks.size == this.sentences.size && marks.first() >= 0)
            require((1 until marks.size).all { marks[it] > marks[it - 1] })
        }
    }

    fun pin(index: Int): Pin<M>? = if (index in sentences.indices) Pin(message, index) else null

    fun reopen(pin: Pin<M>): Position? {
        if (pin.message != message || pin.sentence !in sentences.indices) return null
        return Position(pin.sentence, marksMs?.get(pin.sentence))
    }

    fun highlighted(playing: Boolean, positionMs: Long): IntRange {
        if (!playing || positionMs < 0) return IntRange.EMPTY
        val found = marksMs?.binarySearch(positionMs) ?: return sentences.indices
        val index = if (found >= 0) found else -found - 2
        return if (index < 0) IntRange.EMPTY else index..index
    }

    /** Spans come from the measured sentence. Never reconstruct a submitted phrase by joining tokens. */
    fun words(index: Int, ranges: List<IntRange>): Picker? {
        val text = sentences.getOrNull(index) ?: return null
        val spans = buildList { addAll(ranges) }
        if (spans.isEmpty()) return null
        var next = 0
        for (span in spans) {
            if (span.isEmpty() || span.first < next || span.last > text.lastIndex) return null
            if (text[span.first].isLowSurrogate() || text[span.last].isHighSurrogate()) return null
            if (text.substring(next, span.first).any(Char::isLetterOrDigit) || text.substring(span).isBlank()) return null
            next = span.last + 1
        }
        if (text.substring(next).any(Char::isLetterOrDigit)) return null
        return Picker(text, spans)
    }

    inner class Picker internal constructor(private val text: String, private val spans: List<IntRange>) {
        val state = WordPickerState(spans.map(text::substring))

        fun phrase(): Phrase<M>? {
            val selected = state.range ?: return null
            val offsets = spans[selected.first].first..spans[selected.last].last
            return Phrase(message, text.substring(offsets))
        }
    }
}
