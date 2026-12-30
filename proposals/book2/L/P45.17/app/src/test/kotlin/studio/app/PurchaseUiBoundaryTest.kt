package studio.app

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.pay.PurchaseCoordinator
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value
import studio.ui.hub.pay.BuyProgress
import studio.ui.hub.pay.BuyProgress.Action
import studio.ui.hub.pay.OfferSheet

/** Draft model boundaries only. No engine, app composition or production coordinator. */
class PurchaseUiBoundaryTest {
    @get:Rule val files = TemporaryFolder()
    private val title = TitleId("demo")
    private val pass = ProductId("alpha")
    private val coverage = mapOf(1 to emptySet(), 2 to setOf(pass))
    private val details = ProductDetails(pass, "Example", "  STORE\u00a0TEXT  ")
    private val store = FakeStore(listOf(details))
    private val paid = BuyState.Purchased(pass, "fixture", "checked", "sample")
    private val free = UnitId(title.value, "a", "v1", 1)
    private val next = free.copy(file = "b", chapter = 2)
    private val words = OfferSheet.Words("now", "later", "dates", "once", "single", "restore", "buy")
    private var presses = 0
    private var acknowledgements = 0
    private val sessions = RestorePurchases.Sessions()
    private var ownershipQueries = 0
    private var ownershipFailure: StoreFailure? = null
    private var clearCalls = 0
    private var deletions = 0

    private inner class Host(dir: Path) {
        private val progress = dir.resolve("completed")
        private val disk = EntitlementStore(dir.resolve("held"), mapOf(title to coverage)) { id, proof ->
            id == pass && proof == EntitlementSource.Purchase(paid.receipt, paid.signature)
        }
        private val channel = FakeDelivery(mapOf(free to 1L, next to 4L), setOf(free))
        private val verified = mutableSetOf(free)
        private val owner = DeliveryOwner(DeliveryOwner.Journal("demo", channel) { 1L })
        private val client = owner.openClient()
        private var epoch = 0L
        private val policy = AccessPolicy { error("No clock in own pace") }
        private val snapshot = TitleSnapshot(Handover.Next, Pace.Own, null)
        private var current: InProgress? = null
        private var refunds: RevokePolicy? = null
        private lateinit var session: RestorePurchases
        val sheet = OfferSheet(words, coverage, coverage.keys, emptyMap())
        private val binding = sessions.replace()
        private val bound = store.forSession(binding::current)
        private val countedStore = object : Store by bound {
            override suspend fun owned(): StoreResult<List<BuyState.Purchased>> {
                ownershipQueries++
                return ownershipFailure?.let(::Failure) ?: bound.owned()
            }

            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                acknowledgements++
                return bound.acknowledge(token)
            }
        }
        private val pending = dir.resolve("pending")
        private var clearUnconfirmed = false
        var beforeMarker = {}
        var afterMarker = {}
        private val opening = marker()
        private val payment = store.pendingAttempt(pass)
        // A surviving fake payment can block another press even if its marker write failed.
        val line = BuyProgress(pass, "waiting", opening ?: payment?.let { pass }) { it.name }.also {
            // A marker-free reopening can use verified local access without a store reply.
            if (it.row.action == Action.Offer) it.ownership(disk.read())
        }
        private val restored = line.row.takeIf { opening == pass && it.action == Action.None }
        lateinit var callback: suspend (BuyState) -> StoreResult<Entitlements>
            private set

        // Synthetic authority only. Revoke the exact pending payment on the same writer as the marker.
        fun cancelRestored(): Boolean {
            if (restored == null || !binding.current() || line.row !== restored || marker() != pass) return false
            if (payment == null || store.pendingAttempt(pass) !== payment) return false
            store.revoke(pass)
            try {
                writeMarker(pass, false)
            } catch (_: IOException) {
                return false
            }
            line.cancelPending(pass, restored)
            return true
        }

        fun pressPassRow(): OfferSheet.Offer? {
            if (!binding.current() || current != null) return null
            if (line.row.action !in setOf(Action.Offer, Action.Retry)) return null
            return sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, pass)
        }

        var queries = 0
        var fetches = 0

        fun history() = if (Files.exists(progress)) Files.readAllBytes(progress) else byteArrayOf()
        private fun completed() = history().map { title.value to it.toInt() }.toSet()

        fun row(unit: UnitId = next, playing: InProgress? = current): EpisodeAccess {
            val bytes = if (unit == free) 1L else 4L
            val raw = channel.state(unit).value
            val state = if (raw == DeliveryState.Installed && unit !in verified)
                DeliveryState.Downloading(bytes, bytes) else raw
            val delivery = AccessDelivery(unit, state, bytes, false, true, 0)
            val held = disk.read()
            val policyAfterRefund = refunds
            val answer = if (policyAfterRefund == null) policy.access(snapshot, unit, completed(), delivery, held)
            else policyAfterRefund.access(policy, snapshot, unit, completed(), delivery, held, playing)
            if (held.covers(title, unit.chapter)) {
                val chapter = ChapterDelivery(unit, listOf(RequiredFile(unit, bytes)), mapOf(unit to raw),
                    verified.toSet(), false, true, true, 0)
                check(answer == policy.access(snapshot, unit, completed(), chapter))
            }
            return answer
        }

        private fun writeMarker(product: ProductId, waiting: Boolean) {
            check(product == pass)
            clearUnconfirmed = !waiting
            if (!waiting) clearCalls++
            beforeMarker()
            if (waiting) Files.writeString(pending, product.value)
            else if (Files.deleteIfExists(pending)) deletions++
            afterMarker()
            clearUnconfirmed = false
        }

        private val coordinator = PurchaseCoordinator(
            countedStore, disk,
            verify = { it == paid },
            acknowledged = { it.token in store.acknowledgements },
            current = binding::current,
            pending = ::writeMarker,
            publish = line::ownership,
        )

        fun marker() = if (Files.exists(pending)) ProductId(Files.readString(pending)) else null
        fun waiting() = marker() != null

        suspend fun start() {
            check(owner.commit(client, checkNotNull(owner.prepare(client))))
            session = RestorePurchases.start(binding::current, {
                queries++
                coordinator.refresh()
            }) { reply -> if (reply is Value) check(reply.value.owned() == disk.read().owned()) }
            check(queries == 1)
            schedule()
        }

        suspend fun refresh() = session.restore().also { if (it is Value) schedule() }

        suspend fun refund() {
            store.revoke(pass)
            // This host omits the P45.10 removal plan. A separate complete query drives P45.11.
            check(refresh() == Failure(StoreFailure.Rejected))
            check(bound.owned() == Value(emptyList<BuyState.Purchased>()))
            val decision = RevokePolicy.decide(disk.read(), Value(emptySet()), current, Removal.Refunded, refunds)
            check(decision.removals == mapOf(pass to Removal.Refunded))
            for ((id, reason) in decision.removals) check(disk.remove(id, reason) == reason)
            refunds = decision
            check((refresh() as Value).value.owned().isEmpty())
            schedule()
        }

        // A service event drives scheduling. Rendering a row never requests a file.
        private suspend fun schedule() {
            if (!binding.current() || line.row.action == Action.None) return
            val key = FileKey(next.title, next.chapter, next.file, next.version)
            val status = if (next in verified) Status.Verified else Status.Missing
            val facts = Facts(Trigger.ForegroundBetweenChapters, title.value, 1, ++epoch,
                mapOf(2 to listOf(Asset(key, status))), completed(), Network.Unmetered)
            val request = owner.select(facts, disk.read()) ?: return
            check(request.file == key && row() == NeedsDownload(4) && line.row.action == Action.Delivery)
            val op = checkNotNull(owner.reserve(client, request))
            check(owner.start(client, op))
            fetches++
            check(row() == Downloading(0f))
            check(owner.advance(client, op, Event.Progress(4)))
            check(row() == Downloading(1f))
            check(owner.advance(client, op, Event.Verified))
            check(row() == Downloading(1f))
            check(owner.confirm(client, op, DeliveryOwner.Phase.Rescanned) && owner.consume(client, op))
            verified.add(next)
            check(row() == EpisodeAccess.Ready)
        }

        fun enter(unit: UnitId) {
            check(current == null && row(unit) == EpisodeAccess.Ready)
            current = InProgress(unit)
            check(sheet.pressPassRow(OfferSheet.Surface.Phone, 2, pass) == null && sheet.visible == null)
        }

        suspend fun finish() {
            val unit = checkNotNull(current).unit
            check(row(unit) == EpisodeAccess.Ready && sheet.visible == null)
            Files.write(progress, history() + unit.chapter.toByte())
            current = null
            if (unit == free) schedule()
        }

        suspend fun offer(): OfferSheet.Offer {
            check(current == null && row() == NeedsPass(pass) && line.row.action == Action.Offer)
            val request = checkNotNull(pressPassRow())
            check(request.price == null && !request.buyEnabled && line.pressBuy(sheet, request) == null)
            sheet.details(request, bound.details(listOf(request.product)))
            return checkNotNull(sheet.visible)
        }

        suspend fun buy(outcome: BuyState, onLaunch: () -> Unit = {}): StoreResult<Entitlements> {
            val shown = offer()
            check(shown.available == listOf(2) && shown.price == details.formattedPrice && shown.buyEnabled)
            val attempt = checkNotNull(line.pressBuy(sheet, shown))
            check(attempt === shown && sheet.visible == null && line.pressBuy(sheet, shown) == null)
            val handle = coordinator.begin(attempt.product) ?: return Failure(StoreFailure.Rejected)
            suspend fun deliver(state: BuyState): StoreResult<Entitlements> {
                val reply = coordinator.update(handle, state)
                if (!binding.current()) return Failure(StoreFailure.Rejected)
                // Deletion can throw after taking effect. An earlier ambiguous write can also survive cancellation.
                if (clearUnconfirmed || state == BuyState.Cancelled && waiting()) return reply
                // A failed ownership query is not a failed press or a cancellation.
                val event = if (state is BuyState.Purchased && reply is Failure && !waiting())
                    BuyState.Failed(reply.reason) else state
                line.update(attempt, event)
                if (reply is Value) schedule()
                return reply
            }
            callback = ::deliver
            store.outcomes += outcome
            presses++
            var result: StoreResult<Entitlements>? = null
            bound.buy(attempt.product).collect {
                result = deliver(it)
                if (it == BuyState.Launching) onLaunch()
            }
            return checkNotNull(result)
        }

        fun locked() {
            check(disk.read().owned().isEmpty() && row() == NeedsPass(pass))
            check(fetches == 0 && channel.active == null && channel.state(next).value == DeliveryState.NotInstalled(4))
            check(acknowledgements == 0 && store.acknowledgements.isEmpty())
        }
    }

    private suspend fun first() = Host(files.root.toPath()).apply {
        start()
        enter(free)
        finish()
        check(history().contentEquals(byteArrayOf(1)))
        locked()
    }

    private suspend fun purchased() = first().apply {
        check(buy(paid) is Value)
        check(presses == 1 && store.acknowledgements == setOf(paid.token))
        check(fetches == 1 && row() == EpisodeAccess.Ready && line.row.action == Action.Delivery)
        check(history().contentEquals(byteArrayOf(1)))
    }

    @Test fun paidRequiresInstallation() = runBlocking {
        val host = purchased()
        store.failure = StoreFailure.Unavailable
        check(host.refresh() == Failure(StoreFailure.Unavailable))
        host.enter(next)
        host.finish()
        check(host.history().contentEquals(byteArrayOf(1, 2)))
    }

    @Test fun pendingSettlesWhileClosed() = runBlocking {
        first().apply {
            check(buy(BuyState.Pending) is Value)
            check(waiting() && line.row == BuyProgress.Row(Action.None, "waiting"))
            locked()
        }
        store.settle(paid)
        val reopened = Host(files.root.toPath())
        reopened.start()
        check(!reopened.waiting() && presses == 1 && reopened.queries == 1 && reopened.fetches == 1)
        check(reopened.row() == EpisodeAccess.Ready && store.acknowledgements == setOf(paid.token))
    }

    @Test fun pendingRemainsQuietAcrossRecreationAndRepeatedQueries() = runBlocking {
        val original = first()
        check(original.buy(BuyState.Pending) is Value)
        store.failure = StoreFailure.Unavailable
        val reopened = Host(files.root.toPath())
        check(reopened.line.row == BuyProgress.Row(Action.None, "waiting"))
        check(reopened.pressPassRow() == null)
        reopened.start()
        check(original.callback(BuyState.Cancelled) == Failure(StoreFailure.Rejected))
        check(original.refresh() == Failure(StoreFailure.Rejected) && original.queries == 1)
        fun stillPending() {
            reopened.locked()
            check(reopened.waiting() && reopened.line.row == BuyProgress.Row(Action.None, "waiting"))
            check(reopened.pressPassRow() == null && reopened.sheet.visible == null)
            check(presses == 1 && reopened.history().contentEquals(byteArrayOf(1)))
        }
        stillPending()
        store.failure = null
        repeat(2) {
            check((reopened.refresh() as Value).value.owned().isEmpty())
            stillPending()
        }
        store.settle(paid)
        store.failure = StoreFailure.Unavailable
        check(reopened.refresh() == Failure(StoreFailure.Unavailable))
        stillPending()
        store.failure = null
        repeat(3) {
            check((reopened.refresh() as Value).value.purchased() == setOf(pass))
            check(!reopened.waiting() && reopened.line.row == BuyProgress.Row(Action.Delivery))
            check(reopened.fetches == 1 && reopened.row() == EpisodeAccess.Ready)
            check(presses == 1 && acknowledgements == 1 && store.acknowledgements == setOf(paid.token))
        }
        check(original.refresh() == Failure(StoreFailure.Rejected) && original.fetches == 0)
        check(original.line.row == BuyProgress.Row(Action.None, "waiting"))
        check(reopened.queries == 7 && reopened.history().contentEquals(byteArrayOf(1)))
        reopened.enter(next)
        reopened.finish()
        check(reopened.history().contentEquals(byteArrayOf(1, 2)))
    }

    @Test fun failedOwnershipQueryDoesNotEndPendingPress() = runBlocking {
        val host = first()
        ownershipFailure = StoreFailure.Unavailable
        check(host.buy(BuyState.Pending) == Failure(StoreFailure.Unavailable))
        val payment = checkNotNull(store.pendingAttempt(pass))
        check(host.waiting() && host.line.row == BuyProgress.Row(Action.None, "waiting"))
        check(host.pressPassRow() == null && presses == 1)
        host.locked()
        ownershipFailure = null
        check(store.settle(payment, paid))
        check(host.callback(paid) is Value)
        check(!host.waiting() && host.line.row == BuyProgress.Row(Action.Delivery))
        check(host.fetches == 1 && acknowledgements == 1 && host.row() == EpisodeAccess.Ready)
        check(host.callback(BuyState.Pending) == Failure(StoreFailure.Rejected))
        check(!host.waiting() && host.fetches == 1 && acknowledgements == 1)
    }

    @Test fun unconfirmedPurchaseCallbackStillAllowsExplicitCancellation() = runBlocking {
        val host = first()
        check(host.buy(BuyState.Pending) is Value)
        ownershipFailure = StoreFailure.Unavailable
        check(host.callback(paid) == Failure(StoreFailure.Unavailable))
        check(host.waiting() && host.line.row == BuyProgress.Row(Action.None, "waiting"))
        check(host.pressPassRow() == null && presses == 1)
        host.locked()
        store.revoke(pass)
        check(host.callback(BuyState.Cancelled) == Failure(StoreFailure.Unavailable))
        check(!host.waiting() && host.line.row == BuyProgress.Row(Action.Offer))
        check(host.offer().buyEnabled && presses == 1)
        host.locked()
    }

    @Test fun failedCancellationDoesNotReopenBuyBeforeTheClearSucceeds() = runBlocking {
        for (deleted in listOf(false, true)) {
            val dir = files.newFolder().toPath()
            val host = Host(dir)
            host.start()
            host.enter(free)
            host.finish()
            check(host.buy(BuyState.Pending) is Value)
            val quiet = host.line.row
            val queries = ownershipQueries
            val launches = presses
            store.revoke(pass)
            if (deleted) host.afterMarker = { throw IOException() } else host.beforeMarker = { throw IOException() }
            check(host.callback(BuyState.Cancelled) == Failure(StoreFailure.Error))
            check(host.waiting() == !deleted)
            check(host.line.row === quiet && host.pressPassRow() == null) { "Buy reopened after failed cancellation" }
            host.beforeMarker = {}
            host.afterMarker = {}
            for (late in listOf(BuyState.Pending, BuyState.Failed(StoreFailure.Error), paid)) {
                check(host.callback(late) == Failure(StoreFailure.Rejected))
                check(host.line.row === quiet && host.pressPassRow() == null)
            }
            check(ownershipQueries == queries && presses == launches)
            host.locked()
            ownershipFailure = StoreFailure.Unavailable
            check(host.callback(BuyState.Cancelled) == Failure(StoreFailure.Unavailable))
            check(!host.waiting() && host.line.row == BuyProgress.Row(Action.Offer))
            check(host.callback(BuyState.Cancelled) == Failure(StoreFailure.Rejected))
            check(ownershipQueries == queries + 1)
            val reopened = Host(dir)
            reopened.start()
            check(!reopened.waiting() && reopened.offer().buyEnabled && presses == launches)
            reopened.locked()
            ownershipFailure = null
        }
    }

    private suspend fun rejectLate(host: Host) {
        val queries = ownershipQueries
        val clears = clearCalls
        val marker = host.marker()
        val payment = store.pendingAttempt(pass)
        val quiet = host.line.row
        for (event in listOf(BuyState.Pending, BuyState.Cancelled, BuyState.Failed(StoreFailure.Error), paid)) {
            check(host.callback(event) == Failure(StoreFailure.Rejected))
            check(ownershipQueries == queries && clearCalls == clears && host.line.row === quiet)
            check(host.marker() == marker && store.pendingAttempt(pass) === payment)
        }
    }

    private enum class Cancellation { DuringClear, AfterFailure, Restored }

    private suspend fun cancelAndReplace(deleted: Boolean, cut: Cancellation) {
        val dir = files.root.toPath()
        val old = first()
        check(old.buy(BuyState.Pending) is Value)
        val firstPayment = checkNotNull(store.pendingAttempt(pass))
        val quiet = old.line.row
        ownershipFailure = StoreFailure.Unavailable
        val cancelling = if (cut == Cancellation.Restored) Host(dir).apply { start() } else old
        val openingRow = cancelling.line.row
        check(openingRow == quiet && cancelling.marker() == pass && store.pendingAttempt(pass) === firstPayment)
        val queries = ownershipQueries
        lateinit var fresh: Host
        val interrupt: () -> Unit = {
            check(store.pendingAttempt(pass) == null && cancelling.waiting() == !deleted)
            check(cancelling.line.row === openingRow)
            if (cut == Cancellation.DuringClear) fresh = Host(dir)
            throw IOException()
        }
        if (deleted) cancelling.afterMarker = interrupt else cancelling.beforeMarker = interrupt
        if (cut == Cancellation.Restored) {
            check(!cancelling.cancelRestored()) { "Interrupted restored cancellation reported success" }
            check(!cancelling.cancelRestored() && cancelling.pressPassRow() == null)
        } else {
            store.revoke(pass)
            val reason = if (cut == Cancellation.DuringClear) StoreFailure.Rejected else StoreFailure.Error
            check(old.callback(BuyState.Cancelled) == Failure(reason))
        }
        check(cancelling.line.row === openingRow && deletions == if (deleted) 1 else 0)
        if (cut != Cancellation.DuringClear) fresh = Host(dir)
        check(old.line.row === quiet && old.pressPassRow() == null && clearCalls == 1)
        check(ownershipQueries == queries && store.pendingAttempt(pass) == null && !store.settle(firstPayment, paid))
        val opening = fresh.line.row
        fun unchanged() {
            check(fresh.marker() == (if (deleted) null else pass) && fresh.line.row === opening)
            check(opening == if (deleted) BuyProgress.Row(Action.Offer) else quiet)
            check(!cancelling.cancelRestored() && !fresh.cancelRestored() && clearCalls == 1)
            check(store.pendingAttempt(pass) == null && presses == 1)
            check(fresh.history().contentEquals(byteArrayOf(1)) && fresh.sheet.visible == null)
            if (!deleted) check(fresh.pressPassRow() == null)
            fresh.locked()
        }
        unchanged()
        fresh.start()
        check(fresh.refresh() == Failure(StoreFailure.Unavailable))
        check(old.refresh() == Failure(StoreFailure.Rejected) && ownershipQueries == queries + 2)
        rejectLate(old)
        unchanged()
        ownershipFailure = null
        check((fresh.refresh() as Value).value.owned().isEmpty())
        unchanged()
        if (!deleted) return // No payment handle can identify the surviving marker.
        check(fresh.buy(BuyState.Pending) is Value)
        val nextPayment = checkNotNull(store.pendingAttempt(pass))
        check(nextPayment !== firstPayment && !store.settle(firstPayment, paid))
        rejectLate(old)
        check(!cancelling.cancelRestored() && store.pendingAttempt(pass) === nextPayment && clearCalls == 1)
        check(fresh.marker() == pass && fresh.line.row == quiet && fresh.pressPassRow() == null)
        check(store.settle(nextPayment, paid))
        repeat(2) { check(fresh.refresh() is Value) }
        check(!fresh.waiting() && fresh.row() == EpisodeAccess.Ready && fresh.fetches == 1)
        check(presses == 2 && acknowledgements == 1 && store.acknowledgements == setOf(paid.token))
        check(clearCalls == 3 && deletions == 2 && fresh.history().contentEquals(byteArrayOf(1)))
    }

    @Test fun replaceDuringCancellationBeforeDelete() = runBlocking {
        cancelAndReplace(deleted = false, Cancellation.DuringClear)
    }

    @Test fun replaceDuringCancellationAfterDelete() = runBlocking {
        cancelAndReplace(deleted = true, Cancellation.DuringClear)
    }

    @Test fun replaceAfterCancellationFailedBeforeDelete() = runBlocking {
        cancelAndReplace(deleted = false, Cancellation.AfterFailure)
    }

    @Test fun replaceAfterCancellationFailedAfterDelete() = runBlocking {
        cancelAndReplace(deleted = true, Cancellation.AfterFailure)
    }

    @Test fun restoredCancellationInterruptedBeforeDelete() = runBlocking {
        cancelAndReplace(deleted = false, Cancellation.Restored)
    }

    @Test fun restoredCancellationInterruptedAfterDelete() = runBlocking {
        cancelAndReplace(deleted = true, Cancellation.Restored)
    }

    @Test fun livePendingWithoutMarkerBlocksAnotherPress() = runBlocking {
        val old = first()
        old.beforeMarker = { throw IOException() }
        check(old.buy(BuyState.Pending) == Failure(StoreFailure.Error))
        val payment = checkNotNull(store.pendingAttempt(pass))
        ownershipFailure = StoreFailure.Unavailable
        val fresh = Host(files.root.toPath())
        check(!fresh.waiting() && fresh.pressPassRow() == null) { "Missing marker exposed a second purchase" }
        fresh.start()
        rejectLate(old)
        ownershipFailure = null
        check((fresh.refresh() as Value).value.owned().isEmpty())
        check(!fresh.waiting() && !fresh.cancelRestored() && fresh.line.row == BuyProgress.Row(Action.None, "waiting"))
        fresh.locked()
        check(store.pendingAttempt(pass) === payment && store.settle(payment, paid))
        repeat(2) { check(fresh.refresh() is Value) }
        check(fresh.row() == EpisodeAccess.Ready && fresh.fetches == 1 && presses == 1 && acknowledgements == 1)
    }

    private suspend fun settledAndReplace(deleted: Boolean) {
        val dir = files.root.toPath()
        val old = first()
        check(old.buy(BuyState.Pending) is Value)
        val quiet = old.line.row
        check(store.settle(checkNotNull(store.pendingAttempt(pass)), paid))
        if (deleted) old.afterMarker = { throw IOException() } else old.beforeMarker = { throw IOException() }
        check(old.callback(paid) == Failure(StoreFailure.Error))
        val held = dir.resolve("held")
        fun key() = checkNotNull(Files.readAttributes(held, BasicFileAttributes::class.java).fileKey())
        val committed = key()
        val proof = Files.readAllBytes(held)
        fun unchanged() {
            check(key() == committed && Files.readAllBytes(held).contentEquals(proof))
            check(old.line.row === quiet && old.fetches == 0 && presses == 1)
            check(store.pendingAttempt(pass) == null && acknowledgements == 1)
            check(store.acknowledgements == setOf(paid.token))
        }
        check(old.marker() == (if (deleted) null else pass) && clearCalls == 1)
        check(old.row() == NeedsDownload(4))
        rejectLate(old) // Retired by settlement even before replacing the session.
        unchanged()
        ownershipFailure = StoreFailure.Unavailable
        val fresh = Host(dir)
        check(fresh.line.row == if (deleted) BuyProgress.Row(Action.Delivery) else quiet) {
            "Reopening ignored the verified grant or the actual pending marker"
        }
        check(fresh.pressPassRow() == null && !fresh.cancelRestored())
        fresh.start()
        check(fresh.refresh() == Failure(StoreFailure.Unavailable) && old.refresh() == Failure(StoreFailure.Rejected))
        rejectLate(old)
        unchanged()
        check(fresh.fetches == if (deleted) 1 else 0)
        check(fresh.waiting() == !deleted && clearCalls == 1)
        ownershipFailure = null
        repeat(2) {
            check((fresh.refresh() as Value).value.purchased() == setOf(pass))
            check(!fresh.waiting() && fresh.line.row == BuyProgress.Row(Action.Delivery) && fresh.fetches == 1)
            check(fresh.row() == EpisodeAccess.Ready && fresh.history().contentEquals(byteArrayOf(1)))
            unchanged()
        }
        check(clearCalls == 3 && deletions == 1)
    }

    @Test fun reopenAfterAcknowledgementBeforeDelete() = runBlocking { settledAndReplace(deleted = false) }

    @Test fun reopenAfterAcknowledgementAfterDelete() = runBlocking { settledAndReplace(deleted = true) }

    @Test fun ambiguousPendingWriteStaysQuietThroughCancellationAndRestart() = runBlocking {
        val host = first()
        host.afterMarker = { throw IOException() }
        check(host.buy(BuyState.Pending) == Failure(StoreFailure.Error))
        val payment = checkNotNull(store.pendingAttempt(pass))
        val quiet = host.line.row
        check(host.waiting() && quiet == BuyProgress.Row(Action.None, "waiting"))
        host.afterMarker = {}
        check(host.callback(BuyState.Cancelled) is Value)
        check(host.waiting() && host.line.row === quiet && host.pressPassRow() == null)
        host.locked()
        val reopened = Host(files.root.toPath())
        reopened.start()
        check(reopened.waiting() && reopened.line.row == quiet && reopened.pressPassRow() == null)
        reopened.locked()
        check(store.settle(payment, paid))
        repeat(2) { check(reopened.refresh() is Value) }
        check(!reopened.waiting() && reopened.row() == EpisodeAccess.Ready && reopened.fetches == 1)
        check(presses == 1 && acknowledgements == 1 && store.acknowledgements == setOf(paid.token))
    }

    @Test fun cancelledAttemptCannotAffectAnotherPress() = runBlocking {
        val host = first()
        check(host.buy(BuyState.Pending) is Value)
        val old = host.callback
        val oldPayment = checkNotNull(store.pendingAttempt(pass))
        store.revoke(pass)
        check(old(BuyState.Cancelled) is Value)
        check(!host.waiting() && host.line.row == BuyProgress.Row(Action.Offer))
        check(host.buy(BuyState.Pending) is Value)
        val payment = checkNotNull(store.pendingAttempt(pass))
        val before = ownershipQueries
        check(old(BuyState.Cancelled) == Failure(StoreFailure.Rejected))
        check(old(BuyState.Pending) == Failure(StoreFailure.Rejected))
        check(!store.settle(oldPayment, paid) && ownershipQueries == before)
        check(host.waiting() && host.line.row == BuyProgress.Row(Action.None, "waiting"))
        check(host.pressPassRow() == null && presses == 2)
        host.locked()
        check(store.settle(payment, paid))
        check(host.callback(paid) is Value)
        check(!host.waiting() && host.fetches == 1 && acknowledgements == 1)
    }

    @Test fun pendingWithInvalidSettlementNeverOpens() = runBlocking {
        check(first().buy(BuyState.Pending) is Value)
        store.settle(paid.copy(signature = "invalid"))
        val reopened = Host(files.root.toPath())
        reopened.start()
        repeat(2) {
            check(reopened.refresh() == Failure(StoreFailure.Rejected))
            reopened.locked()
            check(reopened.waiting() && reopened.line.row == BuyProgress.Row(Action.None, "waiting"))
            check(reopened.pressPassRow() == null && presses == 1)
        }
    }

    @Test fun restoredCancellationSurvivesOfflineRecreation() = runBlocking {
        check(first().buy(BuyState.Pending) is Value)
        ownershipFailure = StoreFailure.Unavailable
        val restored = Host(files.root.toPath())
        restored.start()
        check(restored.waiting() && restored.pressPassRow() == null)
        val before = ownershipQueries
        check(restored.cancelRestored() && !restored.cancelRestored())
        check(ownershipQueries == before && store.pendingAttempt(pass) == null)
        check(!restored.waiting() && restored.line.row == BuyProgress.Row(Action.Offer))
        val reopened = Host(files.root.toPath())
        reopened.start()
        check(!reopened.waiting() && reopened.offer().buyEnabled && presses == 1)
        check(reopened.history().contentEquals(byteArrayOf(1)))
        reopened.locked()
    }

    @Test fun replacingHostDuringLaunchLeavesTheScriptUntouched() = runBlocking {
        val old = first()
        lateinit var returned: Host
        check(old.buy(paid) { returned = Host(files.root.toPath()) } == Failure(StoreFailure.Rejected))
        check(store.outcomes.single() == paid && store.owned() == Value(emptyList<BuyState.Purchased>()))
        check(old.pressPassRow() == null && old.callback(BuyState.Cancelled) == Failure(StoreFailure.Rejected))
        returned.start()
        returned.locked()
        check(!returned.waiting() && returned.offer().buyEnabled && presses == 1)
    }

    @Test fun delayedRestoredCancellationCannotCrossReplacementOrASecondPress() = runBlocking {
        check(first().buy(BuyState.Pending) is Value)
        val previous = Host(files.root.toPath())
        previous.start()
        val late = previous::cancelRestored
        val current = Host(files.root.toPath())
        current.start()
        check(previous.line.row == current.line.row && previous.line.row !== current.line.row)
        check(!late() && current.waiting() && current.pressPassRow() == null)
        val cancel = current::cancelRestored
        check(cancel())
        check(current.buy(BuyState.Pending) is Value)
        val second = checkNotNull(store.pendingAttempt(pass))
        val before = ownershipQueries
        check(!late() && !cancel() && ownershipQueries == before)
        check(current.waiting() && current.line.row == BuyProgress.Row(Action.None, "waiting"))
        current.locked()
        check(store.settle(second, paid))
        check(current.refresh() is Value && current.row() == EpisodeAccess.Ready)
        check(!current.waiting() && presses == 2 && current.fetches == 1 && acknowledgements == 1)
    }

    @Test fun settlementBeforeRefreshInvalidatesRestoredCancellation() = runBlocking {
        check(first().buy(BuyState.Pending) is Value)
        val restored = Host(files.root.toPath())
        restored.start()
        val cancel = restored::cancelRestored
        store.settle(paid)
        check(!cancel() && restored.waiting() && restored.pressPassRow() == null)
        restored.locked()
        check(restored.refresh() is Value && !cancel() && !restored.waiting())
        check(restored.line.row == BuyProgress.Row(Action.Delivery) && restored.row() == EpisodeAccess.Ready)
        check(presses == 1 && restored.fetches == 1 && acknowledgements == 1)
    }

    @Test fun cancelledReturnsToOffer() = runBlocking {
        val host = first()
        host.buy(BuyState.Cancelled)
        host.locked()
        check(host.line.row == BuyProgress.Row(Action.Offer) && host.offer().buyEnabled && presses == 1)
    }

    @Test fun unavailableNeverShowsPrice() = runBlocking {
        store.failure = StoreFailure.Unavailable
        val host = first()
        val offer = host.offer()
        check(!offer.buyEnabled && offer.price == null && host.line.pressBuy(host.sheet, offer) == null)
        check(presses == 0)
        host.locked()
    }

    @Test fun refundPreservesCompletedHistory() = runBlocking {
        val host = purchased()
        host.enter(next)
        host.finish()
        val completed = host.history()
        host.refund()
        check(completed.contentEquals(byteArrayOf(1, 2)) && host.history().contentEquals(completed))
        check(host.row() == NeedsPass(pass) && host.sheet.visible == null)
    }

    @Test fun refundPreservesOnlyTheActiveEntry() = runBlocking {
        val host = purchased()
        host.enter(next)
        host.refund()
        check(host.row() == EpisodeAccess.Ready && host.row(playing = InProgress(next)) == NeedsPass(pass))
        check(host.refresh() is Value && host.sheet.visible == null)
        host.finish()
        check(host.history().contentEquals(byteArrayOf(1, 2)) && host.row() == NeedsPass(pass))
    }

    @Test fun secondInstallRestoresOnlyOwnership() = runBlocking {
        purchased()
        val second = Host(files.newFolder().toPath())
        second.start()
        check(second.line.row.action == Action.Delivery && second.queries == 1 && second.history().isEmpty())
        check(second.row() == EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete))
        check(second.fetches == 0 && presses == 1)
        second.enter(free)
        second.finish()
        check(second.fetches == 1 && second.row() == EpisodeAccess.Ready && presses == 1)
    }

    @Test fun invalidProofOpensNothingEvenAfterRestart() = runBlocking {
        val host = first()
        check(host.buy(paid.copy(signature = "invalid")) == Failure(StoreFailure.Rejected))
        host.locked()
        check(host.line.row.action == Action.Retry)
        val reopened = Host(files.root.toPath())
        reopened.start()
        reopened.locked()
        check(presses == 1 && reopened.history().contentEquals(byteArrayOf(1)))
    }
}
