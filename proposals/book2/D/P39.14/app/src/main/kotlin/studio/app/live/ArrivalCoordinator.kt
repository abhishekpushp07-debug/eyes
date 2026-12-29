package studio.app.live

/** One serial writer owns each occurrence outside both saves. A restored selection gets a fresh visit. */
internal class ArrivalCoordinator(
    private val current: () -> Visit?,
    private val clock: () -> Long,
    private val effectiveEnd: (Long, Long, Long) -> Long,
    private val schedule: (Visit, Wake, Lines) -> Unit,
    private val dispatch: (Visit, Wake, Lines) -> Unit,
    private val clear: (Visit) -> Unit,
) {
    data class Key(val occurrence: Long, val title: String, val episode: Int, val setAt: Long, val initialEnd: Long)
    data class Pending(val due: Long, val lines: Lines, val nominalEnd: Long, val earliest: Long)
    data class Receipt(
        val key: Key,
        val revision: Long = 0,
        val pending: Pending? = null,
        val spent: Boolean = false,
        val closed: Boolean = false,
    )

    /** Independent of both saves. Only the current authorized occurrence may atomically advance. */
    interface Journal {
        fun selected(): Receipt?
        fun replace(previous: Receipt, next: Receipt): Boolean
    }

    class Occurrence(val title: String, val episode: Int, val setAt: Long, val initialEnd: Long) {
        private var journal: Journal? = null
        private var receipt: Receipt? = null
        var record: Record? = null
            private set
        var spent = false
            private set
        var closed = false
            private set

        companion object {
            fun recover(authorized: Key?, journal: Journal, effectiveEnd: (Long, Long, Long) -> Long): Occurrence? {
                val key = authorized ?: return null
                val saved = journal.selected() ?: return null
                if (saved.key != key || key.occurrence <= 0 || key.title.isBlank() || key.episode < 2 ||
                    key.initialEnd <= key.setAt || saved.revision !in 0 until Long.MAX_VALUE) return null
                val wait = saved.pending
                if (saved.revision == 0L && saved != Receipt(key)) return null
                if (saved.revision > 0 && (saved.closed != (wait == null))) return null
                if ((saved.closed || saved.spent) && saved.revision < 2) return null
                if (wait != null && (wait.earliest > key.setAt || wait.nominalEnd <= key.setAt ||
                    wait.due != effectiveEnd(key.setAt, wait.nominalEnd, wait.earliest))) return null
                return Occurrence(key.title, key.episode, key.setAt, key.initialEnd).also {
                    it.journal = journal
                    it.receipt = saved
                    it.spent = saved.spent
                    it.closed = saved.closed
                    if (wait != null) it.record = Record(
                        key.episode, Wake(key.title, wait.due), wait.lines, wait.nominalEnd, wait.earliest,
                    )
                }
            }
        }

        fun selectedKey(): Key? {
            val saved = receipt ?: return null
            return saved.key.takeIf { journal?.selected() == saved && (closed || record != null) }
        }

        /** Freeze this handle on an uncertain write. Recover only through the independent writer. */
        fun advance(next: Record?, dispatch: Boolean = false): Boolean {
            if (closed || (spent && next != null) || (dispatch && (next == null || next !== record))) return false
            val store = journal
            if (store != null) {
                val previous = receipt ?: return false
                if (previous.revision >= Long.MAX_VALUE - 1) return false
                val pending = next?.let { Pending(it.wake.due, it.lines, it.nominalEnd, it.earliest) }
                val updated = Receipt(previous.key, previous.revision + 1, pending, spent || dispatch, next == null)
                receipt = null
                if (!store.replace(previous, updated)) return false
                receipt = updated
            }
            record = next
            spent = spent || dispatch
            closed = next == null
            return true
        }
    }

    class Visit(val owner: Occurrence)
    class Wake(val title: String, val due: Long)
    data class Lines(val sender: String, val line: String, val publicLine: String)
    data class Record(val episode: Int, val wake: Wake, val lines: Lines, val nominalEnd: Long, val earliest: Long)
    data class OwnPace(val key: Key, val revision: Long)
    data class OwnPaceState(
        val edit: OwnPace, val installedFor: Key, val waiting: Boolean, val alarm: Wake?, val posted: Boolean,
    )

    fun selectedKey(visit: Visit): Key? = if (current() === visit) visit.owner.selectedKey() else null

    /** A confirmed own-pace edit supersedes an interrupted hour edit. Never spend the episode release here. */
    fun reconcileOwnPace(
        visit: Visit,
        edit: OwnPace,
        read: () -> OwnPaceState?,
        clearGate: (OwnPace) -> Boolean,
    ): Boolean {
        if (edit.revision !in 0 until Long.MAX_VALUE) return false
        fun selected() = read()?.takeIf {
            it.edit == edit && it.installedFor == edit.key && selectedKey(visit) == edit.key &&
                (it.alarm == null || it.alarm.title == edit.key.title)
        }
        if (selected() == null) return false
        // Retire the wake before clearing the wait. A lost reply resumes from the retained receipt.
        if (!visit.owner.closed && !visit.owner.advance(null)) return false
        val closed = selected() ?: return false
        if (closed.waiting && !clearGate(edit)) return false
        val actual = selected() ?: return false
        if (actual.waiting) return false
        if (actual.alarm != null || actual.posted) clear(visit)
        return selected() == OwnPaceState(edit, edit.key, waiting = false, alarm = null, posted = false)
    }

    /** Called by the same writer after committing a still-waiting gate, including on recovery. */
    fun reconcileWaiting(visit: Visit, key: Key, due: Long, alarm: () -> Wake?): Boolean {
        if (selectedKey(visit) != key) return false
        val owner = visit.owner
        val old = owner.record ?: return false
        if (old.nominalEnd != key.initialEnd || due > old.wake.due) return false
        // A notification already attempted cannot be armed again, even if the clock went back.
        if (owner.spent) return true
        val next = if (due == old.wake.due) old else {
            // Recover the low water mark even if the clock has since moved forward.
            val earliest = key.setAt - (key.initialEnd - due)
            if (earliest > old.earliest || effectiveEnd(key.setAt, key.initialEnd, earliest) != due) return false
            old.copy(wake = Wake(key.title, due), earliest = earliest).also {
                if (!owner.advance(it)) return false
            }
        }
        val installed = alarm()
        if (selectedKey(visit) != key || owner.record !== next || owner.spent) return false
        if (installed !== next.wake) schedule(visit, next.wake, next.lines)
        return alarm() === next.wake && selectedKey(visit) == key && owner.record === next && !owner.spent
    }

    /** Only the gate writer calls this after committing a clear, before its independent release spend. */
    fun eligibleAfterClear(visit: Visit, key: Key, requery: () -> Boolean): Boolean {
        if (selectedKey(visit) != key) return false
        if (!visit.owner.closed && !foreground(visit, openNow = true)) return false
        return requery() && selectedKey(visit) == key
    }

    fun finish(visit: Visit, lines: Lines): Boolean {
        val owner = visit.owner
        if (current() !== visit || owner.closed || owner.record != null) return false
        if (owner.title.isBlank() || owner.episode < 2 || owner.initialEnd <= owner.setAt) return false
        val wake = Wake(owner.title, owner.initialEnd)
        val first = Record(owner.episode, wake, lines, owner.initialEnd, owner.setAt)
        if (!owner.advance(first) || current() !== visit) return false
        schedule(visit, wake, lines)
        return true
    }

    /** A budget decision can still suppress or shift the notification. It never opens the episode. */
    fun fire(visit: Visit, wake: Wake): Boolean {
        val owner = visit.owner
        if (current() !== visit || owner.spent || owner.record?.wake !== wake) return false
        val now = clock()
        val record = owner.record ?: return false
        if (now < wake.due || current() !== visit || owner.spent || record.wake !== wake) return false
        if (!owner.advance(record, dispatch = true) || current() !== visit) return false
        dispatch(visit, wake, record.lines)
        return true
    }

    /** A deliberate hour edit supplies a new nominal end. Preserve the largest previous clock reduction. */
    fun foreground(visit: Visit, openNow: Boolean = false, newEnd: Long? = null): Boolean {
        val owner = visit.owner
        if (current() !== visit) return false
        val old = owner.record ?: return false
        val now = if (openNow || owner.spent) null else clock()
        val nominal = newEnd ?: old.nominalEnd
        if (now != null && now < old.wake.due) {
            if (nominal <= owner.setAt) return false
            val earliest = minOf(now, old.earliest)
            val due = effectiveEnd(owner.setAt, nominal, earliest)
            if (due > now) {
                if (current() !== visit || owner.record !== old || owner.spent) return false
                if (due == old.wake.due) {
                    if (nominal == old.nominalEnd && earliest == old.earliest) return false
                    return owner.advance(old.copy(nominalEnd = nominal, earliest = earliest))
                }
                val wake = Wake(owner.title, due)
                val replacement = old.copy(wake = wake, nominalEnd = nominal, earliest = earliest)
                if (!owner.advance(replacement) || current() !== visit) return false
                schedule(visit, wake, old.lines)
                return true
            }
        }
        if (current() !== visit || owner.record !== old) return false
        if (!owner.advance(null) || current() !== visit) return false
        clear(visit)
        return true
    }
}
