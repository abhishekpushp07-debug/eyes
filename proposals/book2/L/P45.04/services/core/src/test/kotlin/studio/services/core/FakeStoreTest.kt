package studio.services.core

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
        println("FakeStoreTest 37 checks passed, 5 states and 6 failures on 4 calls")
    }
}
