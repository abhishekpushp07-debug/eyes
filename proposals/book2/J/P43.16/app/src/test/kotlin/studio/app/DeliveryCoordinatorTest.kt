package studio.app

import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.delivery.*
import studio.platform.net.FakeConnectivity
import studio.platform.net.Link
import studio.platform.packs.*
import studio.platform.storage.Room
import studio.services.core.access.*
import studio.services.core.delivery.*
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.play.delivery.ForegroundAttempts
import studio.services.play.delivery.ForegroundAttempts.Start

class DeliveryCoordinatorTest {
    @get:Rule val temp = TemporaryFolder()
    private val link = FakeConnectivity(Link.Unmetered)
    private val title = TitleSnapshot(Handover.Next, Pace.Own, null)
    private val completed = mutableSetOf<Pair<String, Int>>()
    private val files = mutableListOf<File>()
    private val cells = mutableMapOf<UnitId, MutableStateFlow<DeliveryState>>()
    private class Arrival(val generation: Long, var dispatch: ForegroundAttempts.Dispatch?)
    private val arrivals = mutableMapOf<UnitId, Arrival>()
    private val terminals = mutableMapOf<UnitId, Discard>()
    private val starts = mutableListOf<UnitId>()
    private var free = 51_000_000L
    private var checked = 0
    private var epoch = 0L
    private var stops = 0
    private var now = 0L
    private var nextStart = Start.Accepted
    private val stopping get() = port.stopping
    private val room = object : Room<UnitId> {
        override fun freeBytes() = free
        override fun unitBytes(unit: UnitId) = 0L
        override fun saveBytes() = 0L
    }
    private val port = object : DeliveryWriter {
        override var client = Any()
        override var request: Request? = null
        override var active: Attempt? = null
        val transport = ForegroundAttempts { active == null }
        fun beginForeground(sequence: Long): Boolean {
            if (!transport.beginForeground(sequence)) return false
            request = null
            client = Any()
            return true
        }
        override val reserved get() = transport.active?.transfer as Attempt?
        override val stopping get() = transport.stopping

        override fun requestStop(attempt: Attempt): Boolean {
            val issued = transport.active ?: return false
            return issued.transfer === attempt && active === attempt && transport.requestStop(issued)
        }

        fun terminal(attempt: Attempt, failure: DeliveryFailure? = null): Boolean {
            val issued = transport.active ?: return false
            return issued.transfer === attempt && transport.settle(issued, failure, now)
        }
        override lateinit var receipts: DispatchReceipts
        override fun generation(id: UnitId) = arrivals[id]?.generation
        override fun state(unit: UnitId) = cells.getValue(unit)
        override val discards get() = terminals.values.toList()
        override fun recordDiscard(event: Discard): Boolean {
            val id = event.attempt.id
            val arrival = arrivals[id] ?: return false
            val issued = arrival.dispatch ?: return false
            if (terminals[id] !== event || issued.transfer !== event.attempt || issued.id != id ||
                issued.client !== event.attempt.client || arrival.generation != event.generation || event.at > now
            ) return false
            val settled = transport.discard(issued, event.generation, event.at) { original, generation ->
                original === issued && Files.notExists(temp.root.toPath().resolve(generation.toString()),
                    java.nio.file.LinkOption.NOFOLLOW_LINKS)
            }
            if (!settled) return false
            terminals.remove(id)
            arrivals.remove(id)
            state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
            return true
        }
        override fun recordVerification(id: UnitId, generation: Long, valid: Boolean): Boolean {
            val arrival = arrivals[id] ?: return false
            if (id in terminals || arrival.generation != generation || state(id).value != DeliveryState.Installed)
                return false
            val issued = arrival.dispatch
            if (issued != null && (issued.id != id || !transport.verify(issued, generation, valid, now))) return false
            arrival.dispatch = null
            if (!valid) {
                arrivals.remove(id)
                state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
            }
            return true
        }
        override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
            check(active == null)
            val r = checkNotNull(request)
            val retry = r.trigger == Trigger.Retry
            val current = retry || r.trigger == Trigger.CurrentRequested
            val transfer = Attempt(client, unit, current, retry, allowMetered && !r.allowMetered)
            transport.admit(client, unit, now, current, transfer) {
                val reply = nextStart
                nextStart = Start.Accepted
                if (reply == Start.Accepted) {
                    active = transfer
                    state(unit).value = DeliveryState.Pending
                    starts.add(unit)
                }
                reply
            }
        }
        override fun cancel(unit: UnitId) {
            check(active?.id == unit)
            check(stopping)
            stops++
        }
        override fun promote(attempt: Attempt) {
            check(attempt === active)
            check(reserved === attempt && !stopping)
            attempt.promote()
        }
        override suspend fun remove(unit: UnitId) = error("never remove by name")
    }
    private fun drain() {
        check(stopping)
        val old = checkNotNull(port.active)
        port.state(old.id).value = if (old.retry) DeliveryState.Failed(DeliveryFailure.Integrity)
            else DeliveryState.NotInstalled(2)
        port.active = null
        check(port.terminal(old))
    }
    @org.junit.Before fun install() {
        DispatchReceipts(temp.root.toPath()).provision()
    }

    private fun open(): DeliveryCoordinator {
        port.receipts = DispatchReceipts(temp.root.toPath())
        port.client = Any()
        port.request = null
        return DeliveryCoordinator(port, link, room, AccessPolicy { 0L }, 1..1) { chapter, stream ->
            checked++
            stream.read().takeIf { it == 1 && stream.read() == chapter }
        }
    }
    private fun hash(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).toHexString()
    private fun file(n: Int, v: Int = 1): UnitId {
        val id = UnitId("demo", "u$n", v.toString(), n)
        val stamp = FileStamp(2, hash(byteArrayOf(1, n.toByte())))
        val edition = Edition(id.title, v, Origin.Delivered)
        val root = temp.root.toPath()
        files.add(File(id, 2, DeliveredPacks(root, root.resolve("retained"), edition, "s", id.file,
            mapOf("packs/e$n.pack" to stamp))))
        cells[id] = MutableStateFlow<DeliveryState>(DeliveryState.NotInstalled(2))
        return id
    }
    private fun arrive(id: UnitId, bad: Boolean = false) {
        check(port.active == null || port.active?.id == id && !stopping)
        val n = id.chapter
        val bytes = byteArrayOf(1, n.toByte())
        val generation = ++epoch
        val root = temp.root.toPath().resolve(generation.toString())
        Files.createDirectories(root.resolve("packs"))
        Files.writeString(root.resolve("manifest.tsv"), "packs/e$n.pack\t2\t${hash(bytes)}\n")
        if (bad) bytes[0] = 0
        Files.write(root.resolve("packs/e$n.pack"), bytes)
        val issued = port.transport.active
        check(issued?.transfer === port.active && arrivals[id]?.dispatch == null)
        port.active = null
        if (issued != null) check(port.transport.settle(issued, null, now, generation))
        arrivals[id] = Arrival(generation, issued)
        port.state(id).value = DeliveryState.Installed
    }
    private fun select(
        id: UnitId, trigger: Trigger, mobile: Boolean = false, always: Boolean = false, tooOld: Boolean = false,
    ): Request {
        val n = if (trigger == Trigger.CurrentRequested || trigger == Trigger.Retry) id.chapter else id.chapter - 1
        return Request(port.client, ++epoch, trigger, n, id, title, completed.toSet(),
            files.filter { it.id.version == id.version }, allowMetered = always, once = id.takeIf { mobile },
            appTooOld = tooOld).also { port.request = it }
    }
    @Test fun finishAndForegroundVerifyArrivalAcrossColdReplacement() = runBlocking {
        val next = file(2)
        val old = open()
        check(old.reconcile(select(next, Trigger.Finished)) is EpisodeAccess.Unavailable)
        check(starts.isEmpty())
        completed.add("demo" to 1)
        val finish = select(next, Trigger.Finished)
        repeat(2) { check(old.reconcile(finish) is Downloading) }
        check(starts == listOf(next))
        val app = open()
        arrive(next)
        check(old.reconcile(finish) == null && app.reconcile(finish) == null)
        check(checked == 0)
        repeat(3) {
            check(open().reconcile(select(next, Trigger.ForegroundBetweenChapters)) == EpisodeAccess.Ready)
        }
        check(checked == 1 && starts.size == 1)
    }

    @Test fun entryStagesOnlyOneAheadWithoutUnlockOrDailyCap() = runBlocking {
        val ids = (1..9).map { file(it) }
        val app = open()
        arrive(ids.first())
        for ((index, next) in ids.drop(1).withIndex()) {
            val entry = select(next, Trigger.Entered)
            check(app.reconcile(entry) is EpisodeAccess.Unavailable)
            check(port.active?.id == next)
            arrive(next)
            check(app.reconcile(entry) is EpisodeAccess.Unavailable)
            check(starts.size == index + 1)
            completed.add("demo" to index + 1)
            check(app.reconcile(select(next, Trigger.Finished)) == EpisodeAccess.Ready)
            check(port.active == null)
        }
    }

    @Test fun exactStopAndForegroundPriority() = runBlocking {
        val first = file(1)
        val second = file(2)
        val third = file(3)
        completed.addAll(listOf("demo" to 1, "demo" to 2))
        val app = open()
        app.reconcile(select(third, Trigger.ForegroundBetweenChapters))
        val old = checkNotNull(port.active)
        repeat(2) { app.reconcile(select(second, Trigger.CurrentRequested)) }
        check(stops == 1 && starts == listOf(third))
        drain()
        app.reconcile(select(second, Trigger.CurrentRequested))
        app.reconcile(select(third, Trigger.ForegroundBetweenChapters))
        check(port.active?.id == second && !stopping && !app.stop(old))
        val exact = checkNotNull(port.active)
        val fresh = open()
        check(!app.stop(exact))
        val request = select(first, Trigger.CurrentRequested)
        val other = Attempt(Any(), exact.id, false, false, false)
        port.active = other
        check(fresh.reconcile(request) == null && !fresh.stop(other) && !stopping)
        port.active = exact
        fresh.reconcile(request)
        check(stopping && stops == 2)
        drain()
        fresh.reconcile(request)
        check(port.active == null)
        fresh.reconcile(select(first, Trigger.CurrentRequested))
        check(!fresh.stop(exact) && starts == listOf(third, second, first))
    }

    @Test fun corruptArrivalRequiresRetryAndMeteredConsent() = runBlocking {
        val next = file(2)
        completed.add("demo" to 1)
        val app = open()
        link.set(Link.Metered)
        app.reconcile(select(next, Trigger.Finished, true))
        app.reconcile(select(next, Trigger.CurrentRequested))
        check(starts.isEmpty())
        val approved = select(next, Trigger.CurrentRequested, true)
        app.reconcile(approved)
        check(port.active?.once == true)
        arrive(next, true)
        check(app.reconcile(approved) is NeedsDownload)
        now = 1_000
        app.reconcile(select(next, Trigger.Retry))
        link.set(Link.Unmetered)
        app.reconcile(select(next, Trigger.ForegroundBetweenChapters))
        check(starts.size == 1)
        val retry = select(next, Trigger.Retry)
        app.reconcile(retry)
        check(port.active?.retry == true)
        arrive(next)
        check(app.reconcile(retry) == EpisodeAccess.Ready)
        check(starts.size == 2)
    }

    @Test fun roomNetworkAndVersionRecheckedOnForeground() = runBlocking {
        val old = file(2)
        val next = file(2, 2)
        completed.add("demo" to 1)
        val app = open()
        free = 50_000_000L
        check(app.reconcile(select(old, Trigger.Finished)) == StorageFull(2))
        free += 2
        link.set(Link.None)
        app.reconcile(select(old, Trigger.ForegroundBetweenChapters))
        check(starts.isEmpty())
        link.set(Link.Unmetered)
        app.reconcile(select(old, Trigger.ForegroundBetweenChapters))
        app.reconcile(select(next, Trigger.ForegroundBetweenChapters))
        check(stopping && starts == listOf(old))
        drain()
        val current = select(next, Trigger.ForegroundBetweenChapters)
        app.reconcile(current)
        free--
        app.reconcile(current)
        check(stopping && starts == listOf(old, next))
    }

    @Test fun noApprovalReplayAfterFailureOrLossAndRevokeStaleFinish() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val app = open()
        link.set(Link.None)
        val stale = select(id, Trigger.CurrentRequested, true)
        app.reconcile(stale)
        link.set(Link.Metered)
        app.reconcile(stale)
        check(starts.isEmpty())
        val once = select(id, Trigger.CurrentRequested, true)
        app.reconcile(once)
        val failed = checkNotNull(port.active)
        port.active = null
        port.state(id).value = DeliveryState.Failed(DeliveryFailure.Network)
        check(port.terminal(failed, DeliveryFailure.Network))
        app.reconcile(once)
        check(starts == listOf(id))
        now = 1_000
        link.set(Link.Unmetered)
        app.reconcile(select(id, Trigger.Finished))
        completed.clear()
        app.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        check(stopping && starts.size == 2)
    }

    @Test fun revokingDefaultMobilePermissionStopsTheActiveFile() = runBlocking {
        val first = file(1)
        val app = open()
        link.set(Link.Metered)
        app.reconcile(select(first, Trigger.CurrentRequested, always = true))
        check(port.active?.once == false)
        app.reconcile(select(first, Trigger.CurrentRequested))
        check(stopping && starts == listOf(first))
    }

    @Test fun coldReopenCannotReplaySpentApprovalOrResetTheCounter() = runBlocking {
        val id = file(1)
        val app = open()
        link.set(Link.Metered)
        val once = select(id, Trigger.CurrentRequested, mobile = true)
        app.reconcile(once)
        val old = checkNotNull(port.active)
        val next = open()
        check(port.reserved === old && port.active?.client === once.client)
        val draining = select(id, Trigger.CurrentRequested, mobile = true)
        next.reconcile(draining)
        drain()
        epoch = 0
        val fresh = open()
        repeat(2) { fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true)) }
        check(starts == listOf(id) && !fresh.stop(old))
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        check(port.active == null)
        fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(id, id))
    }

    @Test fun interruptedWriteAndBrokenReceiptCannotAuthorizeFetch() = runBlocking {
        val id = file(1)
        val path = temp.root.toPath().resolve("consumed")
        val original = Files.readAllBytes(path)
        val damaged = original.clone()
        damaged[0] = 1
        for (bytes in listOf(byteArrayOf(), original.copyOf(8), original.copyOf(17), damaged)) {
            Files.write(path, bytes)
            open().reconcile(select(id, Trigger.CurrentRequested))
            check(starts.isEmpty())
        }
        Files.delete(path)
        open().reconcile(select(id, Trigger.CurrentRequested))
        check(starts.isEmpty())
        Files.write(path, original)
        Files.write(path.resolveSibling("receipt-stale.tmp"), damaged)
        open().reconcile(select(id, Trigger.CurrentRequested))
        check(starts == listOf(id))
    }

    @Test fun diskFailureDuringDrainRetiresThePressAndNeedsNewConsent() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        val path = temp.root.toPath().resolve("consumed")
        val previous = Files.readAllBytes(path)
        Files.delete(path)
        link.set(Link.Metered)
        val app = open()
        val press = select(id, Trigger.CurrentRequested, mobile = true)
        app.reconcile(press)
        check(stopping)
        drain()
        Files.write(path, previous)
        app.reconcile(press)
        check(port.active == null && starts == listOf(id))
        app.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(id, id))
    }

    @Test fun replacementMustNotAdoptAnEqualNameOccupant() = runBlocking {
        val id = file(1)
        val owner = open()
        owner.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.active)
        val other = Attempt(issued.client, id, issued.current, issued.retry, issued.once)
        port.active = other
        val next = open()
        next.reconcile(select(id, Trigger.CurrentRequested))
        check(!stopping && starts == listOf(id))
    }

    @Test fun missingOccupantAndWrongTerminalCannotReleaseTheGlobalSlot() = runBlocking {
        val id = file(1)
        val owner = open()
        owner.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.active)
        val same = Attempt(issued.client, id, issued.current, issued.retry, issued.once)
        val next = open()
        check(next.stop(issued))
        check(!port.terminal(issued))
        port.active = null
        port.state(id).value = DeliveryState.NotInstalled(2)
        check(!port.terminal(same))
        link.set(Link.Metered)
        val pending = select(id, Trigger.CurrentRequested, mobile = true)
        check(next.reconcile(pending) == null && starts.size == 1)
        check(port.terminal(issued))
        next.reconcile(pending)
        next.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.size == 1)
        next.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(id, id) && !next.stop(issued))
        check(!port.terminal(issued) && port.reserved === port.active)
    }

    @Test fun promotionPreservesTheOriginalReceiptThroughTwoReplacements() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val app = open()
        app.reconcile(select(id, Trigger.Finished))
        val original = checkNotNull(port.active)
        check(!original.current)
        app.reconcile(select(id, Trigger.CurrentRequested))
        check(original.current && port.active === original && port.reserved === original)
        val interim = open()
        val next = open()
        check(!interim.stop(original))
        repeat(2) { next.reconcile(select(id, Trigger.CurrentRequested)) }
        check(stops == 1 && port.stopping)
        drain()
        check(!next.stop(original) && port.reserved == null)
    }

    @Test fun cancellationAndColdReplacementCannotBuyAFourthDispatch() = runBlocking {
        val id = file(1)
        repeat(3) {
            val app = open()
            app.reconcile(select(id, Trigger.CurrentRequested))
            val attempt = checkNotNull(port.active)
            check(app.stop(attempt))
            drain()
        }
        open().reconcile(select(id, Trigger.CurrentRequested))
        check(starts.size == 3 && port.active == null) { "accepted ${starts.size} starts" }
    }

    @Test fun refusedPressIsSpentAndUnknownStartBlocksEvenAFreshClient() = runBlocking {
        val id = file(1)
        val newer = file(1, 2)
        val app = open()
        link.set(Link.Metered)
        nextStart = Start.Refused
        val approval = select(id, Trigger.CurrentRequested, mobile = true)
        repeat(2) { app.reconcile(approval) }
        check(port.reserved == null && starts.isEmpty())
        nextStart = Start.Unknown
        app.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        val original = checkNotNull(port.transport.active)
        check(original.number == 1 && original.client === port.client)
        val issued = checkNotNull(port.reserved)
        check(original.transfer === issued && issued.once && port.active == null)
        val fresh = open()
        val blocked = select(newer, Trigger.CurrentRequested, mobile = true)
        check(fresh.reconcile(blocked) == null && !fresh.stop(issued))
        val wrong = Attempt(issued.client, id, issued.current, issued.retry, issued.once)
        check(!port.terminal(wrong) && port.transport.active === original)
        check(port.terminal(issued, DeliveryFailure.Network))
        fresh.reconcile(blocked)
        fresh.reconcile(select(newer, Trigger.CurrentRequested))
        check(starts.isEmpty() && stops == 0)
        fresh.reconcile(select(newer, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(newer) && port.transport.active?.number == 1)
    }

    @Test fun finishAndForegroundRecheckDelayConsentAndOriginalClient() = runBlocking {
        val id = file(2)
        val app = open()
        completed.add("demo" to 1)
        app.reconcile(select(id, Trigger.Finished))
        val first = checkNotNull(port.active)
        port.active = null
        port.state(id).value = DeliveryState.Failed(DeliveryFailure.Network)
        check(port.terminal(first, DeliveryFailure.Network))
        now = 999
        app.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        now = 1_000
        link.set(Link.Metered)
        app.reconcile(select(id, Trigger.Finished))
        check(starts.size == 1)
        link.set(Link.Unmetered)
        app.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        val second = checkNotNull(port.active)
        check(port.transport.active?.number == 2 && second.client === first.client)
        port.active = null
        port.state(id).value = DeliveryState.Failed(DeliveryFailure.Store)
        check(port.terminal(second, DeliveryFailure.Store))
        val fresh = open()
        now = 2_999
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        now = 3_000
        fresh.reconcile(select(id, Trigger.Finished))
        fresh.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        check(starts.size == 2)
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.size == 3 && port.transport.active?.number == 3)
    }

    @Test fun integrityBackoffStartsAtDiscoveryOnTheOriginalChargedTransfer() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val app = open()
        app.reconcile(select(id, Trigger.Finished))
        arrive(id, bad = true)
        now = 10_000
        val fresh = open()
        check(fresh.reconcile(select(id, Trigger.ForegroundBetweenChapters)) is NeedsDownload)
        now = 10_999
        link.set(Link.Metered)
        val early = select(id, Trigger.Retry, mobile = true)
        fresh.reconcile(early)
        check(starts.size == 1) { "accepted retry before integrity delay elapsed" }
        now = 11_000
        fresh.reconcile(early)
        fresh.reconcile(select(id, Trigger.Retry))
        check(starts.size == 1)
        fresh.reconcile(select(id, Trigger.Retry, mobile = true))
        check(starts.size == 2 && port.transport.active?.number == 2)
        arrive(id, bad = true)
        val third = open()
        third.reconcile(select(id, Trigger.CurrentRequested))
        now = 12_999
        third.reconcile(select(id, Trigger.Retry, mobile = true))
        check(starts.size == 2)
        now = 13_000
        third.reconcile(select(id, Trigger.Retry, mobile = true))
        check(starts.size == 3 && port.transport.active?.number == 3)
        arrive(id, bad = true)
        third.reconcile(select(id, Trigger.CurrentRequested))
        now = Long.MAX_VALUE
        open().reconcile(select(id, Trigger.Retry, mobile = true))
        check(starts.size == 3 && port.active == null)
    }

    @Test fun staleGenerationOrRequiredAppUpdateCannotDisposeOfAnInstallation() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val original = checkNotNull(port.transport.active)
        arrive(id, bad = true)
        val generation = checkNotNull(port.generation(id))
        check(!port.recordVerification(id, generation + 1, false))
        val fresh = open()
        check(fresh.reconcile(select(id, Trigger.CurrentRequested, tooOld = true)) == NeedsAppUpdate)
        check(!port.beginForeground(1) && arrivals.getValue(id).dispatch === original)
        check(port.state(id).value == DeliveryState.Installed && port.generation(id) == generation)
        check(fresh.reconcile(select(id, Trigger.CurrentRequested)) is NeedsDownload)
        check(port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        check(port.generation(id) == null && !port.recordVerification(id, generation, true))
        check(port.beginForeground(1))
    }

    @Test fun onlyDrainedForegroundRotatesAndNewRequestRechecksConsentRoomAndVersion() = runBlocking {
        val id = file(2)
        val newer = file(2, 2)
        completed.add("demo" to 1)
        val app = open()
        link.set(Link.Metered)
        repeat(3) {
            app.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
            check(!port.beginForeground(1) && app.stop(checkNotNull(port.active)))
            check(!port.beginForeground(1))
            drain()
        }
        val once = select(id, Trigger.CurrentRequested, mobile = true)
        app.reconcile(once)
        check(starts.size == 3 && port.beginForeground(1))
        check(app.reconcile(once) == null && port.request == null)
        val fresh = open()
        check(fresh.reconcile(once) == null)
        fresh.reconcile(select(id, Trigger.Finished))
        fresh.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        free = 0
        check(fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true)) == StorageFull(50_000_002))
        free = 51_000_000
        fresh.reconcile(select(newer, Trigger.CurrentRequested))
        check(starts.size == 3)
        fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts.size == 4 && port.transport.active?.number == 1)
        arrive(id)
        check(!port.beginForeground(2))
        check(fresh.reconcile(select(id, Trigger.Finished)) == EpisodeAccess.Ready)
        check(port.beginForeground(2))
    }

    @Test fun missingOrTruncatedPackNeedsExactDisposalAndFreshMeteredRetry() = runBlocking {
        for (v in 1..2) {
            val id = file(1, v)
            link.set(Link.Unmetered)
            val owner = open()
            owner.reconcile(select(id, Trigger.CurrentRequested))
            val original = checkNotNull(port.active)
            arrive(id)
            val generation = checkNotNull(port.generation(id))
            val root = temp.root.toPath().resolve(generation.toString())
            val pack = root.resolve("packs/e1.pack")
            if (v == 1) Files.delete(pack) else Files.write(pack, byteArrayOf(1))
            val fresh = open()
            check(fresh.reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
            check(!port.beginForeground(1) && checked == v - 1)
            val copy = Attempt(original.client, id, true, false, false)
            for (wrong in listOf(Discard(copy, generation, now), Discard(original, generation + 1, now))) {
                terminals[id] = wrong
                check(!port.recordDiscard(wrong))
            }
            terminals.remove(id)
            check(root.toFile().deleteRecursively())
            fresh.reconcile(select(id, Trigger.CurrentRequested))
            check(!port.beginForeground(1) && port.generation(id) == generation)
            val event = Discard(original, generation, now)
            terminals[id] = event
            check(!port.recordDiscard(Discard(original, generation, now)))
            link.set(Link.Metered)
            now += 1_000
            val stale = select(id, Trigger.Retry, mobile = true)
            repeat(2) { fresh.reconcile(stale) }
            check(!port.recordDiscard(event) && port.generation(id) == null)
            fresh.reconcile(select(id, Trigger.Retry))
            check(port.active == null && port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
            fresh.reconcile(select(id, Trigger.Retry, mobile = true))
            check(port.transport.active?.number == 2)
            arrive(id)
            check(fresh.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        }
        check(starts.size == 4 && port.beginForeground(1))
    }

    @Test fun retiredGenerationDrainsOnlyAfterRescanWithoutDisturbingNewerForeground() = runBlocking {
        val old = file(1)
        val next = file(1, 2)
        val owner = open()
        owner.reconcile(select(old, Trigger.CurrentRequested))
        val original = checkNotNull(port.active)
        arrive(old)
        val generation = checkNotNull(port.generation(old))
        val root = temp.root.toPath().resolve(generation.toString())
        Files.writeString(root.resolve("manifest.tsv"), "incomplete")
        check(owner.reconcile(select(old, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        terminals[old] = Discard(original, generation, now)
        val fresh = open()
        fresh.reconcile(select(next, Trigger.CurrentRequested))
        val newer = checkNotNull(port.transport.active)
        check(newer.id == next && arrivals.getValue(old).dispatch?.transfer === original)
        check(!port.recordVerification(old, generation, true) && !port.beginForeground(1))
        check(root.toFile().deleteRecursively())
        fresh.reconcile(select(next, Trigger.CurrentRequested))
        check(port.generation(old) == null && port.transport.active === newer && !stopping)
        arrive(next)
        check(fresh.reconcile(select(next, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(starts == listOf(old, next) && port.beginForeground(1))
    }

    @Test fun interruptedVerificationCanStillFinishWithoutDiscardAfterReplacement() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val generation = checkNotNull(port.generation(id))
        val pack = temp.root.toPath().resolve("$generation/packs/e1.pack")
        Files.write(pack, byteArrayOf(1))
        check(app.reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        check(!port.beginForeground(1))
        Files.write(pack, byteArrayOf(1, 1))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(port.beginForeground(1) && starts == listOf(id) && checked == 1)
    }

    @Test fun disposalRetiresRetryEvenIfSelectedFileIsAnotherPartOfTheChapter() = runBlocking {
        val id = file(1)
        val other = id.copy(file = "part2")
        files.add(File(other, 2, files.single().storage))
        cells[other] = MutableStateFlow<DeliveryState>(DeliveryState.NotInstalled(2))
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val original = checkNotNull(port.active)
        arrive(id)
        val generation = checkNotNull(port.generation(id))
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        terminals[id] = Discard(original, generation, now)
        now = 1_000
        val stale = select(other, Trigger.Retry)
        repeat(2) { app.reconcile(stale) }
        check(port.active == null && starts == listOf(id))
        app.reconcile(select(other, Trigger.Retry))
        check(port.active == null && starts == listOf(id))
        app.reconcile(select(id, Trigger.Retry))
        check(port.active?.id == id && starts == listOf(id, id))
    }
}
