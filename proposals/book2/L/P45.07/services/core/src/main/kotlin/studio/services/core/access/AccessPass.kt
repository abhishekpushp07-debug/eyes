package studio.services.core.access

import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.UnitId
import studio.services.core.pay.Entitlements
import studio.services.core.pay.ProductId
import studio.services.core.pay.TitleId

data class NeedsPass(val product: ProductId) : EpisodeAccess
data object UnknownAccessRow : NoNextReason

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
