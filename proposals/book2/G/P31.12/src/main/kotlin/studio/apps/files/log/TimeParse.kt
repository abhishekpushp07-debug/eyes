package studio.apps.files.log

import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant

internal data class RowTime(val from: StoryInstant, val to: StoryInstant = from) {
    init { require(from <= to) }
}

/** Call once per declared time cell at lowering. Supply the validated story day and literal range word. */
internal object TimeParse {
    fun parse(raw: String, day: StoryDate, rangeWord: String): RowTime? {
        fun instant(value: String) = StoryClock.parse(value.trim()).getOrNull()?.let { StoryInstant(day, it) }

        instant(raw)?.let { return RowTime(it) }
        val word = rangeWord.trim()
        if (word.isEmpty()) return null
        val text = raw.trim()
        val split = text.indexOfFirst { it.isWhitespace() }
        if (split < 0) return null
        val rest = text.substring(split).trimStart()
        if (!rest.startsWith(word) || rest.getOrNull(word.length)?.isWhitespace() != true) return null
        val from = instant(text.substring(0, split)) ?: return null
        val to = instant(rest.substring(word.length)) ?: return null
        return if (from <= to) RowTime(from, to) else null
    }
}
