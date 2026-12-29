package studio.app

import java.nio.file.Path
import kotlinx.coroutines.flow.MutableStateFlow
import studio.app.delivery.*
import studio.services.core.delivery.*
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.play.delivery.ForegroundAttempts
import studio.services.play.delivery.ForegroundAttempts.Dispatch
import studio.services.play.delivery.ForegroundAttempts.Pending

/** One serialized synthetic transport. Replace the shell, its readers and its selection together. */
internal class ReceiptHandover(
    private val journal: Path,
    private val settled: Path,
    private val removed: (Dispatch, Long) -> Boolean,
) : DeliveryWriter {
    override var client = Any()
        private set
    override var request: Request? = null
    override var receipts = DispatchReceipts(journal)
        private set
    var owner = SettledGenerations(settled)
    var now = 0L
    val physical = mutableMapOf<UnitId, Long>()
    private val states = mutableMapOf<UnitId, MutableStateFlow<DeliveryState>>()
    override fun state(unit: UnitId) = states.getOrPut(unit) { MutableStateFlow(DeliveryState.NotInstalled(2)) }
    override var active: Attempt? = null
    val transport = ForegroundAttempts { active == null }
    val starts = mutableListOf<Dispatch>()
    val stops = mutableListOf<() -> Dispatch?>()
    override val reserved get() = transport.active?.transfer as Attempt?
    override val stopping get() = transport.stopping

    private var installed = InstallationReceipts<Dispatch>(owner)
    private var bound = emptyList<Pending>()
    override var installationWriter = Any()
        private set
    override val installationsCurrent get() = installed.owner === owner &&
        installationWriter === transport.authority && transport.matchesPending(bound)

    fun reopen() {
        request = null
        client = Any()
        receipts = DispatchReceipts(journal)
        owner = SettledGenerations(settled)
    }

    fun bind(snapshot: List<Pending> = transport.pending()): Boolean {
        val caller = client
        val rows = snapshot.toList()
        val fresh = InstallationReceipts<Dispatch>(owner)
        val ok = transport.bindPending(rows) {
            val d = it.attempt
            fresh.bind(d.id, d.client, d.transfer, d, it.generation, it.discardedAt)
        }
        if (!ok || caller !== client || fresh.owner !== owner) return false
        installed = fresh
        bound = rows
        installationWriter = transport.authority
        return true
    }

    override val discards get() = installed.discards
    override fun generation(id: UnitId) =
        if (installationsCurrent) installed.generation(id, physical[id]) else null

    private fun current(selection: Request, writer: Any) = selection === request && selection.client === client &&
        writer === installationWriter && installationsCurrent

    private fun retired(id: UnitId) {
        bound = bound.filterNot { it.attempt.id == id }
        physical.remove(id)
        state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
    }

    var beforeVerdict: () -> Unit = {}
    override fun recordVerification(writer: Any, id: UnitId, generation: Long, valid: Boolean): Boolean {
        val selection = request ?: return false
        beforeVerdict()
        if (!current(selection, writer) || state(id).value != DeliveryState.Installed) return false
        val ok = installed.verify(id, generation, physical[id], valid) { dispatch ->
            transport.verify(writer, dispatch, generation, valid, now)
        }
        if (!ok) return false
        if (valid) bound = bound.filterNot { it.attempt.id == id } else retired(id)
        return true
    }

    override fun recordDiscard(event: Discard): Boolean {
        val selection = request ?: return false
        val writer = installationWriter
        if (!current(selection, writer)) return false
        val id = event.attempt.id
        val ok = installed.discard(event, physical[id], now) { dispatch ->
            transport.discard(writer, dispatch, event.generation, event.at) { original, generation ->
                original === dispatch && original.transfer === event.attempt && removed(original, generation) &&
                    current(selection, writer) && physical[id] == generation
            }
        }
        if (!ok || !owner.clear(id)) return false
        retired(id)
        return true
    }

    override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
        val selection = checkNotNull(request)
        check(current(selection, installationWriter) && selection.selected == unit)
        val retry = selection.trigger == Trigger.Retry
        val foreground = retry || selection.trigger == Trigger.CurrentRequested
        val attempt = Attempt(client, unit, foreground, retry, allowMetered && !selection.allowMetered)
        transport.admit(client, unit, now, foreground, attempt) {
            active = attempt
            starts.add(it)
            state(unit).value = DeliveryState.Pending
            ForegroundAttempts.Start.Accepted
        }
    }

    override fun requestStop(caller: Any, attempt: Attempt): Boolean {
        val issued = transport.active ?: return false
        fun exact() = issued === transport.active && issued.transfer === attempt && attempt === active &&
            issued.client === attempt.client && issued.id == attempt.id
        if (caller !== client || !exact() || !transport.requestStop(issued)) return false
        var sent = false
        stops.add {
            issued.takeIf { !sent && stopping && exact() }?.also { sent = true }
        }
        return true
    }

    override fun promote(attempt: Attempt) {
        check(attempt === active && attempt === reserved && !stopping)
        attempt.promote()
    }
    override fun cancel(unit: UnitId) = error("cancel by dispatch only")
    override suspend fun remove(unit: UnitId) = error("discard by receipt only")
}
