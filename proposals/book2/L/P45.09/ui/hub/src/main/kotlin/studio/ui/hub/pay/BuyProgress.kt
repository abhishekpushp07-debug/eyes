package studio.ui.hub.pay

import studio.services.core.pay.BuyState
import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId
import studio.services.core.pay.StoreFailure

/** One title-page pass row. Only verified local ownership can replace it with the delivery row. */
class BuyProgress(
    private val product: ProductId,
    private val confirming: String,
    restoredPending: ProductId? = null,
    private val reason: (StoreFailure) -> String,
) {
    enum class Action { Offer, Retry, Delivery, None }

    data class Row(val action: Action, val line: String? = null)

    private val restored = if (restoredPending == product) Row(Action.None, confirming) else null
    var row = restored ?: Row(Action.Offer)
        private set
    private var active: OfferSheet.Offer? = null

    /** Capture this opening's row before requesting authoritative cancellation of a restored payment. */
    fun cancelPending(id: ProductId, marker: Row) {
        if (id == product && marker === restored && row === marker) row = Row(Action.Offer)
    }

    /** Capture the offer when rendering Buy. An old press cannot consume a new price or retry. */
    fun pressBuy(sheet: OfferSheet, offer: OfferSheet.Offer): OfferSheet.Offer? {
        if (row.action != Action.Offer && row.action != Action.Retry) return null
        if (sheet.visible !== offer || !offer.buyEnabled || offer.product != product) return null
        sheet.dismiss()
        active = offer
        row = Row(Action.None)
        return offer
    }

    fun update(attempt: OfferSheet.Offer, state: BuyState) {
        if (active !== attempt) return
        if (row.line != null && state != BuyState.Cancelled) {
            if (state is BuyState.Failed) active = null
            return
        }
        row = when (state) {
            BuyState.Launching -> return
            BuyState.Pending -> Row(Action.None, confirming)
            is BuyState.Purchased -> if (state.product == product) Row(Action.None, confirming)
                else Row(Action.Retry, reason(StoreFailure.Error))
            BuyState.Cancelled -> Row(Action.Offer)
            is BuyState.Failed -> Row(Action.Retry, reason(state.reason))
        }
        if (state != BuyState.Pending) active = null
    }

    fun ownership(snapshot: Entitlements) {
        val confirmingPayment = row.action == Action.None && row.line != null
        if (product in (if (confirmingPayment) snapshot.purchased() else snapshot.owned())) {
            active = null
            row = Row(Action.Delivery)
        } else if (row.action == Action.Delivery) {
            row = Row(Action.Offer)
        }
    }
}
