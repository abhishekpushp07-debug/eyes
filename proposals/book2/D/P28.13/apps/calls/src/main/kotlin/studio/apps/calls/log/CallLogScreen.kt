package studio.apps.calls.log

import java.util.Collections.unmodifiableList
import studio.engine.query.Entry
import studio.engine.query.Kind
import studio.engine.session.CallSelector
import studio.engine.session.ContactId

/** One serial writer per selected season, retained independently of both restorable views. */
internal class CallLogScreen(
    private val selected: CallSelector,
    private val app: App?,
    private val dayOf: (Entry) -> Int,
    private val label: (ContactId) -> String?,
    private val describe: (Kind, Long) -> String,
) {
    data class App(val label: String, val icon: String)
    enum class Glyph { Incoming, Outgoing, Missed, Declined, Duration }
    enum class Role { Normal, Alert }
    data class Call(val entry: Entry, val day: Int, val name: String)
    data class Day(val day: Int, val rows: List<Row>)
    data class Row(val latest: Call, val count: Long, val description: String) {
        val role get() = if (latest.entry.kind == Kind.Missed) Role.Alert else Role.Normal
        val glyph get() = when (latest.entry.kind) {
            Kind.Incoming -> Glyph.Incoming
            Kind.Outgoing -> Glyph.Outgoing
            Kind.Missed -> Glyph.Missed
            Kind.Declined -> Glyph.Declined
            Kind.LengthOnly -> Glyph.Duration
        }
    }

    class Visit(val entries: List<Entry>)
    private val issued = mutableSetOf<String>()
    private val seen = mutableSetOf<String>()
    private var visit: Visit? = null
    private var owner: Frame? = null

    /** Only a new, independently authorized navigation may start a visit. */
    fun authorize(id: String): Visit? {
        if (app == null || visit != null || id.isBlank() || !issued.add(id)) return null
        return Visit(selected.callLog().entries).also { visit = it }
    }

    fun withdraw(grant: Visit) {
        if (visit !== grant) return
        visit = null
        owner = null
    }

    fun attach(grant: Visit?, restored: CallSelector): Frame? {
        if (app == null || grant == null || grant !== visit) return null
        val previous = owner
        val seenCount = seen.size
        fun current() = grant === visit && previous === owner && seenCount == seen.size &&
            grant.entries == selected.callLog().entries && grant.entries == restored.callLog().entries
        if (!current()) return null
        val calls = grant.entries.asReversed().map {
            Call(it, dayOf(it), label(it.contact)?.takeIf(String::isNotBlank) ?: return null)
        }.sortedWith(compareByDescending<Call> { it.day }.thenByDescending { it.entry.storyMs })
        var unseenGroups = 0
        var missedCalls = 0L
        val days = calls.groupBy { it.day }.map { (day, entries) ->
            val rows = mutableListOf<Row>()
            var index = 0
            while (index < entries.size) {
                val latest = entries[index]
                val first = latest.entry
                val before = missedCalls
                var count = 0L
                do {
                    val item = entries[index++].entry
                    count += item.count
                    if (item.kind == Kind.Missed && item.id !in seen) missedCalls += item.count
                    val next = entries.getOrNull(index)?.entry
                } while (next?.contact == first.contact && next.kind == first.kind)
                if (missedCalls > before) unseenGroups++
                rows.add(Row(latest, count, describe(first.kind, count)))
            }
            Day(day, unmodifiableList(rows))
        }
        if (!current()) return null
        return Frame(app, unmodifiableList(days), unseenGroups, missedCalls, grant, restored, calls).also { owner = it }
    }

    inner class Frame(
        val identity: App,
        val days: List<Day>,
        badgeCount: Int,
        missedCalls: Long,
        private val grant: Visit,
        private val restored: CallSelector,
        private val calls: List<Call>,
    ) {
        var unseenMissedCalls = missedCalls
            private set
        var badge = badgeCount
            private set
        private var page: ContactCalls? = null

        private fun live() = owner === this && visit === grant &&
            grant.entries == selected.callLog().entries && grant.entries == restored.callLog().entries

        /** Only actual visibility of the full log acknowledges the displayed misses. */
        fun visible() {
            if (!live() || page != null || badge == 0) return
            for (entry in grant.entries) if (entry.kind == Kind.Missed) seen.add(entry.id)
            unseenMissedCalls = 0
            badge = 0
        }

        fun openContact(groupId: String): ContactCalls? {
            if (!live() || page != null) return null
            val row = days.asSequence().flatMap { it.rows }.firstOrNull { it.latest.entry.id == groupId } ?: return null
            val contact = row.latest.entry.contact
            return ContactCalls(contact, unmodifiableList(calls.filter { it.entry.contact == contact })) {
                if (!live()) false else {
                    withdraw(grant)
                    true
                }
            }.also { page = it }
        }
    }
}
