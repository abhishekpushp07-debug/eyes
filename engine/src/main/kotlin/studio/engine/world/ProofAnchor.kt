package studio.engine.world

import studio.kernel.Fold
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body

private const val INITIAL_REVEAL = 0

/** Search the visible prefix of the named thread, newest first. History is visible before the first reveal. */
public fun World.resolveAnchor(
    anchor: Anchor,
    revealedThrough: Int = seq,
): Item.Bubble? {
    val through = revealedThrough.coerceAtLeast(INITIAL_REVEAL)
    val thread =
        when (anchor) {
            is Anchor.ByText -> anchor.thread
            is Anchor.LastFromContact -> anchor.thread
        }
    val items = threads[thread]?.items ?: return null
    val fragment = (anchor as? Anchor.ByText)?.let { Fold.normalize(it.fragment) }
    if (fragment != null && fragment.isEmpty()) return null
    return items.lastOrNull { item ->
        item is Item.Bubble && item.seq <= through &&
            if (fragment == null) item.from != player else fragment in Fold.normalize(item.body.anchorText())
    } as? Item.Bubble
}

private fun Body.anchorText(): String =
    when (this) {
        is Body.Text -> text
        is Body.Media -> caption
        is Body.Forward -> what
        is Body.Doc -> name
    }
