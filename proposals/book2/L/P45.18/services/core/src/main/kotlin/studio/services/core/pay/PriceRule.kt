package studio.services.core.pay

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Collect afresh per offer. Clear the old display before the store can suspend. */
fun Store.offerPrice(id: ProductId): Flow<String?> = flow {
    emit(null)
    when (val result = details(listOf(id))) {
        is StoreResult.Failure -> Unit
        is StoreResult.Value -> {
            val item = result.value.singleOrNull() ?: return@flow
            if (item.id == id && item.formattedPrice.isNotBlank()) emit(item.formattedPrice)
        }
    }
}
