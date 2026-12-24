package studio.ui.phone.notify

import studio.kernel.AppId
import studio.kernel.ThreadId

private const val READ_DWELL_MS = 300L
private const val ZERO = 0

// Negative sequences are already-read title history. Zero is a valid first reveal.
private fun Long.unreadAfter(through: Long): Boolean = this >= ZERO && this > through

/** The caller passes revealed item sequences only, including sparse sequences across conversations. */
internal data class ThreadReadState(
    val app: AppId,
    val thread: ThreadId,
    val revealed: List<Long>,
    val through: Long = Long.MIN_VALUE,
)

// Revealed rows normally arrive ordered. Only overlapping, out-of-order replay needs a set.
private fun ThreadReadState.unreadCount(): Int {
    var last = Long.MIN_VALUE
    var count = ZERO
    for (seq in revealed) {
        if (!seq.unreadAfter(through) || seq == last) continue
        if (seq < last) return revealed.filterTo(hashSetOf()) { it.unreadAfter(through) }.size
        last = seq
        count++
    }
    return count
}

internal object Badges {
    /** Each state is a full snapshot. A later one replaces the earlier mark, rows and owning app. */
    fun counts(threads: Collection<ThreadReadState>): BadgeCounts =
        sum(threads.associateBy { it.thread }.values) { it.unreadCount() }

    /** The director prefix contains sorted, unique incoming ids. Updating a mark need not rescan the history. */
    fun fromPrefix(
        threads: Collection<ThreadReadState>,
        marks: Map<ThreadId, Long>,
    ): BadgeCounts =
        sum(threads) { row ->
            val index = row.revealed.binarySearch(marks[row.thread] ?: Long.MIN_VALUE)
            row.revealed.size - if (index >= ZERO) index.inc() else index.inv()
        }

    private inline fun sum(
        threads: Collection<ThreadReadState>,
        count: (ThreadReadState) -> Int,
    ): BadgeCounts {
        val apps = mutableMapOf<AppId, Int>()
        val perThread = mutableMapOf<ThreadId, Int>()
        for (state in threads) {
            val unread = count(state)
            perThread[state.thread] = unread
            apps[state.app] = apps.getOrDefault(state.app, ZERO) + unread
        }
        return BadgeCounts(apps.toMap(), perThread.toMap())
    }

    fun animate(
        before: Int,
        after: Int,
    ): Boolean = after > before
}

/** UI-only exposure state. Send just the highest newly qualified sequence through the session writer. */
internal data class ReadDwell(
    val thread: ThreadId,
    val sinceMs: Map<Long, Long> = emptyMap(),
    val sentThrough: Long = Long.MIN_VALUE,
) {
    fun observe(
        nowMs: Long,
        focused: ThreadId?,
        visible: Set<Long>,
        savedThrough: Long,
    ): ReadStep {
        val floor = maxOf(savedThrough, sentThrough)
        if (focused != thread) return ReadStep(ReadDwell(thread, sentThrough = floor))
        val active = visible.filter { it.unreadAfter(floor) }.associateWith { sinceMs[it] ?: nowMs }
        val mark = active.filterValues { nowMs - it >= READ_DWELL_MS }.keys.maxOrNull()
        val through = mark ?: floor
        return ReadStep(ReadDwell(thread, active.filterKeys { it > through }, through), mark)
    }

    fun nextDeadlineMs(): Long? = sinceMs.values.minOrNull()?.plus(READ_DWELL_MS)
}

internal data class ReadStep(
    val state: ReadDwell,
    val markThrough: Long? = null,
)
