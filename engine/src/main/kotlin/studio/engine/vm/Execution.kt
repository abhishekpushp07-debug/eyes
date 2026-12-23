package studio.engine.vm

import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.adjustMeter
import studio.engine.world.append
import studio.engine.world.setFlag
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef

/** One call owns this accumulator. Its inputs and published results are immutable. */
internal class Execution(
    val pack: EpisodePack,
    val start: World,
) {
    var world = start
    val emits = mutableListOf<Emit>()
    val visited = mutableListOf<Int>()
    var block: Block? = null

    fun item(value: Item) {
        world = world.append(value)
        emits.add(Emit.ItemAdded(world.context, value))
    }

    fun bubble(op: Op.Say) {
        if (op.at != null) world = world.copy(clock = op.at)
        item(Item.Bubble(world.nextSeq, op.at ?: world.clock, op.from, op.body, op.meta))
    }

    fun attempt(
        index: Int,
        option: Int?,
        pin: PinId? = null,
    ) {
        val pending = world.pending
        val previous = pending.attempt(index)
        val next =
            previous.copy(
                tries = previous.tries.inc(),
                tried = if (option == null) previous.tried else previous.tried.adding(option),
                pins = if (pin == null) previous.pins else previous.pins.adding(pin),
            )
        world = world.copy(pending = pending.update(index, next))
    }

    fun close(
        interaction: Int,
        reason: CloseReason,
        option: Int? = null,
    ) {
        val pending = world.pending
        val state =
            when (reason) {
                CloseReason.CHOSEN -> AttemptState.RESOLVED
                CloseReason.EXHAUSTED -> AttemptState.EXHAUSTED
                CloseReason.EXPIRED, CloseReason.DISMISSED -> AttemptState.EXPIRED
                CloseReason.TIMED_OUT -> AttemptState.TIMED_OUT
            }
        val record = pending.attempt(interaction).copy(state = state, settled = option)
        val next =
            pending.update(interaction, record).copy(
                interaction = pending.interaction?.takeUnless { it == interaction },
                optional = pending.optional.removing(interaction),
            )
        world = world.copy(pending = next)
        emits.add(Emit.Closed(interaction, reason))
    }

    fun effects(option: OptionDef) {
        for (flag in option.flags) {
            val change = world.setFlag(flag)
            world = change.world
            change.emit?.let { emits.add(Emit.FlagSet(it)) }
        }
        for (delta in option.meters) {
            val change = world.adjustMeter(delta.meter, delta.delta)
            world = change.world
            change.emit?.let { emits.add(Emit.MeterChanged(it.meter, it.from, it.to)) }
        }
    }

    fun choose(
        interaction: Int,
        option: OptionDef,
        index: Int,
    ) {
        close(interaction, CloseReason.CHOSEN, index)
        effects(option)
    }
}
