package studio.engine.query

import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant

/** Use each item's story date, including seeded history. Device clocks and time zones never enter here. */
internal object DayBreaks {
    private const val MIDNIGHT = 0
    private const val PREVIOUS_MINUTE = -1L
    private const val TODAY = "chat.today"
    private const val YESTERDAY = "chat.yesterday"
    private val defaults = Lexicon(mapOf(TODAY to "Today", YESTERDAY to "Yesterday"))

    fun before(
        previous: StoryDate?,
        date: StoryDate,
        firstSeq: Long,
    ): TimelineRow.DateRow? = if (previous == date) null else TimelineRow.DateRow(date, firstSeq)

    fun insert(
        items: Iterable<TimelineRow.Item>,
        dateOf: (TimelineRow.Item) -> StoryDate,
    ): List<TimelineRow> =
        buildList {
            var previous: StoryDate? = null
            for (item in items) {
                val date = dateOf(item)
                before(previous, date, item.seq)?.let { add(it) }
                add(item)
                previous = date
            }
        }

    /** Replace the formatter, not the row snapshots, when the story date or locale changes. */
    class Labels(
        private val today: StoryDate,
        lexicon: Lexicon,
    ) {
        private val yesterday = (StoryInstant(today, StoryClock(MIDNIGHT)) + PREVIOUS_MINUTE).date
        private val words = Lexicon.layered(defaults, lexicon)

        fun label(date: StoryDate): String =
            when (date) {
                today -> words.text(TODAY)
                yesterday -> words.text(YESTERDAY)
                else -> date.format()
            }
    }
}
