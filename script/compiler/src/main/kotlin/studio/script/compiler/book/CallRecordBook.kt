package studio.script.compiler.book

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.AssetId
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.DocBinding
import studio.script.compiler.bind.FileEntry
import studio.script.model.ir.LogRowTarget
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable.Fact

/** An operator's list of calls: an ordinary log for whoever reads it, and one fact a row for the phone it is about. */
internal class CallRecord(
    val home: Home,
    val paper: DocBinding,
    val facts: List<BookFact>,
)

/** A row as it is printed: [words] are its way, number, length and tower. */
private class Call(
    val row: BookRow,
    val time: StoryClock,
    val words: List<String>,
    val minutes: Int,
    val tower: String?,
) {
    val nextDay = row.flag(NEXT_DAY)
}

private const val NEXT_DAY = "next_day"

/** [printed] knows the clock that prints the times of a paper. */
internal class CallRecordBook(
    private val names: BookNames,
    private val sources: BookSources,
    private val printed: (AssetId) -> String?,
) {
    fun read(row: BookRow): CallRecord? {
        val file = file(row)
        val lane = owner(row)
        val lines = row.rows(ROWS, CALL)
        if (lines.isEmpty()) return row.say(ROWS, "Write a row for each call: { time = \"21:05\", way = \"out\", ... }")
        val calls = lines.mapNotNull(::call)
        val towers = towers(row, lines)
        val saved = saved(row, lines)
        if (file == null || lane == null || calls.isEmpty() || calls.size < lines.size) return null
        val home = sources.papers.home(file) { row.say("id", it) } ?: return null
        val times = times(calls, file.details.date) ?: return null
        val end = times.zip(calls) { at, call -> at + call.minutes.toLong() }.max()
        sources.far(home, times.first(), end)?.let { return row.say("id", "$it. Check its date in files.toml") }
        val id = file.link.value
        val paper = BindingBlock(paper(id, calls, saved), row.ref)
        if (!sources.papers.add(paper, home.origin, times)) {
            return row.say("id", "A log is called \"$id\" already. Give this one its own id")
        }
        val facts =
            calls.mapIndexed { index, call ->
                val target = LogRowTarget(file.id, index.inc())
                val found = Found(target, home, call.words.joinToString(" · "), times[index], paper = file.id)
                val place = towers[call.tower]
                BookFact(call.row.ref, found, Fact(target, lane, times[index], call.minutes, place, printed(file.id)))
            }
        return CallRecord(home, DocBinding("log", id, paper), facts)
    }

    private fun file(row: BookRow): FileEntry? {
        val id = row.text("id", "red-phone-calls") ?: return null
        return sources.papers.showing(id)
            ?: row.say("id", "No file shows it. Add a log with log = \"$id\" to files.toml")
    }

    /** A phone is not the hand that held it, so its calls say nothing about a person. */
    private fun owner(row: BookRow): LaneId? {
        val lane = names.lane(row, OF) ?: return null
        return lane.takeIf(names::thing)
            ?: row.say(
                OF,
                "A record speaks for a phone and not for a person. Add a [[lane]] for the phone and name it here",
            )
    }

    private fun towers(
        row: BookRow,
        lines: List<BookRow>,
    ): Map<String, PlaceId> {
        val places = row.words("places") ?: return emptyMap()
        val named = lines.mapNotNull { it.glimpse(TOWER) }.toSet()
        for (tower in places.keys - named) places.say(tower, "No row names \"$tower\". Write a tower as the rows do")
        return places.keys.mapNotNull { tower -> names.place(places, tower)?.let { tower to it } }.toMap()
    }

    /** Which numbers the phone itself knows by name. The others stay numbers, whoever the cast says they are. */
    private fun saved(
        row: BookRow,
        lines: List<BookRow>,
    ): Map<String, String> {
        val names = row.words("saved") ?: return emptyMap()
        val printed = lines.mapNotNull { it.glimpse(NUMBER) }
        return names.keys
            .filter { number ->
                if (number !in printed) names.say(number, "No row prints \"$number\". Write a number as the rows do")
                number in printed && this.names.contact(names, number) != null
            }.associateWith { names.text(it, "contact").orEmpty() }
    }

    private fun call(row: BookRow): Call? {
        val time = row.text(TIME, "21:05")?.let { StoryClock.parse(it).getOrNull() ?: row.say(TIME, "Write 21:05") }
        val way = way(row)
        val number = row.text(NUMBER, "+44 001")
        val (length, minutes) = way?.let { length(row, it) } ?: return null
        if (time == null || number == null) return null
        val tower = row.textOrNull(TOWER, "Tower 3")
        return Call(row, time, listOf(way, number, length, tower ?: BLANK), minutes, tower)
    }

    private fun way(row: BookRow): String? {
        val way = row.text(WAY, OUT) ?: return null
        return if (way in WAYS) way else row.say(WAY, "Write $OUT, $IN or $MISSED")
    }

    /** As printed, and in whole minutes: a paper that says 4:32 vouches for four. */
    private fun length(
        row: BookRow,
        way: String,
    ): Pair<String, Int>? {
        if (way == MISSED) return if (LENGTH in row) row.say(LENGTH, "A missed call has no length") else BLANK to NONE
        val written = row.text(LENGTH, "4:32") ?: return null
        val (hours, rest, minutes) =
            SPAN.matchEntire(written)?.destructured
                ?: return row.say(LENGTH, "Write minutes and seconds, as in 4:32, or 1:04:32 with an hour")
        return written to (hours.toIntOrNull() ?: NONE) * HOUR + (rest + minutes).toInt()
    }

    private fun times(
        calls: List<Call>,
        date: StoryDate,
    ): List<StoryInstant>? {
        val start = StoryInstant(date, StoryClock(NONE))
        val times = mutableListOf<StoryInstant>()
        for (call in calls) {
            val above = times.lastOrNull()
            val at = if (above == null) start + call.time.minuteOfDay.toLong() else below(start, above, call)
            if (above != null && at < above) {
                return call.row.say(
                    TIME,
                    "${call.time} stands below ${above.clock}. Put the rows in the order of time, or write $NEXT_DAY = true",
                )
            }
            if (at >=
                start + TWO_DAYS
            ) {
                return call.row.say(TIME, "A record may pass midnight once. Begin a new one here")
            }
            times.add(at)
        }
        if (calls.first().nextDay) return calls.first().row.say(NEXT_DAY, "The first row is of the day of the paper")
        return times
    }

    /** Ten hours back and more is the next day, as everywhere in a script, and so it is when the row says so. */
    private fun below(
        start: StoryInstant,
        above: StoryInstant,
        call: Call,
    ): StoryInstant {
        if (call.nextDay) return StoryInstant(above.date, call.time) + A_DAY
        val earliest = maxOf(start, above + TEN_HOURS_BACK)
        return earliest + (call.time.minuteOfDay - earliest.clock.minuteOfDay).mod(A_DAY)
    }

    private fun paper(
        id: String,
        calls: List<Call>,
        saved: Map<String, String>,
    ): JsonObject {
        val rows =
            calls.map { call ->
                val cells = call.words.drop(WAY_CELL).map(::JsonPrimitive)
                JsonObject(
                    mapOf(
                        TIME to JsonPrimitive(call.time.format()),
                        "text" to JsonPrimitive(call.words.first()),
                        "cells" to JsonArray(cells),
                    ),
                )
            }
        return buildJsonObject {
            put("id", id)
            put(FORM, CALLS)
            put("columns", JsonArray(COLUMNS.map(::JsonPrimitive)))
            if (saved.isNotEmpty()) put("saved", JsonObject(saved.mapValues { JsonPrimitive(it.value) }))
            put(ROWS, JsonArray(rows))
        }
    }

    companion object {
        /** Tells a reader that knows call records that this log is one. The others show it as any log. */
        const val FORM = "form"
        const val CALLS = "calls"
        val KEYS = setOf("id", "of", "places", "saved", "rows")
        private const val ROWS = "rows"
        private const val OF = "of"
        private const val TIME = "time"
        private const val WAY = "way"
        private const val LENGTH = "length"
        private const val TOWER = "tower"
        private const val OUT = "out"
        private const val IN = "in"
        private const val MISSED = "missed"
        private const val BLANK = "–"
        private const val NONE = 0
        private const val HOUR = 60
        private const val A_DAY = 1_440L
        private const val TWO_DAYS = 2_880L
        private const val TEN_HOURS_BACK = -600L
        private const val NUMBER = "number"
        private const val WAY_CELL = 1
        private val WAYS = listOf(OUT, IN, MISSED)
        private val COLUMNS = listOf("Number", "Length", "Tower")
        private val CALL = setOf(TIME, WAY, NUMBER, LENGTH, TOWER, NEXT_DAY)
        private val SPAN = Regex("""(?:(\d{1,2}):([0-5]\d)|(\d{1,3})):[0-5]\d""")
    }
}
