package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.FileContent
import studio.script.model.story.Held
import studio.script.model.story.Paper

/** One line of a register as a reader understands it. [held] is null when the line lies. */
internal data class PaperLine(
    val number: Int,
    val at: StoryInstant,
    val held: Held?,
)

/**
 * Reads a register as its own ledger, so page and truth cannot drift apart. The day comes from the file, and an hour that
 * goes backwards is the next day. What a line does not say goes to [fault].
 */
internal class PaperLines(
    private val paper: Paper,
    cast: Cast,
    private val fault: (String) -> Unit,
) {
    private val people =
        buildMap {
            for (contact in cast.contacts) {
                for (name in contact.aliases + contact.name) put(Fold.normalize(name), contact.id)
            }
        }

    fun read(
        date: StoryDate,
        table: FileContent.Log.Table,
    ): List<PaperLine> {
        paper.forged.firstOrNull { it !in FIRST..table.rows.size }?.let { fault("There is no line $it to be forged") }
        var last = StoryInstant(date, StoryClock(MIDNIGHT))
        return table.rows.mapIndexedNotNull { index, row ->
            val from = last.next(row.time)
            last = from
            line(index.inc(), row, from)
        }
    }

    private fun line(
        number: Int,
        row: FileContent.Log.Row,
        from: StoryInstant,
    ): PaperLine? {
        if (number in paper.forged) return PaperLine(number, from, null)
        val by = paper.by ?: person(number, row) ?: return null
        val until = paper.covers?.let { from + it.toLong() } ?: until(number, row, from)
        return PaperLine(number, from, Held(paper.subject, by, from, until, paper.given))
    }

    private fun person(
        number: Int,
        row: FileContent.Log.Row,
    ): ContactId? {
        val name = cell(number, row, paper.who) ?: return null
        val person = people[Fold.normalize(name)]
        if (person == null) fault("Nobody in the cast signs as '$name' in line $number")
        return person
    }

    /** A cell without digits says that the thing is still there, however the paper puts it. */
    private fun until(
        number: Int,
        row: FileContent.Log.Row,
        from: StoryInstant,
    ): StoryInstant? {
        val cell = cell(number, row, paper.until)?.takeIf { it.any(Char::isDigit) } ?: return null
        val clock = StoryClock.parse(cell).getOrNull()
        if (clock == null) fault("Line $number ends at no time: $cell")
        return clock?.let { from.next(it) }
    }

    private fun cell(
        number: Int,
        row: FileContent.Log.Row,
        column: Int?,
    ): String? {
        val text = column?.let { (listOf(row.text) + row.cells).getOrNull(it) }
        if (text == null) fault("Line $number has no column $column")
        return text
    }

    private companion object {
        const val FIRST = 1
        const val MIDNIGHT = 0
        const val DAY = 1_440L

        /** The first time this clock shows [clock] from here on, this minute included. */
        fun StoryInstant.next(clock: StoryClock): StoryInstant =
            StoryInstant(date, clock).let { if (it < this) it + DAY else it }
    }
}

/** What the paper is about, by its own name. */
internal val Paper.subject: String get() = thing ?: place.orEmpty()
