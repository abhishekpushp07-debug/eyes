package studio.services.play.delivery

import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId

/** Single transport writer. A foreground session survives shell replacement and includes the initial dispatch. */
internal class ForegroundAttempts(private val vacant: () -> Boolean) {
    private val counts = mutableMapOf<UnitId, Int>()
    private val failed = mutableMapOf<UnitId, Failure>()
    private var active: Dispatch? = null

    private data class Terminal(val reason: DeliveryFailure?, val at: Long)
    private var terminal: Terminal? = null

    class Dispatch internal constructor(val client: Any, val id: UnitId, val number: Int, val admittedAt: Long)
    private class Failure(val attempt: Dispatch, val reason: DeliveryFailure, val at: Long)

    /** Call only after the current policy has admitted this exact request, including current consent and room. */
    fun admit(client: Any, id: UnitId, nowMs: Long, explicit: Boolean): Dispatch? {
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
        val next = Dispatch(client, id, count + 1, nowMs)
        counts[id] = next.number
        failed.remove(id)
        active = next
        return next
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
        if (failure != null) failed[attempt.id] = Failure(attempt, failure, nowMs)
        return true
    }
}
