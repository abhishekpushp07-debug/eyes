package studio.services.core.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

/** Keep this single-writer fixture alive while destroying and recreating the synthetic host. */
class FakeStore(products: List<ProductDetails>) : Store {
    private val catalogue = products.associateBy { it.id }
    private val purchases = mutableMapOf<ProductId, Purchased>()
    class PendingAttempt internal constructor()
    private val pending = mutableMapOf<ProductId, PendingAttempt>()
    private val revocations = mutableMapOf<ProductId, Any>()
    private val acknowledged = mutableSetOf<String>()
    val outcomes = ArrayDeque<BuyState>()
    val acknowledgements: Set<String> get() = acknowledged.toSet()
    var failure: StoreFailure? = null

    override suspend fun details(ids: List<ProductId>): StoreResult<List<ProductDetails>> {
        failure?.let { return Failure(it) }
        if (ids.any { it !in catalogue }) return Failure(StoreFailure.ItemUnavailable)
        return Value(ids.map(catalogue::getValue))
    }

    override fun buy(id: ProductId): Flow<BuyState> = flow {
        val reason = failure
        if (reason != null) {
            emit(BuyState.Failed(reason))
            return@flow
        }
        val before = revocations[id]
        emit(BuyState.Launching)
        if (before !== revocations[id]) {
            emit(BuyState.Failed(StoreFailure.Rejected))
            return@flow
        }
        val result = when (id) {
            !in catalogue -> BuyState.Failed(StoreFailure.ItemUnavailable)
            in purchases -> BuyState.Failed(StoreFailure.AlreadyOwned)
            in pending -> BuyState.Pending
            else -> outcomes.removeFirstOrNull() ?: BuyState.Failed(StoreFailure.Error)
        }
        when (result) {
            BuyState.Launching -> error("script a terminal result")
            BuyState.Pending -> if (id !in pending) pending[id] = PendingAttempt()
            is Purchased -> {
                require(result.product == id)
                purchases[id] = result
            }
            BuyState.Cancelled, is BuyState.Failed -> Unit
        }
        emit(result)
    }

    fun pendingAttempt(id: ProductId): PendingAttempt? = pending[id]

    /** Capture the handle on Pending. Never look it up anew when delivering a delayed result. */
    fun settle(attempt: PendingAttempt, receipt: Purchased): Boolean {
        if (pending[receipt.product] !== attempt) return false
        pending.remove(receipt.product)
        purchases[receipt.product] = receipt
        return true
    }

    /** Existing single-attempt scripts only. Following revocation the product alone is ambiguous. */
    fun settle(receipt: Purchased) {
        require(receipt.product !in revocations)
        require(settle(requireNotNull(pending[receipt.product]), receipt))
    }

    fun revoke(id: ProductId) {
        if (id !in catalogue) return
        revocations[id] = Any()
        pending.remove(id)
        purchases.remove(id)?.let { acknowledged.remove(it.token) }
    }

    override suspend fun owned(): StoreResult<List<Purchased>> =
        failure?.let(::Failure) ?: Value(purchases.values.toList())

    override suspend fun acknowledge(token: String): StoreResult<Unit> {
        failure?.let { return Failure(it) }
        if (purchases.values.none { it.token == token }) return Failure(StoreFailure.NotOwned)
        acknowledged += token
        return Value(Unit)
    }
}
