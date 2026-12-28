package studio.ui.hub.pay

data class OwnedPass(val titleName: String, val productName: String)

enum class PurchasesAction { Restore, OrderHistoryAndRefunds }

// Inputs are resolved display names for this store account. Keep receipts outside the UI.
class PurchasesSection private constructor(owned: List<OwnedPass>, val status: String?) {
    constructor(owned: List<OwnedPass>) : this(owned, null)

    val rows = owned.toList()
    val actions = PurchasesAction.entries
    val help = listOf(
        "If payment is pending, the episodes will open when the store confirms it.",
        "If a pass is missing, switch to the store account you used and restore again.",
        "If the store is unreachable, check your connection and try again later."
    )

    // A failed query must never look like a successful query that found no passes.
    fun restored(found: List<OwnedPass>?): PurchasesSection {
        val line = when (found?.size) {
            null -> "Could not reach the store. Try again later."
            0 -> "No passes found on this store account."
            1 -> "Found one pass on this store account."
            else -> "Found ${found.size} passes on this store account."
        }
        return PurchasesSection(found ?: rows, line)
    }
}
