package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*

object PriceRuleTest {
    @JvmStatic fun main(args: Array<String>) = runBlocking {
        val id = ProductId("fixture")
        val item = ProductDetails(id, "fixture", "\u200f\u00a0store display\u202f")
        val store = FakeStore(listOf(item))
        val offer = store.offerPrice(id)
        val shown = offer.toList()
        check(shown.size == 2 && shown.first() == null && shown.last() === item.formattedPrice)
        for (failure in StoreFailure.entries) {
            store.failure = failure
            check(offer.toList() == listOf(null))
        }
        store.failure = null
        check(offer.toList() == shown)

        val entered = CompletableDeferred<Unit>()
        val reply = CompletableDeferred<List<ProductDetails>>()
        val slow = object : Store by store {
            override suspend fun details(ids: List<ProductId>): StoreResult<List<ProductDetails>> {
                check(ids == listOf(id))
                entered.complete(Unit)
                return StoreResult.Value(reply.await())
            }
        }
        val display = shown.toMutableList()
        val refresh = launch { slow.offerPrice(id).toList(display) }
        entered.await()
        check(display.last() == null)
        refresh.cancel()
        reply.complete(listOf(item))
        refresh.join()
        check(display.last() == null)

        for (rows in listOf(
            emptyList(), listOf(item, item), listOf(item.copy(id = ProductId("other"))),
            listOf(item.copy(formattedPrice = " \u00a0")),
        )) {
            val malformed = object : Store by store {
                override suspend fun details(ids: List<ProductId>) = StoreResult.Value(rows)
            }
            check(malformed.offerPrice(id).toList() == listOf(null))
        }
        val count = StoreFailure.entries.size
        println("PriceRuleTest passed: exact display, $count failures, retry, cancellation, 4 invalid replies")
    }
}
