package studio.services.core.delivery

import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event
import studio.services.core.delivery.PrefetchPolicy.Decision.Fetch
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.delivery.PrefetchPolicy.Status

/** JVM model. All calls run on one app-wide writer. Only trusted setup may prepare, abandon or restart. */
class DeliveryOwner internal constructor(private val journal: Journal) {
    constructor(site: String, generation: () -> Long) : this(Journal(site, null, generation))

    /** Kept by the service fixture, separately from any one client or app owner. */
    internal class Journal(val site: String, val script: FakeDelivery?, val generation: () -> Long) {
        val pinned = generation()
        var session: Any? = null
        var operation: Operation? = null
        var attempt: FakeDelivery.Attempt? = null
        var phase: Phase? = null
        var epoch = Long.MIN_VALUE
    }

    private val script = journal.script
    private val port: PackDelivery? = script
    private var session = Any()
    private val retired = java.util.Collections.newSetFromMap(java.util.WeakHashMap<Client, Boolean>())
    private var needsLiveClient = journal.session != null
    private fun live() = journal.session === session && journal.generation() == journal.pinned
    private fun FileKey.id() = UnitId(title, name, version, chapter)

    class Client internal constructor(val site: String, val generation: Long, internal val session: Any)
    fun openClient() = Client(journal.site, journal.pinned, session)
    class Wake internal constructor(val file: FileKey, val current: Boolean)
    class Ticket internal constructor(internal val client: Client, internal val cleanup: Operation?)
    class Operation internal constructor(val file: FileKey)
    enum class Phase { Reserved, Started, Verified, Withdrawing, Stopped, Discarded, Rescanned }

    private var selected: Client? = null
    private var proposal: Ticket? = null
    private var cleanupOnly = false
    private var consent: Wake? = null
    private var snapshot: Facts? = null
    private var issued: Wake? = null
    var wake: Wake? = null
        private set
    var operation: Operation?
        get() = journal.operation
        private set(value) { journal.operation = value }
    var phase: Phase?
        get() = journal.phase
        private set(value) { journal.phase = value }

    init {
        check(journal.generation() == journal.pinned)
        check(port != null || operation == null || phase == Phase.Rescanned)
        journal.session = session
        // The previous owner may already be gone. Recover from the service journal alone.
        withdrawActive()
    }

    private fun valid(c: Client) = live() && c.session === session &&
        c.site == journal.site && c.generation == journal.pinned
    private fun owns(c: Client, op: Operation) = c === selected && op === operation && valid(c)

    // A rotated client gets only the exact outstanding receipt. Live work needs a second setup.
    fun prepare(c: Client): Ticket? {
        if (!valid(c) || c === selected || c in retired || proposal != null) return null
        if (selected != null && operation != null && phase != Phase.Rescanned) return null
        return Ticket(c, operation).also { proposal = it }
    }

    fun commit(c: Client, ticket: Ticket): Boolean {
        if (ticket !== proposal || ticket.client !== c || ticket.cleanup !== operation || !valid(c)) return false
        selected?.let { retired.add(it) }
        selected = c
        cleanupOnly = operation != null
        if (!cleanupOnly) needsLiveClient = false
        proposal = null
        consent = null
        return true
    }

    fun abandon(ticket: Ticket): Boolean {
        if (!live() || proposal !== ticket) return false
        retired.add(ticket.client)
        proposal = null
        return true
    }

    /** Trusted producer publishes each selection with an increasing epoch, including equal reissues. */
    fun select(facts: Facts): Wake? {
        if (!live() || facts.epoch <= journal.epoch) return null
        journal.epoch = facts.epoch
        if (needsLiveClient) return null
        val view = facts.copy(
            catalogue = facts.catalogue.mapValues { it.value.toList() },
            completed = facts.completed.toSet(),
        )
        val target = PrefetchPolicy.decide(view.copy(network = Network.Unmetered)) as? Fetch
        val pending = wake
        val background = view.trigger == Trigger.Finished || view.trigger == Trigger.ForegroundBetweenChapters ||
            view.trigger == Trigger.Entered && target?.current != true
        if (pending?.current == true && background) {
            val file = pending.file
            if (file.title != view.title || file.chapter != view.chapter) return null
            // Foreground priority preserves the request, never obsolete completion or file evidence.
            val refreshed = view.copy(trigger = checkNotNull(snapshot).trigger)
            if ((file.title to file.chapter) !in view.completed &&
                PrefetchPolicy.decide(refreshed.copy(network = Network.Unmetered)) == Fetch(file, true)) {
                snapshot = refreshed
                if (view.network != Network.Metered) consent = null
                if (issued === pending && !permitted(pending)) withdrawActive()
                return null
            }
        }
        snapshot = view
        consent = null
        wake = target?.let { Wake(it.file, it.current) }
        withdrawActive()
        return wake
    }

    fun approve(request: Wake): Boolean {
        if (!live() || request !== wake || operation != null || selected == null || cleanupOnly || proposal != null) return false
        val view = snapshot ?: return false
        if (view.network != Network.Metered || PrefetchPolicy.decide(view, once = request.file) !is Fetch) return false
        consent = request
        return true
    }

    fun stop(request: Wake): Boolean {
        if (!live() || request !== wake) return false
        consent = null
        wake = null
        if (request === issued) withdrawActive()
        return true
    }

    fun conditions(network: Network, meteredSetting: Boolean, noRoom: Set<FileKey>) {
        if (!live()) return
        val view = snapshot ?: return
        snapshot = view.copy(network = network, allowMetered = meteredSetting,
            catalogue = view.catalogue.mapValues { (_, files) -> files.map { it.copy(fits = it.key !in noRoom) } })
        if (consent != null && (network != Network.Metered || consent?.file in noRoom)) consent = null
        if (issued != null && !permitted(issued)) {
            consent = null
            withdrawActive()
        }
    }

    private fun permitted(request: Wake?): Boolean {
        if (request == null || request !== wake) return false
        val fetch = PrefetchPolicy.decide(snapshot ?: return false, once = consent?.file) as? Fetch
        return fetch?.file == request.file
    }

    private fun available(file: FileKey): Boolean {
        if (script?.active != null) return false
        val state = try {
            port?.state(file.id())?.value
        } catch (_: NoSuchElementException) {
            return false
        }
        if (state == null || state is DeliveryState.NotInstalled) return true
        return state is DeliveryState.Failed &&
            (state.reason != DeliveryFailure.Integrity || snapshot?.trigger == Trigger.Retry)
    }

    fun reserve(c: Client, request: Wake): Operation? {
        if (selected !== c || cleanupOnly || proposal != null || !valid(c) || operation != null) return null
        if (!permitted(request)) return null
        if (!available(request.file)) {
            consent = null
            return null
        }
        issued = request
        phase = Phase.Reserved
        return Operation(request.file).also { operation = it }
    }

    suspend fun start(c: Client, op: Operation): Boolean {
        if (!owns(c, op) || phase != Phase.Reserved || !permitted(issued)) return false
        if (port != null) {
            val view = checkNotNull(snapshot)
            val unit = op.file.id()
            if (!available(op.file)) return refuseReservation()
            try {
                port.fetch(unit, view.allowMetered || consent === issued)
            } catch (_: FakeDelivery.FetchRefused) {
                return refuseReservation()
            }
            journal.attempt = checkNotNull(script?.active).also { check(it.unit == unit) }
        }
        phase = Phase.Started
        return true
    }

    private fun refuseReservation(): Boolean {
        // No transfer started. Never cancel, discard or adopt the occupant's file.
        wake = null
        clearOperation()
        return false
    }

    fun acceptsByte(c: Client, op: Operation) = owns(c, op) && phase == Phase.Started && permitted(issued)

    internal fun advance(c: Client, op: Operation, event: Event): Boolean {
        if (!acceptsByte(c, op)) return false
        val attempt = journal.attempt ?: return false
        if (script?.advance(attempt, event) != true) return false
        when (event) {
            Event.Verified -> phase = Phase.Verified
            is Event.Fail -> withdrawActive()
            else -> Unit
        }
        return true
    }

    private fun withdrawActive() {
        if (phase != Phase.Reserved && phase != Phase.Started) return
        phase = Phase.Withdrawing
        consent = null
        journal.attempt?.takeIf { script?.active === it }?.let { port?.cancel(it.unit) }
    }

    fun withdraw(c: Client, op: Operation): Boolean {
        if (!owns(c, op) || phase != Phase.Started && phase != Phase.Reserved) return false
        withdrawActive()
        consent = null
        return true
    }

    /** Observe exact stop and discard receipts, then re-read the versioned file through the port. */
    fun confirm(c: Client, op: Operation, next: Phase): Boolean {
        if (!owns(c, op)) return false
        val attempt = journal.attempt
        val accepted = when (phase) {
            Phase.Withdrawing -> next == Phase.Stopped &&
                (attempt == null || script?.advance(attempt, Event.Stopped) == true)
            Phase.Stopped -> next == Phase.Discarded &&
                (attempt == null || script?.advance(attempt, Event.Discard(attempt)) == true)
            Phase.Verified, Phase.Discarded -> {
                if (next != Phase.Rescanned || script?.active != null) return false
                val state = port?.state(op.file.id())?.value
                if (phase == Phase.Verified) state == DeliveryState.Installed
                else if (attempt == null && state == DeliveryState.Installed) true
                else state == null || state is DeliveryState.NotInstalled || state is DeliveryState.Failed
            }
            else -> false
        }
        if (!accepted) return false
        // Only a verified attempt may survive into the rescan receipt.
        if (next == Phase.Discarded) journal.attempt = null
        phase = next
        return true
    }

    fun ready() = live() && snapshot?.let(PrefetchPolicy::ready) == true

    private fun afterInstall(view: Facts, file: FileKey): Wake? {
        val files = view.catalogue.getValue(file.chapter).map {
            if (it.key == file) it.copy(status = Status.Verified) else it
        }
        val updated = view.copy(
            trigger = if (view.trigger == Trigger.Retry) Trigger.CurrentRequested else view.trigger,
            catalogue = view.catalogue + (file.chapter to files),
        )
        snapshot = updated
        val next = PrefetchPolicy.decide(updated.copy(network = Network.Unmetered)) as? Fetch
        return next?.takeIf { it.file.chapter == file.chapter }?.let { Wake(it.file, it.current) }
    }

    fun consume(c: Client, op: Operation): Boolean {
        if (!owns(c, op) || proposal != null || phase != Phase.Rescanned) return false
        if (issued != null && issued === wake) {
            wake = if (journal.attempt != null && port?.state(op.file.id())?.value == DeliveryState.Installed)
                afterInstall(checkNotNull(snapshot), op.file) else null
        }
        clearOperation()
        if (cleanupOnly) {
            retired.add(c)
            selected = null
            cleanupOnly = false
        }
        return true
    }

    private fun clearOperation() {
        journal.attempt = null
        consent = null
        issued = null
        operation = null
        phase = null
    }

    /** Cold replacement retains only the external operation and its cleanup obligations. */
    fun coldReplace(): Boolean {
        if (!live() || port == null && operation != null && phase != Phase.Rescanned) return false
        withdrawActive()
        session = Any()
        journal.session = session
        needsLiveClient = true
        retired.clear()
        selected = null
        proposal = null
        wake = null
        consent = null
        snapshot = null
        issued = null
        return true
    }
}
