package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.world.Item
import studio.engine.world.OutcomeFrame
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

/** Debug and test checks. The VM does not call them on its release path. */
public object Invariants {
    public fun check(
        pack: EpisodePack,
        world: World,
    ): PersistentList<String> =
        buildList<String> {
            if (world.cursor.pc !in pack.ops.indices) add("pc")
            if (world.cursor.frame?.let { !validFrame(pack, world, it) } == true) add("frame")
            if (!validSequence(world)) add("sequence")
            if (!validPending(pack, world)) add("pending")
            if (world.pending.offers.keys
                    .any { it in world.inventory }
            ) {
                add("offered-and-held")
            }
            if (world.patience.values.any { it < NONE }) add("patience")
            if (world.status == Status.ENDED && world.result == null) add("ending-result")
        }.toPersistentList()

    private fun validFrame(
        pack: EpisodePack,
        world: World,
        frame: OutcomeFrame,
    ): Boolean {
        val choice = pack.interactions.getOrNull(frame.interaction) ?: return false
        val option = choice.options.getOrNull(frame.option) ?: return false
        if (frame.index !in option.outcome.indices) return false
        val pending = world.pending
        val preceding = pack.ops.getOrNull(world.cursor.pc.dec()) as? Op.Ask
        return pending.interaction == frame.interaction || frame.interaction in pending.optional ||
            preceding?.interaction == frame.interaction || frame.option in pending.attempt(frame.interaction).tried
    }

    private fun validSequence(world: World): Boolean {
        val seen = mutableSetOf<Int>()
        if (world.seq < NONE) return false
        return world.threads.all { (id, state) ->
            ordered(state.items, seen, world.seq) && world.validHistory(id, state.items)
        } &&
            world.timelines.values.all { items ->
                items.all { it.seq > NONE } && ordered(items, seen, world.seq)
            }
    }

    private fun World.validHistory(
        id: ThreadId,
        items: List<Item>,
    ): Boolean {
        if (items.isEmpty() || items.first().seq > NONE) return true
        val thread = cast.threads.firstOrNull { it.id == id } ?: return false
        if (!thread.preexisting && thread.kind != ThreadKind.ARCHIVE) return false
        return items.asSequence().takeWhile { it.seq < NONE }.all { item ->
            item is Item.Bubble && item.body is Body.Text && item.at != null &&
                cast.contacts.any { it.id == item.from }
        }
    }

    private fun ordered(
        items: List<Item>,
        seen: MutableSet<Int>,
        last: Int,
    ): Boolean {
        var previous: Int? = null
        for (item in items) {
            if (item.seq == NONE || item.seq > last || !seen.add(item.seq)) return false
            if (previous != null && item.seq <= previous) return false
            previous = item.seq
        }
        return true
    }

    private fun validPending(
        pack: EpisodePack,
        world: World,
    ): Boolean {
        val pending = world.pending
        return pending.interaction?.let { it in pack.interactions.indices } != false &&
            pending.page?.let { it in pack.pages.indices } != false &&
            pending.optional.all { it in pack.interactions.indices } &&
            pending.attempts.all { (interaction, record) ->
                val choice = pack.interactions.getOrNull(interaction)
                choice != null && record.tried.all { it in choice.options.indices }
            }
    }

    private const val NONE = 0
}
