package studio.services.play.delivery

import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId

/** Single transport writer. A foreground session survives shell replacement and includes the initial dispatch. */
internal class ForegroundAttempts(private val vacant: () -> Boolean) {
    private val counts = mutableMapOf<UnitId, Int>()
    private val failed = mutableMapOf<UnitId, Failure>()
    private val staged = mutableMapOf<UnitId, Installed>()
    private var foreground = 0L
    var authority: Any = Any()
        private set
    var active: Dispatch? = null
        private set
    var stopping = false
        private set

    private data class Terminal(val reason: DeliveryFailure?, val at: Long, val generation: Long?)
    private class Installed(val attempt: Dispatch, val generation: Long, val at: Long) {
        var discardedAt: Long? = null
        var scanning = false
    }
    private var terminal: Terminal? = null

    enum class Start { Accepted, Refused, Unknown }

    class Dispatch internal constructor(
        val client: Any,
        val id: UnitId,
        val number: Int,
        val admittedAt: Long,
        val transfer: Any = Any(),
    )
    private class Failure(val attempt: Dispatch, val reason: DeliveryFailure, val at: Long)

    /** Only the lifecycle owner can attest a new foreground. Shell replacement is not a boundary. */
    fun beginForeground(sequence: Long): Boolean {
        if (sequence <= foreground || active != null || staged.isNotEmpty() || !vacant()) return false
        foreground = sequence
        authority = Any()
        counts.clear()
        return true
    }

    /** Call only after the current policy has admitted this exact request, including current consent and room. */
    fun admit(
        client: Any,
        id: UnitId,
        nowMs: Long,
        explicit: Boolean,
        transfer: Any = Any(),
        start: (Dispatch) -> Start = { Start.Accepted },
    ): Dispatch? {
        if (active != null || nowMs < 0 || id in staged) return null
        val count = counts[id] ?: 0
        if (count >= 3) return null
        val prior = failed[id]
        if (prior != null) {
            val transient = when (prior.reason) {
                DeliveryFailure.Network, DeliveryFailure.Store -> true
                DeliveryFailure.Denied, DeliveryFailure.Integrity,
                DeliveryFailure.StorageFull, DeliveryFailure.Unavailable -> false
            }
            if (!explicit && (!transient || prior.attempt.client !== client)) return null
            if (nowMs - prior.at < prior.attempt.number * 1_000L) return null
        }
        if (!vacant()) return null
        val next = Dispatch(client, id, count + 1, nowMs, transfer)
        active = next
        counts[id] = next.number
        // Only definitive refusal before acceptance can release a reservation without a terminal.
        when (start(next)) {
            Start.Refused -> {
                active = null
                if (count == 0) counts.remove(id) else counts[id] = count
                return null
            }
            Start.Accepted, Start.Unknown -> return next
        }
    }

    fun requestStop(attempt: Dispatch): Boolean {
        if (attempt !== active || stopping || terminal != null) return false
        stopping = true
        return true
    }

    /** Supply the original transport event again after cleanup if the rescan was busy or inconclusive. */
    fun settle(attempt: Dispatch, failure: DeliveryFailure?, nowMs: Long, generation: Long? = null): Boolean {
        if (attempt !== active || nowMs < attempt.admittedAt) return false
        if (generation != null && (generation <= 0 || failure != null)) return false
        val event = Terminal(failure, nowMs, generation)
        if (terminal != null && terminal != event) return false
        terminal = event
        if (!vacant()) return false
        terminal = null
        active = null
        stopping = false
        failed.remove(attempt.id)
        if (failure != null) failed[attempt.id] = Failure(attempt, failure, nowMs)
        if (generation != null) staged[attempt.id] = Installed(attempt, generation, nowMs)
        return true
    }

    private fun installation(attempt: Dispatch, generation: Long, at: Long) =
        staged[attempt.id]?.takeIf { it.attempt === attempt && it.generation == generation && at >= it.at }

    /** A verified marker or definitive corruption resolves the original charge at discovery time. */
    fun verify(writer: Any, attempt: Dispatch, generation: Long, valid: Boolean, nowMs: Long): Boolean {
        if (writer !== authority) return false
        val installed = installation(attempt, generation, nowMs) ?: return false
        if (installed.discardedAt != null) return false
        resolve(attempt, valid, nowMs)
        return true
    }

    /** A snapshot for a cold shell. Only this transport owns the dispatch and may settle it. */
    class Pending(val attempt: Dispatch, val generation: Long, val discardedAt: Long?)
    fun pending(): List<Pending> = staged.values.map { Pending(it.attempt, it.generation, it.discardedAt) }

    /** Validate the whole ordered handover before a replacement writer can use any of its bindings. */
    fun matchesPending(snapshot: List<Pending>): Boolean {
        if (snapshot.size != staged.size) return false
        val entries = staged.values.iterator()
        return snapshot.all { item ->
            val live = entries.next()
            live.attempt === item.attempt && live.generation == item.generation && live.discardedAt == item.discardedAt
        }
    }

    /** Build detached receipts. Publish them only if this handover still describes the same writer state. */
    fun bindPending(snapshot: List<Pending>, bind: (Pending) -> Boolean): Boolean {
        val writer = authority
        val reservation = active
        val stop = stopping
        val end = terminal
        val sequence = foreground
        val entries = snapshot.toList()
        fun current() = active === reservation && stopping == stop && terminal === end &&
            writer === authority && foreground == sequence && matchesPending(entries)
        if (!current()) return false
        for (entry in entries) {
            if (!bind(entry) || !current()) return false
        }
        authority = Any()
        return true
    }

    /** Pin the trusted terminal before notifying the shell, even if no shell is attached. */
    fun pinDiscard(attempt: Dispatch, generation: Long, at: Long): Boolean {
        val installed = installation(attempt, generation, at) ?: return false
        if (installed.discardedAt != null) return installed.discardedAt == at
        installed.discardedAt = at
        return true
    }

    fun discard(
        writer: Any, attempt: Dispatch, generation: Long, at: Long, removed: (Dispatch, Long) -> Boolean,
    ): Boolean {
        if (writer !== authority || !pinDiscard(attempt, generation, at)) return false
        val installed = staged.getValue(attempt.id)
        if (installed.scanning) return false
        installed.scanning = true
        try {
            if (!removed(attempt, generation) || writer !== authority) return false
        } finally {
            installed.scanning = false
        }
        resolve(attempt, false, at)
        return true
    }

    private fun resolve(attempt: Dispatch, valid: Boolean, at: Long) {
        staged.remove(attempt.id)
        if (!valid) failed[attempt.id] = Failure(attempt, DeliveryFailure.Integrity, at)
    }
}
