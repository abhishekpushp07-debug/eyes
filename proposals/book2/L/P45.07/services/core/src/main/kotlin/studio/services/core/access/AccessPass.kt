package studio.services.core.access

import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.pay.Entitlements
import studio.services.core.pay.TitleId

/** Apply on each new delivery selection, after the release filter and before choosing a target. */
fun Facts.withAccess(ownership: Entitlements): Facts {
    val id = TitleId(title)
    return copy(catalogue = catalogue.filterKeys { ownership.covers(id, it) })
}
