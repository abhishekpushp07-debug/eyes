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
    private val pending = mutableSetOf<ProductId>()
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
        emit(BuyState.Launching)
        val result = when (id) {
            !in catalogue -> BuyState.Failed(StoreFailure.ItemUnavailable)
            in purchases -> BuyState.Failed(StoreFailure.AlreadyOwned)
            in pending -> BuyState.Pending
            else -> outcomes.removeFirstOrNull() ?: BuyState.Failed(StoreFailure.Error)
        }
        when (result) {
            BuyState.Launching -> error("script a terminal result")
            BuyState.Pending -> pending += id
            is Purchased -> {
                require(result.product == id)
                purchases[id] = result
            }
            BuyState.Cancelled, is BuyState.Failed -> Unit
        }
        emit(result)
    }

    fun settle(receipt: Purchased) {
        require(pending.remove(receipt.product))
        purchases[receipt.product] = receipt
    }

    fun revoke(id: ProductId) {
        pending.remove(id)
        purchases.remove(id)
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
