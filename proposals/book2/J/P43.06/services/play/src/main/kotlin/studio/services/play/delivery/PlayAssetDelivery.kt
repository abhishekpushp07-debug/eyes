package studio.services.play.delivery

import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId

/** Single transport writer. A foreground session survives shell replacement and includes the initial dispatch. */
internal class ForegroundAttempts(private val vacant: () -> Boolean) {
    private val counts = mutableMapOf<UnitId, Int>()
    private val failed = mutableMapOf<UnitId, Failure>()
    var active: Dispatch? = null
        private set
    var stopping = false
        private set

    private data class Terminal(val reason: DeliveryFailure?, val at: Long)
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

    /** Call only after the current policy has admitted this exact request, including current consent and room. */
    fun admit(
        client: Any,
        id: UnitId,
        nowMs: Long,
        explicit: Boolean,
        transfer: Any = Any(),
        start: (Dispatch) -> Start = { Start.Accepted },
    ): Dispatch? {
        if (active != null || nowMs < 0) return null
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
            if (nowMs - prior.at < count * 1_000L) return null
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
    fun settle(attempt: Dispatch, failure: DeliveryFailure?, nowMs: Long): Boolean {
        if (attempt !== active || nowMs < attempt.admittedAt) return false
        val event = Terminal(failure, nowMs)
        if (terminal != null && terminal != event) return false
        terminal = event
        if (!vacant()) return false
        terminal = null
        active = null
        stopping = false
        failed.remove(attempt.id)
        if (failure != null) failed[attempt.id] = Failure(attempt, failure, nowMs)
        return true
    }
}
