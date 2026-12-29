package studio.script.compiler.lower

import studio.kernel.ContactId
import studio.kernel.Fold
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.LedgerBook.End
import studio.script.compiler.bind.LedgerBook.Paper
import studio.script.compiler.bind.LedgerBook.Who
import studio.script.compiler.bind.invalid
import studio.script.model.Cast
import studio.script.model.ir.FileContent
import studio.script.model.story.Held

/** One line of a register as a reader understands it. [held] is null when the line lies. */
internal data class PaperLine(
    val number: Int,
    val at: StoryInstant,
    val held: Held?,
)

/** Reads a register as its own ledger. The day comes from the file, and an hour that goes backwards is the next day. */
internal class PaperRows(
    private val paper: Paper,
    cast: Cast,
) {
    private val people =
        buildMap {
            for (contact in cast.contacts) {
                for (name in contact.aliases + contact.name) put(Fold.normalize(name), contact.id)
            }
        }
    private val problems = mutableListOf<Problem>()

    fun read(
        date: StoryDate,
        table: FileContent.Log.Table,
    ): Outcome<List<PaperLine>> {
        val strange = paper.forged.filter { it > table.rows.size }
        if (strange.isNotEmpty()) fault("There is no line ${strange.first()} to be forged")
        var last = StoryInstant(date, StoryClock(MIDNIGHT))
        val lines =
            table.rows.mapIndexedNotNull { index, row ->
                val from = last.next(row.time)
                last = from
                line(index.inc(), row, from)
            }
        return if (problems.isEmpty()) Outcome.Ok(lines) else Outcome.Err(problems.toList())
    }

    private fun line(
        number: Int,
        row: FileContent.Log.Row,
        from: StoryInstant,
    ): PaperLine? {
        if (number in paper.forged) return PaperLine(number, from, null)
        val by = person(number, row) ?: return null
        val until =
            when (val end = paper.end) {
                is End.After -> {
                    from + end.minutes.toLong()
                }

                is End.In -> {
                    val cell = row.cell(end.column) ?: return fault("Line $number has no column ${end.column}")
                    // A line without digits says that the thing is still there, however the paper puts it.
                    val clock = if (cell.any(Char::isDigit)) StoryClock.parse(cell).getOrNull() else null
                    if (clock == null && cell.any(Char::isDigit)) return fault("Line $number ends at no time: $cell")
                    clock?.let { from.next(it) }
                }
            }
        return PaperLine(number, from, Held(paper.subject.name, by, from, until, paper.given))
    }

    private fun person(
        number: Int,
        row: FileContent.Log.Row,
    ): ContactId? =
        when (val who = paper.who) {
            is Who.Always -> {
                who.person
            }

            is Who.In -> {
                val name = row.cell(who.column) ?: return fault("Line $number has no column ${who.column}")
                people[Fold.normalize(name)] ?: fault("Nobody in the cast signs as '$name' in line $number")
            }
        }

    private fun fault(message: String): Nothing? {
        problems.add(invalid(paper.ref, "$message of ${paper.file}", ProblemCode.BIND_FACT_INVALID))
        return null
    }

    private companion object {
        const val MIDNIGHT = 0
        const val DAY = 1_440L

        /** The first time this clock shows [clock] from here on, this minute included. */
        fun StoryInstant.next(clock: StoryClock): StoryInstant =
            StoryInstant(date, clock).let { if (it < this) it + DAY else it }

        fun FileContent.Log.Row.cell(column: Int): String? = (listOf(text) + cells).getOrNull(column)
    }
}
