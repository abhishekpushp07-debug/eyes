package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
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

        var current = true
        var cleared = 0
        val host = PriceRule(store) { current }
        val visible = checkNotNull(host.open(id) { cleared++ })
        visible.load()
        check(visible.details?.formattedPrice === item.formattedPrice)
        check(host.open(id) { error("Duplicate opening") } == null)
        host.retire()
        host.retire()
        check(visible.details == null && cleared == 1 && host.open(id) {} == null)
        store.failure = StoreFailure.Unavailable
        val returned = PriceRule(store) { current }
        val offline = checkNotNull(returned.open(id) { cleared++ })
        offline.load()
        check(offline.details == null)
        store.failure = null
        offline.load()
        check(offline.details == null)
        offline.dismiss()
        val retried = checkNotNull(returned.open(id) { cleared++ })
        retried.load()
        check(retried.details === item)
        current = false
        check(retried.details == null && cleared == 3)
        current = true
        check(returned.open(id) {} == null)

        val fresh = item.copy(formattedPrice = "refreshed display")
        var replyStore = store
        val sameHost = PriceRule(object : Store by store {
            override suspend fun details(ids: List<ProductId>) = replyStore.details(ids)
        }) { true }
        var dismissed = 0
        fun open() = checkNotNull(sameHost.open(id) { dismissed++ })
        val priced = open()
        priced.load()
        check(priced.details === item)
        priced.dismiss()
        replyStore = FakeStore(listOf(fresh)).apply { failure = StoreFailure.Unavailable }
        val unavailable = open()
        unavailable.load()
        check(priced.details == null && unavailable.details == null && dismissed == 1)
        unavailable.dismiss()
        replyStore.failure = null
        val latest = open()
        latest.load()
        priced.dismiss()
        unavailable.dismiss()
        check(dismissed == 2 && latest.details === fresh)
        println("PriceRuleTest: same product on one host, unavailable refresh, stale dismissals after retry")

        for (end in End.entries) {
            val delayed = CompletableDeferred<ProductDetails>()
            var calls = 0
            val next = item.copy(formattedPrice = "fresh display")
            val waiting = object : Store by store {
                override suspend fun details(ids: List<ProductId>): StoreResult<List<ProductDetails>> {
                    check(ids == listOf(id))
                    calls++
                    // Even an adapter that ignores cancellation can return successfully.
                    val row = if (calls == 1) withContext(NonCancellable) { delayed.await() } else next
                    return StoreResult.Value(listOf(row))
                }
            }
            var live = true
            var withdrawals = 0
            val first = PriceRule(waiting) { live }
            val old = checkNotNull(first.open(id) { withdrawals++ })
            val load = launch(start = CoroutineStart.UNDISPATCHED) { old.load() }
            check(calls == 1 && old.details == null)
            old.load()
            check(calls == 1)
            when (end) {
                End.Dismiss -> old.dismiss()
                End.Replace -> first.retire()
                End.Session -> live = false
                End.Cancel -> load.cancel()
            }
            val replacement = if (end == End.Dismiss) first else PriceRule(waiting) { true }
            val newer = checkNotNull(replacement.open(id) { error("Wrong sheet cleared") })
            newer.load()
            delayed.complete(item)
            load.join()
            check(old.details == null && newer.details === next && calls == 2)
            if (end == End.Cancel) check(withdrawals == 0 && load.isCancelled)
            old.dismiss()
            check(withdrawals == 1 && newer.details === next)
        }
        println("PriceRuleTest: foreground withdrawal and retry, idle session loss, ${End.entries.size} delayed endings")
    }

    private enum class End { Dismiss, Replace, Session, Cancel }
}
