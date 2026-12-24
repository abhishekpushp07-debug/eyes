package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentSet
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.OpContext

// Timelines are append-only. Comparing the tail avoids walking a long unchanged prefix.
internal fun sameTimeline(
    old: Timeline,
    next: Timeline,
): Boolean =
    old.items.size == next.items.size && old.items.lastOrNull() === next.items.lastOrNull() &&
        old.typing == next.typing && old.composing == next.composing &&
        old.ready == next.ready && old.draft == next.draft

internal fun SessionState.releasingBeats(ctx: OpContext.InThread): PersistentList<String>? {
    val prefix = director.threadBeats ?: return null
    if (ctx.id != prefix.thread || director.focus != ctx) return null
    return prefix.released.takeUnless { director.locked || director.gate != null }
}

internal fun SessionState.visiblePins(): Pins {
    val world = view.raw
    val inventory = world.inventory
    // A carried pin's sequence belongs to an earlier episode and can collide with any item here.
    val visible =
        inventory.pins.filterNot { (id, pin) ->
            val seq = pin.grantedSeq
            seq > view.revealed && seq <= world.seq &&
                (
                    world.threads.values.any { it.items.drops(id, seq) } ||
                        world.timelines.values.any { it.drops(id, seq) }
                )
        }
    // A bookmark can survive an episode change. Its old sequence alone cannot identify a visible item.
    val saved =
        inventory.playerPins.removingAll { pin ->
            pin.episode != world.episode.episode || pin.seq > view.revealed ||
                view.items(OpContext.InThread(pin.thread)).binarySearchBy(pin.seq) { it.seq } < START
        }
    return Pins(visible.keys.toPersistentSet(), view.offers.keys.toPersistentSet(), saved)
}

private fun List<Item>.drops(
    id: PinId,
    seq: Int,
): Boolean = (getOrNull(binarySearchBy(seq) { it.seq }) as? Item.PinDrop)?.pin == id

private const val START = 0
