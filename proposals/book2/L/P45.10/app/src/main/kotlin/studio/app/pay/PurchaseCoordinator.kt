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
    // An installed planner can refuse the whole query by returning null, even with no losses.
    private val plan: ((Entitlements, Set<ProductId>) -> RemovalPlan?)? = null,
) {
    /** Install the exact playthrough exception after disk commit, even if acknowledgement needs a retry. */
    class RemovalPlan(val removals: Map<ProductId, Removal>, val committed: () -> Unit)

    private val writer = Mutex()
    class Attempt internal constructor(internal val product: ProductId)
    private class Press(val handle: Attempt?, val marked: Boolean) {
        var cancelling = false
    }
    private val attempts = mutableMapOf<ProductId, Press>()

    private suspend fun isCurrent(): Boolean {
        val context = currentCoroutineContext()
        context.ensureActive()
        val active = current()
        context.ensureActive()
        return active
    }

    suspend fun refresh(): StoreResult<Entitlements> = query(null, null)

    /** Capture once before launching the store sheet. Keep this exact handle for delayed callbacks. */
    suspend fun begin(id: ProductId): Attempt? = writer.withLock {
        if (!isCurrent()) return null
        Attempt(id).also { attempts[id] = Press(it, false) }
    }

    suspend fun update(attempt: Attempt, state: BuyState): StoreResult<Entitlements> =
        query(attempt.product, state, attempt)

    /** Only for an inline collector permanently bound to this coordinator. */
    suspend fun update(id: ProductId, state: BuyState): StoreResult<Entitlements> = query(id, state)

    private suspend fun query(
        id: ProductId?,
        state: BuyState?,
        attempt: Attempt? = null,
    ): StoreResult<Entitlements> = writer.withLock {
        try {
            if (!isCurrent()) return Failure(StoreFailure.Rejected)
            if (id != null) {
                val press = attempts[id]
                if (press?.handle !== attempt) return Failure(StoreFailure.Rejected)
                if (press?.cancelling == true && state != BuyState.Cancelled &&
                    !(attempt == null && state == BuyState.Launching)
                ) return Failure(StoreFailure.Rejected)
                when (state) {
                    BuyState.Pending -> {
                        pending(id, true)
                        attempts[id] = Press(attempt, true)
                    }
                    BuyState.Cancelled -> {
                        // A new sheet does not own a pending payment restored from another press.
                        if (press?.marked == true) {
                            // A failed delete may already have taken effect. Only retry the terminal event.
                            press.cancelling = true
                            pending(id, false)
                        }
                        attempts.remove(id)
                    }
                    is BuyState.Failed -> attempts.remove(id)
                    BuyState.Launching -> if (attempt == null) attempts.remove(id)
                    is Purchased, null -> Unit
                }
                if (!isCurrent()) return Failure(StoreFailure.Rejected)
            }
            val query = store.owned()
            if (!isCurrent()) return Failure(StoreFailure.Rejected)
            val rows = when (query) {
                is Failure -> return query
                is Value -> query.value.toList()
            }
            val ids = mutableSetOf<ProductId>()
            val tokens = mutableSetOf<String>()
            for (row in rows) {
                if (row.token.isBlank() || !tokens.add(row.token) || !ids.add(row.product)) {
                    return Failure(StoreFailure.Rejected)
                }
                val valid = verify(row)
                if (!isCurrent() || !valid) return Failure(StoreFailure.Rejected)
            }
            // A verified purchase ends its press. Only settlement may clear the marker from here.
            for (product in ids) attempts.remove(product)
            val proofs = rows.associate { it.product to Purchase(it.receipt, it.signature) }
            val decision = plan?.let {
                val before = disk.read()
                if (!isCurrent()) return Failure(StoreFailure.Rejected)
                it(before, ids.toSet())
            }
            if (!isCurrent() || (plan != null && decision == null)) return Failure(StoreFailure.Rejected)
            if (!disk.reconcile(proofs, decision?.removals.orEmpty())) return Failure(StoreFailure.Rejected)
            decision?.committed?.invoke()
            if (!isCurrent()) return Failure(StoreFailure.Rejected)
            val saved = disk.read()
            if (saved.purchased() != ids) return Failure(StoreFailure.Rejected)
            publishAfterAcknowledgement(rows, saved)
        } catch (_: IOException) {
            Failure(if (isCurrent()) StoreFailure.Error else StoreFailure.Rejected)
        }
    }

    private suspend fun publishAfterAcknowledgement(
        rows: List<Purchased>,
        saved: Entitlements,
    ): StoreResult<Entitlements> {
        for (row in rows) {
            if (!isCurrent()) return Failure(StoreFailure.Rejected)
            val known = acknowledged(row)
            if (!isCurrent()) return Failure(StoreFailure.Rejected)
            if (!known) {
                val result = store.acknowledge(row.token)
                if (!isCurrent()) return Failure(StoreFailure.Rejected)
                when (result) {
                    is Failure -> return result
                    is Value -> Unit
                }
            }
            pending(row.product, false)
        }
        if (!isCurrent()) return Failure(StoreFailure.Rejected)
        publish(saved)
        return if (isCurrent()) Value(saved) else Failure(StoreFailure.Rejected)
    }
}
