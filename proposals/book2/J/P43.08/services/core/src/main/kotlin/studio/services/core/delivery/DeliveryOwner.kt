package studio.services.core.delivery

import studio.services.core.delivery.PrefetchPolicy.Decision.Fetch
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.delivery.PrefetchPolicy.Status

/** JVM model. All calls run on one app-wide writer. Only trusted setup may prepare, abandon or restart. */
class DeliveryOwner(private val site: String, private val generation: () -> Long) {
    class Client(val site: String, val generation: Long)
    class Wake internal constructor(val file: FileKey, val current: Boolean)
    class Ticket internal constructor(internal val client: Client, internal val cleanup: Operation?)
    class Operation internal constructor(val file: FileKey)
    enum class Phase { Reserved, Started, Withdrawing, Stopped, Discarded, Rescanned }

    private val pinned = generation()
    private var selected: Client? = null
    private val retired = java.util.Collections.newSetFromMap(java.util.WeakHashMap<Client, Boolean>())
    private var proposal: Ticket? = null
    private var cleanupOnly = false
    private var consent: Wake? = null
    private var snapshot: Facts? = null
    private var epoch = Long.MIN_VALUE
    private var issued: Wake? = null
    var wake: Wake? = null
        private set
    var operation: Operation? = null
        private set
    var phase: Phase? = null
        private set

    private fun valid(c: Client) = c.site == site && c.generation == pinned && generation() == pinned
    private fun owns(c: Client, op: Operation) = c === selected && op === operation && valid(c)

    // A rotated client gets only the exact outstanding receipt. Live work needs a second setup.
    fun prepare(c: Client): Ticket? {
        if (!valid(c) || c === selected || c in retired || proposal != null) return null
        if (operation != null && phase != Phase.Rescanned) return null
        return Ticket(c, operation).also { proposal = it }
    }

    fun commit(c: Client, ticket: Ticket): Boolean {
        if (ticket !== proposal || ticket.client !== c || ticket.cleanup !== operation || !valid(c)) return false
        selected?.let { retired.add(it) }
        selected = c
        cleanupOnly = operation != null
        proposal = null
        consent = null
        return true
    }

    fun abandon(ticket: Ticket): Boolean {
        if (proposal !== ticket) return false
        proposal = null
        return true
    }

    /** Trusted producer publishes each selection with an increasing epoch, including equal reissues. */
    fun select(facts: Facts): Wake? {
        if (facts.epoch <= epoch) return null
        epoch = facts.epoch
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
            val needed = if (snapshot?.trigger == Trigger.Retry) Status.IntegrityFailure else Status.Missing
            if ((file.title to file.chapter) !in view.completed &&
                view.catalogue[file.chapter]?.any { it.key == file && it.fits && it.status == needed } == true) {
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
        if (request !== wake || operation != null || selected == null || cleanupOnly || proposal != null) return false
        val view = snapshot ?: return false
        if (view.network != Network.Metered || PrefetchPolicy.decide(view, once = request.file) !is Fetch) return false
        consent = request
        return true
    }

    fun stop(request: Wake): Boolean {
        if (request !== wake) return false
        consent = null
        wake = null
        if (request === issued) withdrawActive()
        return true
    }

    fun conditions(network: Network, meteredSetting: Boolean, noRoom: Set<FileKey>) {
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

    fun reserve(c: Client, request: Wake): Operation? {
        if (selected !== c || cleanupOnly || proposal != null || !valid(c) || operation != null) return null
        if (!permitted(request)) return null
        issued = request
        phase = Phase.Reserved
        return Operation(request.file).also { operation = it }
    }

    fun start(c: Client, op: Operation): Boolean {
        if (!owns(c, op) || phase != Phase.Reserved || !permitted(issued)) return false
        phase = Phase.Started
        return true
    }

    fun acceptsByte(c: Client, op: Operation) = owns(c, op) && phase == Phase.Started && permitted(issued)

    private fun withdrawActive() {
        if (phase == Phase.Reserved || phase == Phase.Started) phase = Phase.Withdrawing
    }

    fun withdraw(c: Client, op: Operation): Boolean {
        if (!owns(c, op) || phase != Phase.Started && phase != Phase.Reserved) return false
        withdrawActive()
        consent = null
        return true
    }

    /** Each step represents the corresponding transport acknowledgement. */
    fun confirm(c: Client, op: Operation, next: Phase): Boolean {
        if (!owns(c, op) || cleanupOnly) return false
        val expected = when (phase) {
            Phase.Withdrawing -> Phase.Stopped
            Phase.Stopped -> Phase.Discarded
            Phase.Discarded -> Phase.Rescanned
            else -> return false
        }
        if (next != expected) return false
        phase = next
        return true
    }

    fun consume(c: Client, op: Operation): Boolean {
        if (!owns(c, op) || proposal != null || phase != Phase.Rescanned) return false
        if (issued === wake) wake = null
        consent = null
        issued = null
        operation = null
        phase = null
        if (cleanupOnly) {
            retired.add(c)
            selected = null
            cleanupOnly = false
        }
        return true
    }

    /** Simulated cold replacement at the rescan boundary. The external operation survives, local rights do not. */
    fun coldReplace(): Boolean {
        if (operation != null && phase != Phase.Rescanned) return false
        selected?.let { retired.add(it) }
        selected = null
        proposal = null
        wake = null
        consent = null
        snapshot = null
        issued = null
        return true
    }
}
