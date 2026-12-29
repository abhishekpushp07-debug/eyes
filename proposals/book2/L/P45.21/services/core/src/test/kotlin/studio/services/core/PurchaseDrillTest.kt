package studio.services.core

import java.nio.file.Files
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
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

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

        // A separate reader rejects even a bad proof which the normal reader would silently filter.
        private fun audit(): Set<ProductId> {
            val saved = EntitlementStore(file, catalogue) { id, proof ->
                check(proof == proofs[id])
                true
            }.read().owned()
            if (committed != null || saved == expected) {
                check(saved == expected && charged)
                val key = checkNotNull(Files.readAttributes(file, BasicFileAttributes::class.java).fileKey())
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
}
