package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorState
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.engine.world.PinState
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

// Timelines are append-only. Comparing the tail avoids walking a long unchanged prefix.
internal fun sameTimeline(
    old: Timeline,
    next: Timeline,
): Boolean =
    old.items.size == next.items.size && old.items.lines.lastOrNull() === next.items.lines.lastOrNull() &&
        old.typing == next.typing && old.composing == next.composing &&
        old.ready == next.ready && old.draft == next.draft

internal fun SessionState.releasingBeats(ctx: OpContext.InThread): PersistentList<String>? {
    val prefix = director.threadBeats ?: return null
    if (ctx.id != prefix.thread || director.focus != ctx) return null
    return prefix.released.takeUnless { director.locked || director.gate != null }
}

internal fun Flow<SessionState>.header(thread: ThreadId): Flow<Pair<Timeline, DirectorState.PeerStatus?>> {
    val context = OpContext.InThread(thread)
    return map { state -> state.timeline(context) to state.director.presence[thread] }
        .distinctUntilChanged { old, next -> old.second == next.second && sameTimeline(old.first, next.first) }
}

internal fun SessionState.conversation(context: OpContext.InThread): Selectors.Conversation =
    Selectors.Conversation(timeline(context), releasingBeats(context))

internal fun Flow<SessionState>.conversation(thread: ThreadId): Flow<Selectors.Conversation> {
    val context = OpContext.InThread(thread)
    return map { it.conversation(context) }
        .distinctUntilChanged { old, next ->
            old.releasing === next.releasing && sameTimeline(old.timeline, next.timeline)
        }
}

internal fun SessionState.visiblePins(): Pins {
    val world = view.raw
    val inventory = world.inventory
    // A carried pin's sequence belongs to an earlier episode and can collide with any item here.
    val visible =
        inventory.pins.filterNot { (id, pin) ->
            pin.grantedSeq.let { it > view.revealed && it <= world.seq } && world.handed(id, pin)
        }
    // A bookmark can survive an episode change. Its old sequence alone cannot identify a visible item.
    val saved =
        inventory.playerPins.removingAll { pin ->
            pin.episode != world.episode.episode || pin.seq > view.revealed ||
                view.items(OpContext.InThread(pin.thread)).binarySearchBy(pin.seq) { it.seq } < START
        }
    return Pins(visible.keys.toPersistentSet(), view.offers.keys.toPersistentSet(), saved, viewState.player.names)
}

/** Whether he was handed the pin in this episode. The row of that number says so, and a carried one has none here. */
internal fun World.handed(
    id: PinId,
    pin: PinState,
): Boolean =
    threads.values.any { it.items.drops(id, pin.grantedSeq) } || timelines.values.any { it.drops(id, pin.grantedSeq) }

private fun List<Item>.drops(
    id: PinId,
    seq: Int,
): Boolean = (getOrNull(binarySearchBy(seq) { it.seq }) as? Item.PinDrop)?.pin == id

private const val START = 0
