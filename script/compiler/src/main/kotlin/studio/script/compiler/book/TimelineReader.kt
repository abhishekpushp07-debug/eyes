package studio.script.compiler.book

import studio.kernel.EpisodeClock
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable.Clock
import studio.script.model.story.TimelineTable.Fact

/** Reads the file from top to bottom and says everything that is wrong at once. */
internal class TimelineReader(
    private val page: BookPage,
    private val names: BookNames,
    private val sources: BookSources,
    private val cameras: BookCameras,
) {
    private val clocks = mutableListOf<BookClock>()
    private val named = mutableSetOf<String>()
    private val said = mutableMapOf<Triple<Target, LaneId, StoryInstant>, BookFact>()

    /** The clock that prints every time of a paper. */
    private val printed = mutableMapOf<String, String>()

    fun read(): TimelineBook {
        page.top.only(TABLES)
        page.top.rows("clock", CLOCK).forEach(::clock)
        val calls = CallRecordBook(names, sources) { printed[it.value] }
        val records = page.top.rows("calls", CallRecordBook.KEYS).mapNotNull(calls::read)
        for (stated in records.flatMap { it.facts }) said[stated.key()] = stated
        val facts = page.top.rows("fact", FACT).mapNotNull(::fact)
        alone(facts + records.flatMap { it.facts })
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
        clocks.add(BookClock(row, Clock(id, name, offset, found.target), found.home, sources.heard(found)))
    }

    private fun offset(row: BookRow): Int? {
        val ways = listOf(FAST, SLOW, CAMERA).filter { it in row }
        if (ways.size != LEAST) {
            return row.say(ways.lastOrNull() ?: "id", "Write one: fast = 7, slow = 7, or camera = \"wall/camera\"")
        }
        if (CAMERA in row) return cameras.offset(row, CAMERA)
        val key = if (FAST in row) FAST else SLOW
        val minutes = row.minutes(key, LEAST, TWO_DAYS) ?: return null
        return if (key == FAST) -minutes else minutes
    }

    private fun paper(
        row: BookRow,
        clock: String?,
    ) {
        for (kind in listOf("log", "doc")) {
            val written = row.textOrNull(kind, "register") ?: continue
            val file = sources.papers.paper(kind, written)?.value
            when {
                file == null -> {
                    row.say(
                        kind,
                        "files.toml has no $kind \"$written\". It has ${sources.papers.names(kind)}",
                    )
                }

                clock == null -> {}

                printed.putIfAbsent(
                    file,
                    clock,
                ) != null -> {
                    row.say(kind, "\"$file\" has a clock already: ${printed[file]}")
                }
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
        val clock = dial(row, found)
        val about = row.about(ABOUT, found)
        if (lane == null || at == null || lasts == null || about == null) return null
        return once(row, BookFact(row.ref, found, Fact(found.target, lane, at, lasts, place, clock, about)))
    }

    /**
     * A slip in a date would make the night years long. Nothing tells of a day after the one on which it is found, and
     * an old night has more than one witness, so a witness alone in another year is a slip. What a paper prints
     * itself stands under one date and is told once; a day that the writer has written stands for itself.
     */
    private fun alone(facts: List<BookFact>) {
        for (words in facts.groupBy { it.witness to it.writtenDay }.values) {
            val first = words.first()
            val noon = sources.noon(first.found.home)
            val others = facts.filter { it.witness != first.witness }.map { it.fact }
            val late = words.find { it.fact.last > noon + TWO_DAYS.toLong() }
            if (late != null) {
                page.say(late.ref, "It is on ${late.fact.last.date}, and the player finds it on ${noon.date} already")
            } else if (words.none { it.fact.near(noon) || it.fact.meets(others) }) {
                page.say(
                    first.ref,
                    "It is on ${first.fact.at.date}, and nothing else of this book is within two days of it. $WAY_OUT",
                )
            }
        }
    }

    private fun Fact.meets(others: List<Fact>) = others.any { it.near(at) || near(it.at) }

    private val BookFact.witness: Any get() = found.paper ?: fact.source

    /** The day, unless the paper prints this very moment itself. */
    private val BookFact.writtenDay: StoryDate? get() = fact.at.date.takeIf { fact.at != found.at }

    private val Fact.last: StoryInstant get() = at + lasts.toLong()

    private fun Fact.near(minute: StoryInstant): Boolean =
        minute >= at + -TWO_DAYS.toLong() && minute <= last + TWO_DAYS.toLong()

    /** The same words of the same thing twice are one. Two different words about one minute cannot both be meant. */
    private fun once(
        row: BookRow,
        fact: BookFact,
    ): BookFact? {
        val first = said.putIfAbsent(fact.key(), fact)
        if (first == null || first.fact == fact.fact) return fact
        return row.say(
            "source",
            "Line ${first.ref.line} says something else of this thing and this minute. Keep one of the two",
        )
    }

    private fun BookFact.key() = Triple(fact.source, fact.lane, fact.at)

    /** A message speaks for its sender. A wrong source is told already, and who speaks may well stand in it. */
    private fun lane(
        row: BookRow,
        found: Found?,
    ): LaneId? {
        if (WHO in row || (found != null && found.by == null)) return named(row, found)
        val by = found?.by ?: return null
        if (names.hides(found.target, by)) return row.say("source", "Nobody knows whose number this is. $TELLS_OF")
        return names.lanes.find { it.contact == by }?.id
            ?: row.say("source", "The cast has nobody who writes this. Say who = \"...\"")
    }

    /** The line of the one behind a number would say whose number it is, long before the story does. */
    private fun named(
        row: BookRow,
        found: Found?,
    ): LaneId? {
        val lane = names.lane(row, WHO) ?: return null
        val by = found?.by
        val shown = by == null || lane.value != by.value || !names.hides(found.target, by)
        return if (shown) lane else row.say(WHO, "This tells the player whose number it is. $TELLS_OF")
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
        val date = stamp.day ?: day?.takeIf { stamp.clock.minuteOfDay >= MORNING }
        if (date != null) return StoryInstant(date, stamp.clock)
        val unsure = if (day == null) "" else "This is the night before the $day or the one after it. "
        val meant = if (day == null) day(found) else (StoryInstant(day, stamp.clock) + A_DAY).date.toString()
        return row.say(AT, "${unsure}Write the day too: at = \"$meant · ${stamp.clock}\"")
    }

    private fun lasts(
        row: BookRow,
        at: StoryInstant,
    ): Int? {
        if (UNTIL in row && LASTS in row) return row.say(LASTS, "Write until or lasts, not both")
        val key = if (UNTIL in row) UNTIL else LASTS
        val minutes =
            if (key == UNTIL) {
                ends(row, at)
            } else if (LASTS in row) {
                row.minutes(LASTS, LEAST)
            } else {
                NONE
            }
        if (minutes != null && minutes > A_MONTH) return row.say(key, "Nothing vouches for more than a month")
        return minutes
    }

    private fun ends(
        row: BookRow,
        at: StoryInstant,
    ): Int? {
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
        found: Found?,
    ): String? {
        val printed = found?.paper?.let { printed[it.value] }
        val clock = row.textOrNull(DIAL, "gate") ?: return printed
        return when {
            found?.by != null -> {
                row.say(
                    DIAL,
                    "A message shows the time of the player's own phone. Take this line away",
                )
            }

            printed != null -> {
                row.say(DIAL, "The clock of this paper is \"$printed\" already. Take this line away")
            }

            clock in named -> {
                clock
            }

            named.isEmpty() -> {
                row.say(DIAL, "This book has no [[clock]]. Add one, or take this line away")
            }

            else -> {
                row.say(DIAL, "No [[clock]] is called \"$clock\". Write one of ${named.joinToString()}")
            }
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
        const val A_DAY = 1_440L

        /** Before six a night has not ended, and whoever writes only the hour may mean either day. */
        const val MORNING = 360
        const val TELLS_OF =
            "Say who it tells of, with who = \"...\". If that is the one who writes, give the number a [[lane]] of its own"
        const val NONE = 0
        const val LEAST = 1
        const val WAY_OUT = "Correct its date, or let a second paper, clue or message tell of that night too"
        const val TWO_DAYS = 2_880
        const val A_MONTH = 44_640
        const val DOT = " · "
        const val WHO = "who"
        const val AT = "at"
        const val UNTIL = "until"
        const val LASTS = "lasts"
        const val DIAL = "clock"
        const val ABOUT = "about"
        const val FAST = "fast"
        const val CAMERA = "camera"
        const val SLOW = "slow"
        const val SHORTEST = "shortest"
        val TABLES = setOf("lane", "clock", "road", "fact", "calls", SHORTEST)
        val CLOCK = setOf("id", "name", FAST, SLOW, CAMERA, "log", "doc", "learned")
        val FACT = setOf("source", WHO, "place", AT, UNTIL, LASTS, DIAL, ABOUT)
    }
}
