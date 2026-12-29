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

class DeliveryCoordinatorTest {
    @get:Rule val temp = TemporaryFolder()
    private val link = FakeConnectivity(Link.Unmetered)
    private val title = TitleSnapshot(Handover.Next, Pace.Own, null)
    private val completed = mutableSetOf<Pair<String, Int>>()
    private val files = mutableListOf<File>()
    private val cells = mutableMapOf<UnitId, MutableStateFlow<DeliveryState>>()
    private val generations = mutableMapOf<UnitId, Long>()
    private val starts = mutableListOf<UnitId>()
    private var free = 51_000_000L
    private var checked = 0
    private var epoch = 0L
    private var stops = 0
    private var stopping = false
    private val room = object : Room<UnitId> {
        override fun freeBytes() = free
        override fun unitBytes(unit: UnitId) = 0L
        override fun saveBytes() = 0L
    }
    private val port = object : DeliveryWriter {
        override var client = Any()
        override var request: Request? = null
        override var active: Attempt? = null
        override val transport = TransportReceipts()
        override lateinit var receipts: DispatchReceipts
        override fun generation(id: UnitId) = generations[id]
        override fun state(unit: UnitId) = cells.getValue(unit)
        override fun reject(id: UnitId, generation: Long) {
            check(generations.remove(id, generation))
            state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
        }
        override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
            check(active == null)
            val r = checkNotNull(request)
            val retry = r.trigger == Trigger.Retry
            active = Attempt(client, unit, retry || r.trigger == Trigger.CurrentRequested, retry, allowMetered && !r.allowMetered)
            transport.accept(checkNotNull(active))
            state(unit).value = DeliveryState.Pending
            starts.add(unit)
        }
        override fun cancel(unit: UnitId) {
            check(active?.id == unit)
            if (!stopping) stops++
            stopping = true
        }
        override fun promote(attempt: Attempt) {
            check(attempt === active)
            check(transport.accepted === attempt && !transport.stopping)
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
        check(port.transport.terminal(old, port.active))
        stopping = false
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
        val arriving = port.active
        port.active = null
        generations[id] = generation
        port.state(id).value = DeliveryState.Installed
        if (arriving != null) check(port.transport.terminal(arriving, port.active))
    }
    private fun select(id: UnitId, trigger: Trigger, mobile: Boolean = false, always: Boolean = false): Request {
        val n = if (trigger == Trigger.CurrentRequested || trigger == Trigger.Retry) id.chapter else id.chapter - 1
        return Request(port.client, ++epoch, trigger, n, id, title, completed.toSet(),
            files.filter { it.id.version == id.version }, allowMetered = always, once = id.takeIf { mobile }).also { port.request = it }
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
        check(port.transport.terminal(failed, port.active))
        app.reconcile(once)
        check(starts == listOf(id))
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
        check(port.transport.accepted === old && port.active?.client === once.client)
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
        check(!port.transport.terminal(issued, port.active))
        port.active = null
        port.state(id).value = DeliveryState.NotInstalled(2)
        check(!port.transport.terminal(same, port.active))
        link.set(Link.Metered)
        val pending = select(id, Trigger.CurrentRequested, mobile = true)
        check(next.reconcile(pending) == null && starts.size == 1)
        check(port.transport.terminal(issued, port.active))
        stopping = false
        next.reconcile(pending)
        next.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.size == 1)
        next.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(id, id) && !next.stop(issued))
        check(!port.transport.terminal(issued, null) && port.transport.accepted === port.active)
    }

    @Test fun promotionPreservesTheOriginalReceiptThroughTwoReplacements() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val app = open()
        app.reconcile(select(id, Trigger.Finished))
        val original = checkNotNull(port.active)
        check(!original.current)
        app.reconcile(select(id, Trigger.CurrentRequested))
        check(original.current && port.active === original && port.transport.accepted === original)
        val interim = open()
        val next = open()
        check(!interim.stop(original))
        repeat(2) { next.reconcile(select(id, Trigger.CurrentRequested)) }
        check(stops == 1 && port.transport.stopping)
        drain()
        check(!next.stop(original) && port.transport.accepted == null)
    }
}
