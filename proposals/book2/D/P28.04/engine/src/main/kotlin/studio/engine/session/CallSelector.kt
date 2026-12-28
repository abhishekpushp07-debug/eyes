package studio.engine.session

import studio.engine.query.*
import studio.engine.session.CallState.*
import studio.engine.session.CallFact.*

// Local stand-in until the script model is available.
typealias ContactId = String

sealed interface CallState {
    data object Idle : CallState
    data class Dialing(val with: ContactId) : CallState
    data class Ringing(val from: ContactId) : CallState
    data class Connected(val with: ContactId, val elapsedMs: Long, val speaking: ContactId?) : CallState
    data class Ended(val with: ContactId, val durationSec: Int?, val note: String?) : CallState
}

/** Ordered, already revealed occurrences. IDs are unique within their season. */
sealed interface CallFact {
    val id: String
    data class Open(override val id: String, val contact: ContactId, val time: Long, val kind: Kind,
                    val staged: Boolean = false) : CallFact
    data class Missed(override val id: String, val contact: ContactId, val time: Long, val count: Int = 1) : CallFact
    data class LengthOnly(override val id: String, val contact: ContactId, val time: Long,
                          val seconds: Int, val note: String? = null) : CallFact
    data class Answer(override val id: String) : CallFact
    data class Position(override val id: String, val elapsedMs: Long, val speaking: ContactId?) : CallFact
    data class Finish(override val id: String, val seconds: Int?, val note: String? = null) : CallFact
    data class Resolve(override val id: String, val outcome: Kind) : CallFact
    data class Clear(override val id: String) : CallFact
    data class Recording(override val id: String, val start: Boolean) : CallFact
}

/** Fold on one thread. Rebuild from ordered facts for a rewind. */
class CallSelector {
    private val rows = linkedMapOf<String, Entry>()
    private val seen = mutableSetOf<String>()
    private val conflicts = mutableListOf<String>()
    val faults get() = conflicts.toList()
    private var active: String? = null
    val ringingId get() = active.takeIf { call is Ringing }
    var call: CallState = Idle
        private set
    var recording: String? = null
        private set

    fun callLog() = CallLog(rows.values)

    private fun claim(id: String): Boolean {
        if (!seen.add(id)) return false
        if (recording == null && (call == Idle || call is Ended)) return true
        conflicts.add(id)
        return false
    }

    fun accept(f: CallFact) {
        val id = f.id
        require(id.isNotBlank())
        val current = call
        when (f) {
            is Recording -> {
                if (f.start && claim(id)) recording = id
                if (!f.start && recording == id) recording = null
            }
            is Missed -> {
                val row = Entry(id, f.contact, f.time, Kind.Missed, count = f.count)
                if (seen.add(id)) rows[id] = row
            }
            is Open -> {
                require(f.kind == Kind.Incoming || f.kind == Kind.Outgoing)
                require(!f.staged || f.kind == Kind.Incoming)
                val row = Entry(id, f.contact, f.time, f.kind, staged = f.staged)
                if (!claim(id)) return
                rows[id] = row
                active = id
                call = if (f.kind == Kind.Outgoing) Dialing(f.contact) else Ringing(f.contact)
            }
            is LengthOnly -> {
                val row = Entry(id, f.contact, f.time, Kind.LengthOnly, f.seconds)
                if (!claim(id)) return
                rows[id] = row
                active = id
                call = Ended(f.contact, f.seconds, f.note)
            }
            else -> {
                if (active != id) return
                val row = rows.getValue(id)
                when (f) {
                    is Answer -> if (current is Ringing || current is Dialing)
                        call = Connected(row.contact, 0, null)
                    is Position -> if (current is Connected && f.elapsedMs >= current.elapsedMs)
                        call = Connected(row.contact, f.elapsedMs, f.speaking)
                    is Finish -> if (current is Connected || current is Dialing) {
                        rows[id] = row.copy(durationSec = f.seconds)
                        call = Ended(row.contact, f.seconds, f.note)
                    }
                    is Resolve -> if (current is Ringing) {
                        require(f.outcome == Kind.Missed || f.outcome == Kind.Declined)
                        rows[id] = row.copy(kind = f.outcome)
                        call = Ended(row.contact, null, null)
                    }
                    is Clear -> if (current is Ended || current is Dialing) {
                        active = null
                        call = Idle
                    }
                }
            }
        }
    }
}
