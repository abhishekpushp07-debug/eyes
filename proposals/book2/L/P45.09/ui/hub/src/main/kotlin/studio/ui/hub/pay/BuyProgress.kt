package studio.ui.hub.pay

import studio.services.core.pay.BuyState
import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId
import studio.services.core.pay.StoreFailure

/** One title-page pass row. Only verified local ownership can replace it with the delivery row. */
class BuyProgress(
    private val product: ProductId,
    private val confirming: String,
    private val reason: (StoreFailure) -> String,
) {
    enum class Action { Offer, Retry, Delivery, None }

    data class Row(val action: Action, val line: String? = null)

    var row = Row(Action.Offer)
        private set
    private var active: OfferSheet.Offer? = null

    fun pressBuy(sheet: OfferSheet): OfferSheet.Offer? {
        if (row.action != Action.Offer && row.action != Action.Retry) return null
        val offer = sheet.visible ?: return null
        if (!offer.buyEnabled || offer.product != product) return null
        sheet.dismiss()
        active = offer
        row = Row(Action.None)
        return offer
    }

    fun update(attempt: OfferSheet.Offer, state: BuyState) {
        if (active !== attempt) return
        row = when (state) {
            BuyState.Launching -> return
            BuyState.Pending -> Row(Action.None, confirming)
            is BuyState.Purchased -> if (state.product == product) Row(Action.None, confirming)
                else Row(Action.Retry, reason(StoreFailure.Error))
            BuyState.Cancelled -> Row(Action.Offer)
            is BuyState.Failed -> Row(Action.Retry, reason(state.reason))
        }
        active = null
    }

    fun ownership(snapshot: Entitlements) {
        if (product in snapshot.owned()) {
            active = null
            row = Row(Action.Delivery)
        } else if (row.action == Action.Delivery) {
            row = Row(Action.Offer)
        }
    }
}
