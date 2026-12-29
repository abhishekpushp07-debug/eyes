package studio.services.core.outbound

import studio.services.core.pay.ProductId

enum class OutboundKind { CloudSave, AchievementUnlock, Purchase }

/** One per service writer. The shared Outbound gate consumes the press synchronously for Purchase only. */
class OutboundPay {
    private var binding: Any? = null
    private var pending = false
    private var sending = false

    internal fun consumeBuyPress(): Boolean {
        if (!pending) return false
        pending = false
        return true
    }

    // Bind once per enabled offer. Only the latest binding can call the Buy button handler.
    fun <Offer : Any> bind(
        outbound: Outbound,
        offer: Offer,
        product: (Offer) -> ProductId,
        pressBuy: () -> Offer?,
        launch: (ProductId) -> Unit,
    ): () -> Boolean {
        val id = product(offer)
        val key = Any()
        binding = key
        return press@{
            if (binding !== key || sending || id.value.isBlank()) return@press false
            binding = null
            if (pressBuy() !== offer) return@press false
            sending = true
            var live = true
            pending = true
            try {
                outbound.send(OutboundKind.Purchase) {
                    if (!live || pending) return@send false
                    live = false
                    launch(id)
                    true
                } == true
            } finally {
                live = false
                pending = false
                sending = false
            }
        }
    }
}
