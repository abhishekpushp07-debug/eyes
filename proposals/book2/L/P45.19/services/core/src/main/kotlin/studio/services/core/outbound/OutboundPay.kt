package studio.services.core.outbound

import studio.services.core.pay.ProductId

enum class OutboundKind { CloudSave, AchievementUnlock, Purchase }

/** One per service writer. The shared Outbound gate consumes the press synchronously for Purchase only. */
class OutboundPay {
    private var binding: Any? = null
    private var pending: (() -> Boolean)? = null
    private var sending = false

    internal fun consumeBuyPress(): Boolean {
        val current = pending ?: return false
        pending = null
        return current()
    }

    // A delayed render from a retired session must not displace a newer Buy handler.
    fun <Offer : Any> bind(
        outbound: Outbound,
        offer: Offer,
        product: (Offer) -> ProductId,
        pressBuy: () -> Offer?,
        current: () -> Boolean,
        begin: suspend (ProductId) -> ((ProductId) -> Unit)?,
    ): suspend () -> Boolean {
        val previous = binding
        if (!current()) return { false }
        val id = product(offer)
        if (!current() || binding !== previous) return { false }
        val key = Any()
        binding = key
        var used = false
        fun active() = current() && binding === key
        return press@{
            if (used || sending || id.value.isBlank()) return@press false
            used = true
            if (!active() || pressBuy() !== offer || !active()) return@press false
            // Capture the attempt before admission. The writer may switch sessions or rebind while waiting.
            val launch = begin(id) ?: return@press false
            if (!active()) return@press false
            sending = true
            var live = true
            pending = ::active
            try {
                outbound.send(OutboundKind.Purchase) {
                    if (!live || pending != null || !active()) return@send false
                    live = false
                    launch(id)
                    true
                } == true
            } finally {
                live = false
                pending = null
                sending = false
            }
        }
    }
}
