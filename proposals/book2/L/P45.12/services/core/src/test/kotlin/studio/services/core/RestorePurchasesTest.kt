package studio.services.core

import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

class RestorePurchasesTest {
    @get:Rule val files = TemporaryFolder()
    private val title = TitleId("demo")
    private val pass = ProductId("alpha")
    private val proof = Purchase("synthetic", "checked")
    private val fake = FakeStore(listOf(ProductDetails(pass, "Example", "")))
    private var queries = 0

    private fun disk() = EntitlementStore(
        files.root.toPath().resolve("owned"),
        mapOf(title to mapOf(1 to emptySet(), 4 to setOf(pass))),
    ) { id, input -> id == pass && input == proof }

    private suspend fun seed(signature: String = proof.signature) {
        val owned = BuyState.Purchased(pass, proof.receipt, signature, "synthetic")
        fake.outcomes += owned
        check(fake.buy(pass).last() == owned)
    }

    // Fresh installs only. The separate app test supplies P45.10 with a removal plan.
    private suspend fun query(): StoreResult<Entitlements> {
        queries++
        val owner = disk()
        val purchases = when (val result = fake.owned()) {
            is Failure -> return result
            is Value -> result.value.associate { item ->
                item.product to Purchase(item.receipt, item.signature)
            }
        }
        if (!owner.reconcile(purchases, emptyMap())) return Failure(StoreFailure.Rejected)
        return Value(disk().read())
    }

    @Test fun firstQueryRestoresAndBothManualRequestsRefresh() = runBlocking {
        seed()
        check(!disk().read().covers(title, 4))
        val first = mutableListOf<StoreResult<Entitlements>>()
        val session = RestorePurchases.start(::query) { first += it }
        check(queries == 1 && (first.single() as Value).value.purchased() == setOf(pass))
        check(disk().read().covers(title, 4))
        fake.failure = StoreFailure.Unavailable
        check(session.restore() == Failure(StoreFailure.Unavailable))
        check(disk().read().covers(title, 4))
        fake.failure = null
        check((session.restore() as Value).value.purchased() == setOf(pass))
        check(queries == 3 && first.size == 1)
    }

    @Test fun episodeFourWaitsWithoutLosingProgress() = runBlocking {
        val original = byteArrayOf(4, 3, 8, 6, 5)
        val local = files.newFile("restored").toPath()
        Files.write(local, original)
        val progress = Files.readAllBytes(local)
        val unit = UnitId(title.value, "part", "v1", progress[0].toInt())
        val completed = setOf(title.value to progress[1].toInt())
        val snapshot = TitleSnapshot(Handover.Next, Pace.Own, null)
        val installed = AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0)
        val policy = AccessPolicy { error("No clock needed") }
        fun row(held: Entitlements, delivery: AccessDelivery) = policy.access(snapshot, unit, completed, delivery, held)

        val session = RestorePurchases.start(::query) { result ->
            val empty = (result as Value).value
            check(empty.purchased().isEmpty() && empty.covers(title, 1))
            check(row(empty, installed) == NeedsPass(pass))
            check(row(empty, installed.copy(state = DeliveryState.NotInstalled(8))) == NeedsPass(pass))
        }
        check(queries == 1 && Files.readAllBytes(local).contentEquals(original))
        seed()
        check(row((session.restore() as Value).value, installed) == EpisodeAccess.Ready)
        check(queries == 2 && Files.readAllBytes(local).contentEquals(original))
    }

    @Test fun failedFirstQueryCanRetryButInvalidProofNeverOpens() = runBlocking {
        fake.failure = StoreFailure.Unavailable
        val session = RestorePurchases.start(::query) { check(it == Failure(StoreFailure.Unavailable)) }
        fake.failure = null
        seed("invalid")
        check(session.restore() == Failure(StoreFailure.Rejected))
        check(queries == 2 && !disk().read().covers(title, 4))
    }

    @Test fun retiredSessionCannotReportFirstOrManualResultsOrQueryAgain() = runBlocking {
        val held = disk().also { check(it.record(pass, proof)) }.read()
        val rejected = Failure(StoreFailure.Rejected)
        for (first in listOf(true, false)) {
            val sessions = RestorePurchases.Sessions()
            val original = sessions.replace()
            var calls = 0
            var reports = 0
            val reply = CompletableDeferred<StoreResult<Entitlements>>()
            val starting = async(start = CoroutineStart.UNDISPATCHED) {
                RestorePurchases.start(original::current, {
                    if (++calls == 1 && !first) Value(disk().read()) else reply.await()
                }) { reports++ }
            }
            val manual = if (first) null else async(start = CoroutineStart.UNDISPATCHED) {
                starting.await().restore()
            }
            check(!reply.isCompleted && calls == if (first) 1 else 2)
            val replacement = sessions.replace()
            original.retire()
            check(!original.current() && replacement.current())
            reply.complete(Value(held))
            if (manual != null) check(manual.await() == rejected)
            check(starting.await().restore() == rejected)
            check(reports == (if (first) 0 else 1) && calls == reports + 1)
            replacement.retire()
            check(!replacement.current())
        }
    }

    @Test fun reentrantRetirementCannotOverwriteANewerSessionOrRunTwice() {
        val sessions = RestorePurchases.Sessions()
        val ended = mutableListOf<Int>()
        lateinit var newest: RestorePurchases.Sessions.Session
        val old = sessions.replace {
            ended += 1
            newest = sessions.replace { ended += 3 }
        }
        val skipped = sessions.replace { ended += 2 }
        old.retire()
        skipped.retire()
        check(!old.current() && !skipped.current() && newest.current())
        check(ended == listOf(1, 2))
        newest.retire()
        newest.retire()
        check(!newest.current() && ended == listOf(1, 2, 3))
    }

    @Test fun cancelledQueryCannotPublishEvenIfItReturnsNormally() = runBlocking {
        var reported = false
        val attempt = async {
            RestorePurchases.start({
                currentCoroutineContext().cancel()
                Value(disk().read())
            }) { reported = true }
        }
        attempt.join()
        check(attempt.isCancelled && !reported)
    }
}
