package studio.engine.search

import studio.engine.query.RecordingRow
import studio.kernel.Fold
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Target

/** One director-owned projection per selected episode. Rebuild from committed reveals on load. */
internal class RecordingIndex {
    class Take internal constructor(val thread: ThreadId, val place: String)
    data class Speech(val take: Take, val offsetMs: Long, val text: String) {
        fun target(): Target.Message? =
            Fold.normalize(text).takeIf { it.isNotBlank() }?.let { Target.Message(take.thread, it) }
    }
    data class Result(val hit: Hit<ThreadId>, val speech: Speech?)

    private var index = SearchIndex.empty<ThreadId>()
    private val lines = mutableMapOf<SearchEntry<ThreadId>, Speech>()
    private var active: Take? = null
    private var previousOffset = 0L
    private var lastSeq = -1L

    fun start(thread: ThreadId, place: String): Take {
        check(active == null)
        require(place.isNotBlank())
        previousOffset = 0L
        return Take(thread, place).also { active = it }
    }

    fun reveal(take: Take, seq: Long, at: StoryInstant, row: RecordingRow): Boolean {
        if (take !== active || seq <= lastSeq || row.offsetMs < previousOffset) return false
        if (!row.isNotification) {
            if (row.text.isBlank()) return false
            val location = Location(take.thread, seq, SearchField.TRANSCRIPT)
            val entry = SearchEntry(location, at, row.speaker)
            index = index.plus(entry, row.text)
            lines[entry] = Speech(take, row.offsetMs, row.text)
        }
        previousOffset = row.offsetMs
        lastSeq = seq
        return true
    }

    fun stop(take: Take): Boolean {
        if (take !== active) return false
        active = null
        return true
    }

    fun narration(context: ThreadId, seq: Long, at: StoryInstant, text: String): Boolean {
        if (active != null || seq <= lastSeq || text.isBlank()) return false
        index = index.plus(SearchEntry(Location(context, seq, SearchField.NARRATION), at), text)
        lastSeq = seq
        return true
    }

    fun query(query: Query<ThreadId>): List<Result> = index.query(query).map { Result(it, lines[it.entry]) }

    // The binder matches a literal prefix at a wall-clock minute, then folds the full selected line.
    fun message(thread: ThreadId, time: StoryClock?, start: String): Target.Message? {
        if (start.isBlank()) return null
        return lines.entries.singleOrNull { (entry, line) ->
            entry.location.context == thread && (time == null || entry.at?.clock == time) &&
                line.text.startsWith(start)
        }?.value?.target()
    }
}
