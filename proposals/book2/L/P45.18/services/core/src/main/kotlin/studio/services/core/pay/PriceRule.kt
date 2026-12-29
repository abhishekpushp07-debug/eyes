package studio.services.core.pay

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private suspend fun Store.offerDetails(id: ProductId): ProductDetails? = when (val result = details(listOf(id))) {
    is StoreResult.Failure -> null
    is StoreResult.Value -> result.value.singleOrNull()?.takeIf { it.id == id && it.formattedPrice.isNotBlank() }
}

/** A single lookup. A collector by itself cannot withdraw a price once the flow ends. */
fun Store.offerPrice(id: ProductId): Flow<String?> = flow {
    emit(null)
    offerDetails(id)?.let { emit(it.formattedPrice) }
}

/** One writer, foreground host and exact store session. Retire before leaving the foreground. */
class PriceRule(private val store: Store, private val current: () -> Boolean) {
    private var active: Opening? = null
    private var retired = false

    private fun live(): Boolean {
        if (!retired && !current()) retire()
        return !retired
    }

    fun retire() {
        retired = true
        active?.dismiss()
    }

    /** Bind withdrawal to this opening's sheet and restore controls, synchronously on the writer. */
    fun open(id: ProductId, withdraw: () -> Unit): Opening? {
        if (!live() || active != null) return null
        return Opening(id, withdraw).also { active = it }
    }

    inner class Opening internal constructor(private val id: ProductId, private var withdraw: (() -> Unit)?) {
        private var started = false
        var details: ProductDetails? = null
            get() = if (active === this && live()) field else null
            private set

        suspend fun load() {
            currentCoroutineContext().ensureActive()
            if (active !== this || !live() || started) return
            started = true
            val reply = store.offerDetails(id)
            currentCoroutineContext().ensureActive()
            if (active === this && live()) details = reply
        }

        fun dismiss() {
            if (active !== this) return
            active = null
            details = null
            val clear = withdraw
            withdraw = null
            clear?.invoke()
        }
    }
}
