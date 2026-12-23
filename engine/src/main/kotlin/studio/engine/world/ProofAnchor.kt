package studio.engine.world

import studio.engine.vm.searchableText
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.ir.Anchor

private const val INITIAL_REVEAL = 0

/** Search the visible prefix of the named thread, newest first. History is visible before the first reveal. */
public fun World.resolveAnchor(
    anchor: Anchor,
    revealedThrough: Int = seq,
): Item.Bubble? = AnchorLookup.parse(anchor)?.latest(this, revealedThrough, contactsOnly = false)

/** A quoted player line is searchable, but only a contact can answer a proof. */
internal class AnchorLookup private constructor(
    val thread: ThreadId,
    private val fragment: String?,
) {
    fun latest(
        world: World,
        revealedThrough: Int,
        contactsOnly: Boolean,
    ): Item.Bubble? {
        val through = revealedThrough.coerceAtLeast(INITIAL_REVEAL)
        val requireContact = contactsOnly || fragment == null
        return world.threads[thread]?.items?.lastOrNull { item ->
            item is Item.Bubble && item.seq <= through &&
                (!requireContact || item.from != world.player) &&
                (fragment == null || fragment in Fold.normalize(item.searchableText()))
        } as? Item.Bubble
    }

    companion object {
        fun parse(anchor: Anchor): AnchorLookup? =
            when (anchor) {
                is Anchor.LastFromContact -> {
                    AnchorLookup(anchor.thread, null)
                }

                is Anchor.ByText -> {
                    val key = Fold.normalize(anchor.fragment)
                    if (key.isEmpty()) null else AnchorLookup(anchor.thread, key)
                }
            }
    }
}
