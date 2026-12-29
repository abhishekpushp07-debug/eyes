package studio.ui.hub.pay

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId
import studio.services.core.pay.RestorePurchases
import studio.services.core.pay.StoreFailure
import studio.services.core.pay.StoreResult

data class OwnedPass(val titleName: String, val productName: String)

enum class PurchasesAction { Restore, OrderHistoryAndRefunds }

/** One writer and one instance per settings visit and store session. Publish verified snapshots only. */
class PurchasesSection(
    catalogue: Map<ProductId, OwnedPass>,
    initial: Entitlements,
    private val current: () -> Boolean = { true },
) {
    class Restore internal constructor()

    /** Capture this handle when drawing the actions, before scheduling a tap. */
    inner class Controls internal constructor() {
        fun pressRestore(): Restore? = if (this === controls) this@PurchasesSection.pressRestore() else null

        suspend fun restore(purchases: RestorePurchases, publish: (Entitlements) -> Unit = {}) {
            if (this === controls) this@PurchasesSection.restore(purchases, publish)
        }

        fun openOrderHistoryAndRefunds(openStorePage: () -> Boolean) {
            if (this === controls) this@PurchasesSection.openOrderHistoryAndRefunds(openStorePage)
        }
    }

    var controls = Controls()
        private set
    private fun named(catalogue: Map<ProductId, OwnedPass>) =
        catalogue.filterValues { it.titleName.isNotBlank() && it.productName.isNotBlank() }

    private var names = named(catalogue)
    private var active: Restore? = null
    private var displayedIds: Set<ProductId>? = null
    private var retired = false
    // An idle session may be replaced without a callback before the next render.
    var rows: List<OwnedPass> = emptyList()
        get() = if (live()) field else emptyList()
        private set
    var status: String? = null
        get() = if (live()) field else null
        private set
    var historyError: String? = null
        get() = if (live()) field else null
        private set
    val actions: List<PurchasesAction> get() = if (live()) PurchasesAction.entries else emptyList()
    val help = listOf(
        "If payment is pending, the episodes will open when the store confirms it.",
        "If a pass is missing, switch to the store account you used and restore again.",
        "If the store is unreachable, check your connection and try again later."
    )

    init {
        ownership(initial)
    }

    /** Retire on the writer before leaving settings or switching accounts, even on same-account re-entry. */
    fun retire() {
        retired = true
        active = null
        displayedIds = null
        rows = emptyList()
        status = null
        historyError = null
    }

    private fun live(): Boolean {
        if (!retired && !current()) retire()
        return !retired
    }

    /** The host opens the store's fixed destination and reports whether it could launch. */
    fun openOrderHistoryAndRefunds(openStorePage: () -> Boolean) {
        if (!live()) return
        val origin = controls
        val opened = openStorePage()
        if (!live() || origin !== controls) return
        historyError = if (opened) null else "Could not open order history and refunds. Try again later."
    }

    fun replaceCatalogue(catalogue: Map<ProductId, OwnedPass>, snapshot: Entitlements) {
        if (!live()) return
        names = named(catalogue)
        displayedIds = null
        display(snapshot, restored = false)
    }

    fun ownership(snapshot: Entitlements) {
        if (live()) display(snapshot, restored = false)
    }

    private fun display(snapshot: Entitlements, restored: Boolean) {
        // Even equal purchase IDs can come from a replacement snapshot.
        controls = Controls()
        active = null
        val ids = snapshot.purchased()
        // A cached refresh must not erase the outcome of a failed or successful restore.
        if (!restored && ids == displayedIds && status != null) return
        displayedIds = ids
        rows = names.filterKeys { it in ids }.values.toList()
        val missing = rows.size != ids.size
        status = when {
            !restored && missing -> "Some pass names are unavailable."
            !restored -> null
            ids.isEmpty() -> "No passes found on this store account."
            ids.size == 1 && missing -> "Found one pass. Name unavailable."
            ids.size == 1 -> "Found one pass on this store account."
            rows.isEmpty() -> "Found ${ids.size} passes. Names unavailable."
            missing -> "Found ${ids.size} passes. Some names are unavailable."
            else -> "Found ${ids.size} passes on this store account."
        }
    }

    fun pressRestore(): Restore? {
        if (!live() || active != null) return null
        status = null
        return Restore().also { active = it }
    }

    /** Run on the section's writer. Independent ownership updates supersede a suspended query. */
    suspend fun restore(purchases: RestorePurchases, publish: (Entitlements) -> Unit = {}) {
        currentCoroutineContext().ensureActive()
        val request = pressRestore() ?: return
        try {
            val result = purchases.restore()
            currentCoroutineContext().ensureActive()
            if (!live() || active !== request) return
            when (result) {
                is StoreResult.Value -> {
                    display(result.value, restored = true)
                    publish(result.value)
                }
                is StoreResult.Failure -> if (result.reason == StoreFailure.Unavailable) restored(request, null)
                    else status = "Could not restore purchases. Try again later."
            }
        } finally {
            if (active === request) active = null
        }
    }

    // A failed query must never look like a successful query that found no passes.
    fun restored(request: Restore, found: Entitlements?) {
        if (!live() || active !== request) return
        if (found == null) {
            active = null
            status = "Could not reach the store. Try again later."
            return
        }
        display(found, restored = true)
    }
}
