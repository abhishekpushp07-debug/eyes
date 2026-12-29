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
    class Occurrence(val title: String, val episode: Int, val setAt: Long, val initialEnd: Long) {
        var record: Record? = null
        var spent = false
        var closed = false
    }

    class Visit(val owner: Occurrence)
    class Wake(val title: String, val due: Long)
    data class Lines(val sender: String, val line: String, val publicLine: String)
    data class Record(val episode: Int, val wake: Wake, val lines: Lines, val nominalEnd: Long, val earliest: Long)

    fun finish(visit: Visit, lines: Lines): Boolean {
        val owner = visit.owner
        if (current() !== visit || owner.closed || owner.record != null) return false
        if (owner.title.isBlank() || owner.episode < 2 || owner.initialEnd <= owner.setAt) return false
        val wake = Wake(owner.title, owner.initialEnd)
        owner.record = Record(owner.episode, wake, lines, owner.initialEnd, owner.setAt)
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
        owner.spent = true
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
                    owner.record = old.copy(nominalEnd = nominal, earliest = earliest)
                    return true
                }
                val wake = Wake(owner.title, due)
                owner.record = old.copy(wake = wake, nominalEnd = nominal, earliest = earliest)
                schedule(visit, wake, old.lines)
                return true
            }
        }
        if (current() !== visit || owner.record !== old) return false
        owner.closed = true
        owner.record = null
        clear(visit)
        return true
    }
}
