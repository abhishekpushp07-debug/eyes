package studio.script.compiler.book

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.EpisodeClock
import studio.kernel.PlaceId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.DocBinding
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
)

/** [printed] knows the clock that prints the times of a paper. */
internal class CallRecordBook(
    private val names: BookNames,
    private val sources: BookSources,
    private val printed: (AssetId) -> String?,
) {
    fun read(row: BookRow): CallRecord? {
        val id = row.text("id", "red-phone-calls")
        val lane = owner(row)
        val lines = row.rows(ROWS, CALL)
        if (lines.isEmpty()) row.say(ROWS, "Write a row for each call: { time = \"21:05\", way = \"out\", ... }")
        val calls = lines.mapNotNull(::call)
        val towers = towers(row, lines)
        val file = id?.let(sources::showing)
        if (id != null && file == null) row.say("id", "No file shows it. Add a log with log = \"$id\" to files.toml")
        val home = file?.let(sources::home)
        if (home == null || lane == null || calls.isEmpty() || calls.size < lines.size) return null
        val times = times(calls, file.details.date) ?: return null
        val paper = BindingBlock(paper(id, calls), row.ref)
        if (!sources.add(
                "log",
                paper,
            )
        ) {
            return row.say("id", "A log is called \"$id\" already. Give this one its own id")
        }
        val facts =
            calls.mapIndexed { index, call ->
                val target = LogRowTarget(file.id, index.inc())
                val place = call.tower?.let(towers::get)
                val found = Found(target, home, call.words.joinToString(" · "), times[index], paper = file.id)
                BookFact(call.row.ref, found, Fact(target, lane, times[index], call.minutes, place, printed(file.id)))
            }
        return CallRecord(home, DocBinding("log", id, paper), facts)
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
        val named = lines.mapNotNull { if (TOWER in it) it.text(TOWER, TOWER) else null }.toSet()
        for (tower in places.keys - named) places.say(tower, "No row names \"$tower\". Write a tower as the rows do")
        return places.keys.mapNotNull { tower -> names.place(places, tower)?.let { tower to it } }.toMap()
    }

    private fun call(row: BookRow): Call? {
        val time = row.text(TIME, "21:05")?.let { StoryClock.parse(it).getOrNull() ?: row.say(TIME, "Write 21:05") }
        val way =
            row.text(WAY, WAYS.first())?.let {
                if (it in
                    WAYS
                ) {
                    it
                } else {
                    row.say(WAY, "Write $OUT, $IN or $MISSED")
                }
            }
        val number = row.text("number", "+44 001")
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
        val (hours, minutes) =
            SPAN.matchEntire(written)?.destructured ?: return row.say(LENGTH, "Write minutes and seconds, as in 4:32")
        return written to (hours.toIntOrNull() ?: NONE) * HOUR + minutes.toInt()
    }

    private fun times(
        calls: List<Call>,
        date: StoryDate,
    ): List<StoryInstant>? {
        val times = EpisodeClock.assign(date, calls.map { it.time }).value
        val late = StoryInstant(date, StoryClock(NONE)) + TWO_DAYS
        for ((index, call) in calls.withIndex()) {
            if (times[index] >= late) return call.row.say(TIME, "A record may pass midnight once. Begin a new one here")
            val above = times.getOrNull(index.dec()) ?: continue
            if (times[index] < above) {
                return call.row.say(TIME, "${call.time} stands below ${above.clock}. Put the rows in the order of time")
            }
        }
        return times
    }

    private fun paper(
        id: String,
        calls: List<Call>,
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
        val columns = JsonArray(COLUMNS.map(::JsonPrimitive))
        return JsonObject(
            mapOf(
                "id" to JsonPrimitive(id),
                FORM to JsonPrimitive(CALLS),
                "columns" to columns,
                ROWS to JsonArray(rows),
            ),
        )
    }

    companion object {
        /** Tells a reader that knows call records that this log is one. The others show it as any log. */
        const val FORM = "form"
        const val CALLS = "calls"
        val KEYS = setOf("id", "of", "places", "rows")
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
        private const val TWO_DAYS = 2_880L
        private const val WAY_CELL = 1
        private val WAYS = listOf(OUT, IN, MISSED)
        private val COLUMNS = listOf("Number", "Length", "Tower")
        private val CALL = setOf(TIME, WAY, "number", LENGTH, TOWER)
        private val SPAN = Regex("""(?:(\d{1,2}):(?=\d\d:))?(\d{1,3}):[0-5]\d""")
    }
}
