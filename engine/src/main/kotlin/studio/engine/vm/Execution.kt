package studio.engine.vm

import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.adjustMeter
import studio.engine.world.append
import studio.engine.world.setFlag
import studio.script.model.ir.Body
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

    fun item(
        value: Item,
        mediaOrigin: MediaOrigin? = null,
    ) {
        world = world.append(value)
        emits.add(Emit.ItemAdded(world.context, value, mediaOrigin))
    }

    fun bubble(op: Op.Say) {
        if (op.at != null) world = world.copy(clock = op.at)
        val message = Item.Bubble(world.nextSeq, op.at ?: world.clock, op.from, op.body, op.meta)
        item(message, mediaOrigin(op))
    }

    /** A reply outcome has its own cursor. Its parent operation cannot name the reply's artwork. */
    private fun mediaOrigin(op: Op.Say): MediaOrigin? {
        val cursor = world.cursor
        if (op.body !is Body.Media || cursor.frame != null || pack.header.contentHash.isBlank()) return null
        if (pack.ops.getOrNull(cursor.pc) !== op) return null
        return MediaOrigin(world.episode, cursor.pc, pack.header.contentHash)
    }

    fun close(
        interaction: Int,
        reason: CloseReason,
    ) {
        val pending = world.pending
        val next =
            pending.copy(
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
    ) {
        close(interaction, CloseReason.CHOSEN)
        effects(option)
    }
}
