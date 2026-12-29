package studio.services.play.delivery

import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId

/** Single transport writer. A foreground session survives shell replacement and includes the initial dispatch. */
internal class ForegroundAttempts {
    private val counts = mutableMapOf<UnitId, Int>()
    private val failed = mutableMapOf<UnitId, Failure>()
    private var active: Dispatch? = null

    class Dispatch internal constructor(val client: Any, val id: UnitId, val number: Int)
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
        val next = Dispatch(client, id, count + 1)
        counts[id] = next.number
        failed.remove(id)
        active = next
        return next
    }

    /** Trusted transport only, after an exact terminal and a vacant rescan. A cancel is terminal too. */
    fun settle(attempt: Dispatch, failure: DeliveryFailure?, nowMs: Long): Boolean {
        if (attempt !== active || nowMs < 0) return false
        active = null
        if (failure != null) failed[attempt.id] = Failure(attempt, failure, nowMs)
        return true
    }
}
