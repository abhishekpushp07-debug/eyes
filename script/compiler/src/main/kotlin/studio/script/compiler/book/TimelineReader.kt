package studio.script.compiler.book

import studio.kernel.EpisodeClock
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable.Clock
import studio.script.model.story.TimelineTable.Fact

/** Reads the file from top to bottom and says everything that is wrong at once. */
internal class TimelineReader(
    private val page: BookPage,
    private val names: BookNames,
    private val sources: BookSources,
) {
    private val clocks = mutableListOf<BookClock>()
    private val named = mutableSetOf<String>()

    /** The clock that prints every time of a paper. */
    private val printed = mutableMapOf<String, String>()

    fun read(): TimelineBook {
        page.top.only(TABLES)
        page.top.rows("clock", CLOCK).forEach(::clock)
        val calls = CallRecordBook(names, sources) { printed[it.value] }
        val records = page.top.rows("calls", CallRecordBook.KEYS).mapNotNull(calls::read)
        val facts = page.top.rows("fact", FACT).mapNotNull(::fact)
        names.checkRoads()
        val shortest = if (SHORTEST in page.top) page.top.minutes(SHORTEST, LEAST) else null
        return TimelineBook(names, sources.order, clocks, facts + records.flatMap { it.facts }, records, shortest)
    }

    private fun clock(row: BookRow) {
        val id = row.text("id", "gate")
        // Named even when the rest of the row is wrong, so that one mistake is told once.
        val first = id == null || named.add(id)
        val name = row.text("name", "The gate register")
        val offset = offset(row)
        paper(row, id)
        val told = row.text("learned", "message(thread, 21:05, \"first words\")")
        val found = told?.let { raw -> sources.find(raw) { row.say("learned", it) } }
        if (!first) row.say("id", "A clock above is called \"$id\" already")
        if (id == null || name == null || offset == null || found == null) return
        clocks.add(BookClock(Clock(id, name, offset, found.target), found.home))
    }

    private fun offset(row: BookRow): Int? {
        if ((FAST in row) == (SLOW in row)) {
            return row.say(if (SLOW in row) SLOW else "id", "Write how many minutes it is wrong: fast = 7 or slow = 7")
        }
        return if (FAST in row) row.minutes(FAST, LEAST)?.unaryMinus() else row.minutes(SLOW, LEAST)
    }

    private fun paper(
        row: BookRow,
        clock: String?,
    ) {
        for (kind in listOf("log", "doc")) {
            val written = row.textOrNull(kind, "register") ?: continue
            val file = sources.paper(kind, written)?.value
            when {
                file == null -> row.say(kind, "files.toml has no $kind \"$written\". It has ${sources.papers(kind)}")

                clock == null -> Unit

                printed.putIfAbsent(
                    file,
                    clock,
                ) != null -> row.say(kind, "\"$file\" has a clock already: ${printed[file]}")
            }
        }
    }

    private fun fact(row: BookRow): BookFact? {
        val source = row.text("source", "pin(P01)")
        val found = source?.let { raw -> sources.find(raw) { row.say("source", it) } }
        val lane = lane(row, found)
        val place = names.place(row, "place")
        val at = found?.let { begin(row, it) }
        val lasts = at?.let { lasts(row, it) }
        val clock = dial(row, found?.paper?.let { printed[it.value] })
        if (lane == null || at == null || lasts == null) return null
        return BookFact(row.ref, found, Fact(found.target, lane, at, lasts, place, clock))
    }

    /** A message speaks for its sender. A wrong source is told already, and who speaks may well stand in it. */
    private fun lane(
        row: BookRow,
        found: Found?,
    ): LaneId? {
        if (WHO in row || (found != null && found.by == null)) return names.lane(row, WHO)
        val by = found?.by ?: return null
        return names.lanes.find { it.contact == by }?.id
            ?: row.say("source", "The cast has nobody who writes this. Say who = \"...\"")
    }

    /** What the thing itself prints is never written twice: the two could differ. */
    private fun begin(
        row: BookRow,
        found: Found,
    ): StoryInstant? {
        if (found.at != null) {
            return if (AT in row) row.say(AT, "It says ${found.at.clock} itself. Take this line away") else found.at
        }
        val day = found.day
        val example = if (day == null) "${day(found)} · 21:05" else "21:05"
        val stamp =
            row.text(AT, example)?.let(::stamp)
                ?: return if (AT in row) row.say(AT, "Write at = \"$example\"") else null
        val date = stamp.day ?: day ?: return row.say(AT, "Write the day too: at = \"${day(found)} · ${stamp.clock}\"")
        return StoryInstant(date, stamp.clock)
    }

    private fun lasts(
        row: BookRow,
        at: StoryInstant,
    ): Int? {
        if (UNTIL !in row) return if (LASTS in row) row.minutes(LASTS, LEAST) else NONE
        if (LASTS in row) return row.say(LASTS, "Write until or lasts, not both")
        val end = row.text(UNTIL, "21:30") ?: return null
        val stamp = stamp(end) ?: return row.say(UNTIL, "Write until = \"21:30\"")
        // A time far behind the first one is the next morning, as everywhere in a script.
        val until =
            stamp.day?.let { StoryInstant(it, stamp.clock) }
                ?: EpisodeClock.assign(at.date, listOf(at.clock, stamp.clock)).value.last()
        val minutes = (until - at).toInt()
        return if (minutes < NONE) row.say(UNTIL, "It begins at ${at.clock}, so it cannot end at $end") else minutes
    }

    private fun dial(
        row: BookRow,
        printed: String?,
    ): String? {
        val clock = row.textOrNull(DIAL, "gate") ?: return printed
        return when {
            printed != null -> row.say(DIAL, "The clock of this paper is \"$printed\" already. Take this line away")
            clock in named -> clock
            named.isEmpty() -> row.say(DIAL, "This book has no [[clock]]. Add one, or take this line away")
            else -> row.say(DIAL, "No [[clock]] is called \"$clock\". Write one of ${named.joinToString()}")
        }
    }

    private class Stamp(
        val day: StoryDate?,
        val clock: StoryClock,
    )

    private fun stamp(raw: String): Stamp? {
        val clock = StoryClock.parse(raw.substringAfter(DOT)).getOrNull() ?: return null
        if (DOT !in raw) return Stamp(null, clock)
        return StoryDate.parse(raw.substringBefore(DOT)).getOrNull()?.let { Stamp(it, clock) }
    }

    private fun day(found: Found) = sources.date(found.home.origin)

    private companion object {
        const val NONE = 0
        const val LEAST = 1
        const val DOT = " · "
        const val WHO = "who"
        const val AT = "at"
        const val UNTIL = "until"
        const val LASTS = "lasts"
        const val DIAL = "clock"
        const val FAST = "fast"
        const val SLOW = "slow"
        const val SHORTEST = "shortest"
        val TABLES = setOf("lane", "clock", "road", "fact", "calls", SHORTEST)
        val CLOCK = setOf("id", "name", FAST, SLOW, "log", "doc", "learned")
        val FACT = setOf("source", WHO, "place", AT, UNTIL, LASTS, DIAL)
    }
}
