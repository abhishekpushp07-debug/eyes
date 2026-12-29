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
    private val plan: ((Entitlements, Set<ProductId>) -> RemovalPlan)? = null,
) {
    /** Install the exact playthrough exception after disk commit, even if acknowledgement needs a retry. */
    class RemovalPlan(val removals: Map<ProductId, Removal>, val committed: () -> Unit)

    private val writer = Mutex()

    suspend fun refresh(): StoreResult<Entitlements> = query(null, null)

    suspend fun update(id: ProductId, state: BuyState): StoreResult<Entitlements> = query(id, state)

    private suspend fun query(id: ProductId?, state: BuyState?): StoreResult<Entitlements> = writer.withLock {
        try {
            currentCoroutineContext().ensureActive()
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
            val proofs = rows.associate { it.product to Purchase(it.receipt, it.signature) }
            val decision = plan?.invoke(disk.read(), ids.toSet())
            currentCoroutineContext().ensureActive()
            if (!current() || !disk.reconcile(proofs, decision?.removals.orEmpty())) {
                return Failure(StoreFailure.Rejected)
            }
            decision?.committed?.invoke()
            val saved = disk.read()
            if (saved.purchased() != ids) return Failure(StoreFailure.Rejected)
            publishAfterAcknowledgement(rows, saved)
        } catch (_: IOException) {
            Failure(StoreFailure.Error)
        }
    }

    private suspend fun publishAfterAcknowledgement(
        rows: List<Purchased>,
        saved: Entitlements,
    ): StoreResult<Entitlements> {
        for (row in rows) {
            val known = acknowledged(row)
            currentCoroutineContext().ensureActive()
            if (!current()) return Failure(StoreFailure.Rejected)
            if (!known) {
                when (val result = store.acknowledge(row.token)) {
                    is Failure -> return result
                    is Value -> Unit
                }
                currentCoroutineContext().ensureActive()
                if (!current()) return Failure(StoreFailure.Rejected)
            }
            pending(row.product, false)
        }
        currentCoroutineContext().ensureActive()
        if (!current()) return Failure(StoreFailure.Rejected)
        publish(saved)
        return Value(saved)
    }
}
