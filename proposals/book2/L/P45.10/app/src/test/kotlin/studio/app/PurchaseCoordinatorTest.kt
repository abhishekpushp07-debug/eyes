package studio.app

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.pay.PurchaseCoordinator
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

class PurchaseCoordinatorTest {
    @get:Rule val files = TemporaryFolder()
    private val title = TitleId("demo")
    private val id = ProductId("alpha")
    private val paid = Purchased(id, "fixture", "checked", "sample")
    private val coverage = mapOf(title to mapOf(1 to emptySet(), 2 to setOf(id)))
    private class Stop : RuntimeException()
    private enum class Point { Query, Verify, Record, Acknowledge, Publish }

    private inner class Fixture {
        val store = FakeStore(listOf(ProductDetails(id, "Example", "STORE")))
        val dir: Path = files.newFolder().toPath()
        val waiting = dir.resolve("waiting")
        val held = dir.resolve("held")
        var stop: Point? = null
        var active = true
        var calls = 0
        var queries = 0
        var verified = 0
        var beforeMarker = {}
        var afterMarker = {}
        var afterStatus = {}
        var published: Entitlements? = null
        var publications = 0

        fun disk() = EntitlementStore(held, coverage) { product, proof ->
            product == id && proof == EntitlementSource.Purchase(paid.receipt, paid.signature)
        }

        suspend fun buy(outcome: BuyState) {
            store.outcomes += outcome
            check(store.buy(id).last() == outcome)
        }

        private fun after(point: Point) {
            if (stop == point) throw Stop()
        }

        val observed = object : Store by store {
            override suspend fun owned(): StoreResult<List<Purchased>> {
                queries++
                return store.owned().also { after(Point.Query) }
            }

            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                check(disk().read().purchased() == setOf(id))
                calls++
                return store.acknowledge(token).also { after(Point.Acknowledge) }
            }
        }

        fun host(
            source: Store = observed,
            current: () -> Boolean = { active },
            plan: ((Entitlements, Set<ProductId>) -> PurchaseCoordinator.RemovalPlan?)? = null,
        ) = PurchaseCoordinator(
            source, disk(),
            verify = { row ->
                val valid = row == paid
                if (valid) verified++
                after(Point.Verify)
                valid
            },
            acknowledged = {
                after(Point.Record)
                (it.token in store.acknowledgements).also { afterStatus() }
            },
            current = current,
            pending = { product, pending ->
                check(product == id)
                beforeMarker()
                if (pending) Files.writeString(waiting, product.value) else Files.deleteIfExists(waiting)
                afterMarker()
            },
            publish = {
                if (it.covers(title, 2)) check(paid.token in store.acknowledgements)
                published = it
                publications++
                after(Point.Publish)
            },
            plan = plan,
        )
    }

    @Test fun restartAtEveryBoundary() = runBlocking {
        for (point in Point.entries) with(Fixture()) {
            buy(paid)
            stop = point
            try {
                host().refresh()
                error("Missing stop at $point")
            } catch (_: Stop) {
                check(Files.exists(held) == (point >= Point.Record))
                check(calls == if (point >= Point.Acknowledge) 1 else 0)
            }
            stop = null
            val next = host()
            repeat(2) { check(next.refresh() is Value) }
            check(published?.purchased() == setOf(id))
            check(disk().read().purchased() == setOf(id))
            check(store.acknowledgements == setOf(paid.token) && calls == 1)
        }
    }

    @Test fun invalidReceiptsAndDuplicateRowsDoNotReachDisk() = runBlocking {
        for (row in listOf(paid.copy(signature = "invalid"), paid.copy(token = ""), paid.copy(token = "stale"))) {
            with(Fixture()) {
                buy(row)
                check(host().refresh() == Failure(StoreFailure.Rejected))
                check(!Files.exists(held) && calls == 0 && published == null)
            }
        }
        with(Fixture()) {
            val duplicate = object : Store by store {
                override suspend fun owned() = Value(listOf(paid, paid))
            }
            check(host(duplicate).refresh() == Failure(StoreFailure.Rejected))
            check(!Files.exists(held) && store.acknowledgements.isEmpty() && published == null)
        }
    }

    @Test fun pendingSurvivesRestartUntilVerifiedSettlement() = runBlocking {
        with(Fixture()) {
            buy(BuyState.Pending)
            check(host().update(id, BuyState.Pending) is Value)
            check(host().refresh() is Value && Files.readString(waiting) == id.value)
            check(published?.covers(title, 2) == false && calls == 0 && !Files.exists(held))
            check(host().update(id, paid) is Value && Files.exists(waiting))
            check(published?.covers(title, 2) == false && calls == 0)
            store.settle(paid)
            check(host().refresh() is Value && !Files.exists(waiting))
            check(published?.covers(title, 2) == true && calls == 1)
        }
    }

    @Test fun refusedPlanBlocksEvenAnAdditionUntilTheSameHostAcceptsIt() = runBlocking {
        with(Fixture()) {
            buy(BuyState.Pending)
            val payment = checkNotNull(store.pendingAttempt(id))
            check(host().update(id, BuyState.Pending) is Value)
            check(store.settle(payment, paid))
            val baseline = checkNotNull(published)
            // A readable empty account lets an accidental empty-plan fallback write the addition.
            val initial = byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)
            Files.write(held, initial)
            var plans = 0
            var commits = 0
            var clears = 0
            beforeMarker = { clears++ }
            val coordinator = host(plan = { before, after ->
                check(before.purchased().isEmpty() && after == setOf(id))
                plans++
                check(verified == plans)
                if (plans == 1) null else PurchaseCoordinator.RemovalPlan(emptyMap()) {
                    check(disk().read().purchased() == setOf(id) && calls == 0)
                    commits++
                }
            })
            stop = Point.Record
            check(coordinator.refresh() == Failure(StoreFailure.Rejected))
            check(plans == 1 && queries == 2 && commits == 0 && calls == 0 && clears == 0)
            check(publications == 1 && published === baseline && store.acknowledgements.isEmpty())
            check(Files.readAllBytes(held).contentEquals(initial) && Files.readString(waiting) == id.value)
            stop = null
            check((coordinator.refresh() as Value).value.purchased() == setOf(id))
            check(plans == 2 && queries == 3 && commits == 1 && calls == 1 && clears == 1)
            check(publications == 2 && published?.purchased() == setOf(id))
            check(store.acknowledgements == setOf(paid.token) && !Files.exists(waiting))
        }
    }

    @Test fun cancellationDuringAPlanRefusalStillPropagates() = runBlocking {
        with(Fixture()) {
            buy(paid)
            var returned: StoreResult<Entitlements>? = null
            val caller = launch {
                returned = host(plan = { _, _ ->
                    cancel()
                    null
                }).refresh()
            }
            caller.join()
            check(caller.isCancelled && returned == null && queries == 1 && verified == 1)
            check(!Files.exists(held) && calls == 0 && publications == 0)
        }
    }

    @Test fun unsupportedAccountDefersVerifiedSettlementUntilCompatibleRetry() = runBlocking {
        with(Fixture()) {
            val original = host()
            val press = checkNotNull(original.begin(id))
            buy(BuyState.Pending)
            val payment = checkNotNull(store.pendingAttempt(id))
            check(original.update(press, BuyState.Pending) is Value)
            check(store.settle(payment, paid))
            published = null
            val compatible = byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)
            val newer = compatible.clone().apply { this[3] = 2 }
            Files.write(held, newer)
            val rejected = Failure(StoreFailure.Rejected)
            check(original.update(press, paid) == rejected) { "Unsupported file allowed $calls acknowledgements" }
            check(Files.readAllBytes(held).contentEquals(newer) && Files.readString(waiting) == id.value)
            active = false
            stop = Point.Record
            check(host(current = { true }).refresh() == rejected)
            check(queries == 3 && verified == 2 && calls == 0 && store.acknowledgements.isEmpty())
            check(Files.readAllBytes(held).contentEquals(newer) && Files.readString(waiting) == id.value)
            check(published == null && disk().read().covers(title, 1) && !disk().read().covers(title, 2))

            // The fixture supplies a compatible empty account. The coordinator never migrates it.
            Files.write(held, compatible)
            stop = null
            val retry = host(current = { true })
            repeat(2) { check(retry.refresh() is Value) }
            check(verified == 4 && calls == 1 && store.acknowledgements == setOf(paid.token))
            check(disk().read().purchased() == setOf(id) && published?.purchased() == setOf(id))
            check(!Files.exists(waiting))
        }
    }

    @Test fun verifiedOwnershipRetiresThePressEvenWhenSettlementNeedsRetry() = runBlocking {
        for (callback in listOf(false, true)) for (unsupported in listOf(false, true)) with(Fixture()) {
            var offline = !unsupported
            val source = object : Store by observed {
                override suspend fun acknowledge(token: String): StoreResult<Unit> =
                    if (offline) Failure(StoreFailure.Unavailable) else observed.acknowledge(token)
            }
            val coordinator = host(source)
            val press = checkNotNull(coordinator.begin(id))
            buy(BuyState.Pending)
            check(coordinator.update(press, BuyState.Pending) is Value)
            val prior = checkNotNull(published)
            check(store.settle(checkNotNull(store.pendingAttempt(id)), paid))
            val newer = byteArrayOf(0, 0, 0, 2, 0, 0, 0, 0)
            if (unsupported) Files.write(held, newer)
            val result = if (callback) coordinator.update(press, paid) else coordinator.refresh()
            check(result == Failure(if (unsupported) StoreFailure.Rejected else StoreFailure.Unavailable))
            check(verified == 1 && calls == 0 && store.acknowledgements.isEmpty())
            check(disk().read().purchased().isEmpty() == unsupported)
            val original = Files.readAllBytes(held)
            if (unsupported) check(original.contentEquals(newer))

            for (late in listOf(BuyState.Cancelled, BuyState.Pending, paid)) {
                val reply = coordinator.update(press, late)
                check(Files.exists(waiting) && queries == 2) { "Late event consumed a waiting payment" }
                check(reply == Failure(StoreFailure.Rejected))
                check(Files.readString(waiting) == id.value)
            }
            check(Files.readAllBytes(held).contentEquals(original) && calls == 0 && verified == 1)
            check(publications == 1 && published === prior)
            offline = false
            if (unsupported) Files.write(held, newer.clone().apply { this[3] = 1 })
            repeat(2) { check(coordinator.refresh() is Value) }
            check(!Files.exists(waiting) && disk().read().purchased() == setOf(id))
            check(queries == 4 && verified == 3 && calls == 1 && store.acknowledgements == setOf(paid.token))
            check(publications == 3 && published?.purchased() == setOf(id))
        }
    }

    @Test fun cancelledRetryAfterLostAcknowledgementPreservesTheOriginalMarker() = runBlocking {
        with(Fixture()) {
            val original = host(object : Store by observed {
                override suspend fun acknowledge(token: String): StoreResult<Unit> {
                    check(observed.acknowledge(token) is Value)
                    throw IOException()
                }
            })
            val press = checkNotNull(original.begin(id))
            buy(BuyState.Pending)
            check(original.update(press, BuyState.Pending) is Value)
            val prior = checkNotNull(published)
            check(store.settle(checkNotNull(store.pendingAttempt(id)), paid))
            check(original.update(press, paid) == Failure(StoreFailure.Error))
            check(calls == 1 && store.acknowledgements == setOf(paid.token))
            val saved = Files.readAllBytes(held)
            active = false
            val replacement = Fixture()
            val other = replacement.host()
            replacement.buy(BuyState.Pending)
            check(other.update(id, BuyState.Pending) is Value)
            check(other.update(press, BuyState.Cancelled) == Failure(StoreFailure.Rejected))
            check(original.refresh() == Failure(StoreFailure.Rejected))
            replacement.active = false

            var checked = false
            afterStatus = { checked = true }
            val retry = launch {
                val reopened = host(current = {
                    if (checked) cancel()
                    true
                })
                reopened.refresh()
                error("Cancelled retry returned")
            }
            retry.join()
            check(checked && retry.isCancelled && queries == 3 && calls == 1)
            check(Files.exists(waiting)) { "Cancelled retry cleared a marker after the status check" }
            check(Files.readString(waiting) == id.value && published === prior && publications == 1)
            check(Files.readAllBytes(held).contentEquals(saved))
            afterStatus = {}
            val recovered = host(current = { true })
            repeat(2) { check(recovered.refresh() is Value) }
            check(queries == 5 && calls == 1 && store.acknowledgements == setOf(paid.token))
            check(published?.purchased() == setOf(id) && !Files.exists(waiting))
            check(Files.readString(replacement.waiting) == id.value && replacement.queries == 1)
            check(!Files.exists(replacement.held) && replacement.calls == 0)
        }
    }

    @Test fun cancelledCallerCannotChangePendingOrQueryTheStore() = runBlocking {
        with(Fixture()) {
            val coordinator = host()
            launch {
                cancel()
                coordinator.update(id, BuyState.Pending)
            }.join()
            check(!Files.exists(waiting) && queries == 0 && published == null)

            buy(BuyState.Pending)
            check(coordinator.update(id, BuyState.Pending) is Value)
            launch {
                cancel()
                coordinator.update(id, BuyState.Cancelled)
            }.join()
            check(Files.readString(waiting) == id.value && queries == 1)
            store.settle(paid)
            check(coordinator.refresh() is Value && !Files.exists(waiting))
            check(queries == 2 && published?.covers(title, 2) == true)
        }
    }

    @Test fun replacementRejectsLateCancellationAndPendingEvenOnTheSameProduct() = runBlocking {
        with(Fixture()) {
            val rejected = Failure(StoreFailure.Rejected)
            val old = host()
            val stale = checkNotNull(old.begin(id))
            active = false
            val next = host(current = { true })
            check(old.begin(id) == null)
            check(old.update(stale, BuyState.Pending) == rejected)
            check(next.update(stale, BuyState.Pending) == rejected)
            check(!Files.exists(waiting) && queries == 0 && published == null)

            val press = checkNotNull(next.begin(id))
            buy(BuyState.Pending)
            check(next.update(press, BuyState.Pending) is Value)
            published = null
            check(old.update(stale, BuyState.Cancelled) == rejected)
            check(next.update(stale, BuyState.Cancelled) == rejected)
            check(next.update(id, BuyState.Cancelled) == rejected)
            check(Files.readString(waiting) == id.value && queries == 1 && published == null)
            check(!Files.exists(held) && calls == 0)

            store.settle(paid)
            check(next.refresh() is Value && published?.purchased() == setOf(id))
            check(next.update(press, BuyState.Pending) == rejected)
            check(!Files.exists(waiting) && queries == 2 && calls == 1)
        }
    }

    @Test fun freshCancellationDoesNotClearAnEarlierPayment() = runBlocking {
        for (replaceHost in listOf(true, false)) with(Fixture()) {
            val original = host()
            val older = checkNotNull(original.begin(id))
            buy(BuyState.Pending)
            val payment = checkNotNull(store.pendingAttempt(id))
            check(original.update(older, BuyState.Pending) is Value)
            active = !replaceHost
            val next = if (replaceHost) host(current = { true }) else original
            val fresh = checkNotNull(next.begin(id))
            check(next.update(fresh, BuyState.Launching) is Value)
            val rejected = Failure(StoreFailure.Rejected)
            published = null
            for (late in listOf(BuyState.Pending, BuyState.Cancelled, paid, BuyState.Failed(StoreFailure.Error))) {
                check(original.update(older, late) == rejected && next.update(older, late) == rejected)
            }
            check(queries == 2 && published == null && Files.exists(waiting))
            store.failure = StoreFailure.Unavailable
            check(next.update(fresh, BuyState.Cancelled) == Failure(StoreFailure.Unavailable))
            check(Files.exists(waiting)) { "Fresh cancellation erased another payment, replaceHost=$replaceHost" }
            check(next.update(fresh, BuyState.Pending) == rejected && next.update(fresh, paid) == rejected)
            check(queries == 3 && published == null && !Files.exists(held) && calls == 0)
            store.failure = null
            check(next.refresh() is Value && Files.readString(waiting) == id.value)
            check(published?.purchased()?.isEmpty() == true && store.settle(payment, paid))
            repeat(2) { check(next.refresh() is Value) }
            check(!Files.exists(waiting) && published?.purchased() == setOf(id))
            check(calls == 1 && store.acknowledgements == setOf(paid.token))
        }
    }

    @Test fun inlineCancellationOnlyClearsPendingFromItsOwnCollector() = runBlocking {
        with(Fixture()) {
            val old = host()
            check(old.update(id, BuyState.Pending) is Value)
            active = false
            val next = host(current = { true })
            check(next.update(id, BuyState.Cancelled) is Value)
            check(Files.exists(waiting)) { "Inline cancellation erased a restored marker" }
            check(next.update(id, BuyState.Pending) is Value)
            check(next.update(id, BuyState.Cancelled) is Value)
            check(!Files.exists(waiting) && !Files.exists(held) && queries == 4 && calls == 0)
        }
    }

    @Test fun onlyTheCurrentPressCanCancelAndRetirementStopsTheQuery() = runBlocking {
        with(Fixture()) {
            val coordinator = host()
            val stale = checkNotNull(coordinator.begin(id))
            val current = checkNotNull(coordinator.begin(id))
            check(coordinator.update(stale, BuyState.Pending) == Failure(StoreFailure.Rejected))
            check(coordinator.update(current, BuyState.Pending) is Value && Files.exists(waiting))
            check(coordinator.update(stale, BuyState.Cancelled) == Failure(StoreFailure.Rejected))
            check(Files.exists(waiting) && queries == 1)
            check(coordinator.update(current, BuyState.Cancelled) is Value)
            check(coordinator.update(current, BuyState.Pending) == Failure(StoreFailure.Rejected))
            check(!Files.exists(waiting) && queries == 2)
        }
        for (event in listOf(BuyState.Pending, BuyState.Cancelled)) with(Fixture()) {
            val coordinator = host()
            val press = checkNotNull(coordinator.begin(id))
            if (event == BuyState.Cancelled) {
                check(coordinator.update(press, BuyState.Pending) is Value)
                check(Files.exists(waiting))
                published = null
            }
            val before = queries
            afterMarker = { active = false }
            check(coordinator.update(press, event) == Failure(StoreFailure.Rejected))
            check(Files.exists(waiting) == (event == BuyState.Pending))
            check(queries == before && published == null && !Files.exists(held) && calls == 0)
        }
    }

    @Test fun aFailedPressRetiresItsHandleButAnUnavailableQueryPreservesPending() = runBlocking {
        with(Fixture()) {
            val coordinator = host()
            val failed = checkNotNull(coordinator.begin(id))
            check(coordinator.update(failed, BuyState.Failed(StoreFailure.Error)) is Value)
            check(coordinator.update(failed, BuyState.Pending) == Failure(StoreFailure.Rejected))
            check(queries == 1 && !Files.exists(waiting))

            val retry = checkNotNull(coordinator.begin(id))
            store.failure = StoreFailure.Unavailable
            check(coordinator.update(retry, BuyState.Pending) == Failure(StoreFailure.Unavailable))
            check(queries == 2 && Files.readString(waiting) == id.value)
            store.failure = null
            check(coordinator.update(retry, BuyState.Cancelled) is Value)
            check(queries == 3 && !Files.exists(waiting) && !Files.exists(held) && calls == 0)
        }
    }

    @Test fun failedPendingCanRetryWithoutClaimingAnOlderMarker() = runBlocking {
        for (retry in listOf(false, true)) with(Fixture()) {
            val coordinator = host()
            buy(BuyState.Pending)
            val payment = checkNotNull(store.pendingAttempt(id))
            if (!retry) check(coordinator.update(id, BuyState.Pending) is Value)
            val press = checkNotNull(coordinator.begin(id))
            val before = queries
            published = null
            beforeMarker = { throw IOException() }
            check(coordinator.update(press, BuyState.Pending) == Failure(StoreFailure.Error))
            check(queries == before && published == null && Files.exists(waiting) == !retry)
            beforeMarker = {}
            val event = if (retry) BuyState.Pending else BuyState.Cancelled
            check(coordinator.update(press, event) is Value && coordinator.refresh() is Value)
            check(Files.readString(waiting) == id.value && published?.purchased()?.isEmpty() == true)
            check(!Files.exists(held) && calls == 0 && store.settle(payment, paid))
            repeat(2) { check(coordinator.refresh() is Value) }
            check(!Files.exists(waiting) && published?.purchased() == setOf(id))
            check(disk().read().purchased() == setOf(id) && calls == 1)
        }
    }

    @Test fun pendingWrittenBeforeAnExceptionSurvivesAmbiguousCancellation() = runBlocking {
        for (older in listOf(false, true)) for (restart in listOf(false, true)) with(Fixture()) {
            val original = host()
            buy(BuyState.Pending)
            val payment = checkNotNull(store.pendingAttempt(id))
            if (older) check(original.update(id, BuyState.Pending) is Value)
            val press = checkNotNull(original.begin(id))
            val before = queries
            published = null
            afterMarker = { throw IOException() }
            check(original.update(press, BuyState.Pending) == Failure(StoreFailure.Error))
            check(queries == before && published == null && Files.readString(waiting) == id.value)
            afterMarker = {}
            active = !restart
            val next = if (restart) host(current = { true }) else original
            val rejected = Failure(StoreFailure.Rejected)
            if (restart) {
                check(original.update(press, BuyState.Cancelled) == rejected)
                check(next.update(press, BuyState.Cancelled) == rejected)
            }
            val handle = if (restart) checkNotNull(next.begin(id)) else press
            store.failure = StoreFailure.Unavailable
            check(next.update(handle, BuyState.Cancelled) == Failure(StoreFailure.Unavailable))
            check(next.update(handle, BuyState.Pending) == rejected)
            check(queries == before + 1 && published == null && Files.readString(waiting) == id.value)
            store.failure = null
            check(next.refresh() is Value && published?.purchased()?.isEmpty() == true)
            check(!Files.exists(held) && calls == 0 && Files.readString(waiting) == id.value)
            check(store.settle(payment, paid))
            repeat(2) { check(next.refresh() is Value) }
            check(!Files.exists(waiting) && published?.purchased() == setOf(id))
            check(disk().read().purchased() == setOf(id) && calls == 1 && store.acknowledgements == setOf(paid.token))
        }
    }

    @Test fun failedCancellationOnlyAcceptsTheClearRetryForThatPress() = runBlocking {
        for (afterDelete in listOf(false, true)) with(Fixture()) {
            val coordinator = host()
            val press = checkNotNull(coordinator.begin(id))
            buy(BuyState.Pending)
            val payment = checkNotNull(store.pendingAttempt(id))
            check(coordinator.update(press, BuyState.Pending) is Value)
            published = null
            if (afterDelete) afterMarker = { throw IOException() } else beforeMarker = { throw IOException() }
            check(coordinator.update(press, BuyState.Cancelled) == Failure(StoreFailure.Error))
            check(queries == 1 && published == null && Files.exists(waiting) == !afterDelete)
            beforeMarker = {}
            afterMarker = {}
            val rejected = Failure(StoreFailure.Rejected)
            for (late in listOf(BuyState.Pending, BuyState.Failed(StoreFailure.Error), BuyState.Launching, paid)) {
                check(coordinator.update(press, late) == rejected) { "Accepted late $late after failed clear" }
            }
            check(queries == 1 && Files.exists(waiting) == !afterDelete)
            check(coordinator.update(press, BuyState.Cancelled) is Value)
            check(coordinator.update(press, BuyState.Cancelled) == rejected)
            check(!Files.exists(waiting) && !Files.exists(held) && calls == 0 && queries == 2)
            check(store.settle(payment, paid))
            repeat(2) { check(coordinator.refresh() is Value) }
            check(disk().read().purchased() == setOf(id) && published?.purchased() == setOf(id) && calls == 1)
        }
    }

    @Test fun failedMarkerClearAfterAcknowledgementCannotReviveThePress() = runBlocking {
        with(Fixture()) {
            val coordinator = host()
            val press = checkNotNull(coordinator.begin(id))
            buy(BuyState.Pending)
            check(coordinator.update(press, BuyState.Pending) is Value)
            store.settle(paid)
            published = null
            beforeMarker = { throw IOException() }
            check(coordinator.refresh() == Failure(StoreFailure.Error))
            check(disk().read().purchased() == setOf(id) && store.acknowledgements == setOf(paid.token))
            check(published == null && Files.readString(waiting) == id.value)
            beforeMarker = {}
            check(coordinator.update(press, BuyState.Pending) == Failure(StoreFailure.Rejected))
            check(queries == 2 && published == null && calls == 1)
            val next = host()
            repeat(2) { check(next.refresh() is Value) }
            check(!Files.exists(waiting) && published?.purchased() == setOf(id) && calls == 1)
        }
    }

    @Test fun failedQueryStorageAndAcknowledgementNeverPublish() = runBlocking {
        with(Fixture()) {
            buy(paid)
            store.failure = StoreFailure.Unavailable
            check(host().refresh() == Failure(StoreFailure.Unavailable))
            store.failure = null
            Files.createDirectory(held)
            check(host().refresh() == Failure(StoreFailure.Error))
            check(calls == 0 && published == null)
            Files.delete(held)
            val offline = object : Store by store {
                override suspend fun acknowledge(token: String) = Failure(StoreFailure.Unavailable)
            }
            check(host(offline).refresh() == Failure(StoreFailure.Unavailable))
            check(published == null && disk().read().purchased() == setOf(id))
            check(host().refresh() is Value && calls == 1)
            store.revoke(id)
            published = null
            check(host().refresh() == Failure(StoreFailure.Rejected) && published == null)
        }
    }

    @Test fun secondRejectedProofCannotLeaveTheFirstOnDisk() = runBlocking {
        with(Fixture()) {
            val other = ProductId("beta")
            val source = object : Store by store {
                override suspend fun owned() = Value(listOf(paid, paid.copy(product = other, token = "second")))
            }
            val coordinator = PurchaseCoordinator(
                source, disk(), { true }, { error("uncommitted") }, { active },
                { _, _ -> error("pending") }, { error("published") },
            )
            check(coordinator.refresh() == Failure(StoreFailure.Rejected))
            check(!Files.exists(held) && store.acknowledgements.isEmpty())
        }
    }

    @Test fun staleQueryCannotGrantAccess() = runBlocking {
        with(Fixture()) {
            buy(paid)
            val stale = object : Store by store {
                override suspend fun owned() = store.owned().also { active = false }
            }
            check(host(stale).refresh() == Failure(StoreFailure.Rejected))
            check(!Files.exists(held) && store.acknowledgements.isEmpty() && published == null)
        }
    }

    private enum class Callback { FirstProof, LastProof, Plan, Commit, Status, Marker, Publish }

    @Test fun replacingSessionDuringSettlementStopsBeforeTheNextCallback() = runBlocking {
        val second = Purchased(ProductId("beta"), "other", "checked", "second")
        val rows = listOf(paid, second)
        val proofs = rows.associate { it.product to EntitlementSource.Purchase(it.receipt, it.signature) }
        val products = proofs.keys
        for (stop in Callback.entries) {
            val store = FakeStore(products.map { ProductDetails(it, "Example", "STORE") })
            for (row in rows) {
                store.outcomes += row
                check(store.buy(row.product).last() == row)
            }
            val file = files.newFolder().toPath().resolve("held")
            val disk = EntitlementStore(file, mapOf(title to mapOf(2 to products))) { product, proof ->
                proofs[product] == proof
            }
            val calls = mutableListOf<String>()
            val source = object : Store by store {
                override suspend fun acknowledge(token: String): StoreResult<Unit> {
                    check(disk.read().purchased() == products)
                    calls += token
                    return store.acknowledge(token)
                }
            }
            val waiting = products.toMutableSet()
            var published: Entitlements? = null
            fun host(retireAt: Callback? = null): PurchaseCoordinator {
                var active = true
                fun visit(at: Callback) {
                    check(active) { "Called $at after retirement at $retireAt" }
                    if (retireAt == at) active = false
                }
                return PurchaseCoordinator(
                    source, disk,
                    verify = {
                        visit(if (it == paid) Callback.FirstProof else Callback.LastProof)
                        it in rows
                    },
                    acknowledged = {
                        visit(Callback.Status)
                        it.token in store.acknowledgements
                    },
                    current = { active },
                    pending = { product, pending ->
                        check(!pending)
                        visit(Callback.Marker)
                        waiting.remove(product)
                    },
                    publish = {
                        published = it
                        visit(Callback.Publish)
                    },
                    plan = { _, _ ->
                        visit(Callback.Plan)
                        PurchaseCoordinator.RemovalPlan(emptyMap()) { visit(Callback.Commit) }
                    },
                )
            }
            check(host(stop).refresh() == Failure(StoreFailure.Rejected)) { "Returned success at $stop" }
            check(Files.exists(file) == (stop >= Callback.Commit))
            val settled = when (stop) {
                Callback.FirstProof, Callback.LastProof, Callback.Plan -> emptyList()
                Callback.Commit, Callback.Status -> emptyList()
                Callback.Marker -> listOf(paid)
                Callback.Publish -> rows
            }
            check(calls == settled.map { it.token } && waiting == products - settled.map { it.product })
            check((published != null) == (stop == Callback.Publish))
            val retry = host()
            repeat(2) { check(retry.refresh() is Value) }
            check(calls == rows.map { it.token } && waiting.isEmpty() && published?.purchased() == products)
        }
    }

    private enum class Reply { Success, Unavailable, Io }

    @Test fun lateStoreRepliesRespectCancellationAndSessionReplacement() = runBlocking {
        for (point in listOf(Point.Query, Point.Acknowledge)) {
            for (reply in Reply.entries) {
                for (cancelCaller in listOf(true, false)) with(Fixture()) {
                    buy(BuyState.Pending)
                    check(host().update(id, BuyState.Pending) is Value)
                    published = null
                    store.settle(paid)
                    lateinit var callback: Continuation<Unit>
                    suspend fun <T> delayReply(at: Point, result: StoreResult<T>): StoreResult<T> {
                        if (point != at) return result
                        // A callback can outlive cancellation, including after the store accepted an ack.
                        suspendCoroutine<Unit> { callback = it }
                        return when (reply) {
                            Reply.Success -> result
                            Reply.Unavailable -> Failure(StoreFailure.Unavailable)
                            Reply.Io -> throw IOException()
                        }
                    }
                    val old = host(object : Store by observed {
                        override suspend fun owned() = delayReply(Point.Query, observed.owned())
                        override suspend fun acknowledge(token: String) =
                            delayReply(Point.Acknowledge, observed.acknowledge(token))
                    })
                    var returned: StoreResult<Entitlements>? = null
                    val call = launch(start = CoroutineStart.UNDISPATCHED) { returned = old.refresh() }
                    val replacement = Fixture()
                    if (cancelCaller) call.cancel() else active = false
                    check(replacement.host().refresh() is Value)
                    callback.resume(Unit)
                    call.join()
                    val expected = if (cancelCaller) null else Failure(StoreFailure.Rejected)
                    check(returned == expected) { "$point $reply cancelled=$cancelCaller returned $returned" }
                    check(published == null && Files.readString(waiting) == id.value)
                    check(Files.exists(held) == (point == Point.Acknowledge))
                    check(replacement.published?.purchased()?.isEmpty() == true)
                    check(!Files.exists(replacement.held) && replacement.calls == 0)

                    val retry = host(current = { true })
                    repeat(2) { check(retry.refresh() is Value) }
                    check(!Files.exists(waiting) && published?.purchased() == setOf(id))
                    check(disk().read().purchased() == setOf(id))
                    check(calls == 1 && store.acknowledgements == setOf(paid.token))
                }
            }
        }
    }
}
