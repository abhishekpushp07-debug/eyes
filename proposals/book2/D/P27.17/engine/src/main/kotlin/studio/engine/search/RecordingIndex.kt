package studio.engine.search

import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState
import studio.kernel.Fold
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Target

/** A stopped take selected by an exact transcript hit. Arrival rows have no message identity. */
class RecordingDestination internal constructor(
    val thread: ThreadId,
    val place: String,
    val writtenLengthMs: Long,
    val rows: List<Row>,
    val selectedRow: Int,
) {
    class Row internal constructor(val seq: Long, val caption: RecordingRow, val messageId: String?)
}

/** One director-owned projection per selected episode. Rebuild from committed reveals on load. */
internal class RecordingIndex {
    class Take internal constructor(val thread: ThreadId, val place: String)
    data class Speech(val take: Take, val offsetMs: Long, val text: String) {
        fun target(): Target.Message? =
            Fold.normalize(text).takeIf { it.isNotBlank() }?.let { Target.Message(take.thread, it) }
    }
    data class Result(val hit: Hit<ThreadId>, val speech: Speech?)

    class Opening(
        val selector: RecorderSelector,
        val owner: RecorderSelector.Take,
        val confirmed: () -> Event?,
    )

    sealed class Event(val owner: RecorderSelector.Take, val ordinal: Int) {
        class Row(
            owner: RecorderSelector.Take,
            ordinal: Int,
            val seq: Long,
            val at: StoryInstant,
            val row: RecordingRow,
            val messageId: String? = null,
            val noticeFrom: ThreadId? = null,
        ) : Event(owner, ordinal)

        class Stop(owner: RecorderSelector.Take, ordinal: Int, val lengthMs: Long?) : Event(owner, ordinal)
    }

    private var index = SearchIndex.empty<ThreadId>()
    private val lines = mutableMapOf<SearchEntry<ThreadId>, Speech>()
    private class Finished(val lengthMs: Long, val rows: List<RecordingDestination.Row>)

    private val finished = mutableMapOf<Take, Finished>()
    private val pending = mutableListOf<RecordingDestination.Row>()
    private var active: Take? = null
    private var live: (() -> Opening?)? = null
    private var previousOffset = 0L
    private var lastSeq = -1L

    // Replay of confirmed history only. Live publishers must use startLive and committed.
    fun start(thread: ThreadId, place: String): Take {
        check(active == null)
        require(place.isNotBlank())
        previousOffset = 0L
        return Take(thread, place).also { active = it }
    }

    fun startLive(selected: () -> Opening?): Take? {
        if (active != null) return null
        val opening = selected() ?: return null
        val state = opening.selector.recorder as? RecorderState.Live ?: return null
        if (opening.owner.thread != state.thread) return null
        if (opening.selector.recordingRows(state.thread).isNotEmpty()) return null
        live = {
            if (selected() === opening) opening else {
                live = { null } // A retired opening cannot resume through an old screen.
                null
            }
        }
        return start(state.thread, state.place)
    }

    // Publish one confirmed session event to both projections. A view cannot supply row metadata.
    fun committed(take: Take): Boolean {
        if (take !== active) return false
        val selected = live ?: return false
        val opening = selected() ?: return false
        val event = opening.confirmed() ?: return false
        if (selected() !== opening) return false
        if (event.owner !== opening.owner || event.ordinal != pending.size) return false
        val selector = opening.selector
        if (selector.recordingRows(take.thread).size != pending.size) return false
        if (event is Event.Row) {
            val row = event.row
            if (event.seq <= lastSeq || row.offsetMs < previousOffset) return false
            if (row.isNotification != (event.noticeFrom != null)) return false
            if (!row.isNotification && (row.text.isBlank() || row.mine != (row.speaker == null))) return false
        }

        // A callback can throw after selector mutation. Leave this opening retired on uncertainty.
        live = { null }
        val accepted = when (event) {
            is Event.Stop -> selector.stop(event.owner)
            is Event.Row -> if (event.noticeFrom == null) {
                selector.reveal(event.owner, event.seq, event.row)
            } else {
                selector.notice(event.owner, event.seq, event.noticeFrom, event.row.offsetMs)
            }
        }
        if (!accepted || selected() !== opening || opening.confirmed() !== event) return false
        // The final confirmation can switch openings while returning the original event.
        if (selected() !== opening) return false
        return when (event) {
            is Event.Stop -> finish(event.lengthMs)
            is Event.Row -> {
                val row = selector.recordingRows(take.thread)[event.ordinal]
                if (!append(take, event.seq, event.at, row, event.messageId)) return false
                live = selected
                true
            }
        }
    }

    fun reveal(
        take: Take,
        seq: Long,
        at: StoryInstant,
        row: RecordingRow,
        messageId: String? = null,
    ): Boolean = live == null && append(take, seq, at, row, messageId)

    private fun append(take: Take, seq: Long, at: StoryInstant, row: RecordingRow, messageId: String?): Boolean {
        if (take !== active || seq <= lastSeq || row.offsetMs < previousOffset) return false
        if (!row.isNotification) {
            if (row.text.isBlank()) return false
            val location = Location(take.thread, seq, SearchField.TRANSCRIPT)
            val entry = SearchEntry(location, at, row.speaker)
            index = index.plus(entry, row.text)
            lines[entry] = Speech(take, row.offsetMs, row.text)
        }
        pending += RecordingDestination.Row(seq, row, if (row.isNotification) null else messageId)
        previousOffset = row.offsetMs
        lastSeq = seq
        return true
    }

    // A confirmed stop always ends recording, even if playback metadata is incomplete.
    fun stop(take: Take, writtenLengthMs: Long? = null): Boolean =
        live == null && take === active && finish(writtenLengthMs)

    private fun finish(writtenLengthMs: Long?): Boolean {
        val take = active ?: return false
        live = null
        active = null
        if (writtenLengthMs != null && writtenLengthMs >= previousOffset) {
            val ids = mutableSetOf<String>()
            val complete = pending.all { row ->
                row.caption.isNotification || (!row.messageId.isNullOrBlank() && ids.add(row.messageId))
            }
            if (complete) finished[take] = Finished(writtenLengthMs, buildList { addAll(pending) })
        }
        pending.clear()
        return true
    }

    fun playback(result: Result): RecordingDestination? {
        val speech = result.speech ?: return null
        val entry = result.hit.entry
        if (lines[entry] !== speech) return null
        val take = speech.take
        val stopped = finished[take] ?: return null
        val selected = stopped.rows.binarySearchBy(entry.location.seq) { it.seq }
        if (selected < 0) return null
        return RecordingDestination(take.thread, take.place, stopped.lengthMs, stopped.rows, selected)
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
