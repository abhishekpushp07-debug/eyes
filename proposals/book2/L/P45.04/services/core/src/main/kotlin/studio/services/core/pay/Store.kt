package studio.services.core.pay

import kotlinx.coroutines.flow.Flow

data class ProductDetails(val id: ProductId, val name: String, val formattedPrice: String)

enum class StoreFailure { Unavailable, ItemUnavailable, AlreadyOwned, NotOwned, Rejected, Error }

sealed interface StoreResult<out T> {
    data class Value<T>(val value: T) : StoreResult<T>
    data class Failure(val reason: StoreFailure) : StoreResult<Nothing>
}

sealed interface BuyState {
    data object Launching : BuyState
    data object Pending : BuyState
    data class Purchased(
        val product: ProductId,
        val receipt: String,
        val signature: String,
        val token: String,
    ) : BuyState
    data object Cancelled : BuyState
    data class Failed(val reason: StoreFailure) : BuyState
}

interface Store {
    suspend fun details(ids: List<ProductId>): StoreResult<List<ProductDetails>>
    fun buy(id: ProductId): Flow<BuyState>
    suspend fun owned(): StoreResult<List<BuyState.Purchased>>
    suspend fun acknowledge(token: String): StoreResult<Unit>
}
