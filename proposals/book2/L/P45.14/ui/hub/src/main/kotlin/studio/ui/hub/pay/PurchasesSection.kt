package studio.ui.hub.pay

import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId

data class OwnedPass(val titleName: String, val productName: String)

enum class PurchasesAction { Restore, OrderHistoryAndRefunds }

/** One writer and one settings session per store account. Only publish verified snapshots. */
class PurchasesSection(catalogue: Map<ProductId, OwnedPass>, initial: Entitlements) {
    class Restore internal constructor()

    private val names = catalogue.filterValues { it.titleName.isNotBlank() && it.productName.isNotBlank() }
    private var active: Restore? = null
    var rows: List<OwnedPass> = emptyList()
        private set
    var status: String? = null
        private set
    val actions = PurchasesAction.entries
    val help = listOf(
        "If payment is pending, the episodes will open when the store confirms it.",
        "If a pass is missing, switch to the store account you used and restore again.",
        "If the store is unreachable, check your connection and try again later."
    )

    init {
        ownership(initial)
    }

    fun ownership(snapshot: Entitlements) {
        active = null
        val ids = snapshot.purchased()
        rows = names.filterKeys { it in ids }.values.toList()
        status = if (rows.size == ids.size) null else "Some pass names are unavailable."
    }

    fun pressRestore(): Restore? {
        if (active != null) return null
        return Restore().also { active = it }
    }

    // A failed query must never look like a successful query that found no passes.
    fun restored(request: Restore, found: Entitlements?) {
        if (active !== request) return
        if (found == null) {
            active = null
            status = "Could not reach the store. Try again later."
            return
        }
        ownership(found)
        if (status == null) status = when (rows.size) {
            0 -> "No passes found on this store account."
            1 -> "Found one pass on this store account."
            else -> "Found ${rows.size} passes on this store account."
        }
    }
}
