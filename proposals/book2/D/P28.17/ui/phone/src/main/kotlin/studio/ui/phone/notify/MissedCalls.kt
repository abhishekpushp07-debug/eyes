package studio.ui.phone.notify

import studio.engine.query.Entry
import studio.engine.query.Kind
import studio.engine.session.CallSelector
import studio.engine.session.ContactId

/** Retained on the serial writer outside restored views. Only a visible full log updates seen. */
internal class MissedCalls(
    private val selected: CallSelector,
    private val seen: Set<String>,
    private val dayOf: (Entry) -> Int,
    private val label: (ContactId) -> String?,
    private val wording: (Entry) -> String?,
    private val stackWording: (Long) -> String?,
    private val openCallLog: () -> Unit,
) {
    class Notice(val contactLabel: String, val count: Long, val text: String, val onTap: () -> Unit) {
        val silent = true
    }

    class Frame(val badgeCount: Int, val lockRows: List<Notice>, val banner: Notice?)

    private val observed = mutableSetOf<String>()
    private var owner: Any? = null

    fun withdraw() {
        owner = null
    }

    /** Supply arrivalId only on a live delivery. A newer frame invalidates all previous taps. */
    fun update(restored: CallSelector, locked: Boolean, arrivalId: String? = null): Frame? {
        val token = Any()
        owner = token
        val history = selected.callLog().entries
        val acknowledged = seen.toSet()
        fun current() = owner === token && seen == acknowledged &&
            selected.callLog().entries == history && restored.callLog().entries == history
        if (!current()) return null
        val ordered = history.asReversed().map { it to dayOf(it) }
            .sortedWith(compareByDescending<Pair<Entry, Int>> { it.second }.thenByDescending { it.first.storyMs })
        var badge = 0
        var previous: Entry? = null
        var previousDay: Int? = null
        var counted = false
        val pending = mutableListOf<Entry>()
        for ((row, day) in ordered) {
            // Day, contact and kind split runs, even across already seen rows.
            if (previousDay != day || previous?.kind != row.kind || previous.contact != row.contact) counted = false
            if (row.kind == Kind.Missed && row.id !in acknowledged) {
                if (!counted) badge++
                counted = true
                pending.add(row)
            }
            previous = row
            previousDay = day
        }

        fun notice(rows: List<Entry>): Notice? {
            val first = rows.first()
            val name = label(first.contact)?.takeIf { it.isNotBlank() } ?: return null
            val count = rows.sumOf { it.count.toLong() }
            val text = if (rows.size == 1) wording(first) else stackWording(count)
            if (text.isNullOrBlank()) return null
            return Notice(name, count, text) {
                if (current()) {
                    withdraw()
                    openCallLog()
                }
            }
        }

        val rows = if (locked) {
            pending.groupBy { it.contact }.values.map { notice(it) ?: return null }
        } else emptyList()
        val arrival = pending.firstOrNull { it.id == arrivalId && it.id !in observed }
        val banner = if (!locked && arrival != null) notice(listOf(arrival)) ?: return null else null
        if (!current()) return null
        pending.mapTo(observed) { it.id }
        return Frame(badge, rows, banner)
    }
}
