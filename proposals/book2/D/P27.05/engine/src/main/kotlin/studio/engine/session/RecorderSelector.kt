package studio.engine.session

import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.kernel.ThreadId

sealed interface RecorderState {
    data object Idle : RecorderState
    data class Live(
        val thread: ThreadId,
        val place: String,
        val elapsedMs: Long,
        val speaking: ContactId?,
    ) : RecorderState
}

/** One writer per selected episode. The host queues commands outside the synchronous delivery callback. */
internal class RecorderSelector(
    history: Map<ThreadId, List<RecordingRow>> = emptyMap(),
    private val changed: (RecorderState, ThreadId?) -> Unit = { _, _ -> },
) {
    private val rows = history.mapValues { (_, items) -> buildList { addAll(items) } }.toMutableMap()
    private var active: Take? = null
    private var delivering = false
    private var lastSeq = -1L

    var recorder: RecorderState = RecorderState.Idle
        private set

    fun recordingRows(thread: ThreadId): List<RecordingRow> = rows[thread].orEmpty()

    class Take internal constructor(val thread: ThreadId)

    fun start(thread: ThreadId, place: String): Take? {
        if (delivering || active != null || place.isBlank() || recordingRows(thread).isNotEmpty()) return null
        val take = Take(thread)
        active = take
        try {
            commit(RecorderState.Live(thread, place, 0L, null))
        } catch (failure: Exception) {
            // No caller received the handle. Never leave an unreachable live recording.
            active = null
            recorder = RecorderState.Idle
            throw failure
        }
        return take
    }

    // Immediate director dispatch. Delayed delivery must retain the state captured when scheduled.
    fun speaking(take: Take, contact: ContactId): Boolean = speaking(take, contact, recorder)

    fun speaking(take: Take, contact: ContactId?, expected: RecorderState): Boolean {
        if (delivering || take !== active || expected !== recorder) return false
        val live = recorder as RecorderState.Live
        // One director line at a time. Only its reveal or an explicit clear ends it.
        if (contact == live.speaking || (contact != null && live.speaking != null)) return false
        commit(live.copy(speaking = contact))
        return true
    }

    fun reveal(take: Take, seq: Long, row: RecordingRow): Boolean = reveal(take, seq, row, recorder)

    // A delayed reveal belongs to the captured line even if the same speaker starts again.
    fun reveal(take: Take, seq: Long, row: RecordingRow, expected: RecorderState): Boolean {
        if (expected !== recorder) return false
        if (row.text.isBlank() || row.mine != (row.speaker == null)) return false
        val speaker = (recorder as? RecorderState.Live)?.speaking
        if (!row.mine && speaker != null && row.speaker != speaker) return false
        return append(take, seq, row)
    }

    // Never accept a notice body, sender or title from the host.
    fun notice(take: Take, seq: Long, context: ThreadId, offsetMs: Long): Boolean =
        context != take.thread && append(take, seq, RecordingRow.notification(offsetMs))

    private fun append(take: Take, seq: Long, row: RecordingRow): Boolean {
        if (delivering || take !== active || seq <= lastSeq) return false
        val live = recorder as RecorderState.Live
        if (row.offsetMs < live.elapsedMs) return false
        val previous = recordingRows(take.thread)
        rows[take.thread] = buildList(previous.size + 1) {
            addAll(previous)
            add(row)
        }
        lastSeq = seq
        val speaker = if (row.isNotification) live.speaking else null
        commit(live.copy(elapsedMs = row.offsetMs, speaking = speaker), take.thread)
        return true
    }

    fun stop(take: Take): Boolean {
        if (delivering || take !== active) return false
        active = null
        commit(RecorderState.Idle)
        return true
    }

    // A non-null thread identifies the only row list that changed, including tied offsets.
    private fun commit(state: RecorderState, changedRows: ThreadId? = null) {
        recorder = state
        delivering = true
        try {
            changed(state, changedRows)
        } finally {
            delivering = false
        }
    }
}
