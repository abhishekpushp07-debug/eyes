package studio.services.core.access

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.UnitId
import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId
import studio.services.core.pay.TitleId

data class NeedsPass(val product: ProductId) : EpisodeAccess
data object UnknownAccessRow : NoNextReason

/** One selection on the service writer. Bind the exact session and its local entitlement file. */
class AccessReads(private val current: () -> Boolean, private val read: suspend () -> Entitlements) {
    private var latest: Any? = Any()

    /** Close before replacing progress or committing different ownership, even in the same session. */
    fun retire() {
        latest = null
    }

    /** Compute without effects. Publish the row and select delivery together in one non-reentrant turn. */
    suspend fun refresh(
        decide: (Entitlements) -> EpisodeAccess,
        publish: (EpisodeAccess, Entitlements) -> Unit,
    ): Boolean {
        val context = currentCoroutineContext()
        context.ensureActive()
        if (!current() || latest == null) return false
        val request = Any()
        latest = request
        val ownership = read()
        context.ensureActive()
        if (!current() || latest !== request) return false
        val row = decide(ownership)
        context.ensureActive()
        if (!current() || latest !== request) return false
        publish(row, ownership)
        return true
    }
}

/** Recheck the local selection and ownership on every read, even for an installed unit. */
fun AccessPolicy.access(
    title: TitleSnapshot,
    selected: UnitId,
    completed: Set<Pair<String, Int>>,
    delivery: AccessDelivery,
    ownership: Entitlements,
): EpisodeAccess {
    val id = TitleId(selected.title)
    if (title.handover is Handover.NoNext || delivery.unit != selected ||
        selected.chapter > 1 && completed.none { it.first == selected.title && it.second == selected.chapter - 1 } ||
        delivery.appTooOld || !delivery.released || ownership.covers(id, selected.chapter)
    ) return access(title, selected, completed, delivery)

    // No delivery or clock read on the pass path. Use the first product declared by the title.
    val product = ownership.productsFor(id, selected.chapter)?.firstOrNull()
        ?: return EpisodeAccess.Unavailable(UnknownAccessRow)
    return NeedsPass(product)
}

/** Apply on each new delivery selection, after the release filter and before choosing a target. */
fun Facts.withAccess(ownership: Entitlements): Facts {
    val id = TitleId(title)
    return copy(catalogue = catalogue.filterKeys { ownership.covers(id, it) })
}

/** On the writer, use current ownership even when a background event cannot replace current demand. */
fun DeliveryOwner.select(facts: Facts, ownership: Entitlements): DeliveryOwner.Wake? {
    val pending = wake
    if (pending != null && !ownership.covers(TitleId(pending.file.title), pending.file.chapter)) stop(pending)
    return select(facts.withAccess(ownership))
}
