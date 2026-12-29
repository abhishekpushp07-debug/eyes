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

    @Test fun chapterOnlyComparatorCannotImplyCompletionOfAnotherTitle() {
        val foreign = sortedSetOf(compareBy<Pair<String, Int>> { it.second }, "b" to 1)
        val wrong = request.copy(completed = foreign, network = Network.Unmetered)
        check(!PrefetchPolicy.ready(wrong.copy(catalogue = mapOf(2 to listOf(Asset(second, Status.Verified))))))
        check(PrefetchPolicy.decide(wrong) == Decision.Idle)
        for (trigger in listOf(Trigger.Finished, Trigger.ForegroundBetweenChapters)) {
            check(PrefetchPolicy.decide(baseline.copy(trigger = trigger, completed = foreign)) == Decision.Idle)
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
            val old = host.openClient()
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
            val alien = host.openClient()
            check(!host.consume(alien, op) && host.prepare(DeliveryOwner("other") { 1 }.openClient()) == null)
            val lost = checkNotNull(host.prepare(alien))
            check(!host.consume(old, op) && !host.commit(host.openClient(), lost))
            if (cold) check(host.coldReplace()) else check(host.abandon(lost))
            check(!host.commit(alien, lost) && host.operation === op)
            check(host.wake === if (cold) null else demand)
            if (stop) check(host.stop(demand) == !cold)
            val recovery = host.openClient()
            check(host.commit(recovery, checkNotNull(host.prepare(recovery))))
            check(!host.consume(old, op) && !host.consume(alien, op))
            check(!host.consume(recovery, DeliveryOwner.Operation(op.file)))
            check(host.consume(recovery, op) && !host.consume(recovery, op))
            check(host.reserve(recovery, demand) == null && host.prepare(old) == null)
            val fresh = host.openClient()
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
        val client = host.openClient()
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
        val client = host.openClient()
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

    private fun DeliveryOwner.install(): Client = openClient().also { check(commit(it, checkNotNull(prepare(it)))) }

    @Test fun refusedFetchExpiresTheReservationAndMobileConsent() = runBlocking {
        val script = FakeDelivery(mapOf(second.id() to 8L))
        val journal = Journal("service", script) { 1 }
        val host = DeliveryOwner(journal)
        val c = host.install()
        val demand = checkNotNull(host.select(request))
        check(host.approve(demand))
        val op = checkNotNull(host.reserve(c, demand))
        script.refuseNextFetch = true
        check(!host.start(host.openClient(), op) && host.operation === op)
        check(!host.start(c, op) && !host.acceptsByte(c, op))
        check(host.phase == null && host.operation == null && host.wake == null)
        check(script.active == null && journal.attempt == null && !host.ready())
        check(!host.consume(c, op) && !host.approve(demand) && !host.start(c, op))
        check(host.select(request) == null)
        val next = checkNotNull(host.select(request.copy(epoch = 2)))
        check(host.reserve(c, next) == null && host.approve(next))
        check(host.start(c, checkNotNull(host.reserve(c, next))))
        check(!host.withdraw(c, op) && script.active?.allowMetered == true)
    }

    @Test fun foreignFetchBetweenReserveAndStartKeepsExclusiveOwnership() = runBlocking {
        for (file in listOf(second, second.copy(title = "other"), second.copy(version = "2"))) {
            val script = FakeDelivery(listOf(second, file).associate { it.id() to 8L })
            val journal = Journal("service", script) { 1 }
            val host = DeliveryOwner(journal)
            val c = host.install()
            val prior = checkNotNull(host.reserve(c, checkNotNull(host.select(baseline))))
            script.fetch(file.id(), false)
            val other = checkNotNull(script.active)
            check(!host.start(c, prior) && host.operation == null && journal.attempt == null)
            check(!host.withdraw(c, prior) && !host.advance(c, prior, Event.Progress(8)))
            check(script.active === other && !script.draining && script.advance(other, Event.Progress(1)))
            val next = checkNotNull(host.select(baseline.copy(epoch = 2)))
            check(host.reserve(c, next) == null)
            script.cancel(other.unit)
            check(script.advance(other, Event.Stopped) && host.reserve(c, next) == null)
            check(script.advance(other, Event.Discard(other)))
            check(host.start(c, checkNotNull(host.reserve(c, next))))
            check(script.active !== other && script.active?.unit == second.id())
        }
    }

    @Test fun startRechecksInstallationAndIntegrityAfterReservation() = runBlocking {
        for (installed in listOf(true, false)) {
            val script = FakeDelivery(mapOf(second.id() to 8L))
            val host = DeliveryOwner(Journal("service", script) { 1 })
            val c = host.install()
            val op = checkNotNull(host.reserve(c, checkNotNull(host.select(baseline))))
            script.fetch(second.id(), false)
            val other = checkNotNull(script.active)
            check(script.advance(other, Event.Progress(8)))
            if (installed) check(script.advance(other, Event.Verified)) else {
                check(script.advance(other, Event.Fail(DeliveryFailure.Integrity)))
                check(script.advance(other, Event.Stopped) && script.advance(other, Event.Discard(other)))
            }
            check(!host.start(c, op) && host.operation == null && script.active == null)
            check(host.reserve(c, checkNotNull(host.select(baseline.copy(epoch = 2)))) == null)
            val expected = if (installed) DeliveryState.Installed else DeliveryState.Failed(DeliveryFailure.Integrity)
            check(script.state(second.id()).value == expected)
        }
    }

    @Test fun unusedReservationCanDrainWithoutTakingCreditForAnExternalInstall() = runBlocking {
        for (cold in listOf(false, true)) {
            val script = FakeDelivery(mapOf(second.id() to 8L))
            val journal = Journal("service", script) { 1 }
            val old = DeliveryOwner(journal)
            val c = old.install()
            val demand = checkNotNull(old.select(request.copy(network = Network.Unmetered)))
            val op = checkNotNull(old.reserve(c, demand))
            script.fetch(second.id(), false)
            val other = checkNotNull(script.active)
            check(script.advance(other, Event.Progress(8)) && script.advance(other, Event.Verified))
            val host = if (cold) DeliveryOwner(journal) else old.also { check(it.withdraw(c, op)) }
            val client = if (cold) host.install() else c
            for (step in listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)) check(host.confirm(client, op, step))
            check(host.consume(client, op) && !host.consume(client, op) && !host.ready() && host.wake == null)
            check(script.state(second.id()).value == DeliveryState.Installed)
        }
    }

    @Test fun foreignInstallOnEitherSideOfRescanCannotReviveADiscardedAttempt() = runBlocking {
        for (rescanned in listOf(false, true)) {
            val script = FakeDelivery(mapOf(second.id() to 8L))
            val host = DeliveryOwner(Journal("service", script) { 1 })
            val c = host.install()
            val demand = checkNotNull(host.select(request.copy(network = Network.Unmetered)))
            val op = checkNotNull(host.reserve(c, demand))
            check(host.start(c, op) && host.withdraw(c, op))
            check(host.confirm(c, op, Phase.Stopped) && host.confirm(c, op, Phase.Discarded))
            if (rescanned) check(host.confirm(c, op, Phase.Rescanned))
            script.fetch(second.id(), false)
            val other = checkNotNull(script.active)
            check(script.advance(other, Event.Progress(8)) && script.advance(other, Event.Verified))
            if (!rescanned) check(host.confirm(c, op, Phase.Rescanned))
            check(host.consume(c, op) && !host.ready() && host.wake == null)
            check(script.state(second.id()).value == DeliveryState.Installed)
        }
    }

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
            val lost = old.openClient()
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
                check(!old.confirm(live, op, step) && !host.confirm(host.openClient(), op, step))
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

    @Test fun coldRecoveryRequiresFreshClientAndSelection() = runBlocking {
        val script = FakeDelivery(mapOf(second.id() to 8L))
        val journal = Journal("service", script) { 1 }
        val old = DeliveryOwner(journal)
        val c = old.install()
        val unopened = old.openClient()
        val demand = checkNotNull(old.select(request))
        check(old.approve(demand))
        val op = checkNotNull(old.reserve(c, demand))
        check(old.start(c, op))
        val fresh = DeliveryOwner(journal)
        val foreign = DeliveryOwner("service") { 1 }.openClient()
        check(fresh.prepare(unopened) == null && fresh.prepare(foreign) == null)
        check(fresh.prepare(old.openClient()) == null && fresh.prepare(c) == null)
        check(fresh.select(request.copy(epoch = 2)) == null && fresh.wake == null)
        val recovery = fresh.openClient()
        val ticket = checkNotNull(fresh.prepare(recovery))
        check(!fresh.confirm(recovery, op, Phase.Stopped))
        check(fresh.commit(recovery, ticket))
        check(fresh.select(request.copy(epoch = 3)) == null && !fresh.approve(demand))
        for (step in listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)) check(fresh.confirm(recovery, op, step))
        check(fresh.consume(recovery, op) && fresh.wake == null)
        check(fresh.select(request.copy(epoch = 4)) == null)
        val live = fresh.install()
        check(fresh.select(request.copy(epoch = 4)) == null)
        val next = checkNotNull(fresh.select(request.copy(epoch = 5)))
        check(fresh.reserve(live, next) == null && !fresh.approve(demand) && fresh.approve(next))
        check(fresh.start(live, checkNotNull(fresh.reserve(live, next))))
    }

    @Test fun sameUnitDifferentAttemptCannotBeCancelledByRecovery() = runBlocking {
        val script = FakeDelivery(mapOf(second.id() to 8L))
        val journal = Journal("service", script) { 1 }
        val old = DeliveryOwner(journal)
        val c = old.install()
        val demand = checkNotNull(old.select(request.copy(network = Network.Unmetered)))
        val op = checkNotNull(old.reserve(c, demand))
        check(old.start(c, op))
        val first = checkNotNull(script.active)
        script.cancel(first.unit)
        check(script.advance(first, Event.Stopped) && script.advance(first, Event.Discard(first)))
        script.fetch(first.unit, false)
        val replacement = checkNotNull(script.active)
        val fresh = DeliveryOwner(journal)
        val recovery = fresh.install()
        check(!fresh.confirm(recovery, op, Phase.Stopped))
        check(fresh.operation === op && script.active === replacement && !script.draining)
        check(script.advance(replacement, Event.Progress(1)))
    }

    @Test fun sameChapterRollbackRetiresObsoleteForegroundWork() = runBlocking {
        val current = request.copy(network = Network.Unmetered)
        for (trigger in listOf(Trigger.Entered, Trigger.Finished, Trigger.ForegroundBetweenChapters)) {
            for (started in listOf(false, true)) {
                val script = FakeDelivery(mapOf(second.id() to 8L))
                val host = DeliveryOwner(Journal("service", script) { 1 })
                val client = host.install()
                val demand = checkNotNull(host.select(current))
                val op = checkNotNull(host.reserve(client, demand))
                if (started) check(host.start(client, op))
                val rollback = current.copy(trigger = trigger, epoch = 2, completed = setOf("other" to 1))
                check(PrefetchPolicy.decide(rollback, Transfer(second, true)) == Decision.CancelPartial(second))
                check(host.select(rollback) == null && host.wake == null && host.phase == Phase.Withdrawing)
                check(!host.start(client, op) && !host.advance(client, op, Event.Progress(8)))
                check(!host.approve(demand) && !host.ready() && host.select(current) == null)
                for (step in listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)) {
                    check(host.confirm(client, op, step))
                }
                check(host.consume(client, op) && !host.ready() && script.active == null)
            }
        }
    }

    @Test fun foregroundKeepsItsPlaceButUsesTheRefreshedManifest() = runBlocking {
        val extra = second.copy(name = "extra")
        val script = FakeDelivery(listOf(second, extra, third).associate { it.id() to 8L })
        val host = DeliveryOwner(Journal("service", script) { 1 })
        val client = host.install()
        val demand = checkNotNull(host.select(request))
        check(host.approve(demand))
        val op = checkNotNull(host.reserve(client, demand))
        check(host.start(client, op))
        val expanded = catalogue + (2 to listOf(Asset(second, Status.Missing), Asset(extra, Status.Missing)))
        val refreshed = request.copy(epoch = 2, trigger = Trigger.ForegroundBetweenChapters, catalogue = expanded)
        check(host.select(refreshed) == null && host.wake === demand && host.acceptsByte(client, op))
        check(host.advance(client, op, Event.Progress(8)) && host.advance(client, op, Event.Verified))
        check(host.confirm(client, op, Phase.Rescanned) && host.consume(client, op))
        val next = checkNotNull(host.wake)
        check(next.current && next.file == extra && !host.ready() && host.reserve(client, next) == null)
        check(script.state(third.id()).value == DeliveryState.NotInstalled(8))
    }

    @Test fun mixedVersionsAndReorderedFirstMissingFileInvalidateTheOldRequest() = runBlocking {
        val current = request.copy(network = Network.Unmetered)
        val extra = second.copy(name = "extra")
        for (files in listOf(
            listOf(Asset(second, Status.Missing), Asset(extra.copy(version = "0"), Status.Verified)),
            listOf(Asset(extra, Status.Missing), Asset(second, Status.Missing)),
        )) {
            val host = DeliveryOwner("service") { 1 }
            val client = host.install()
            val op = checkNotNull(host.reserve(client, checkNotNull(host.select(current))))
            check(host.start(client, op))
            val changed = current.copy(trigger = Trigger.Entered, epoch = 2, catalogue = mapOf(2 to files))
            check(PrefetchPolicy.decide(changed, Transfer(second, true)) == Decision.CancelPartial(second))
            check(host.select(changed) == null && host.phase == Phase.Withdrawing && !host.acceptsByte(client, op))
        }
        val mixed = listOf(Asset(second, Status.Verified), Asset(extra.copy(version = "0"), Status.Verified))
        check(!PrefetchPolicy.ready(current.copy(catalogue = mapOf(2 to mixed))))
    }

    @Test fun reservationRefusalDropsOnlyThePendingMobileGrant() = runBlocking {
        val script = FakeDelivery(mapOf(second.id() to 8L, third.id() to 8L))
        val host = DeliveryOwner(Journal("service", script) { 1 })
        val client = host.install()
        val demand = checkNotNull(host.select(request))
        check(host.approve(demand))
        script.fetch(third.id(), false)
        val occupied = checkNotNull(script.active)
        check(host.reserve(client, demand) == null && script.active === occupied && !script.draining)
        script.cancel(occupied.unit)
        check(script.advance(occupied, Event.Stopped) && script.advance(occupied, Event.Discard(occupied)))
        check(host.reserve(client, demand) == null && host.operation == null)
        check(host.approve(demand) && host.reserve(host.openClient(), demand) == null)
        check(host.start(client, checkNotNull(host.reserve(client, demand))))
        check(script.active?.unit == second.id() && script.active?.allowMetered == true)
    }

    @Test fun laterEventsCannotGrantOrEraseAnActiveRetry() {
        val failed = request.copy(trigger = Trigger.Retry, network = Network.Unmetered,
            catalogue = mapOf(2 to listOf(Asset(second, Status.IntegrityFailure))))
        val retry = Transfer(second, current = true, retry = true)
        for (trigger in listOf(Trigger.Entered, Trigger.Finished, Trigger.ForegroundBetweenChapters)) {
            check(PrefetchPolicy.decide(failed.copy(trigger = trigger), retry) == Decision.Idle)
        }
        for (current in listOf(false, true)) {
            val original = Transfer(second, current)
            check(PrefetchPolicy.decide(failed, original) == Decision.CancelPartial(second))
        }
        check(PrefetchPolicy.decide(request.copy(network = Network.Unmetered), retry) ==
            Decision.CancelPartial(second))
    }
}
