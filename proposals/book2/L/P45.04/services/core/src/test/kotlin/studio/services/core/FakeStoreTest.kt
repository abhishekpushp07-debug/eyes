package studio.services.core

import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.*
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

object FakeStoreTest {
    @JvmStatic fun main(args: Array<String>) = runBlocking {
        val id = ProductId("fixture")
        val details = ProductDetails(id, "synthetic", "formatted")
        val paid = Purchased(id, "receipt", "signature", "token")
        val fake = FakeStore(listOf(details))
        check(fake.details(listOf(id)) == Value(listOf(details)))
        for (reason in StoreFailure.entries) {
            fake.failure = reason
            check(fake.details(listOf(id)) == Failure(reason))
            check(fake.buy(id).toList() == listOf(Failed(reason)))
            check(fake.owned() == Failure(reason))
            check(fake.acknowledge(paid.token) == Failure(reason))
        }
        fake.failure = null
        fake.outcomes.addAll(listOf(Cancelled, Pending, paid))
        check(fake.buy(id).toList() == listOf(Launching, Cancelled))
        check(fake.buy(id).toList() == listOf(Launching, Pending))
        check(fake.owned() == Value(emptyList<Purchased>()))
        check(fake.acknowledge(paid.token) == Failure(StoreFailure.NotOwned))
        // No active collector while the synthetic store completes the pending payment.
        fake.settle(paid)
        check(fake.owned() == Value(listOf(paid)))
        check(fake.buy(id).toList() == listOf(Launching, Failed(StoreFailure.AlreadyOwned)))
        repeat(2) { check(fake.acknowledge(paid.token) == Value(Unit)) }
        check(fake.acknowledgements == setOf(paid.token))
        fake.revoke(id)
        check(fake.owned() == Value(emptyList<Purchased>()))
        check(fake.buy(id).toList() == listOf(Launching, paid))
        check(fake.owned() == Value(listOf(paid)))
        check(fake.acknowledgements.isEmpty())
        val store = FakeStore(listOf(details))
        store.outcomes.addAll(listOf(Pending, Pending, Cancelled))
        check(store.buy(id).toList() == listOf(Launching, Pending))
        val first = checkNotNull(store.pendingAttempt(id))
        store.revoke(id)
        check(!store.settle(first, paid))
        check(store.buy(id).toList() == listOf(Launching, Pending))
        val second = checkNotNull(store.pendingAttempt(id))
        check(second !== first)
        check(runCatching { store.settle(paid) }.exceptionOrNull() is IllegalArgumentException) {
            "An old, unbound result settled the replacement"
        }
        check(!store.settle(first, paid))
        check(!store.settle(second, paid.copy(product = ProductId("other"))))
        check(store.owned() == Value(emptyList<Purchased>()))
        check(store.acknowledge(paid.token) == Failure(StoreFailure.NotOwned))
        check(store.buy(id).toList() == listOf(Launching, Pending))
        check(store.pendingAttempt(id) === second)
        val current = paid.copy(token = "replacement")
        check(store.settle(second, current))
        check(!store.settle(second, paid) && store.pendingAttempt(id) == null)
        check(store.owned() == Value(listOf(current)))
        store.revoke(id)
        val interrupted = store.buy(id).onEach { if (it == Launching) store.revoke(id) }
        check(interrupted.toList() == listOf(Launching, Failed(StoreFailure.Rejected)))
        check(store.buy(id).toList() == listOf(Launching, Cancelled))

        val delayed = store.buy(id)
        store.revoke(id)
        store.outcomes += paid
        check(delayed.toList() == listOf(Failed(StoreFailure.Rejected)))
        check(store.owned() == Value(emptyList<Purchased>()) && store.outcomes.single() == paid)
        for (reason in StoreFailure.entries) {
            val failed = store.buy(id).onEach { if (it == Launching) store.failure = reason }
            check(failed.toList() == listOf(Launching, Failed(reason)))
            store.failure = null
            check(store.owned() == Value(emptyList<Purchased>()) && store.outcomes.single() == paid)
        }
        check(store.buy(id).toList() == listOf(Launching, paid))

        for (beforeCollection in listOf(true, false)) {
            val account = FakeStore(listOf(details))
            var active = true
            val old = account.forSession { active }
            val press = old.buy(id)
            account.outcomes += paid
            if (beforeCollection) active = false
            val events = press.onEach { if (it == Launching) active = false }.toList()
            val expected = if (beforeCollection) emptyList() else listOf(Launching)
            check(events == expected + Failed(StoreFailure.Rejected))
            check(account.owned() == Value(emptyList<Purchased>()) && account.outcomes.single() == paid)
            val returned = account.forSession { true }
            check(returned.buy(id).toList() == listOf(Launching, paid))
            check(old.buy(id).toList() == listOf(Failed(StoreFailure.Rejected)))
            check(old.details(listOf(id)) == Failure(StoreFailure.Rejected))
            check(old.owned() == Failure(StoreFailure.Rejected))
            check(old.acknowledge(paid.token) == Failure(StoreFailure.Rejected))
            check(account.acknowledgements.isEmpty() && returned.owned() == Value(listOf(paid)))
        }

        val account = FakeStore(listOf(details))
        var active = true
        val original = account.forSession { active }
        account.outcomes += Pending
        check(original.buy(id).toList() == listOf(Launching, Pending))
        val attempt = checkNotNull(account.pendingAttempt(id))
        active = false
        check(account.settle(attempt, paid))
        check(original.owned() == Failure(StoreFailure.Rejected))
        val returned = account.forSession { true }
        check(returned.details(listOf(id)) == Value(listOf(details)))
        check(returned.owned() == Value(listOf(paid)) && returned.acknowledge(paid.token) == Value(Unit))
        check(account.acknowledgements == setOf(paid.token))
        println("FakeStoreTest passed, 5 states and 6 failures on 4 calls plus revoked and repeated attempts")
        println("Delayed revocation, 6 failures during launch, 2 session replacements and pending settlement passed")
    }
}
