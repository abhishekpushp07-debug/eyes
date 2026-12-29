package studio.ui.hub.pay

import java.time.LocalDate
import studio.services.core.pay.ProductDetails
import studio.services.core.pay.ProductId
import studio.services.core.pay.StoreResult

/** One instance per title and session. The host supplies resolved lexicon entries and release facts. */
class OfferSheet(
    val words: Words,
    coverage: Map<Int, Set<ProductId>>,
    inBuild: Set<Int>,
    planned: Map<Int, LocalDate?>,
) {
    data class Words(
        val availableHeading: String,
        val plannedHeading: String,
        val datesNotPromised: String,
        val onePayment: String,
        val notSubscription: String,
        val restoreLink: String,
        val buyButton: String,
    )

    enum class Surface { TitlePage, Phone, Other }

    class Offer internal constructor(
        val product: ProductId,
        val available: List<Int>,
        val planned: Map<Int, LocalDate?>,
        val price: String? = null,
    ) {
        val buyEnabled get() = price != null
    }

    private val available = coverage.filterKeys { it in inBuild }.mapValues { it.value.toSet() }.toSortedMap()
    private val future = planned.filterKeys { it !in inBuild }.toSortedMap()
    private val plans = coverage.filterKeys { it in future }.mapValues { it.value.toSet() }

    var visible: Offer? = null
        private set

    fun pressPassRow(surface: Surface, episode: Int, product: ProductId): Offer? {
        if (surface != Surface.TitlePage || visible != null || product !in available[episode].orEmpty()) return null
        val today = available.filterValues { product in it }.keys.toList()
        val later = future.filterKeys { product in plans[it].orEmpty() }
        return Offer(product, today, later).also { visible = it }
    }

    // A response belongs to the particular opening, even when the same product is opened again.
    fun details(request: Offer, result: StoreResult<List<ProductDetails>>) {
        if (visible !== request || request.buyEnabled) return
        val row = (result as? StoreResult.Value)?.value?.singleOrNull()?.takeIf { it.id == request.product }
        val price = row?.formattedPrice?.takeIf { it.isNotBlank() }
        visible = Offer(request.product, request.available, request.planned, price)
    }

    fun dismiss() {
        visible = null
    }
}
