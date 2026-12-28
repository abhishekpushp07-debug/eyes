package studio.services.core

import kotlinx.coroutines.runBlocking
import studio.services.core.delivery.DeliveryOwner.Journal
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event
import org.junit.Test
import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.DeliveryOwner.Client
import studio.services.core.delivery.DeliveryOwner.Phase
import studio.services.core.delivery.PrefetchPolicy
import studio.services.core.delivery.PrefetchPolicy.Transfer
import studio.services.core.delivery.PrefetchPolicy.Decision
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Trigger

class PrefetchPolicyTest {
    private val first = FileKey("a", 1, "base", "1")
    private val second = first.copy(chapter = 2)
    private val third = first.copy(chapter = 3)
    private val catalogue = listOf(first, second, third).associate {
        it.chapter to listOf(Asset(it, if (it == first) Status.Verified else Status.Missing))
    }
    private val baseline = Facts(Trigger.Entered, "a", 1, 1, catalogue, emptySet(), Network.Unmetered)
    private val request = baseline.copy(trigger = Trigger.CurrentRequested, chapter = 2, completed = setOf("a" to 1),
        network = Network.Metered)
    private fun client() = Client("service", 1)

    @Test fun oneAheadOnly() {
        for (trigger in listOf(Trigger.Entered, Trigger.Finished, Trigger.ForegroundBetweenChapters)) {
            val facts = baseline.copy(trigger = trigger, completed = if (trigger == Trigger.Entered) emptySet()
                else setOf("a" to 1))
            if (trigger != Trigger.Entered) check(PrefetchPolicy.decide(facts.copy(completed = emptySet())) ==
                Decision.Idle)
            val ahead = Decision.Fetch(second, false)
            check(PrefetchPolicy.decide(facts) == ahead)
            check(PrefetchPolicy.decide(facts.copy(catalogue = catalogue - 2)) == Decision.Idle)
            val mobile = facts.copy(network = Network.Metered)
            check(PrefetchPolicy.decide(mobile, once = second) == Decision.Idle)
            check(PrefetchPolicy.decide(mobile.copy(allowMetered = true)) == ahead)
            check(PrefetchPolicy.decide(facts, Transfer(second, false, false)) == Decision.CancelPartial(second))
            check(PrefetchPolicy.decide(facts, Transfer(second, false)) == Decision.Idle)
        }
        for (n in 1..33) {
            val file = first.copy(chapter = n + 1)
            val facts = baseline.copy(trigger = Trigger.Finished, chapter = n, completed = setOf("a" to n - 1, "a" to n),
                catalogue = mapOf(n + 1 to listOf(Asset(file, Status.Missing))))
            check(PrefetchPolicy.decide(facts) == Decision.Fetch(file, false))
        }
    }

    @Test fun verificationAndPriority() {
        val files = catalogue + (2 to listOf(Asset(second, Status.Verified)))
        val installed = request.copy(catalogue = files)
        check(PrefetchPolicy.ready(installed))
        val host = DeliveryOwner("service") { 1 }
        val queued = checkNotNull(host.select(request))
        val entered = checkNotNull(host.select(installed.copy(trigger = Trigger.Entered, epoch = 2)))
        check(!host.stop(queued) && entered.file == third && !entered.current)
        check(!PrefetchPolicy.ready(installed.copy(completed = setOf("b" to 1))))
        check(!PrefetchPolicy.ready(request.copy(catalogue = mapOf(2 to listOf(Asset(second, Status.Staged))))))
        val current = request.copy(network = Network.Unmetered)
        check(PrefetchPolicy.decide(current, Transfer(second, false)) == Decision.Promote(second))
        val other = third.copy(title = "b")
        check(PrefetchPolicy.decide(current, Transfer(other, false)) == Decision.CancelPartial(other))
        check(PrefetchPolicy.decide(current, Transfer(other, true)) == Decision.Idle)
        val error = current.copy(catalogue = mapOf(2 to listOf(Asset(second, Status.IntegrityFailure))))
        check(PrefetchPolicy.decide(error) == Decision.Idle)
        check(PrefetchPolicy.decide(error.copy(trigger = Trigger.Retry)) == Decision.Fetch(second, true))
    }

    @Test fun interruptedRescan() = runBlocking {
        for (cold in listOf(false, true)) for (stop in listOf(false, true)) {
            val host = DeliveryOwner("service") { 1 }
            val old = client()
            check(host.commit(old, checkNotNull(host.prepare(old))))
            val firstWake = checkNotNull(host.select(request))
            check(host.approve(firstWake))
            val op = checkNotNull(host.reserve(old, firstWake))
            check(host.start(old, op) && !host.start(old, op) && host.acceptsByte(old, op))
            host.conditions(Network.Metered, false, setOf(second))
            check(!host.acceptsByte(old, op))
            val demand = checkNotNull(host.select(request.copy(epoch = 2)))
            check(!host.confirm(old, op, Phase.Rescanned))
            for (step in listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)) check(host.confirm(old, op, step))
            val alien = client()
            check(!host.consume(alien, op) && host.prepare(Client("other", 1)) == null)
            val lost = checkNotNull(host.prepare(alien))
            check(!host.consume(old, op) && !host.commit(client(), lost))
            if (cold) check(host.coldReplace()) else check(host.abandon(lost))
            check(!host.commit(alien, lost) && host.operation === op)
            check(host.wake === if (cold) null else demand)
            if (stop) check(host.stop(demand) == !cold)
            val recovery = client()
            check(host.commit(recovery, checkNotNull(host.prepare(recovery))))
            check(!host.consume(old, op) && !host.consume(alien, op))
            check(!host.consume(recovery, DeliveryOwner.Operation(op.file)))
            check(host.consume(recovery, op) && !host.consume(recovery, op))
            check(host.reserve(recovery, demand) == null && host.prepare(old) == null)
            val fresh = client()
            check(host.commit(fresh, checkNotNull(host.prepare(fresh))))
            val retry = if (cold || stop) checkNotNull(host.select(request.copy(epoch = 3))) else demand
            check(host.reserve(fresh, retry) == null && !host.approve(firstWake) && host.approve(retry))
            val resumed = checkNotNull(host.reserve(fresh, retry))
            check(!host.withdraw(old, resumed) && host.start(fresh, resumed) && !host.start(fresh, resumed))
            check(host.reserve(fresh, retry) == null && host.acceptsByte(fresh, resumed))
        }
    }

    @Test fun queuedConsentAndVersionAreRechecked() = runBlocking {
        val host = DeliveryOwner("service") { 1 }
        val client = client()
        check(host.commit(client, checkNotNull(host.prepare(client))))
        val demand = checkNotNull(host.select(request))
        check(host.approve(demand))
        host.conditions(Network.Metered, false, setOf(second))
        host.conditions(Network.Metered, false, emptySet())
        check(host.reserve(client, demand) == null && host.approve(demand))
        host.conditions(Network.Offline, false, emptySet())
        host.conditions(Network.Metered, false, emptySet())
        check(host.reserve(client, demand) == null && host.approve(demand))
        val op = checkNotNull(host.reserve(client, demand))
        check(!host.coldReplace() && host.start(client, op))
        check(host.select(baseline.copy(epoch = 2)) == null)
        check(host.select(request.copy(trigger = Trigger.ForegroundBetweenChapters, epoch = 3)) == null)
        check(host.wake === demand && host.acceptsByte(client, op))
        val updated = request.copy(epoch = 4,
            catalogue = mapOf(2 to listOf(Asset(second.copy(version = "2"), Status.Missing))))
        check(PrefetchPolicy.decide(updated.copy(network = Network.Unmetered), Transfer(second, true)) ==
            Decision.CancelPartial(second))
        check(host.select(updated) != null && !host.acceptsByte(client, op))
        check(host.phase == Phase.Withdrawing)
    }

    @Test fun staleProducerAndService() = runBlocking {
        var generation = 1L
        val host = DeliveryOwner("service") { generation }
        val client = client()
        check(host.commit(client, checkNotNull(host.prepare(client))))
        val old = checkNotNull(host.select(request.copy(catalogue =
            mapOf(2 to listOf(Asset(second.copy(version = "0"), Status.Missing))))))
        val pending = checkNotNull(host.select(request.copy(epoch = 2)))
        val active = checkNotNull(host.select(request.copy(epoch = 3)))
        check(host.select(request) == null && !host.approve(old) && !host.stop(pending))
        check(host.approve(active))
        val op = checkNotNull(host.reserve(client, active))
        generation++
        check(!host.start(client, op) && !host.withdraw(client, op) && host.operation === op)
    }

    private fun FileKey.id() = UnitId(title, name, version, chapter)

    private fun DeliveryOwner.install(): Client = client().also { check(commit(it, checkNotNull(prepare(it)))) }

    @Test fun installedFilesAdvanceOnlyAfterRescan() = runBlocking {
        val files = listOf(second, second.copy(name = "b"), second.copy(name = "c"))
        val script = FakeDelivery((files + third).associate { it.id() to 8L })
        val host = DeliveryOwner(Journal("service", script) { 1 })
        val client = host.install()
        val ordered = catalogue + (2 to files.map { Asset(it, Status.Missing) })
        check(host.select(request.copy(catalogue = ordered)) != null)
        for (file in files) {
            val demand = checkNotNull(host.wake)
            check(demand.file == file && demand.current && !host.ready())
            check(host.reserve(client, demand) == null && host.approve(demand))
            val op = checkNotNull(host.reserve(client, demand))
            check(host.start(client, op))
            val attempt = checkNotNull(script.active)
            check(attempt.unit == file.id() && attempt.allowMetered)
            check(!host.advance(client, op, Event.Verified))
            check(host.advance(client, op, Event.Progress(8)))
            check(!host.confirm(client, op, Phase.Rescanned) && !host.ready())
            check(host.advance(client, op, Event.Verified))
            check(!host.consume(client, op) && !host.ready() && host.wake === demand)
            check(host.confirm(client, op, Phase.Rescanned) && host.consume(client, op))
            check(!host.advance(client, op, Event.Progress(8)) && !host.consume(client, op))
            check(script.state(file.id()).value == DeliveryState.Installed)
        }
        check(host.wake == null && host.ready())
        check(script.state(third.id()).value == DeliveryState.NotInstalled(8))
    }

    @Test fun coldReplacementCanOnlyDrainAnExactOperation() = runBlocking {
        for (boundary in Phase.entries) {
            val script = FakeDelivery(mapOf(second.id() to 8L))
            val journal = Journal("service", script) { 1 }
            val old = DeliveryOwner(journal)
            val live = old.install()
            val demand = checkNotNull(old.select(request))
            check(old.approve(demand))
            val op = checkNotNull(old.reserve(live, demand))
            if (boundary != Phase.Reserved) {
                check(old.start(live, op) && old.advance(live, op, Event.Progress(8)))
                when (boundary) {
                    Phase.Verified -> check(old.advance(live, op, Event.Verified))
                    Phase.Started -> Unit
                    else -> check(old.withdraw(live, op))
                }
            }
            val drain = listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)
            for (step in drain.take(drain.indexOf(boundary) + 1)) check(old.confirm(live, op, step))
            check(old.phase == boundary)
            val lost = client()
            val ticket = old.prepare(lost)
            val host = DeliveryOwner(journal)
            check(host.operation === op && host.wake == null && host.select(request) == null)
            check(host.prepare(live) == null && !old.advance(live, op, Event.Verified))
            if (ticket != null) check(!old.commit(lost, ticket) && host.prepare(lost) == null)
            val recovery = host.install()
            check(!host.start(recovery, op) && !host.advance(recovery, op, Event.Progress(8)))
            for (step in drain) {
                if (host.phase == Phase.Rescanned || step.ordinal <= checkNotNull(host.phase).ordinal) continue
                if (host.phase == Phase.Verified && step != Phase.Rescanned) continue
                check(!old.confirm(live, op, step) && !host.confirm(client(), op, step))
                check(!host.confirm(recovery, DeliveryOwner.Operation(op.file), step))
                check(host.confirm(recovery, op, step))
            }
            check(host.consume(recovery, op) && !host.consume(recovery, op))
            check(script.active == null && host.prepare(recovery) == null)
            if (boundary == Phase.Verified) {
                check(script.state(second.id()).value == DeliveryState.Installed && !host.ready())
            } else {
                val fresh = host.install()
                val next = checkNotNull(host.select(request.copy(epoch = 2)))
                check(host.reserve(fresh, next) == null && !host.approve(demand) && host.approve(next))
                check(host.start(fresh, checkNotNull(host.reserve(fresh, next))))
            }
        }
    }

    @Test fun integrityDrainRequiresExplicitRetryAndCurrentGeneration() = runBlocking {
        val script = FakeDelivery(mapOf(second.id() to 8L))
        var generation = 1L
        val journal = Journal("service", script) { generation }
        val host = DeliveryOwner(journal)
        val c = host.install()
        val facts = request.copy(network = Network.Unmetered)
        check(host.select(facts.copy(trigger = Trigger.Entered, epoch = 0)) == null)
        val op = checkNotNull(host.reserve(c, checkNotNull(host.select(facts))))
        check(host.start(c, op) && host.advance(c, op, Event.Progress(3)))
        check(host.advance(c, op, Event.Fail(DeliveryFailure.Integrity)))
        check(!host.advance(c, op, Event.Progress(8)) && script.draining)
        for (step in listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)) check(host.confirm(c, op, step))
        check(host.consume(c, op))
        check(host.reserve(c, checkNotNull(host.select(facts.copy(epoch = 2)))) == null)
        val retry = facts.copy(trigger = Trigger.Retry, epoch = 3,
            catalogue = mapOf(2 to listOf(Asset(second, Status.IntegrityFailure))))
        val active = checkNotNull(host.reserve(c, checkNotNull(host.select(retry))))
        check(host.start(c, active) && !host.advance(c, op, Event.Progress(8)))
        generation++
        check(!host.advance(c, active, Event.Progress(8)) && !host.coldReplace())
        check(runCatching { DeliveryOwner(journal) }.exceptionOrNull() is IllegalStateException)
        check(script.state(second.id()).value == DeliveryState.Pending)
    }

    @Test fun foreignAndMalformedVersionsNeverReserve() {
        val script = FakeDelivery(mapOf(second.id() to 8L))
        val host = DeliveryOwner(Journal("service", script) { 1 })
        val c = host.install()
        for ((i, version) in listOf("2", "").withIndex()) {
            val facts = request.copy(epoch = i.toLong(), network = Network.Unmetered,
                catalogue = mapOf(2 to listOf(Asset(second.copy(version = version), Status.Missing))))
            val wake = host.select(facts)
            check(wake == null || host.reserve(c, wake) == null)
            check(host.operation == null && script.active == null)
        }
        val valid = request.copy(epoch = 2, network = Network.Unmetered)
        check(host.reserve(c, checkNotNull(host.select(valid))) != null)
    }
}
