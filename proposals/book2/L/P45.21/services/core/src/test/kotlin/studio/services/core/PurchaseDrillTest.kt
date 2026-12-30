package studio.services.core

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import kotlin.random.Random
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.pay.PurchaseCoordinator
import studio.services.core.fake.FakeStore
import studio.services.core.outbound.Outbound
import studio.services.core.outbound.OutboundKind
import studio.services.core.outbound.OutboundPay
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value
import studio.ui.hub.pay.BuyProgress
import studio.ui.hub.pay.OfferSheet

class PurchaseDrillTest {
    @get:Rule val files = TemporaryFolder()
    private enum class Call { Details, Buy, Query, AckA, AckB }
    private enum class Cut { Details, Launch, Paid, Query, Verify, Plan, Commit, Status, AckA, AckB, Clear, Publish, Error }
    private class Stop : RuntimeException()

    private val receipts = listOf("a", "b", "kept", "removed").map {
        Purchased(ProductId(it), "proof-$it", "checked-$it", "token-$it")
    }
    private val catalogue = mapOf(TitleId("demo") to receipts.mapIndexed { i, row -> i + 2 to setOf(row.product) }.toMap())
    private val proofs = receipts.associate { it.product to Purchase(it.receipt, it.signature) }

    // Reject even a bad proof which the normal reader would silently filter.
    private fun saved(file: Path) = EntitlementStore(file, catalogue) { id, proof ->
        check(proof == proofs[id])
        true
    }.read().owned()

    private fun key(file: Path) = checkNotNull(Files.readAttributes(file, BasicFileAttributes::class.java).fileKey())

    private enum class AckCut { None, BeforeAcceptance, LostReply, BeforeMarkerClear, AfterMarkerClear }

    @Test fun offerReplacedBeforeDeferredLaunch() = runBlocking { replaceOffer(AckCut.None) }

    @Test fun interruptedAfterReplacementSettles() = runBlocking {
        replaceOffer(AckCut.BeforeAcceptance)
        replaceOffer(AckCut.LostReply)
        replaceOffer(AckCut.BeforeMarkerClear)
        replaceOffer(AckCut.AfterMarkerClear)
    }

    private suspend fun replaceOffer(cut: AckCut) {
        val paid = receipts.first()
        val id = paid.product
        val file = files.root.toPath().resolve("replacement-$cut")
        val fake = FakeStore(listOf(ProductDetails(id, "Example", "STORE")))
        fake.outcomes += BuyState.Pending
        val sessions = RestorePurchases.Sessions()
        val session = sessions.replace()
        val bound = fake.forSession(session::current)
        val sheet = OfferSheet(
            OfferSheet.Words("now", "later", "dates", "once", "pass", "restore", "buy"),
            catalogue.getValue(TitleId("demo")), setOf(2), emptyMap(),
        )
        val line = BuyProgress(id, "waiting") { it.name }
        var marker: ProductId? = null
        var writes = 0
        var clears = 0
        var deletions = 0
        val launches = mutableListOf<OfferSheet.Offer>()
        lateinit var launched: PurchaseCoordinator.Attempt
        var queries = 0
        var acks = 0
        var accepted = 0
        lateinit var grant: Any
        lateinit var bytes: ByteArray
        fun disk() = EntitlementStore(file, catalogue) { product, proof -> proof == proofs[product] }
        fun checkGrant() {
            check(saved(file) == setOf(id) && key(file) == grant && Files.readAllBytes(file).contentEquals(bytes))
        }
        val published = mutableListOf<Set<ProductId>>()
        fun host(current: () -> Boolean, progress: BuyProgress): PurchaseCoordinator {
            val store = fake.forSession(current)
            val observed = object : Store by store {
                override suspend fun owned(): StoreResult<List<Purchased>> {
                    queries++
                    return store.owned()
                }

                override suspend fun acknowledge(token: String): StoreResult<Unit> {
                    check(token == paid.token && saved(file) == setOf(id))
                    check(token !in fake.acknowledgements) { "Repeated accepted acknowledgement" }
                    check(marker == id && writes == 1 && clears == 0)
                    if (acks == 0) {
                        grant = key(file)
                        bytes = Files.readAllBytes(file)
                    } else checkGrant()
                    acks++
                    if (acks == 1 && cut == AckCut.BeforeAcceptance) throw Stop()
                    val result = store.acknowledge(token)
                    if (result is Value) accepted++
                    if (acks == 1 && cut == AckCut.LostReply) {
                        check(result is Value)
                        throw Stop()
                    }
                    return result
                }
            }
            return PurchaseCoordinator(
                observed, disk(),
                verify = { it == paid }, acknowledged = { it.token in fake.acknowledgements },
                current = current,
                pending = { product, waiting ->
                    check(product == id)
                    if (waiting) {
                        writes++
                        marker = product
                    } else {
                        check(paid.token in fake.acknowledgements)
                        clears++
                        if (cut == AckCut.BeforeMarkerClear && progress === line) throw Stop()
                        if (marker != null) deletions++
                        marker = null
                        if (cut == AckCut.AfterMarkerClear && progress === line) throw Stop()
                    }
                },
                publish = {
                    published += it.purchased()
                    progress.ownership(it)
                },
            )
        }
        val coordinator = host(session::current, line)
        val pay = OutboundPay()
        val gate = object : Outbound {
            var admitted = 0
            lateinit var replace: () -> Unit
            lateinit var replay: () -> Unit
            override fun count(kind: OutboundKind) = if (kind == OutboundKind.Purchase) admitted else 0
            override fun <T> send(kind: OutboundKind, block: () -> T): T? {
                check(kind == OutboundKind.Purchase && pay.consumeBuyPress())
                admitted++
                if (admitted == 1) {
                    replay = { check((block() as? Boolean) == false) { "Retired launch accepted" } }
                    replace()
                    replay() // Inside send, only the new binding invalidates the first press.
                    return null
                }
                replay()
                return block()
            }
        }
        fun open() = runBlocking {
            val request = checkNotNull(sheet.pressPassRow(OfferSheet.Surface.TitlePage, 2, id))
            sheet.details(request, bound.details(listOf(id)))
            checkNotNull(sheet.visible).also { check(it.buyEnabled) }
        }
        fun bind(offer: OfferSheet.Offer) = pay.bind(
            gate, offer, { it.product }, { line.pressBuy(sheet, offer) }, session::current,
        ) begin@{ product ->
            val attempt = coordinator.begin(product) ?: return@begin null
            fun launch(productId: ProductId) = runBlocking {
                check(productId == id)
                launched = attempt
                launches += offer
                bound.buy(productId).collect {
                    check(coordinator.update(attempt, it) is Value)
                    line.update(offer, it)
                }
            }
            ::launch
        }
        val first = open()
        val stale = bind(first)
        lateinit var replacement: OfferSheet.Offer
        lateinit var fresh: suspend () -> Boolean
        gate.replace = {
            // Nothing reached billing. Withdraw just this offer and bind an identical-looking one.
            line.update(first, BuyState.Failed(StoreFailure.Rejected))
            check(line.row.action == BuyProgress.Action.Retry)
            replacement = open()
            check(replacement !== first && replacement.product == first.product && replacement.price == first.price)
            fresh = bind(replacement)
        }
        check(!stale() && !stale() && !pay.consumeBuyPress())
        gate.replay()
        check(sheet.visible === replacement && gate.admitted == 1 && launches.isEmpty())
        check(queries == 0 && writes == 0 && clears == 0 && fake.outcomes.single() == BuyState.Pending)
        check(fresh() && !fresh() && sheet.visible == null)
        val payment = checkNotNull(fake.pendingAttempt(id))
        val quiet = line.row
        check(quiet == BuyProgress.Row(BuyProgress.Action.None, "waiting") && queries == 2)
        fun stillWaiting() {
            gate.replay()
            check(line.row === quiet && marker == id && writes == 1 && clears == 0 && sheet.visible == null)
            check(launches.single() === replacement && gate.admitted == 2 && !pay.consumeBuyPress())
            check(saved(file).isEmpty() && acks == 0 && fake.acknowledgements.isEmpty())
        }
        stillWaiting()
        for (failure in StoreFailure.entries) {
            fake.failure = failure
            check(coordinator.refresh() == Failure(failure))
            stillWaiting()
        }
        fake.failure = null
        check((coordinator.refresh() as Value).value.owned().isEmpty())
        stillWaiting()
        check(fake.settle(payment, paid) && fake.owned() == Value(listOf(paid)))
        check(fake.pendingAttempt(id) == null && fake.acknowledgements.isEmpty() && saved(file).isEmpty())
        val interrupted = cut != AckCut.None
        val clearing = cut == AckCut.BeforeMarkerClear || cut == AckCut.AfterMarkerClear
        val cleared = cut == AckCut.AfterMarkerClear
        val attempts = if (clearing) 1 else 0
        val active: PurchaseCoordinator
        val progress: BuyProgress
        if (interrupted) {
            try {
                coordinator.refresh()
                error("No interruption at $cut")
            } catch (_: Stop) {
                check(acks == 1 && saved(file) == setOf(id))
                check(fake.acknowledgements == if (cut == AckCut.BeforeAcceptance) emptySet() else setOf(paid.token))
            }
            fun unchanged() {
                checkGrant()
                check(marker == (if (cleared) null else id) && deletions == if (cleared) 1 else 0)
                check(writes == 1 && clears == attempts && acks == 1 && line.row === quiet)
                check(published == List(3) { emptySet<ProductId>() } && launches.single() === replacement)
            }
            unchanged()
            fake.failure = StoreFailure.Unavailable
            if (clearing) {
                // Probe the settled handle while its session is still current.
                val before = queries
                for (event in listOf(BuyState.Pending, BuyState.Cancelled, paid)) {
                    check(coordinator.update(launched, event) == Failure(StoreFailure.Rejected)) {
                        "Settled press accepted a late callback"
                    }
                }
                check(queries == before)
                unchanged()
            }
            val next = sessions.replace()
            progress = BuyProgress(id, "waiting", marker) { it.name }
            if (progress.row.action == BuyProgress.Action.Offer) progress.ownership(disk().read())
            val opening = progress.row
            check(opening == if (cleared) BuyProgress.Row(BuyProgress.Action.Delivery) else quiet) {
                "Reopened row ignored the retained marker or verified grant"
            }
            active = host(next::current, progress)
            gate.replay()
            check(!stale() && !fresh() && coordinator.refresh() == Failure(StoreFailure.Rejected))
            check(active.refresh() == Failure(StoreFailure.Unavailable))
            check(progress.row === opening)
            unchanged()
            fake.failure = null
        } else {
            active = coordinator
            progress = line
        }
        repeat(2) { round ->
            check((active.refresh() as Value).value.purchased() == setOf(id))
            gate.replay()
            checkGrant()
            check(marker == null && writes == 1 && clears == attempts + round + 1 && deletions == 1)
            check(progress.row.action == BuyProgress.Action.Delivery && sheet.visible == null)
            check(accepted == 1 && fake.acknowledgements == setOf(paid.token))
            if (interrupted) check(line.row === quiet)
        }
        check(acks == if (cut == AckCut.BeforeAcceptance) 2 else 1)
        check(published.takeLast(2) == listOf(setOf(id), setOf(id)) && published.size == 5)
        check(launches.single() === replacement && gate.admitted == 2 && !pay.consumeBuyPress())
        check(queries == StoreFailure.entries.size + if (interrupted) 7 else 5)
    }

    private inner class Case(val seed: Int, val call: Call, val reason: StoreFailure, val cut: Cut) {
        private val fake = FakeStore(receipts.map { ProductDetails(it.product, "Example", "STORE") })
        private val file = files.root.toPath().resolve("held-$seed")
        private val a = receipts[0]
        private val b = receipts[1]
        private val deferred = seed and 4 != 0
        private val old = receipts.drop(2).filterIndexed { i, _ -> seed and (1 shl i) != 0 }
        private val expected = (listOf(a, b) + old.filter { it == receipts[2] }).map { it.product }.toSet()
        private var charged = false
        private var failed = false
        private var stopped = false
        private var published: Set<ProductId>? = null
        private var committed: Any? = null
        private val acknowledged = mutableSetOf<String>()

        private fun disk() = EntitlementStore(file, catalogue) { id, proof -> proof == proofs[id] }

        private fun audit(): Set<ProductId> {
            val saved = saved(file)
            if (committed != null || saved == expected) {
                check(saved == expected && charged)
                val key = key(file)
                if (committed == null) committed = key
                check(committed == key) { "Second durable replacement for the same purchases" }
            } else {
                check(saved == old.map { it.product }.toSet())
            }
            return saved
        }

        private fun stop(at: Cut) {
            if (!stopped && at == cut) {
                stopped = true
                throw Stop()
            }
        }

        private fun inject(at: Call) {
            fake.failure = if (!failed && call == at) reason else null
        }

        private fun <T> observe(result: StoreResult<T>, at: Cut): StoreResult<T> {
            if (fake.failure != null) {
                check(result == Failure(reason))
                failed = true
                fake.failure = null
                stop(Cut.Error)
            } else {
                check(result is Value)
                stop(at)
            }
            return result
        }

        private val observed = object : Store by fake {
            override suspend fun owned(): StoreResult<List<Purchased>> {
                inject(Call.Query)
                return observe(fake.owned(), Cut.Query)
            }

            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                val row = receipts.single { it.token == token }
                check(row.product in audit() && token !in fake.acknowledgements)
                check(row == a || row == b)
                inject(if (row == a) Call.AckA else Call.AckB)
                val result = fake.acknowledge(token)
                if (result is Value) check(acknowledged.add(token))
                return observe(result, if (row == a) Cut.AckA else Cut.AckB)
            }
        }

        private fun host(store: Store = observed) = PurchaseCoordinator(
            store, disk(),
            verify = { (it in receipts).also { stop(Cut.Verify) } },
            acknowledged = {
                stop(Cut.Status)
                it.token in fake.acknowledgements
            },
            current = { true },
            pending = { _, waiting ->
                check(!waiting)
                stop(Cut.Clear)
            },
            publish = {
                check(it.owned() == expected && audit() == expected)
                check(acknowledged == setOf(a.token, b.token))
                published = it.owned()
                stop(Cut.Publish)
            },
            plan = { before, ids ->
                check(ids == expected)
                val missing = before.purchased() - ids
                check(missing.all { it == receipts[3].product })
                stop(Cut.Plan)
                PurchaseCoordinator.RemovalPlan(missing.associateWith { Removal.Refunded }) {
                    check(audit() == expected)
                    stop(Cut.Commit)
                }
            },
        )

        private suspend fun attempt(coordinator: PurchaseCoordinator): StoreResult<Entitlements> {
            if (charged) return coordinator.refresh()
            inject(Call.Details)
            val details = observe(fake.details(listOf(a.product)), Cut.Details)
            if (details is Failure) return details
            inject(Call.Buy)
            val result = fake.buy(a.product).onEach { if (it == BuyState.Launching) stop(Cut.Launch) }.last()
            if (result is BuyState.Failed) return observe(Failure(result.reason), Cut.Paid)
            check(result == a && fake.failure == null)
            charged = true
            if (deferred) fake.settle(b)
            stop(Cut.Paid)
            return coordinator.update(a.product, a)
        }

        suspend fun run(): Int {
            check(disk().reconcile(proofs.filterKeys { id -> old.any { it.product == id } }, emptyMap()))
            for (row in old) {
                fake.outcomes += row
                check(fake.buy(row.product).last() == row)
                check(row.product in audit() && fake.acknowledge(row.token) is Value)
                if (row == receipts[3]) fake.revoke(row.product)
            }
            val other = if (deferred) BuyState.Pending else b
            fake.outcomes += other
            check(fake.buy(b.product).last() == other)
            fake.outcomes += a
            var coordinator = host()
            var rounds = 0
            repeat(3) { // At most one targeted failure, one interrupted attempt and one success.
                if (stopped) rounds++
                try {
                    val result = attempt(coordinator)
                    val saved = audit()
                    if (result is Failure) {
                        check(failed && result.reason == reason && published == null)
                    } else {
                        check(failed && stopped && result is Value)
                        val owned = (fake.owned() as Value).value.map { it.product }.toSet()
                        check(saved == owned && published == owned && result.value.owned() == owned)
                        check(coordinator.refresh() is Value && audit() == owned)
                        return rounds
                    }
                } catch (_: Stop) {
                    val prior = audit()
                    published = null
                    fake.failure = StoreFailure.Unavailable
                    val offline = host(fake)
                    repeat(Random(seed).nextInt(4)) {
                        rounds++
                        check(offline.refresh() == Failure(StoreFailure.Unavailable))
                        check(audit() == prior && published == null)
                    }
                    fake.failure = null
                    coordinator = host()
                }
            }
            error("Did not settle")
        }
    }

    @Test fun failuresAndInterruptions() = runBlocking {
        var count = 0
        var longest = 0
        var slowest = 0
        for (call in Call.entries) for (reason in StoreFailure.entries) for (cut in Cut.entries) repeat(8) {
            val seed = 45210000 + count++
            val rounds = try {
                Case(seed, call, reason, cut).run()
            } catch (failure: Throwable) {
                throw AssertionError("seed=$seed call=$call reason=$reason cut=$cut", failure)
            }
            if (rounds > longest) {
                longest = rounds
                slowest = seed
            }
        }
        check(count >= 3000)
        println("cases=$count violations=0 longestRounds=$longest seed=$slowest")
    }

    @Test fun revokedWhilePartlyAcknowledged() = runBlocking {
        val (a, b) = receipts
        val losses = listOf(setOf(a.product), setOf(b.product), setOf(a.product, b.product))
        var count = 0
        for (lost in losses) for (failure in listOf(null) + StoreFailure.entries) {
            try {
                recoverRefund(files.newFile("refund-${count++}").toPath(), lost, failure)
            } catch (cause: Throwable) {
                throw AssertionError("lost=$lost secondAckFailure=$failure", cause)
            }
        }
        println("partialAckRefunds=$count violations=0")
    }

    private suspend fun recoverRefund(file: Path, lost: Set<ProductId>, failure: StoreFailure?) {
        val (a, b) = receipts
        val both = setOf(a.product, b.product)
        val kept = both - lost
        val fake = FakeStore(receipts.map { ProductDetails(it.product, "Example", "STORE") })
        for (row in listOf(a, b)) {
            fake.outcomes += row
            check(fake.buy(row.product).last() == row)
        }
        val calls = mutableListOf<String>()
        val commits = mutableListOf<Set<ProductId>>()
        val published = mutableListOf<Set<ProductId>>()
        val observed = object : Store by fake {
            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                check(receipts.single { it.token == token }.product in saved(file))
                calls += token
                if (calls.size == 2) fake.failure = failure
                val result = fake.acknowledge(token)
                // Lose the first success before the host sees it, or let it see the second failure.
                if (calls.size == 1 && failure == null) {
                    check(result is Value)
                    throw Stop()
                }
                return result
            }
        }
        fun host() = PurchaseCoordinator(
            observed, EntitlementStore(file, catalogue) { id, proof -> proof == proofs[id] },
            verify = { it == a || it == b },
            acknowledged = { it.token in fake.acknowledgements },
            current = { true },
            pending = { _, waiting -> check(!waiting) },
            publish = { published += it.owned() },
            plan = { before, ids ->
                val decision = RevokePolicy.decide(before, Value(ids), null, Removal.Refunded)
                PurchaseCoordinator.RemovalPlan(decision.removals) {
                    check(saved(file) == ids)
                    commits += decision.removals.keys
                    if (decision.removals.isNotEmpty()) throw Stop()
                }
            },
        )
        try {
            val result = host().refresh()
            check(failure != null && result == Failure(failure))
        } catch (_: Stop) {
            check(failure == null)
        }
        val attempted = if (failure == null) listOf(a.token) else listOf(a.token, b.token)
        check(calls == attempted && fake.acknowledgements == setOf(a.token))
        check(saved(file) == both && published.isEmpty() && commits == listOf(emptySet<ProductId>()))
        val initial = key(file)
        lost.forEach(fake::revoke)

        suspend fun restartOffline(expected: Set<ProductId>, identity: Any): PurchaseCoordinator {
            fake.failure = StoreFailure.Unavailable
            val restarted = host()
            check(restarted.refresh() == Failure(StoreFailure.Unavailable))
            check(saved(file) == expected && key(file) == identity && calls == attempted && published.isEmpty())
            fake.failure = null
            return restarted
        }
        val restarted = restartOffline(both, initial)
        try {
            restarted.refresh()
            error("Missing interruption after refund commit")
        } catch (_: Stop) {
            check(commits == listOf(emptySet(), lost) && saved(file) == kept)
        }
        val reduced = key(file)
        check(reduced != initial)
        val recovered = restartOffline(kept, reduced)
        val owned = (fake.owned() as Value).value
        check(owned.map { it.product }.toSet() == kept)
        repeat(2) {
            val result = recovered.refresh()
            check(result is Value && result.value.owned() == kept)
            check(saved(file) == kept && key(file) == reduced)
            check(calls == attempted + listOfNotNull(b.token.takeIf { b.product in kept }))
            check(fake.acknowledgements == owned.map { it.token }.toSet())
        }
        check(published == listOf(kept, kept) && commits == listOf(emptySet(), lost, emptySet(), emptySet()))
    }
}
