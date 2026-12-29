package studio.app.pay

import java.io.IOException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

/** One session on the service writer. The store must report acknowledgement for this exact token. */
class PurchaseCoordinator(
    private val store: Store,
    private val disk: EntitlementStore,
    private val verify: (Purchased) -> Boolean,
    private val acknowledged: (Purchased) -> Boolean,
    private val current: () -> Boolean,
    private val pending: (ProductId, Boolean) -> Unit,
    private val publish: (Entitlements) -> Unit,
) {
    private val writer = Mutex()

    suspend fun refresh(): StoreResult<Entitlements> = query(null, null)

    suspend fun update(id: ProductId, state: BuyState): StoreResult<Entitlements> = query(id, state)

    private suspend fun query(id: ProductId?, state: BuyState?): StoreResult<Entitlements> = writer.withLock {
        try {
            if (!current()) return Failure(StoreFailure.Rejected)
            if (id != null && state == BuyState.Pending) pending(id, true)
            if (id != null && state == BuyState.Cancelled) pending(id, false)
            val rows = when (val query = store.owned()) {
                is Failure -> return query
                is Value -> query.value.toList()
            }
            currentCoroutineContext().ensureActive()
            if (!current()) return Failure(StoreFailure.Rejected)
            val ids = mutableSetOf<ProductId>()
            val tokens = mutableSetOf<String>()
            for (row in rows) {
                if (row.token.isBlank() || !tokens.add(row.token) || !ids.add(row.product) || !verify(row)) {
                    return Failure(StoreFailure.Rejected)
                }
            }
            for (row in rows) {
                val proof = Purchase(row.receipt, row.signature)
                if (!disk.record(row.product, proof)) return Failure(StoreFailure.Rejected)
            }
            val saved = disk.read()
            val purchased = saved.purchased()
            for (row in rows) {
                if (row.product !in purchased) return Failure(StoreFailure.Rejected)
                if (!acknowledged(row)) {
                    when (val result = store.acknowledge(row.token)) {
                        is Failure -> return result
                        is Value -> Unit
                    }
                    currentCoroutineContext().ensureActive()
                    if (!current()) return Failure(StoreFailure.Rejected)
                }
                pending(row.product, false)
            }
            // Missing purchases need P45.11 reconciliation before this can become a restore result.
            if (purchased != ids) return Failure(StoreFailure.Rejected)
            publish(saved)
            Value(saved)
        } catch (_: IOException) {
            Failure(StoreFailure.Error)
        }
    }
}
