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
    private enum class Report { Found, Unreachable, Failed }
    private var report: Report? = null
    private var displayedIds = emptySet<ProductId>()
    private var retired = false
    private var openingHistory = false
    // An idle session may be replaced without a callback before the next render.
    private var passes = emptyList<OwnedPass>()
    val rows: List<OwnedPass> get() = if (live()) passes else emptyList()
    val status: String?
        get() {
            if (!live() || active != null) return null
            val count = displayedIds.size
            val named = passes.size
            return when (report) {
                null -> if (named < count) "Some pass names are unavailable." else null
                Report.Unreachable -> "Could not reach the store. Try again later."
                Report.Failed -> "Could not restore purchases. Try again later."
                Report.Found -> when {
                    count == 0 -> "No passes found on this store account."
                    count == 1 && named == 0 -> "Found one pass. Name unavailable."
                    count == 1 -> "Found one pass on this store account."
                    named == 0 -> "Found $count passes. Names unavailable."
                    named < count -> "Found $count passes. Some names are unavailable."
                    else -> "Found $count passes on this store account."
                }
            }
        }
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
        if (retired) return
        retired = true
        // Invalidate queued taps before they can enter restore on a cancelled visit.
        controls = Controls()
        active = null
        displayedIds = emptySet()
        passes = emptyList()
        report = null
        historyError = null
    }

    private fun live(): Boolean {
        if (!retired && !current()) retire()
        return !retired
    }

    /** The host opens the store's fixed destination and reports whether it could launch. */
    fun openOrderHistoryAndRefunds(openStorePage: () -> Boolean) {
        if (!live() || openingHistory) return
        val origin = controls
        openingHistory = true
        val opened = try {
            openStorePage()
        } finally {
            openingHistory = false
        }
        if (!live() || origin !== controls) return
        historyError = if (opened) null else "Could not open order history and refunds. Try again later."
    }

    /** A names-only repaint replaces the controls, but the same session still owns the running query. */
    fun updateNames(catalogue: Map<ProductId, OwnedPass>) {
        if (!live()) return
        names = named(catalogue)
        redraw()
    }

    fun replaceCatalogue(catalogue: Map<ProductId, OwnedPass>, snapshot: Entitlements) {
        if (!live()) return
        names = named(catalogue)
        display(snapshot, restored = false)
    }

    fun ownership(snapshot: Entitlements) {
        if (live()) display(snapshot, restored = false)
    }

    private fun display(snapshot: Entitlements, restored: Boolean) {
        // Even equal purchase IDs can come from a replacement snapshot.
        active = null
        val ids = snapshot.purchased()
        // Names can change independently of the verified purchases the report describes.
        report = when {
            restored -> Report.Found
            ids != displayedIds -> null
            else -> report
        }
        displayedIds = ids
        redraw()
    }

    private fun redraw() {
        controls = Controls()
        passes = names.filterKeys { it in displayedIds }.values.toList()
    }

    fun pressRestore(): Restore? = if (live()) beginRestore() else null

    private fun beginRestore(): Restore? {
        if (active != null) return null
        report = null
        return Restore().also { active = it }
    }

    /** Run on the section's writer. Independent ownership updates supersede a suspended query. */
    suspend fun restore(purchases: RestorePurchases, publish: (Entitlements) -> Unit = {}) {
        // Even the last handle of a retired or replaced visit must be inert during cancelled cleanup.
        if (!live()) return
        currentCoroutineContext().ensureActive()
        val request = beginRestore() ?: return
        try {
            val result = purchases.restore()
            currentCoroutineContext().ensureActive()
            if (!live() || active !== request) return
            when (result) {
                is StoreResult.Value -> {
                    display(result.value, restored = true)
                    publish(result.value)
                }
                is StoreResult.Failure -> finishWithoutSnapshot(
                    if (result.reason == StoreFailure.Unavailable) Report.Unreachable else Report.Failed
                )
            }
        } finally {
            if (active === request) finishWithoutSnapshot(null)
        }
    }

    // A tap queued while busy cannot become a retry after failure or cancellation.
    private fun finishWithoutSnapshot(outcome: Report?) {
        active = null
        report = outcome
        controls = Controls()
    }

    // A failed query must never look like a successful query that found no passes.
    fun restored(request: Restore, found: Entitlements?) {
        if (!live() || active !== request) return
        if (found == null) finishWithoutSnapshot(Report.Unreachable)
        else display(found, restored = true)
    }
}
