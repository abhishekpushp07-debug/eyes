package studio.app

import java.nio.file.Files
import java.security.MessageDigest
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.async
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
    private val generations = mutableMapOf<UnitId, Long>()
    private lateinit var owner: SettledGenerations
    private lateinit var installations: InstallationReceipts<ForegroundAttempts.Dispatch>
    private val settledDir get() = temp.root.toPath().resolve("settled")
    private var bound = emptyList<ForegroundAttempts.Pending>()
    private var inspecting: () -> Unit = {}
    private var beforeVerdict: () -> Unit = {}
    private var delayStop = false
    private val delayed = mutableListOf<() -> Boolean>()
    private var namedStops = 0
    private var cancelled: ForegroundAttempts.Dispatch? = null
    private var afterCheck: (UnitId) -> Unit = {}
    private var beforeFetch: suspend () -> Unit = {}
    private var savedAdmission: (() -> Boolean)? = null
    private var afterStart: () -> Unit = {}
    private var beforeDiscard: () -> Unit = {}
    private var scanning: () -> Unit = {}
    private var interruptScan = false
    private var loseDiscardReply = false
    private val acknowledged = mutableListOf<ForegroundAttempts.Dispatch>()
    private val starts = mutableListOf<UnitId>()
    private var free = 51_000_000L
    private val verified = mutableListOf<ForegroundAttempts.Dispatch>()
    private var checked = 0
    private var physicalGeneration = 0L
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
        private val retirement = DiscardRetirement()
        fun beginForeground(sequence: Long): Boolean {
            if (retirement.pending || !transport.beginForeground(sequence)) return false
            request = null
            client = Any()
            return true
        }
        override val reserved get() = transport.active?.transfer as Attempt?
        override val stopping get() = transport.stopping

        override fun requestStop(caller: Any, attempt: Attempt): Boolean {
            val issued = transport.active ?: return false
            if (caller !== client || issued.transfer !== attempt || active !== attempt ||
                issued.client !== attempt.client || issued.id != attempt.id || !transport.requestStop(issued)) return false
            val send = { deliverStop(issued.client, issued) }
            if (delayStop) delayed.add(send) else check(send())
            return true
        }

        fun deliverStop(original: Any, issued: ForegroundAttempts.Dispatch): Boolean {
            if (issued !== transport.active || issued === cancelled || !stopping || issued.transfer !== active ||
                issued.client !== original || active?.client !== original || active?.id != issued.id) return false
            cancelled = issued
            stops++
            return true
        }

        fun terminal(attempt: Attempt, failure: DeliveryFailure? = null): Boolean {
            val issued = transport.active ?: return false
            return issued.transfer === attempt && transport.settle(issued, failure, now)
        }
        override lateinit var receipts: DispatchReceipts
        override var installationWriter = transport.authority
        override val installationsCurrent get() = !retirement.pending && installationWriter === transport.authority &&
            installations.owner === owner && owner.available && transport.matchesPending(bound)
        override fun generation(id: UnitId) =
            if (installationsCurrent) installations.generation(id, generations[id]) else null
        override fun state(unit: UnitId) = cells.getValue(unit)
        override val discards get() = installations.discards
        override fun scanDiscard(writer: Any, event: Discard, stillCurrent: () -> Boolean): Boolean {
            beforeDiscard()
            if (!stillCurrent()) return false
            val id = event.attempt.id
            val settled = installations.discard(event, generations[id], now, retirement) { issued ->
                val confirmed = retirement.acknowledge(event) {
                    transport.discard(writer, issued, event.generation, event.at) { original, generation ->
                        scanning()
                        if (interruptScan) throw java.io.IOException("interrupted scan")
                        val folder = temp.root.toPath().resolve(generation.toString())
                        original === issued && generation == event.generation &&
                            Files.notExists(folder, java.nio.file.LinkOption.NOFOLLOW_LINKS) &&
                            stillCurrent()
                    }
                }
                if (confirmed) {
                    acknowledged.add(issued)
                    if (loseDiscardReply) throw java.io.IOException("lost discard reply")
                }
                confirmed
            }
            return settled && finishRetirement()
        }
        fun finishRetirement() = retirement.finish(installations, reserved, active, generations::get) { event ->
            val id = event.attempt.id
            bound = bound.filterNot { it.attempt.transfer === event.attempt && it.generation == event.generation }
            generations.remove(id)
            state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
        }
        override fun recordVerification(
            request: Request, writer: Any, id: UnitId, generation: Long, valid: Boolean, caller: CoroutineContext,
        ): Boolean {
            beforeVerdict()
            return super.recordVerification(request, writer, id, generation, valid, caller)
        }
        override fun recordVerification(writer: Any, id: UnitId, generation: Long, valid: Boolean): Boolean {
            if (writer !== installationWriter || !installationsCurrent ||
                state(id).value != DeliveryState.Installed) return false
            val settled = installations.verify(id, generation, generations[id], valid, now, retirement) { issued ->
                transport.verify(writer, issued, generation, valid, now).also { if (it) verified.add(issued) }
            }
            if (!settled || !finishRetirement()) return false
            bound = bound.filterNot { it.attempt.id == id }
            if (!valid && generations[id] == generation) {
                generations.remove(id)
                state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
            }
            afterCheck(id)
            return true
        }
        override suspend fun fetch(unit: UnitId, allowMetered: Boolean) = error("never fetch by name")
        override suspend fun fetch(unit: UnitId, allowMetered: Boolean, admit: () -> Boolean): Boolean {
            val r = request ?: return false
            val retry = r.trigger == Trigger.Retry
            val current = retry || r.trigger == Trigger.CurrentRequested
            val transfer = Attempt(r.client, unit, current, retry, allowMetered && !r.allowMetered)
            savedAdmission = admit
            beforeFetch()
            if (!admit()) return false
            transport.admit(r.client, unit, now, current, transfer) {
                val reply = nextStart
                nextStart = Start.Accepted
                if (reply == Start.Accepted) {
                    active = transfer
                    state(unit).value = DeliveryState.Pending
                    starts.add(unit)
                    afterStart()
                }
                reply
            }
            return true
        }
        override fun cancel(unit: UnitId) {
            check(active?.id == unit)
            namedStops++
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
        owner = SettledGenerations(Files.createDirectory(settledDir))
        owner.provision()
    }

    private fun restore() = check(restore(port.transport.pending()))

    private fun restore(input: List<ForegroundAttempts.Pending>, afterBind: () -> Unit = {}): Boolean {
        val entries = input.toList()
        val fresh = InstallationReceipts<ForegroundAttempts.Dispatch>(owner)
        val complete = port.transport.bindPending(entries) { snapshot ->
            val issued = snapshot.attempt
            if (!fresh.bind(issued.id, issued.client, issued.transfer, issued,
                    snapshot.generation, snapshot.discardedAt)) return@bindPending false
            afterBind()
            fresh.owner === owner
        }
        if (!complete || fresh.owner !== owner) return false
        port.installationWriter = port.transport.authority
        bound = entries
        installations = fresh
        port.finishRetirement()
        return true
    }

    private suspend fun discard(event: Discard): Boolean {
        val request = port.request ?: return false
        return port.recordDiscard(request, port.installationWriter, event, kotlinx.coroutines.currentCoroutineContext())
    }

    private fun terminal(attempt: Attempt, generation: Long): Discard {
        val issued = port.transport.pending().single { it.attempt.transfer === attempt }.attempt
        check(port.transport.pinDiscard(issued, generation, now))
        restore()
        return port.discards.single { it.attempt === attempt }
    }

    private fun open(client: Any = Any()): DeliveryCoordinator {
        owner = SettledGenerations(settledDir)
        restore()
        port.receipts = DispatchReceipts(temp.root.toPath())
        port.client = client
        port.request = null
        return coordinator()
    }

    private fun coordinator() = DeliveryCoordinator(port, link, room, AccessPolicy { 0L }, 1..1) { chapter, stream ->
        checked++
        inspecting()
        stream.read().takeIf { it == 1 && stream.read() == chapter }
    }

    private fun hash(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).toHexString()
    private fun file(n: Int, v: Int = 1, name: String = "u$n"): UnitId {
        val id = UnitId("demo", name, v.toString(), n)
        files.add(storage(id))
        cells[id] = MutableStateFlow<DeliveryState>(DeliveryState.NotInstalled(2))
        return id
    }
    private fun storage(id: UnitId): File {
        val n = id.chapter
        val stamp = FileStamp(2, hash(byteArrayOf(1, n.toByte())))
        val edition = Edition(id.title, id.version.toInt(), Origin.Delivered)
        val root = temp.root.toPath()
        return File(id, 2, DeliveredPacks(root, root.resolve("retained"), edition, "s", id.file,
            mapOf("packs/e$n.pack" to stamp)))
    }
    private fun arrive(id: UnitId, bad: Boolean = false, rebind: Boolean = true) {
        check(port.active == null || port.active?.id == id && !stopping)
        val n = id.chapter
        val bytes = byteArrayOf(1, n.toByte())
        val generation = ++physicalGeneration
        check(owner.register(id, generation))
        val root = temp.root.toPath().resolve(generation.toString())
        Files.createDirectories(root.resolve("packs"))
        Files.writeString(root.resolve("manifest.tsv"), "packs/e$n.pack\t2\t${hash(bytes)}\n")
        if (bad) bytes[0] = 0
        Files.write(root.resolve("packs/e$n.pack"), bytes)
        val issued = port.transport.active
        check(issued?.transfer === port.active && port.transport.pending().none { it.attempt.id == id })
        port.active = null
        if (issued != null) {
            check(port.transport.settle(issued, null, now, generation))
            check(owner.clear(id))
        } else {
            check(owner.attest(id, generation))
        }
        generations[id] = generation
        if (rebind) restore()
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
        check(!port.recordVerification(port.installationWriter, id, generation + 1, false))
        val fresh = open()
        check(fresh.reconcile(select(id, Trigger.CurrentRequested, tooOld = true)) == NeedsAppUpdate)
        check(!port.beginForeground(1) && port.transport.pending().single().attempt === original)
        check(port.state(id).value == DeliveryState.Installed && port.generation(id) == generation)
        check(fresh.reconcile(select(id, Trigger.CurrentRequested)) is NeedsDownload)
        check(port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        check(port.generation(id) == null && !port.recordVerification(port.installationWriter, id, generation, true))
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
                check(!discard(wrong))
            }
            check(root.toFile().deleteRecursively())
            fresh.reconcile(select(id, Trigger.CurrentRequested))
            check(!port.beginForeground(1) && port.generation(id) == generation)
            val event = terminal(original, generation)
            check(!discard(Discard(original, generation, now)))
            link.set(Link.Metered)
            now += 1_000
            val stale = select(id, Trigger.Retry, mobile = true)
            repeat(2) { fresh.reconcile(stale) }
            check(!discard(event) && port.generation(id) == null)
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
        terminal(original, generation)
        val fresh = open()
        fresh.reconcile(select(next, Trigger.CurrentRequested))
        val newer = checkNotNull(port.transport.active)
        check(newer.id == next && port.transport.pending().single().attempt.transfer === original)
        check(!port.recordVerification(port.installationWriter, old, generation, true) && !port.beginForeground(1))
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
        terminal(original, generation)
        now = 1_000
        val stale = select(other, Trigger.Retry)
        repeat(2) { app.reconcile(stale) }
        check(port.active == null && starts == listOf(id))
        app.reconcile(select(other, Trigger.Retry))
        check(port.active == null && starts == listOf(id))
        app.reconcile(select(id, Trigger.Retry))
        check(port.active?.id == id && starts == listOf(id, id))
    }

    @Test fun interruptedCleanupRestoresFirstPartAndRequiresFreshConsentForEachFile() = runBlocking {
        val first = file(1)
        val second = file(1, name = "part2")
        val original = open()
        original.reconcile(select(first, Trigger.CurrentRequested))
        val transfer = checkNotNull(port.active)
        arrive(first)
        val generation = checkNotNull(port.generation(first))
        now = 50
        val retired = terminal(transfer, generation)
        interruptScan = true
        link.set(Link.Metered)
        val stale = select(second, Trigger.Retry, mobile = true)
        check(original.reconcile(stale) != EpisodeAccess.Ready)
        check(checked == 0 && !port.beginForeground(1))
        interruptScan = false
        val app = open()
        val restored = port.discards.single()
        check(restored !== retired && restored.attempt === transfer && restored.at == 50L)
        check(restored.attempt.client !== port.client && !discard(retired))
        check(!port.recordVerification(port.installationWriter, first, generation, true))
        check(app.reconcile(stale) == null)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        now = 1049
        val early = select(first, Trigger.Retry, mobile = true)
        app.reconcile(early)
        check(port.discards.isEmpty() && port.generation(first) == null)
        app.reconcile(select(first, Trigger.Retry, mobile = true))
        now = 1050
        app.reconcile(select(second, Trigger.Retry, mobile = true))
        app.reconcile(select(first, Trigger.Retry))
        free = 0
        app.reconcile(select(first, Trigger.Retry, mobile = true))
        free = 51_000_000
        check(starts == listOf(first))
        val retry = select(first, Trigger.Retry, mobile = true)
        app.reconcile(retry)
        check(port.transport.active?.number == 2 && port.active?.id == first)
        arrive(first)
        check(app.reconcile(retry) != EpisodeAccess.Ready)
        app.reconcile(select(second, Trigger.CurrentRequested))
        check(port.active == null && starts == listOf(first, first))
        app.reconcile(select(second, Trigger.CurrentRequested, mobile = true))
        check(port.transport.active?.number == 1 && starts == listOf(first, first, second))
        arrive(second)
        check(open().reconcile(select(second, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 2 && port.beginForeground(1))
    }

    @Test fun coldRestoreRefusesGenerationDriftBeforeVerificationAndBeforeDiscard() = runBlocking {
        val id = file(1)
        open().reconcile(select(id, Trigger.CurrentRequested))
        val original = checkNotNull(port.active)
        arrive(id)
        val generation = generations.getValue(id)
        generations[id] = generation + 1
        val app = open()
        check(app.reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        check(port.generation(id) == null && checked == 0 && !port.beginForeground(1))
        terminal(original, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        val next = open()
        val retry = select(id, Trigger.Retry)
        next.reconcile(retry)
        check(port.discards.size == 1 && !port.beginForeground(1))
        generations[id] = generation
        now = 1_000
        next.reconcile(retry)
        check(port.discards.isEmpty() && starts == listOf(id))
        next.reconcile(select(id, Trigger.Retry))
        check(port.transport.active?.number == 2)
    }

    @Test fun installationBindingRejectsWrongClientEditionDuplicateOrUnattestedGeneration() {
        val id = file(1)
        val client = Any()
        val transfer = Attempt(client, id, true, false, false)
        val book = InstallationReceipts<Any>(owner)
        val dispatch = Any()
        check(!book.bind(id, Any(), transfer, dispatch, 2, 3))
        check(!book.bind(id.copy(version = "2"), client, transfer, dispatch, 2, 3))
        check(!book.bind(id, client, transfer, dispatch, 0, 3))
        check(owner.register(id, 2))
        check(book.bind(id, client, transfer, dispatch, 2, 3))
        check(!book.bind(id, client, transfer, Any(), 2, 3))
        val event = book.discards.single()
        val retirement = DiscardRetirement()
        check(!book.discard(event, 2, 1, retirement) { error("future") })
        check(!book.discard(event, 3, 3, retirement) { error("wrong generation") })
        check(!book.discard(Discard(transfer, 2, 3), 2, 3, retirement) { error("copy") })
        check(!book.discard(event, 2, 3, retirement) { true })
        check(book.discard(event, 2, 3, retirement) { issued -> retirement.acknowledge(event) { issued === dispatch } })
        check(retirement.finish(book, null, null, { 2L }) { check(it === event) } && !owner.current(id, 2))
        check(!book.discard(event, 2, 3, retirement) { error("duplicate") })
    }

    @Test fun incompleteOrStaleInventoryCannotPublishOrSettleACharge() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val stale = port.transport.pending()
        val charge = stale.single()
        check(!restore(emptyList()) && !restore(stale + stale))
        check(port.transport.pinDiscard(charge.attempt, charge.generation, now))
        check(!restore(stale))
        check(port.generation(id) == null &&
            !port.recordVerification(port.installationWriter, id, charge.generation, true))
        check(app.reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        check(checked == 0 && port.transport.pending().single().attempt === charge.attempt)
        restore()
        check(port.discards.single().attempt === charge.attempt.transfer)
        check(!port.beginForeground(1))
    }

    @Test fun replacingAnEarlierPartDuringVerificationCannotPublishTheOldChapter() = runBlocking {
        val first = file(1)
        val second = file(1, name = "part2")
        val app = open()
        arrive(first)
        arrive(second)
        afterCheck = { if (it == second) generations[first] = ++epoch }
        check(app.reconcile(select(first, Trigger.CurrentRequested)) == null)
        check(checked == 2 && starts.isEmpty())
        afterCheck = {}
        arrive(first)
        check(app.reconcile(select(first, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
    }

    @Test fun replacedEntryCannotStageTheNextChapterOrReuseTheOldPress() = runBlocking {
        val first = file(1)
        val second = file(2)
        val app = open()
        arrive(first)
        afterCheck = { generations.remove(first) }
        val entry = select(second, Trigger.Entered)
        check(app.reconcile(entry) == null && starts.isEmpty())
        afterCheck = {}
        arrive(first)
        app.reconcile(entry)
        check(starts.isEmpty())
        afterStart = { generations.remove(first) }
        check(app.reconcile(select(second, Trigger.Entered)) == null)
        check(starts == listOf(second))
    }

    @Test fun staleSourceAndNetworkLossStillStopOnlyTheReservedTransfer() = runBlocking {
        val first = file(1)
        val second = file(2)
        val app = open()
        arrive(first)
        app.reconcile(select(second, Trigger.Entered))
        val original = checkNotNull(port.reserved)
        link.set(Link.None)
        afterCheck = { generations.remove(first) }
        val request = select(second, Trigger.Entered)
        repeat(2) { check(app.reconcile(request) == null) }
        check(stops == 1 && stopping && port.reserved === original && port.active === original)
        drain()
        check(port.reserved == null && !stopping && starts == listOf(second))
    }

    @Test fun staleEntryKeepsAnIndependentEligibleForegroundTransfer() = runBlocking {
        val first = file(1)
        val second = file(2)
        val third = file(3)
        completed.add("demo" to 1)
        completed.add("demo" to 2)
        val app = open()
        arrive(first)
        app.reconcile(select(third, Trigger.CurrentRequested))
        val original = checkNotNull(port.reserved)
        afterCheck = { generations.remove(first) }
        check(app.reconcile(select(second, Trigger.Entered)) == null)
        check(original.current && port.active === original && !stopping && stops == 0 && starts == listOf(third))
    }

    @Test fun installedDuringBindingRetainsBothChargesAndSpendsAnUnrelatedPress() = runBlocking {
        val old = file(1)
        val current = file(1, 2)
        val next = file(1, 3)
        val owner = open()
        owner.reconcile(select(old, Trigger.CurrentRequested))
        val first = checkNotNull(port.transport.active)
        arrive(old)
        val app = open()
        app.reconcile(select(current, Trigger.CurrentRequested))
        val second = checkNotNull(port.transport.active)
        check(second.client !== first.client)
        val snapshot = port.transport.pending()
        val previous = installations
        check(!restore(snapshot) { arrive(current, rebind = false) })
        check(previous === installations && !port.installationsCurrent)
        check(port.transport.pending().map { it.attempt } == listOf(first, second))
        check(!port.beginForeground(1) &&
            !port.recordVerification(port.installationWriter, old, generations.getValue(old), true))
        link.set(Link.Metered)
        val stale = select(next, Trigger.CurrentRequested, mobile = true)
        check(app.reconcile(stale) == null && starts == listOf(old, current))
        restore()
        app.reconcile(stale)
        check(port.active == null && checked == 0)
        val cold = open()
        check(cold.reconcile(select(current, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(port.transport.pending().single().attempt === first)
        check(cold.reconcile(select(old, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 2 && port.beginForeground(1) && starts == listOf(old, current))
    }

    @Test fun staleDisposalCannotAuthorizeAnotherFileWithNoVerifiedInventory() = runBlocking {
        val old = file(1)
        val newer = file(1, 2)
        val app = open()
        app.reconcile(select(old, Trigger.CurrentRequested))
        arrive(old)
        val charge = port.transport.pending().single()
        check(port.transport.pinDiscard(charge.attempt, charge.generation, now))
        val stale = select(newer, Trigger.CurrentRequested)
        check(app.reconcile(stale) == null && starts == listOf(old))
        restore()
        app.reconcile(stale)
        check(port.active == null && !port.beginForeground(1))
        app.reconcile(select(newer, Trigger.CurrentRequested))
        val foreground = checkNotNull(port.transport.active)
        check(foreground.id == newer && foreground.number == 1)
        check(port.discards.single().attempt === charge.attempt.transfer)
        check(!discard(port.discards.single()) && port.transport.active === foreground)
        check(!stopping && starts == listOf(old, newer))
    }

    @Test fun disposalAfterStartSuppressesPublicationAndKeepsTheForegroundReservation() = runBlocking {
        val old = file(1)
        val newer = file(1, 2)
        val app = open()
        app.reconcile(select(old, Trigger.CurrentRequested))
        arrive(old)
        val charge = port.transport.pending().single()
        afterStart = { check(port.transport.pinDiscard(charge.attempt, charge.generation, now)) }
        val request = select(newer, Trigger.CurrentRequested)
        check(app.reconcile(request) == null)
        val issued = checkNotNull(port.transport.active)
        repeat(2) { check(app.reconcile(request) == null) }
        check(port.transport.active === issued && issued.client === request.client && issued.number == 1)
        check(!stopping && starts == listOf(old, newer))
        restore()
        check(app.reconcile(request) is Downloading)
        check(port.transport.active === issued && !stopping && !port.beginForeground(1))
    }

    @Test fun staleBindingsNeverMaskRevokedMobileConsentOrReleaseAStoppedTransfer() = runBlocking {
        val old = file(1)
        val newer = file(1, 2)
        val app = open()
        app.reconcile(select(old, Trigger.CurrentRequested))
        arrive(old)
        val charge = port.transport.pending().single()
        link.set(Link.Metered)
        app.reconcile(select(newer, Trigger.CurrentRequested, always = true))
        val issued = checkNotNull(port.transport.active)
        check(port.transport.pinDiscard(charge.attempt, charge.generation, now))
        val revoked = select(newer, Trigger.CurrentRequested)
        repeat(2) { check(app.reconcile(revoked) == null) }
        check(stopping && stops == 1 && port.transport.active === issued)
        check(!port.beginForeground(1) && starts == listOf(old, newer))
        drain()
        check(port.transport.pending().single().attempt === charge.attempt && !port.beginForeground(1))
    }

    @Test fun replacementDuringInspectionLeavesJournalForNewWriter() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val pending = port.transport.pending().single()
        val prior = port.installationWriter
        inspecting = { open() }
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == null)
        check(files.single().storage.installed(pending.generation) == null)
        check(port.transport.pending().single().attempt === pending.attempt && !port.beginForeground(1))
        check(!port.recordVerification(prior, id, pending.generation, true))
        inspecting = {}
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 2 && starts == listOf(id) && port.beginForeground(1))
    }

    @Test fun identicalRebindCannotSettleDelayedCorruptionOrSpendAnotherAttempt() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id, bad = true)
        val original = port.transport.pending().single()
        inspecting = { restore() }
        check(app.reconcile(select(id, Trigger.CurrentRequested)) == null)
        check(port.transport.pending().single().attempt === original.attempt && !port.beginForeground(1))
        check(port.state(id).value == DeliveryState.Installed)
        inspecting = {}
        now = 500
        app.reconcile(select(id, Trigger.CurrentRequested))
        check(port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        now = 1499
        app.reconcile(select(id, Trigger.Retry))
        check(port.active == null)
        now++
        app.reconcile(select(id, Trigger.Retry))
        check(port.transport.active?.number == 2 && starts == listOf(id, id))
    }

    @Test fun lostWriterCannotPublishOrStartFromEntryAndNeedsFreshSelection() = runBlocking {
        val first = file(1)
        val next = file(2)
        val app = open()
        arrive(first)
        val entry = select(next, Trigger.Entered)
        inspecting = { check(port.transport.bindPending(emptyList()) { error("empty") }) }
        check(app.reconcile(entry) == null && starts.isEmpty())
        check(files.first().storage.installed(generations.getValue(first)) == null)
        inspecting = {}
        restore()
        app.reconcile(entry)
        check(starts.isEmpty())
        app.reconcile(select(next, Trigger.Entered))
        check(starts == listOf(next) && checked == 2)
    }

    @Test fun replacementDuringFirstScanCannotConsumeAnotherEditionsPress() = runBlocking {
        val first = file(1)
        val second = file(1, 2)
        val app = open()
        for (id in listOf(first, second)) {
            app.reconcile(select(id, Trigger.CurrentRequested))
            arrive(id)
        }
        val pending = port.transport.pending()
        check(pending.size == 2)
        for (item in pending) {
            check(port.transport.pinDiscard(item.attempt, item.generation, now))
            check(temp.root.toPath().resolve(item.generation.toString()).toFile().deleteRecursively())
        }
        restore()
        val path = temp.root.toPath().resolve("consumed")
        val before = Files.readAllBytes(path)
        scanning = { open() }
        check(app.reconcile(select(second, Trigger.Retry)) == null)
        check(before.contentEquals(Files.readAllBytes(path)))
        check(port.transport.pending().map { it.attempt } == pending.map { it.attempt })
        scanning = {}
        open().reconcile(select(second, Trigger.Retry))
        check(port.transport.pending().isEmpty() && starts == listOf(first, second))
    }

    @Test fun coldWriterReopensTheMarkerAndSettlesOnlyTheOriginalCharge() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val pending = port.transport.pending().single()
        val writer = port.installationWriter
        beforeVerdict = {
            check(storage(id).storage.installed(pending.generation) != null)
            open()
        }
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == null)
        beforeVerdict = {}
        check(port.transport.pending().single().attempt === pending.attempt && !port.beginForeground(1))
        check(!port.recordVerification(writer, id, pending.generation, true))
        check(!owner.confirms(id, pending.generation) && checked == 1)
        files[0] = storage(id)
        repeat(2) { check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready) }
        check(owner.confirms(id, pending.generation) && checked == 1 && starts == listOf(id))
        check(port.transport.pending().isEmpty() && port.beginForeground(1))
    }

    @Test fun durableMarkerAndEmptyPendingListNeedIndependentSettlementEvidence() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val pending = port.transport.pending().single()
        beforeVerdict = { restore() }
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == null)
        beforeVerdict = {}
        check(port.transport.verify(port.installationWriter, pending.attempt, pending.generation, true, now))
        files[0] = storage(id)
        check(files[0].storage.installed(pending.generation) != null)
        for (stale in listOf(null, pending.generation + 1)) {
            check(if (stale == null) owner.clear(id) else !owner.attest(id, stale))
            val fresh = open()
            check(port.installationsCurrent && port.transport.pending().isEmpty())
            check(port.generation(id) == null)
            check(!port.recordVerification(port.installationWriter, id, pending.generation, true))
            check(fresh.reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        }
        check(owner.attest(id, pending.generation))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 1 && starts == listOf(id))
    }

    @Test fun previouslySettledMarkerCannotAuthorizeEntryThroughALostWriter() = runBlocking {
        val id = file(1)
        val next = file(2)
        val owner = open()
        arrive(id)
        check(owner.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        files[0] = storage(id)
        val app = open()
        val stale = select(next, Trigger.Entered)
        beforeVerdict = { restore() }
        check(app.reconcile(stale) == null && starts.isEmpty())
        beforeVerdict = {}
        app.reconcile(stale)
        check(starts.isEmpty() && checked == 1)
        app.reconcile(select(next, Trigger.Entered))
        check(checked == 1 && starts == listOf(next))
    }

    @Test fun delayedCancellationKeepsTheIssuingClientAcrossReopenAndRejectsEqualReissue() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        val original = checkNotNull(port.transport.active)
        val transfer = checkNotNull(port.active)
        delayStop = true
        val replacement = open()
        check(!port.requestStop(original.client, transfer) && !stopping)
        val stale = select(id, Trigger.CurrentRequested)
        check(replacement.reconcile(stale) == null && stopping && stops == 0 && namedStops == 0)
        val fresh = open()
        check(!replacement.stop(transfer) && !port.deliverStop(port.client, original))
        val press = select(id, Trigger.CurrentRequested)
        check(fresh.reconcile(press) == null && !port.beginForeground(1))
        val send = delayed.single()
        check(send() && !send())
        check(port.reserved === transfer && !port.terminal(transfer))
        drain()
        fresh.reconcile(press)
        check(starts == listOf(id))
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        val next = checkNotNull(port.transport.active)
        check(next.id == original.id && next.client !== original.client && next.number == 2)
        check(fresh.stop(checkNotNull(port.active)))
        check(!send() && !port.deliverStop(original.client, next))
        check(!port.terminal(transfer) && port.transport.active === next)
        check(delayed.size == 2 && delayed.last()() && stops == 2 && namedStops == 0)
        drain()
        check(port.beginForeground(1))
    }

    @Test fun coldReturnAfterMarkerRequiresStorageBeforeSettlementOrAnotherPress() = runBlocking {
        val first = file(1)
        val next = file(2)
        val old = open()
        old.reconcile(select(first, Trigger.CurrentRequested))
        arrive(first)
        val pending = port.transport.pending().single()
        beforeVerdict = { open() }
        check(old.reconcile(select(first, Trigger.CurrentRequested)) == null)
        beforeVerdict = {}
        files[0] = storage(first)
        check(files[0].storage.installed(pending.generation) != null && checked == 1)
        generations.clear()
        val fresh = open()
        val stale = select(next, Trigger.Entered)
        check(stale.client !== pending.attempt.client)
        check(fresh.reconcile(stale) != EpisodeAccess.Ready)
        check(port.transport.pending().single().attempt === pending.attempt && !port.beginForeground(1))
        generations[first] = pending.generation
        restore()
        fresh.reconcile(stale)
        check(checked == 1 && port.transport.pending().isEmpty())
        check(starts == listOf(first)) { "old entry started the next file after storage returned" }
        fresh.reconcile(select(next, Trigger.Entered))
        check(starts == listOf(first, next) && port.active?.current == false)
    }

    @Test fun withdrawalDuringDiscardRebindStopsOnlyTheActiveReplacement() = runBlocking {
        val old = file(1)
        val replacement = file(1, 2)
        val app = open()
        app.reconcile(select(old, Trigger.CurrentRequested))
        val original = checkNotNull(port.active)
        arrive(old)
        val generation = generations.getValue(old)
        link.set(Link.Metered)
        app.reconcile(select(replacement, Trigger.CurrentRequested, always = true))
        val issued = checkNotNull(port.transport.active)
        terminal(original, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        scanning = { restore() }
        val withdrawn = select(replacement, Trigger.CurrentRequested)
        check(app.reconcile(withdrawn) == null)
        check(stopping && stops == 1 && cancelled === issued) { "consent withdrawal skipped during rebind" }
        check(port.transport.pending().single().attempt.transfer === original && port.transport.active === issued)
        check(!port.terminal(original) && !port.beginForeground(1))
        scanning = {}
        app.reconcile(withdrawn)
        check(port.transport.pending().isEmpty() && stopping && stops == 1 && namedStops == 0)
        drain()
        link.set(Link.Unmetered)
        app.reconcile(withdrawn)
        check(starts == listOf(old, replacement))
        app.reconcile(select(replacement, Trigger.CurrentRequested))
        check(port.transport.active?.number == 2 && starts == listOf(old, replacement, replacement))
    }

    @Test fun ownerTurnoverAloneInterruptsSettlementEvenWithTheSameTransportWriter() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val writer = port.installationWriter
        val pending = port.transport.pending().single()
        beforeVerdict = { owner = SettledGenerations(settledDir) }
        check(app.reconcile(select(id, Trigger.CurrentRequested)) == null)
        beforeVerdict = {}
        check(writer === port.installationWriter && !port.installationsCurrent)
        check(files.single().storage.installed(pending.generation) != null && checked == 1)
        check(!owner.confirms(id, pending.generation) && !port.beginForeground(1))
        check(!port.recordVerification(writer, id, pending.generation, true))
        check(port.transport.pending().single().attempt === pending.attempt)
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(owner.confirms(id, pending.generation) && port.beginForeground(1) && checked == 1)
    }

    @Test fun settledGenerationSurvivesOwnerLossButDamagedOrForeignEvidenceCannotReplaceIt() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val generation = generations.getValue(id)
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        val path = Files.list(settledDir).use { it.toList().single() }
        val proof = Files.readAllBytes(path)
        files[0] = storage(id)
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(port.transport.pending().isEmpty() && checked == 1)
        val other = id.copy(version = "2")
        check(!owner.confirms(other, generation) && !owner.confirms(id, generation + 1))
        check(owner.register(other, generation + 1) && owner.attest(other, generation + 1))
        val foreign = Files.list(settledDir).use { it.toList().single { file -> file != path } }
        for (bad in listOf(Files.readAllBytes(foreign), proof.copyOf(8), proof + 0, proof.clone().also { it[32]++ })) {
            Files.write(path, bad)
            check(open().reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
            check(port.generation(id) == null && checked == 1)
        }
        Files.delete(path)
        check(open().reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        check(owner.attest(id, generation))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 1 && starts == listOf(id))
    }

    @Test fun interruptedSettlementPublicationNeedsIndependentConfirmation() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val pending = port.transport.pending().single()
        beforeVerdict = { Files.delete(settledDir) }
        check(app.reconcile(select(id, Trigger.CurrentRequested)) == null)
        beforeVerdict = {}
        check(port.transport.pending().isEmpty() && !port.installationsCurrent)
        Files.createDirectory(settledDir)
        files[0] = storage(id)
        check(files[0].storage.installed(pending.generation) != null)
        check(open().reconcile(select(id, Trigger.CurrentRequested)) != EpisodeAccess.Ready)
        check(owner.attest(id, pending.generation))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 1 && starts == listOf(id))
    }

    @Test fun forgottenSettlementCannotRestoreAStaleGenerationOnColdEntry() = runBlocking {
        val id = file(1)
        val next = file(2)
        val first = open()
        arrive(id)
        check(first.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        val previous = generations.getValue(id)
        arrive(id)
        val actual = generations.getValue(id)
        check(actual > previous && owner.clear(id))
        generations[id] = previous
        files[0] = storage(id)
        val fresh = open()
        val stale = select(next, Trigger.Entered)
        check(!owner.attest(id, previous)) { "lost settlement allowed a retired generation" }
        check(fresh.reconcile(stale) == null && starts.isEmpty() && checked == 1)
        generations[id] = actual
        check(owner.attest(id, actual))
        fresh.reconcile(stale)
        check(starts.isEmpty() && checked == 2)
        fresh.reconcile(select(next, Trigger.Entered))
        check(starts == listOf(next) && port.active?.current == false)
    }

    @Test fun lostPublicationCannotRestoreAnEarlierPhysicalInstallation() = runBlocking {
        val id = file(1)
        val old = open()
        arrive(id)
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        val previous = generations.getValue(id)
        port.state(id).value = DeliveryState.NotInstalled(2)
        old.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val pending = port.transport.pending().single()
        beforeVerdict = { Files.delete(settledDir) }
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == null)
        beforeVerdict = {}
        check(port.transport.pending().isEmpty() && checked == 2)
        Files.createDirectory(settledDir)
        generations[id] = previous
        val fresh = open()
        check(port.client !== pending.attempt.client)
        check(!owner.attest(id, previous)) { "lost publication allowed a retired generation" }
        check(fresh.reconcile(select(id, Trigger.CurrentRequested)) == null)
        generations[id] = pending.generation
        check(fresh.reconcile(select(id, Trigger.CurrentRequested)) == null)
        check(owner.attest(id, pending.generation))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 2 && starts == listOf(id))
    }

    @Test fun physicalRegistrationNeverReusesAClaimAcrossWriters() {
        val id = file(1)
        val other = file(1, 2)
        check(owner.register(id, 4))
        check(owner.attest(id, 4) && owner.clear(id))
        open()
        check(!owner.register(id, 4) && !owner.register(other, 4) && !owner.register(id, 3))
        check(!owner.attest(other, 4) && owner.register(id, 5))
        check(!owner.attest(id, 4) && owner.attest(id, 5))
    }

    @Test fun supersededPendingGenerationCannotSettleByReplayingTheInventory() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val original = port.transport.pending().single()
        check(owner.register(id, original.generation + 1))
        val cold = open()
        check(port.installationsCurrent && port.generation(id) == null)
        check(cold.reconcile(select(id, Trigger.CurrentRequested)) == null)
        check(!port.recordVerification(port.installationWriter, id, original.generation, true))
        check(port.transport.pending().single().attempt === original.attempt && checked == 0)
        check(!port.beginForeground(1) && starts == listOf(id))
    }

    @Test fun physicalLossCannotBeRepairedBySettlementOrReusedNumbers() = runBlocking {
        val id = file(1)
        val app = open()
        arrive(id)
        val n = generations.getValue(id)
        check(app.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        val directory = temp.root.toPath().resolve("settled.physical")
        val index = Files.list(directory).use { it.toList().single { file -> file.fileName.toString() != "consumed" } }
        Files.delete(index)
        val cold = open()
        check(!owner.register(id, n) && !owner.attest(id, n))
        check(cold.reconcile(select(id, Trigger.CurrentRequested)) == null)
        check(checked == 1 && starts.isEmpty())
        Files.delete(directory.resolve("consumed"))
        open()
        check(!owner.register(id, n + 1))
    }

    private val physical get() = settledDir.resolveSibling("settled.physical")
    private val counter get() = physical.resolve("consumed")
    private fun sequence(n: Long) = java.nio.ByteBuffer.allocate(16).putLong(n).putLong(n.inv()).array()

    @Test fun interruptedPhysicalPublicationFreezesTheClaimAndEarlierInventory() = runBlocking {
        val id = file(1)
        val next = file(2)
        val first = open()
        arrive(id)
        check(first.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        val prior = generations.getValue(id)
        val index = Files.list(physical).use { it.toList().single { file -> file != counter } }
        val old = Files.readAllBytes(index)
        Files.delete(index)
        Files.createDirectory(index) // Force the atomic move of the per-file record to fail.
        val claimed = prior + 1
        check(!owner.register(id, claimed))
        Files.delete(index)
        Files.write(index, old)
        val cold = open()
        check(cold.reconcile(select(next, Trigger.Entered)) == null && starts.isEmpty()) {
            "failed registration exposed the earlier tree"
        }
        check(Files.readAllBytes(counter).contentEquals(sequence(-claimed)))
        check(!owner.current(id, prior) && !owner.current(id, claimed) && !owner.attest(id, prior))
        check(!owner.register(next, claimed) && !owner.register(id, claimed + 1))
        check(checked == 1 && port.active == null)
    }

    @Test fun unpublishedSequenceCannotSettleEvenAfterThePhysicalRename() = runBlocking {
        val id = file(1)
        val first = open()
        val issued = select(id, Trigger.CurrentRequested)
        first.reconcile(issued)
        arrive(id)
        val pending = port.transport.pending().single()
        val proof = Files.readAllBytes(counter)
        check(proof.contentEquals(sequence(pending.generation)))
        beforeVerdict = { Files.write(counter, sequence(-pending.generation)) }
        check(first.reconcile(issued) == null) { "unfinished registration settled a charge" }
        beforeVerdict = {}
        check(files.single().storage.installed(pending.generation) != null)
        val cold = open()
        check(port.client !== issued.client && pending.attempt.client === issued.client)
        check(!owner.current(id, pending.generation) && !owner.attest(id, pending.generation))
        check(!port.recordVerification(port.installationWriter, id, pending.generation, true))
        check(cold.reconcile(select(id, Trigger.CurrentRequested)) == null)
        check(port.transport.pending().single().attempt === pending.attempt && !port.beginForeground(1))
        Files.write(counter, proof) // Restore independently captured committed inventory.
        check(cold.reconcile(issued) == null && first.reconcile(issued) == null)
        check(cold.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(port.transport.pending().isEmpty() && starts == listOf(id) && checked == 1)
    }

    @Test fun missingSequenceConsumesThePressEvenWithNoInstalledFiles() = runBlocking {
        val id = file(1)
        link.set(Link.Metered)
        val first = open()
        val proof = Files.readAllBytes(counter)
        Files.delete(counter)
        val press = select(id, Trigger.CurrentRequested, mobile = true)
        check(first.reconcile(press) == null && starts.isEmpty()) { "missing register admitted a new transfer" }
        val fresh = open()
        val second = select(id, Trigger.CurrentRequested, mobile = true)
        check(fresh.reconcile(second) == null && !owner.register(id, 1))
        Files.write(counter, proof)
        check(first.reconcile(press) == null && fresh.reconcile(press) == null)
        fresh.reconcile(second)
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.isEmpty())
        fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(id) && port.active?.client === port.client)
    }

    @Test fun truncatedOrInconsistentSequenceCannotConfirmAnExistingTree() {
        val id = file(1)
        arrive(id)
        val n = generations.getValue(id)
        val proof = Files.readAllBytes(counter)
        for (bad in listOf(proof.copyOf(8), proof + 0, proof.clone().also { it[15]++ }, sequence(-n))) {
            Files.write(counter, bad)
            open()
            check(!owner.confirms(id, n) && !owner.attest(id, n)) { "damaged sequence confirmed a tree" }
            check(!owner.register(id, n + 1))
        }
        Files.write(counter, sequence(0))
        check(!owner.current(id, n))
        Files.write(counter, proof)
        check(owner.confirms(id, n))
    }

    @Test fun losingThePhysicalDirectoryCannotTurnReplacementIntoFirstInstall() {
        val id = file(1)
        check(owner.register(id, 1))
        Files.list(physical).use { it.forEach(Files::delete) }
        Files.delete(physical)
        open()
        check(runCatching { owner.provision() }.exceptionOrNull() is java.io.IOException) {
            "repeated setup reset a lost physical sequence"
        }
        check(Files.notExists(physical) && !owner.register(id, 1) && !owner.register(id, 2))
    }

    @Test fun retiredClientCannotSettleAfterCounterReturnsOnTheSameWriter() = runBlocking {
        val id = file(1)
        val next = file(2)
        val original = open()
        original.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id)
        val pending = port.transport.pending().single()
        val writer = port.installationWriter
        val oldEntry = select(next, Trigger.Entered)
        val proof = Files.readAllBytes(counter)
        beforeVerdict = {
            Files.delete(counter)
            check(!port.installationsCurrent && !port.beginForeground(1))
            port.client = Any()
            Files.write(counter, proof)
        }
        check(original.reconcile(oldEntry) == null)
        beforeVerdict = {}
        check(port.installationWriter === writer && port.client !== oldEntry.client)
        check(!owner.confirms(id, pending.generation)) { "a retired client settled the original charge" }
        check(port.transport.pending().single().attempt === pending.attempt && !port.beginForeground(1))
        check(files.first().storage.installed(pending.generation) != null && checked == 1)
        val fresh = open()
        check(fresh.reconcile(oldEntry) == null && original.reconcile(oldEntry) == null)
        check(fresh.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(port.transport.pending().isEmpty() && starts == listOf(id) && checked == 1)
        check(fresh.reconcile(select(next, Trigger.Entered)) is EpisodeAccess.Unavailable)
        check(starts == listOf(id, next) && port.active?.client === port.client && port.active?.current == false)
    }

    @Test fun withdrawnRequestCannotReportCorruptionAfterCounterRecovery() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id, bad = true)
        val pending = port.transport.pending().single()
        val original = select(id, Trigger.CurrentRequested)
        val proof = Files.readAllBytes(counter)
        beforeVerdict = {
            Files.delete(counter)
            check(!port.installationsCurrent)
            select(id, Trigger.CurrentRequested)
            Files.write(counter, proof)
        }
        check(app.reconcile(original) == null)
        beforeVerdict = {}
        check(port.client === original.client && port.request !== original)
        check(port.state(id).value == DeliveryState.Installed) { "a withdrawn request reported corruption" }
        check(port.transport.pending().single().attempt === pending.attempt && !port.beginForeground(1))
        now = 5_000L
        val fresh = open()
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        check(port.transport.pending().isEmpty() && port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        now += 999
        fresh.reconcile(select(id, Trigger.Retry))
        check(starts == listOf(id))
        now++
        fresh.reconcile(select(id, Trigger.Retry))
        check(port.transport.active?.number == 2 && port.active?.client === port.client)
    }

    @Test fun delayedFailureCannotRetireTheCommittedReplacement() = runBlocking {
        val id = file(1)
        val app = open()
        val original = select(id, Trigger.CurrentRequested)
        app.reconcile(original)
        arrive(id)
        val generation = generations.getValue(id)
        val writer = port.installationWriter
        val proof = Files.readAllBytes(counter)
        beforeVerdict = {
            beforeVerdict = {}
            Files.delete(counter)
            check(!port.installationsCurrent)
            val newer = select(id, Trigger.CurrentRequested)
            Files.write(counter, proof)
            check(runBlocking { app.reconcile(newer) } == EpisodeAccess.Ready)
            check(owner.confirms(id, generation) && port.installationWriter === writer)
        }
        check(!port.recordVerification(original, writer, id, generation, false, coroutineContext)) {
            "a delayed failure retired the committed replacement"
        }
        check(port.transport.pending().isEmpty() && owner.confirms(id, generation))
        check(port.state(id).value == DeliveryState.Installed && starts == listOf(id))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready && checked == 1)
    }

    @Test fun delayedAcknowledgementRequiresTheOriginalRequestAndWriter() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val generation = generations.getValue(id)
        val event = terminal(issued.transfer as Attempt, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        val writer = port.installationWriter
        val prior = select(id, Trigger.Retry)
        val live = select(id, Trigger.Retry)
        scanning = { error("stale acknowledgement reached the scanner") }
        check(!port.recordDiscard(prior, writer, event, coroutineContext))
        check(!port.recordDiscard(live, Any(), event, coroutineContext))
        val copy = Discard(event.attempt, generation, event.at)
        check(!port.recordDiscard(live, writer, copy, coroutineContext))
        check(port.transport.pending().single().attempt === issued && owner.current(id, generation))
        scanning = {}
        check(port.recordDiscard(live, writer, event, coroutineContext))
        check(!port.recordDiscard(live, writer, event, coroutineContext))
        check(port.transport.pending().isEmpty() && !owner.current(id, generation))
        check(port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        check(starts == listOf(id) && port.beginForeground(1))
    }

    @Test fun retiredClientCannotAcknowledgeRemovalOnTheSameWriter() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val generation = generations.getValue(id)
        val event = terminal(issued.transfer as Attempt, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        val writer = port.installationWriter
        val retired = select(id, Trigger.Retry)
        scanning = { port.client = Any() }
        check(app.reconcile(retired) == null)
        scanning = {}
        check(port.installationWriter === writer && port.client !== retired.client)
        check(port.discards.singleOrNull() === event) { "a retired client acknowledged physical removal" }
        check(owner.current(id, generation) && port.transport.pending().single().attempt === issued)
        check(!port.beginForeground(1) && port.active == null)
        now = 1_000
        val fresh = open()
        check(fresh.reconcile(retired) == null && !discard(event))
        val draining = select(id, Trigger.Retry)
        repeat(2) { fresh.reconcile(draining) }
        check(port.transport.pending().isEmpty() && !owner.current(id, generation) && starts == listOf(id))
        fresh.reconcile(select(id, Trigger.Retry))
        check(port.transport.active?.number == 2 && port.active?.client === port.client)
    }

    @Test fun changedSelectionDuringRescanCannotAcknowledgeOrReplayTheNewPress() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val generation = generations.getValue(id)
        val event = terminal(issued.transfer as Attempt, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        now = 1_000
        link.set(Link.Metered)
        val prior = select(id, Trigger.Retry, mobile = true)
        scanning = { select(id, Trigger.Retry, mobile = true) }
        check(app.reconcile(prior) == null)
        scanning = {}
        val newer = checkNotNull(port.request)
        check(newer !== prior && newer.client === prior.client)
        check(port.discards.singleOrNull() === event) { "a superseded selection acknowledged physical removal" }
        check(port.transport.pending().single().attempt === issued && owner.current(id, generation))
        repeat(2) { app.reconcile(newer) }
        check(port.transport.pending().isEmpty() && !owner.current(id, generation))
        app.reconcile(select(id, Trigger.Retry))
        check(starts == listOf(id) && port.active == null)
        app.reconcile(select(id, Trigger.Retry, mobile = true))
        check(port.transport.active?.number == 2 && port.active?.once == true)
    }

    @Test fun lateDiscardAfterColdSameKeyReinstallCannotRetireTheNewGeneration() = runBlocking {
        val id = file(1)
        val original = open()
        original.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val old = generations.getValue(id)
        val terminal = terminal(issued.transfer as Attempt, old)
        check(temp.root.toPath().resolve(old.toString()).toFile().deleteRecursively())
        val retired = select(id, Trigger.Retry)
        scanning = { open() }
        check(original.reconcile(retired) == null)
        scanning = {}
        check(port.transport.pending().single().attempt === issued && owner.current(id, old))
        val app = open()
        val rebound = port.discards.single()
        check(rebound !== terminal && rebound.attempt === terminal.attempt && rebound.at == terminal.at)
        now = 1_000
        val draining = select(id, Trigger.Retry)
        repeat(2) { app.reconcile(draining) }
        check(starts == listOf(id) && !owner.current(id, old))
        app.reconcile(select(id, Trigger.Retry))
        val newer = checkNotNull(port.transport.active)
        check(newer !== issued && newer.number == 2)
        arrive(id)
        val installed = generations.getValue(id)
        check(installed > old)
        for (event in listOf(terminal, rebound)) {
            check(!discard(event) && !port.transport.pinDiscard(issued, old, event.at))
            check(!port.transport.discard(port.installationWriter, issued, old, event.at) { _, _ -> error("stale") })
            check(port.transport.pending().single().attempt === newer && owner.current(id, installed))
        }
        check(app.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(!discard(rebound) && !owner.retire(id, old) && owner.confirms(id, installed))
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(checked == 1 && starts == listOf(id, id) && port.beginForeground(1))
    }

    @Test fun lateIntegrityFailureCannotBorrowAnOrdinaryRequest() = runBlocking {
        val id = file(1)
        val app = open()
        port.state(id).value = DeliveryState.Failed(DeliveryFailure.Network)
        val old = select(id, Trigger.CurrentRequested)
        beforeFetch = { port.state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity) }
        check(app.reconcile(old) == null && starts.isEmpty() && port.reserved == null)
        beforeFetch = {}
        app.reconcile(old)
        app.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.isEmpty())
        app.reconcile(select(id, Trigger.Retry))
        check(starts == listOf(id) && port.active?.retry == true && port.transport.active?.number == 1)
    }

    @Test fun aNewReservationWithUnknownReplyHoldsTheSlotWhileTheOldPressExpires() = runBlocking {
        val id = file(1)
        val other = file(1, 2)
        val app = open()
        val press = select(id, Trigger.CurrentRequested)
        val attempt = Attempt(port.client, other, true, false, false)
        beforeFetch = {
            checkNotNull(port.transport.admit(port.client, other, now, true, attempt) { Start.Unknown })
        }
        check(app.reconcile(press) == null && starts.isEmpty())
        check(port.reserved === attempt && port.active == null && stops == 0 && !stopping)
        beforeFetch = {}
        check(port.terminal(attempt))
        check(!checkNotNull(savedAdmission).invoke())
        app.reconcile(press)
        check(starts.isEmpty())
        check(app.reconcile(select(id, Trigger.CurrentRequested)) is Downloading)
        check(starts == listOf(id) && port.transport.active?.number == 1)
    }

    @Test fun rebindingTheSameEmptyInventoryBeforeAdmissionSpendsTheApproval() = runBlocking {
        val id = file(1)
        val app = open()
        link.set(Link.Metered)
        val press = select(id, Trigger.CurrentRequested, mobile = true)
        val writer = port.installationWriter
        beforeFetch = { restore() }
        val answer = app.reconcile(press)
        check(writer !== port.installationWriter && port.installationsCurrent)
        check(starts.isEmpty() && port.reserved == null && answer == null)
        beforeFetch = {}
        app.reconcile(press)
        app.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.isEmpty())
        app.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        check(starts == listOf(id) && port.transport.active?.number == 1 && port.active?.once == true)
    }

    @Test fun linkOrRoomChangeBeforeAdmissionRequiresFreshFacts() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val app = open()
        for (trigger in listOf(Trigger.Finished, Trigger.ForegroundBetweenChapters)) {
            val press = select(id, trigger)
            beforeFetch = {
                if (trigger == Trigger.Finished) link.set(Link.Metered) else free = 50_000_001L
            }
            val answer = app.reconcile(press)
            check(starts.isEmpty() && port.reserved == null && answer == null)
            link.set(Link.Unmetered)
            free = 50_000_002L
            beforeFetch = {}
            app.reconcile(press)
            check(starts.isEmpty())
        }
        app.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        check(starts == listOf(id) && port.transport.active?.number == 1 && port.active?.current == false)
    }

    @Test fun sameKeyReinstallDuringEntryRequiresFreshVerificationBeforePrefetch() = runBlocking {
        val source = file(1)
        val next = file(2)
        val app = open()
        arrive(source)
        val old = generations.getValue(source)
        val writer = port.installationWriter
        val entry = select(next, Trigger.Entered)
        beforeFetch = { arrive(source, rebind = false) }
        val answer = app.reconcile(entry)
        check(writer === port.installationWriter && generations.getValue(source) > old)
        check(starts.isEmpty() && port.reserved == null && answer == null)
        beforeFetch = {}
        check(app.reconcile(entry) is EpisodeAccess.Unavailable && starts.isEmpty() && checked == 2)
        check(app.reconcile(select(next, Trigger.Entered)) is EpisodeAccess.Unavailable)
        check(starts == listOf(next) && port.transport.active?.number == 1 && completed.isEmpty())
    }

    @Test fun installationDuringAdmissionCannotBeOverwrittenByTheOldFetch() = runBlocking {
        val id = file(1)
        val app = open()
        beforeFetch = { arrive(id, rebind = false) }
        val answer = app.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.isEmpty() && port.reserved == null && answer == null)
        check(port.state(id).value == DeliveryState.Installed && checked == 0)
        beforeFetch = {}
        check(app.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(starts.isEmpty() && checked == 1)
    }

    @Test fun delayedFetchCannotBorrowANewClientsSelectionOrSpendItsApproval() = runBlocking {
        val original = file(1)
        val replacement = file(1, 2)
        val app = open()
        link.set(Link.Metered)
        val press = select(original, Trigger.CurrentRequested, mobile = true)
        val resume = kotlinx.coroutines.CompletableDeferred<Unit>()
        beforeFetch = { resume.await() }
        val result = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { app.reconcile(press) }
        check(!result.isCompleted && port.reserved == null)
        val fresh = open()
        val newPress = select(replacement, Trigger.CurrentRequested, mobile = true)
        resume.complete(Unit)
        check(result.await() == null && starts.isEmpty() && port.reserved == null)
        check(port.request === newPress && port.client !== press.client)
        beforeFetch = {}
        check(fresh.reconcile(newPress) is Downloading)
        check(starts == listOf(replacement) && port.active?.client === newPress.client && port.active?.once == true)
    }

    private fun delayedAdmission(cancel: Boolean, changeReceipt: Boolean) = runBlocking {
        val id = file(1)
        val app = open()
        link.set(Link.Metered)
        val press = select(id, Trigger.CurrentRequested, mobile = true)
        lateinit var resume: kotlin.coroutines.Continuation<Unit>
        beforeFetch = { kotlin.coroutines.suspendCoroutine { resume = it } }
        val waiting = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { app.reconcile(press) }
        check(!waiting.isCompleted && port.receipts.committed() == press.epoch && port.reserved == null)
        val callback = checkNotNull(savedAdmission)
        if (cancel) waiting.cancel()
        if (changeReceipt) check(port.receipts.consume(++epoch))
        resume.resumeWith(Result.success(Unit))
        waiting.join()
        check(waiting.isCancelled == cancel && (cancel || waiting.await() == null))
        check(starts.isEmpty() && port.reserved == null && port.active == null && !callback())
        check(port.receipts.committed() == epoch && stops == 0)
        beforeFetch = {}
        app.reconcile(press)
        app.reconcile(select(id, Trigger.CurrentRequested))
        check(starts.isEmpty())
        val fresh = select(id, Trigger.CurrentRequested, mobile = true)
        check(app.reconcile(fresh) is Downloading)
        check(!callback() && starts == listOf(id) && port.active?.once == true && port.transport.active?.number == 1)
    }

    @Test fun cancellationBeforeAdmissionSpendsThePressWithoutStarting() =
        delayedAdmission(cancel = true, changeReceipt = false)

    @Test fun newerReceiptRejectsDelayedAdmissionOnTheSameWriter() =
        delayedAdmission(cancel = false, changeReceipt = true)

    @Test fun cancelledAdmissionCannotConsumeTheNewerReceipt() =
        delayedAdmission(cancel = true, changeReceipt = true)

    private data class Shell(val label: String)

    private fun interruptedVerification(point: String) = runBlocking {
        val id = file(1)
        val old = open(Shell("home"))
        val press = select(id, Trigger.CurrentRequested)
        check(old.reconcile(press) is Downloading)
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val pending = port.transport.pending().single()
        val writer = port.installationWriter
        val generation = pending.generation
        check(pending.attempt === issued && issued.client === press.client && issued.number == 1)
        val original = select(id, Trigger.CurrentRequested)
        var returned = false
        var granted: EpisodeAccess? = null
        val child = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            val cancel = { coroutineContext[kotlinx.coroutines.Job]!!.cancel() }
            when (point) {
                "inspect" -> inspecting = cancel
                "marker" -> beforeVerdict = cancel
                "settled" -> afterCheck = { cancel() }
                else -> error(point)
            }
            granted = old.reconcile(original)
            returned = true
        }
        child.join()
        check(child.isCancelled && returned && granted == null) { "cancelled at $point returned $granted" }
        inspecting = {}
        beforeVerdict = {}
        afterCheck = {}
        val settled = point == "settled"
        check((storage(id).storage.installed(generation) != null) == (point != "inspect"))
        check(owner.confirms(id, generation) == settled && verified.size == if (settled) 1 else 0)
        if (!settled) check(port.transport.pending().single().attempt === issued)
        files[0] = storage(id)
        val fresh = open(Shell("home"))
        check(port.client == original.client && port.client !== original.client && port.installationWriter !== writer)
        check(fresh.reconcile(original) == null && old.reconcile(original) == null)
        check(!port.recordVerification(original, writer, id, generation, true, coroutineContext))
        val newPress = select(id, Trigger.CurrentRequested)
        check(old.reconcile(newPress) == null)
        generations[id] = generation + 1
        check(fresh.reconcile(newPress) == null && port.receipts.committed() == newPress.epoch)
        check(verified.size == if (settled) 1 else 0)
        generations[id] = generation
        repeat(2) { check(fresh.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready) }
        check(verified.single() === issued && owner.confirms(id, generation) && port.transport.pending().isEmpty())
        check(checked == if (point == "inspect") 2 else 1)
        check(starts == listOf(id) && stops == 0 && port.reserved == null && port.beginForeground(1))
    }

    @Test fun cancellationDuringInspectionLeavesOnlyTheJournal() = interruptedVerification("inspect")

    @Test fun cancellationAfterTheMarkerRetainsTheOriginalCharge() = interruptedVerification("marker")

    @Test fun cancellationAfterSettlementCannotPublishAccess() = interruptedVerification("settled")

    private fun revokeDuringScan(revoke: Boolean) = runBlocking {
        val retiring = file(1)
        val replacement = file(1, 2)
        val app = open()
        check(app.reconcile(select(retiring, Trigger.CurrentRequested)) is Downloading)
        val first = checkNotNull(port.active)
        arrive(retiring)
        val generation = generations.getValue(retiring)
        link.set(Link.Metered)
        check(app.reconcile(select(replacement, Trigger.CurrentRequested, always = true)) is Downloading)
        val issued = checkNotNull(port.transport.active)
        terminal(first, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        val request = select(replacement, Trigger.CurrentRequested, always = !revoke)
        val child = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            scanning = { coroutineContext[kotlinx.coroutines.Job]!!.cancel() }
            check(app.reconcile(request) == null)
        }
        child.join()
        check(child.isCancelled && port.request === request && port.transport.active === issued)
        check(port.transport.pending().singleOrNull()?.attempt?.transfer === first && !port.beginForeground(1)) {
            "a cancelled scan acknowledged removal"
        }
        check(owner.current(retiring, generation))
        check(stopping == revoke && stops == (if (revoke) 1 else 0) && namedStops == 0)
        scanning = {}
        app.reconcile(select(replacement, Trigger.CurrentRequested, always = !revoke))
        check(port.transport.pending().isEmpty() && !owner.current(retiring, generation))
        check(stopping == revoke && stops == (if (revoke) 1 else 0)) {
            "revoked=$revoke stops=$stops active=${port.transport.active === issued}"
        }
        if (revoke) {
            check(cancelled === issued && !port.terminal(first))
            drain()
        }
        check(starts == listOf(retiring, replacement))
    }

    @Test fun revokedConsentDuringCancelledRescanStillRequiresExactStop() = revokeDuringScan(true)

    @Test fun permittedTransferSurvivesCancelledRescan() = revokeDuringScan(false)

    private fun interruptedRecheck(revoke: Boolean) = runBlocking {
        val first = file(1)
        val second = file(1, name = "part")
        val app = open()
        arrive(first)
        link.set(Link.Metered)
        check(app.reconcile(select(second, Trigger.CurrentRequested, always = true)) is Downloading)
        val issued = checkNotNull(port.transport.active)
        val generation = generations.getValue(first)
        check(!storage(first).storage.install(generation) { _, _ -> false })
        val request = select(second, Trigger.CurrentRequested, always = !revoke)
        val child = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            inspecting = { coroutineContext[kotlinx.coroutines.Job]!!.cancel() }
            check(app.reconcile(request) == null)
        }
        child.join()
        check(child.isCancelled && port.request === request && port.transport.active === issued)
        check(storage(first).storage.installed(generation) == null && storage(first).storage.history(1) != null)
        check(stopping == revoke && stops == (if (revoke) 1 else 0))
        if (!revoke) {
            check(cancelled == null && port.active === issued.transfer)
            return@runBlocking
        }
        check(cancelled === issued)
        drain()
        inspecting = {}
        check(open().reconcile(select(second, Trigger.CurrentRequested)) !is Downloading)
        check(storage(first).storage.installed(generation) != null && starts == listOf(second))
    }

    @Test fun interruptedRecheckStillHonoursMeteredWithdrawal() = interruptedRecheck(true)

    @Test fun permittedTransferSurvivesInterruptedRecheck() = interruptedRecheck(false)

    private fun replacedDuringDiscard(changeClient: Boolean) = runBlocking {
        val retired = file(1)
        val next = file(1, 2)
        val app = open(Shell("home"))
        app.reconcile(select(retired, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(retired)
        val generation = generations.getValue(retired)
        val event = terminal(issued.transfer as Attempt, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        link.set(Link.Metered)
        val stale = select(retired, Trigger.Retry, mobile = true)
        val writer = port.installationWriter
        var scans = 0
        scanning = { scans++ }
        beforeDiscard = {
            if (changeClient) port.client = Shell("home")
            select(next, Trigger.CurrentRequested, mobile = true)
        }
        check(app.reconcile(stale) == null)
        beforeDiscard = {}
        val fresh = checkNotNull(port.request)
        check(fresh !== stale && fresh.client == stale.client && (fresh.client !== stale.client) == changeClient)
        check(port.installationWriter === writer && port.receipts.committed() == stale.epoch)
        check(port.discards.singleOrNull() === event && owner.current(retired, generation) && scans == 0) {
            "a delayed effect borrowed the replacement press"
        }
        check(port.transport.pending().single().attempt === issued && port.active == null && !port.beginForeground(1))
        val current = coordinator()
        generations[retired] = generation + 1
        check(!port.recordDiscard(fresh, writer, event, coroutineContext) && scans == 0)
        generations[retired] = generation
        repeat(2) { check(current.reconcile(fresh) is Downloading) }
        val transfer = checkNotNull(port.transport.active)
        check(transfer.client === fresh.client && transfer.id == next && port.active?.once == true)
        check(scans == 1 && !owner.current(retired, generation) && port.transport.pending().isEmpty())
        check(app.reconcile(stale) == null && port.transport.active === transfer && !stopping)
        check(port.receipts.committed() == fresh.epoch && starts == listOf(retired, next) && stops == 0)
    }

    @Test fun delayedDiscardCannotBorrowAnotherPress() = replacedDuringDiscard(false)

    @Test fun delayedDiscardCannotBorrowAnEqualLabelClient() = replacedDuringDiscard(true)

    @Test fun cancelledDiscardBeforeTheScanKeepsTheChargeAndDelay() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val generation = generations.getValue(id)
        now = 75L
        val event = terminal(issued.transfer as Attempt, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        link.set(Link.Metered)
        val request = select(id, Trigger.Retry, mobile = true)
        var scans = 0
        scanning = { scans++ }
        val child = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            beforeDiscard = { coroutineContext[kotlinx.coroutines.Job]!!.cancel() }
            check(app.reconcile(request) == null)
        }
        child.join()
        beforeDiscard = {}
        check(child.isCancelled && port.receipts.committed() == request.epoch)
        check(port.discards.singleOrNull() === event && scans == 0 && owner.current(id, generation)) {
            "a cancelled handoff acknowledged removal"
        }
        check(port.transport.pending().single().attempt === issued && !port.beginForeground(1))
        now += 999
        val drain = select(id, Trigger.Retry, mobile = true)
        repeat(2) { app.reconcile(drain) }
        app.reconcile(select(id, Trigger.Retry, mobile = true))
        check(scans == 1 && !owner.current(id, generation) && port.transport.pending().isEmpty())
        now++
        app.reconcile(drain)
        app.reconcile(select(id, Trigger.Retry))
        check(starts == listOf(id) && port.active == null)
        app.reconcile(select(id, Trigger.Retry, mobile = true))
        check(port.transport.active?.number == 2 && port.active?.once == true && starts == listOf(id, id))
    }

    private suspend fun lostReply(id: UnitId, app: DeliveryCoordinator): Discard {
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        now = 75L
        val event = terminal(issued.transfer as Attempt, generations.getValue(id))
        check(temp.root.toPath().resolve(event.generation.toString()).toFile().deleteRecursively())
        loseDiscardReply = true
        val press = select(id, Trigger.Retry)
        check(app.reconcile(press) == null && port.receipts.committed() == press.epoch)
        loseDiscardReply = false
        check(acknowledged.single() === issued && port.transport.pending().isEmpty())
        check(!port.installationsCurrent && owner.current(id, event.generation))
        check(port.discards.single() === event && !discard(event))
        return event
    }

    @Test fun lostDiscardReplyRetiresOnceOnColdOpenWithOriginalDelay() = runBlocking {
        val id = file(1)
        val caller = Shell("same")
        val event = lostReply(id, open(caller))
        val stale = checkNotNull(port.request)
        val fresh = open(Shell("same"))
        check(port.client == caller && port.client !== caller && event.attempt.client === caller)
        check(fresh.reconcile(stale) == null && !discard(event))
        check(!owner.current(id, event.generation) && id !in generations) { "confirmed removal stranded the claim" }
        check(port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        link.set(Link.Metered)
        now = event.at + 999L
        val early = select(id, Trigger.Retry, mobile = true)
        fresh.reconcile(early)
        now++
        fresh.reconcile(early)
        fresh.reconcile(select(id, Trigger.Retry))
        check(starts == listOf(id) && port.active == null)
        fresh.reconcile(select(id, Trigger.Retry, mobile = true))
        val retry = checkNotNull(port.transport.active)
        check(retry.number == 2 && retry.client === port.client && port.active?.once == true)
        arrive(id)
        check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(acknowledged.single().transfer === event.attempt && starts == listOf(id, id) && port.beginForeground(1))
    }

    @Test fun lostReplyWaitsForThePhysicalOwnerBeforeRetry() = runBlocking {
        val id = file(1)
        val event = lostReply(id, open())
        generations[id] = event.generation + 1
        now = event.at + 1_000L
        val fresh = open()
        val stale = select(id, Trigger.Retry)
        check(fresh.reconcile(stale) == null && port.receipts.committed() == stale.epoch)
        check(owner.current(id, event.generation) && !port.installationsCurrent && !port.beginForeground(1)) {
            "unconfirmed inventory cleared retirement"
        }
        generations[id] = event.generation
        restore()
        repeat(2) { fresh.reconcile(stale) }
        check(port.installationsCurrent && !owner.current(id, event.generation) && port.active == null)
        fresh.reconcile(select(id, Trigger.Retry))
        check(port.transport.active?.number == 2 && acknowledged.single().transfer === event.attempt)
    }

    @Test fun lostReplyCannotRetireAProvenNewerInstallation() = runBlocking {
        val id = file(1)
        val event = lostReply(id, open())
        arrive(id)
        val next = generations.getValue(id)
        check(next > event.generation && owner.confirms(id, next))
        repeat(2) {
            check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
            check(!discard(event) && owner.confirms(id, next))
        }
        check(checked == 1 && acknowledged.single().transfer === event.attempt && port.beginForeground(1))
    }

    @Test fun failedSettlementDeletionLeavesConfirmedRemovalRetryable() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val event = terminal(issued.transfer as Attempt, generations.getValue(id))
        check(temp.root.toPath().resolve(event.generation.toString()).toFile().deleteRecursively())
        val name = Files.list(physical).use { it.toList().single { path -> path != counter }.fileName }
        val blocked = Files.createDirectory(settledDir.resolve(name))
        val child = Files.createFile(blocked.resolve("busy"))
        check(app.reconcile(select(id, Trigger.Retry)) == null)
        check(acknowledged.single() === issued && port.transport.pending().isEmpty())
        check(owner.current(id, event.generation)) { "failed local deletion lost the physical claim" }
        open()
        check(!port.installationsCurrent && !port.beginForeground(1) && owner.current(id, event.generation))
        Files.delete(child)
        Files.delete(blocked)
        open()
        check(port.installationsCurrent && !owner.current(id, event.generation))
        check(acknowledged.single() === issued && port.beginForeground(1))
    }

    @Test fun cancellationOnSecondDiscardPreservesFirstSettlementAndLiveForeground() = runBlocking {
        val first = file(1)
        val second = file(1, 2)
        val live = file(1, 3)
        val app = open()
        for (id in listOf(first, second)) {
            app.reconcile(select(id, Trigger.CurrentRequested))
            arrive(id)
        }
        app.reconcile(select(live, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        val entries = port.transport.pending()
        check(entries.map { it.attempt.id } == listOf(first, second))
        for (entry in entries) {
            check(port.transport.pinDiscard(entry.attempt, entry.generation, now))
            check(temp.root.toPath().resolve(entry.generation.toString()).toFile().deleteRecursively())
        }
        restore()
        var scans = 0
        val child = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            scanning = { if (++scans == 2) coroutineContext[kotlinx.coroutines.Job]!!.cancel() }
            check(app.reconcile(select(live, Trigger.CurrentRequested)) == null)
        }
        child.join()
        scanning = {}
        check(child.isCancelled && scans == 2 && acknowledged.single() === entries.first().attempt)
        check(!owner.current(first, entries.first().generation) && owner.current(second, entries.last().generation))
        check(port.transport.pending().single().attempt === entries.last().attempt)
        check(port.transport.active === issued && !stopping && stops == 0)
        app.reconcile(select(live, Trigger.CurrentRequested))
        check(acknowledged == entries.map { it.attempt } && port.transport.pending().isEmpty())
        check(!owner.current(second, entries.last().generation) && port.transport.active === issued && !stopping)
        arrive(live)
        check(app.reconcile(select(live, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(starts == listOf(first, second, live) && port.beginForeground(1))
    }

    private fun blockSettlement(): java.nio.file.Path {
        val name = Files.list(physical).use { it.toList().single { path -> path != counter }.fileName }
        return Files.createFile(Files.createDirectory(settledDir.resolve(name)).resolve("busy"))
    }

    private fun unblockSettlement(child: java.nio.file.Path) {
        Files.delete(child)
        Files.delete(child.parent)
    }

    @Test fun failedIntegrityDeletionSurvivesColdReplacementWithOriginalBackoff() = runBlocking {
        val id = file(1)
        val client = Shell("same")
        val app = open(client)
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id, bad = true)
        val generation = generations.getValue(id)
        val busy = blockSettlement()
        now = 75
        val stale = select(id, Trigger.Retry)
        check(app.reconcile(stale) == null && port.receipts.committed() == stale.epoch)
        check(verified.single() === issued && port.transport.pending().isEmpty() && owner.current(id, generation))
        val fresh = open(Shell("same"))
        check(port.client == client && port.client !== client && fresh.reconcile(stale) == null)
        check(!port.installationsCurrent && !port.beginForeground(1)) { "failed corruption retirement was forgotten" }
        unblockSettlement(busy)
        restore()
        check(!owner.current(id, generation) && port.state(id).value == DeliveryState.Failed(DeliveryFailure.Integrity))
        link.set(Link.Metered)
        now = 1_074
        val early = select(id, Trigger.Retry, mobile = true)
        fresh.reconcile(early)
        now++
        fresh.reconcile(early)
        fresh.reconcile(select(id, Trigger.Retry))
        check(starts == listOf(id))
        fresh.reconcile(select(id, Trigger.Retry, mobile = true))
        check(port.transport.active?.number == 2 && port.active?.client === port.client && verified.single() === issued)
    }

    @Test fun failedDeletionWaitsForTheNewPendingGenerationBeforeChangingInventory() = runBlocking {
        val id = file(1)
        val client = Shell("same")
        val app = open(client)
        app.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val event = terminal(issued.transfer as Attempt, generations.getValue(id))
        check(temp.root.toPath().resolve(event.generation.toString()).toFile().deleteRecursively())
        val busy = blockSettlement()
        check(app.reconcile(select(id, Trigger.Retry)) == null && acknowledged.single() === issued)
        val fresh = open(Shell("same"))
        check(port.client == client && port.client !== client && !port.installationsCurrent)
        unblockSettlement(busy)
        // Simulate an independently authorized transport completion before storage catches up.
        now = event.at + 1_000L
        val transfer = Attempt(port.client, id, true, true, false)
        val next = checkNotNull(port.transport.admit(port.client, id, now, true, transfer))
        val generation = physicalGeneration + 1
        check(port.transport.settle(next, null, now, generation))
        restore()
        check(!port.installationsCurrent && owner.current(id, event.generation) &&
            port.state(id).value == DeliveryState.Installed) { "old retirement overwrote a pending replacement" }
        val stale = select(id, Trigger.Retry)
        check(fresh.reconcile(stale) == null && port.receipts.committed() == stale.epoch)
        check(!port.beginForeground(1) && !discard(event))
        val bytes = byteArrayOf(1, 1)
        val root = temp.root.toPath().resolve(generation.toString())
        Files.createDirectories(root.resolve("packs"))
        Files.writeString(root.resolve("manifest.tsv"), "packs/e1.pack\t2\t${hash(bytes)}\n")
        Files.write(root.resolve("packs/e1.pack"), bytes)
        check(owner.register(id, ++physicalGeneration))
        generations[id] = generation
        val replacement = open(Shell("same"))
        check(port.installationsCurrent && owner.current(id, generation) && !owner.confirms(id, generation))
        check(port.transport.pending().single().attempt === next && next.number == 2)
        check(replacement.reconcile(stale) == null && !discard(event))
        repeat(2) { check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready) }
        check(owner.confirms(id, generation) && verified.single() === next && acknowledged.single() === issued)
        check(port.beginForeground(1))
    }

    @Test fun failedIntegrityDeletionNeverRemovesAnAttestedReinstall() = runBlocking {
        val id = file(1)
        val app = open()
        app.reconcile(select(id, Trigger.CurrentRequested))
        arrive(id, bad = true)
        val original = generations.getValue(id)
        val busy = blockSettlement()
        check(app.reconcile(select(id, Trigger.Retry)) == null)
        unblockSettlement(busy)
        arrive(id, rebind = false)
        val replacement = generations.getValue(id)
        check(replacement > original && owner.confirms(id, replacement))
        repeat(2) {
            check(open().reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
            check(owner.confirms(id, replacement) && !owner.retire(id, original))
        }
        check(verified.size == 1 && starts == listOf(id) && port.beginForeground(1))
    }

    @Test fun interruptedRetirementWaitsForTheActiveReplacementOnColdOpen() = runBlocking {
        val id = file(1)
        val shell = Shell("same")
        val app = open(shell)
        app.reconcile(select(id, Trigger.CurrentRequested))
        val original = checkNotNull(port.transport.active)
        arrive(id, bad = true)
        val old = generations.getValue(id)
        val busy = blockSettlement()
        now = 75
        check(app.reconcile(select(id, Trigger.Retry)) == null && verified.single() === original)
        check(!port.installationsCurrent && !port.beginForeground(1))
        val client = Shell("same")
        val retry = Attempt(client, id, true, true, false)
        now += 1_000
        val replacement = checkNotNull(port.transport.admit(client, id, now, true, retry))
        port.active = retry
        port.state(id).value = DeliveryState.Pending
        unblockSettlement(busy)
        val fresh = open(client)
        check(!port.installationsCurrent && owner.current(id, old) && port.state(id).value == DeliveryState.Pending) {
            "old retirement overwrote the live replacement"
        }
        val stale = select(id, Trigger.Retry)
        check(fresh.reconcile(stale) == null && port.receipts.committed() == stale.epoch)
        check(port.transport.active === replacement && replacement.number == 2 && !stopping)
        check(!port.terminal(original.transfer as Attempt, DeliveryFailure.Integrity))
        arrive(id)
        val installed = generations.getValue(id)
        check(installed > old && port.installationsCurrent && !owner.confirms(id, installed))
        val cold = open(Shell("same"))
        check(cold.reconcile(stale) == null && !port.beginForeground(1))
        repeat(2) { check(cold.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready) }
        check(verified == listOf(original, replacement) && owner.confirms(id, installed) && port.beginForeground(1))
    }

    @Test fun previousFailureCannotSettleTheFreshForegroundRetry() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val shell = Shell("same")
        val app = open(shell)
        app.reconcile(select(id, Trigger.Finished))
        val original = checkNotNull(port.active)
        port.active = null
        now = 50
        port.state(id).value = DeliveryState.Failed(DeliveryFailure.Store)
        check(port.terminal(original, DeliveryFailure.Store) && port.beginForeground(1))
        val fresh = open(Shell("same"))
        check(port.client == shell && port.client !== shell)
        now = 1_049
        link.set(Link.Metered)
        val early = select(id, Trigger.CurrentRequested, mobile = true)
        fresh.reconcile(early)
        now++
        fresh.reconcile(early)
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        link.set(Link.Unmetered)
        fresh.reconcile(select(id, Trigger.Finished))
        fresh.reconcile(select(id, Trigger.ForegroundBetweenChapters))
        check(starts == listOf(id))
        link.set(Link.Metered)
        fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true))
        val current = checkNotNull(port.transport.active)
        check(current.number == 1 && current.client === port.client && starts == listOf(id, id))
        check(!port.terminal(original, DeliveryFailure.Store) && port.transport.active === current)
        arrive(id)
        check(!port.terminal(original, DeliveryFailure.Store) && !port.beginForeground(2))
        check(open().reconcile(select(id, Trigger.ForegroundBetweenChapters)) == EpisodeAccess.Ready)
        check(verified.single() === current && starts == listOf(id, id) && port.beginForeground(2))
    }

    @Test fun retiredShellCannotSpendTheFreshForegroundRetryOnAReusedClient() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val handle = Shell("home")
        val old = open(handle)
        old.reconcile(select(id, Trigger.Finished))
        val original = checkNotNull(port.active)
        port.active = null
        port.state(id).value = DeliveryState.Failed(DeliveryFailure.Store)
        now = 70
        check(port.terminal(original, DeliveryFailure.Store) && port.beginForeground(1))
        val fresh = open(handle)
        link.set(Link.Metered)
        now += 999
        val early = select(id, Trigger.CurrentRequested, mobile = true)
        fresh.reconcile(early)
        now++
        fresh.reconcile(early)
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        fresh.reconcile(select(id, Trigger.CurrentRequested, mobile = true, tooOld = true))
        val retry = select(id, Trigger.CurrentRequested, mobile = true)
        val spent = port.receipts.committed()
        check(starts == listOf(id) && port.reserved == null)
        check(old.reconcile(retry) == null && port.receipts.committed() == spent && port.reserved == null) {
            "retired coordinator consumed the replacement press"
        }
        check(fresh.reconcile(retry) is Downloading)
        val current = checkNotNull(port.transport.active)
        check(current.number == 1 && current.transfer !== original && port.active?.once == true)
        check(!port.terminal(original, DeliveryFailure.Store) && port.transport.active === current)
        arrive(id)
        check(!port.beginForeground(2))
        check(fresh.reconcile(select(id, Trigger.ForegroundBetweenChapters)) == EpisodeAccess.Ready)
        check(verified.single() === current && starts == listOf(id, id) && port.beginForeground(2))
    }

    @Test fun retiredShellCannotStopTheNewWritersExactTransfer() = runBlocking {
        val id = file(1)
        val handle = Shell("home")
        val old = open(handle)
        val fresh = open(handle)
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        val active = checkNotNull(port.active)
        check(!old.stop(active) && !stopping && stops == 0) { "retired coordinator stopped the replacement" }
        check(fresh.stop(active) && fresh.stop(active) && stopping && stops == 1)
        check(!old.stop(active) && !port.beginForeground(1))
        drain()
        check(starts == listOf(id) && port.reserved == null && port.beginForeground(1))
    }

    @Test fun onlyTheNewWriterMayVerifyAReenrolledGeneration() = runBlocking {
        val id = file(1)
        val handle = Shell("home")
        val old = open(handle)
        arrive(id)
        val first = generations.getValue(id)
        check(old.reconcile(select(id, Trigger.CurrentRequested)) == EpisodeAccess.Ready)
        check(port.beginForeground(1))
        val fresh = open(handle)
        port.state(id).value = DeliveryState.NotInstalled(2)
        fresh.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val current = generations.getValue(id)
        val writer = port.installationWriter
        check(current > first && !owner.current(id, first) && !owner.attest(id, first))
        check(!port.recordVerification(writer, id, first, false))
        val press = select(id, Trigger.CurrentRequested)
        check(old.reconcile(press) == null && verified.isEmpty() && checked == 1) {
            "retired coordinator settled the new generation"
        }
        check(!port.beginForeground(2) && port.transport.pending().single().attempt === issued)
        repeat(2) { check(fresh.reconcile(press) == EpisodeAccess.Ready) }
        check(checked == 2 && owner.confirms(id, current) && verified.single() === issued)
        check(port.beginForeground(2) && !port.recordVerification(writer, id, current, false))
    }

    private fun holdRetirement(reservation: Boolean) {
        val id = file(1)
        val prior = Attempt(Shell("home"), id, true, false, false)
        val retry = Attempt(Shell("home"), id, true, true, false)
        val book = InstallationReceipts<Any>(owner)
        val retirement = DiscardRetirement()
        check(owner.register(id, 1) && book.bind(id, prior.client, prior, Any(), 1, 0))
        val event = book.discards.single()
        check(book.discard(event, 1, 0, retirement) { retirement.acknowledge(event) { true } })
        val reserved = retry.takeIf { reservation }
        val observed = retry.takeUnless { reservation }
        check(!retirement.finish(book, reserved, observed, { 1L }) { error("premature removal") })
        check(owner.current(id, 1) && retirement.confirmed === event)
        check(retirement.finish(book, null, null, { 1L }) { check(it === event) })
        check(!owner.current(id, 1) && !retirement.pending)
    }

    @Test fun reservedRetryAloneProtectsTheClaim() = holdRetirement(true)

    @Test fun observedRetryAloneProtectsTheClaim() = holdRetirement(false)

    private fun replaceDispatchDuringCheck(point: String) = runBlocking {
        val id = file(1)
        val old = open(Shell("home"))
        old.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id, bad = point == "rejection")
        val generation = generations.getValue(id)
        val writer = port.installationWriter
        val original = select(id, Trigger.CurrentRequested)
        val prior = port.receipts
        val replace = { port.receipts = DispatchReceipts(temp.root.toPath()) }
        if (point == "inspection") inspecting = replace else beforeVerdict = replace
        check(old.reconcile(original) == null)
        inspecting = {}
        beforeVerdict = {}
        check(port.receipts !== prior && port.receipts.committed() == original.epoch - 1)
        check(port.request === original && port.client === original.client && port.installationWriter === writer)
        check(verified.isEmpty() && port.transport.pending().single().attempt === issued &&
            (files.single().storage.installed(generation) != null) == (point == "settlement")) {
            "retired press survived $point"
        }
        check(!owner.confirms(id, generation) && !port.beginForeground(1))
        val fresh = coordinator()
        check(fresh.reconcile(original) == null && verified.isEmpty())
        now = 5_000
        val result = fresh.reconcile(select(id, Trigger.CurrentRequested))
        check(verified.single() === issued && starts == listOf(id))
        if (point == "rejection") {
            check(result is NeedsDownload && !owner.current(id, generation))
            link.set(Link.Metered)
            now += 999
            fresh.reconcile(select(id, Trigger.Retry, mobile = true))
            now++
            fresh.reconcile(select(id, Trigger.Retry))
            fresh.reconcile(select(id, Trigger.Retry, mobile = true, tooOld = true))
            check(port.active == null)
            fresh.reconcile(select(id, Trigger.Retry, mobile = true))
            check(port.transport.active?.number == 2 && port.active?.once == true && starts == listOf(id, id))
        } else {
            check(result == EpisodeAccess.Ready && owner.confirms(id, generation) && port.beginForeground(1))
            check(checked == if (point == "inspection") 2 else 1)
        }
    }

    @Test fun dispatchReplacementDuringInspectionWithholdsMarker() = replaceDispatchDuringCheck("inspection")

    @Test fun dispatchReplacementAfterMarkerWithholdsSettlement() = replaceDispatchDuringCheck("settlement")

    @Test fun dispatchReplacementBeforeRejectionPreservesCharge() = replaceDispatchDuringCheck("rejection")

    @Test fun dispatchReplacementDuringRemovalScanCannotRetireOriginal() = runBlocking {
        val id = file(1)
        val old = open()
        old.reconcile(select(id, Trigger.CurrentRequested))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val generation = generations.getValue(id)
        val event = terminal(issued.transfer as Attempt, generation)
        check(temp.root.toPath().resolve(generation.toString()).toFile().deleteRecursively())
        val original = select(id, Trigger.Retry)
        scanning = { port.receipts = DispatchReceipts(temp.root.toPath()) }
        check(old.reconcile(original) == null)
        scanning = {}
        check(acknowledged.isEmpty() && port.discards.single() === event && owner.current(id, generation)) {
            "retired press survived disposal"
        }
        check(port.receipts.committed() == original.epoch && !port.beginForeground(1))
        val fresh = coordinator()
        check(fresh.reconcile(original) == null && acknowledged.isEmpty())
        fresh.reconcile(select(id, Trigger.Retry))
        check(acknowledged.single() === issued && !owner.current(id, generation) && starts == listOf(id))
    }

    @Test fun coldReopenDuringForegroundInspectionRejectsRestoredPress() = runBlocking {
        val id = file(2)
        completed.add("demo" to 1)
        val old = open()
        old.reconcile(select(id, Trigger.Finished))
        val issued = checkNotNull(port.transport.active)
        arrive(id)
        val generation = generations.getValue(id)
        val original = select(id, Trigger.ForegroundBetweenChapters)
        val writer = port.installationWriter
        val prior = port.receipts
        lateinit var fresh: DeliveryCoordinator
        inspecting = {
            fresh = open(original.client)
            port.request = original
        }
        check(old.reconcile(original) == null)
        inspecting = {}
        check(port.installationWriter !== writer && port.receipts !== prior && port.client === original.client)
        check(files.single().storage.installed(generation) == null && port.transport.pending().single().attempt === issued)
        check(fresh.reconcile(original) == null && verified.isEmpty() && checked == 1) {
            "retired press survived replay"
        }
        check(fresh.reconcile(select(id, Trigger.ForegroundBetweenChapters)) == EpisodeAccess.Ready)
        check(issued === verified.single() && checked == 2 && starts == listOf(id) && owner.confirms(id, generation))
    }
}
