package studio.services.core.fake

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.PackDelivery
import studio.services.core.delivery.UnitId

/**
 * One serialized script driver advances the port one step at a time. A conflated state flow
 * describes the unit to observers. Only the exact operation can acknowledge stop or cleanup.
 */
internal class FakeDelivery(
    sizes: Map<UnitId, Long>,
    installed: Set<UnitId> = emptySet(),
) : PackDelivery {
    /** This reference identifies both the operation and its unique staging object in this fake. */
    class Attempt internal constructor(val unit: UnitId, val allowMetered: Boolean)

    /** This request created no attempt and owns no partial file. */
    class FetchRefused : IllegalStateException()
    var refuseNextFetch = false

    sealed interface Event {
        data class Progress(val done: Long) : Event
        data object WaitForWifi : Event
        data object RequireConfirmation : Event
        /** Explicit synthetic integrity and installation success, distinct from 100% progress. */
        data object Verified : Event
        data class Fail(val reason: DeliveryFailure) : Event
        data object Stopped : Event
        /** Null means the partial object's owner could not be confirmed. */
        data class Discard(val observedOwner: Attempt?) : Event
    }

    private enum class Phase { Running, Stopping, Cleaning }
    private class Job(val attempt: Attempt) {
        var phase = Phase.Running
        var progress = 0L
        var failure: DeliveryFailure? = null
    }

    private val missing = sizes.mapValues { DeliveryState.NotInstalled(it.value) }
    private val cells = missing.mapValues { (id, absent) ->
        MutableStateFlow<DeliveryState>(if (id in installed) DeliveryState.Installed else absent)
    }
    private val views = cells.mapValues { it.value.asStateFlow() }
    private var job: Job? = null
    val active: Attempt? get() = job?.attempt
    val draining: Boolean get() = job?.let { it.phase != Phase.Running } == true

    init { require(missing.keys.containsAll(installed)) }

    override fun state(unit: UnitId) = views.getValue(unit)

    // Accept or refuse synchronously. A refusal never describes an ambiguous or deferred send.
    override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
        if (job != null) throw FetchRefused()
        val cell = cells.getValue(unit)
        if (cell.value !is DeliveryState.NotInstalled && cell.value !is DeliveryState.Failed) throw FetchRefused()
        if (refuseNextFetch) {
            refuseNextFetch = false
            throw FetchRefused()
        }
        job = Job(Attempt(unit, allowMetered))
        cell.value = DeliveryState.Pending
    }

    override fun cancel(unit: UnitId) {
        val current = job ?: return
        if (current.attempt.unit == unit && current.phase == Phase.Running) {
            current.phase = Phase.Stopping
        }
    }

    override suspend fun remove(unit: UnitId) {
        check(active?.unit != unit) { "Removal cannot substitute for a stop or cleanup" }
        val cell = cells.getValue(unit)
        if (cell.value == DeliveryState.Installed) cell.value = missing.getValue(unit)
    }

    /** False leaves the current owner and the observed state unchanged. */
    fun advance(attempt: Attempt, event: Event): Boolean {
        val current = job ?: return false
        if (current.attempt !== attempt) return false
        val absent = missing.getValue(attempt.unit)
        val cell = cells.getValue(attempt.unit)
        when (current.phase) {
            Phase.Stopping -> {
                if (event != Event.Stopped) return false
                current.phase = Phase.Cleaning
            }
            Phase.Cleaning -> {
                if (event !is Event.Discard || event.observedOwner !== attempt) return false
                job = null
                if (current.failure == null) cell.value = absent
            }
            Phase.Running -> when (event) {
                is Event.Progress -> {
                    if (event.done !in current.progress..absent.bytes) return false
                    current.progress = event.done
                    cell.value = DeliveryState.Downloading(event.done, absent.bytes)
                }
                Event.WaitForWifi -> cell.value = DeliveryState.WaitingForWifi
                Event.RequireConfirmation -> cell.value = DeliveryState.NeedsConfirmation
                Event.Verified -> {
                    if (cell.value != DeliveryState.Downloading(absent.bytes, absent.bytes)) return false
                    job = null
                    cell.value = DeliveryState.Installed
                }
                is Event.Fail -> {
                    current.failure = event.reason
                    current.phase = Phase.Stopping
                    cell.value = DeliveryState.Failed(event.reason)
                }
                Event.Stopped, is Event.Discard -> return false
            }
        }
        return true
    }
}
