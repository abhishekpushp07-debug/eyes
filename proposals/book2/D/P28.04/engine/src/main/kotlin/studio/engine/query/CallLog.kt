package studio.engine.query

import studio.engine.session.ContactId

enum class Kind { Incoming, Outgoing, Missed, Declined, LengthOnly }

data class Entry(
    val id: String,
    val contact: ContactId,
    val storyMs: Long,
    val kind: Kind,
    val durationSec: Int? = null,
    val count: Int = 1,
    val staged: Boolean = false,
) {
    init {
        require(id.isNotBlank() && contact.isNotBlank() && count > 0)
        require(durationSec == null || durationSec >= 0)
    }
}

/** One row per unique occurrence, including one row for a plural missed event. */
class CallLog(rows: Collection<Entry>) {
    val entries = java.util.Collections.unmodifiableList(rows.toList())
    // Missed event rows, before the UI collapses adjacent runs or filters acknowledgments.
    val missedGroups = entries.count { it.kind == Kind.Missed }
    val missedCount = entries.sumOf { if (it.kind == Kind.Missed) it.count.toLong() else 0L }
}
