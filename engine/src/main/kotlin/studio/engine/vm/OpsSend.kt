package studio.engine.vm

import studio.engine.MAX_OPS_PER_INPUT
import studio.engine.world.current
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.PhoneTurns

internal fun Execution.waitsForSend(op: Op): Boolean =
    op is Op.Say && op.from == world.player && !op.meta.dated && !op.meta.sendsItself &&
        world.cursor.frame == null && away == null

internal fun EpisodePack.away(operation: Int): PhoneTurns.Away? = PhoneTurns.TABLE.of(this)?.away(operation)

/** The block that the next line belongs to when it came, or was sent, while the phone lay away. */
internal val Execution.away: PhoneTurns.Away?
    get() = if (world.cursor.frame == null) pack.away(world.cursor.pc) else null

/** For a row without a time of its own. In what came meanwhile it is the last one written there, not the story's. */
internal val Execution.minute: StoryInstant?
    get() {
        val block = away ?: return world.clock
        return (world.cursor.pc downTo block.from).firstNotNullOfOrNull { pack.ops[it].at } ?: world.clock
    }

private val Op.at: StoryInstant?
    get() =
        when (this) {
            is Op.Say -> at
            is Op.Sys -> at
            is Op.Narrate -> at
            is Op.Scene -> at
            else -> null
        }

/** The main instruction is visited exactly once, at acceptance. Outcome lines were chosen already. */
internal fun Execution.send(): String? {
    if (world.pending.interaction != null || world.pending.page != null) return "Another input is pending"
    val line = world.cursor.current(pack) as? Op.Say ?: return "No message waits to be sent"
    if (!waitsForSend(line)) return "Message does not require a send"
    if (publish) {
        visited.add(world.cursor.pc)
        origin = world.cursor.pc
    } else if (groupDeliveries) {
        // The accepted send is an input. Only the following deliveries spend the new instruction budget.
        val count = historyLines(MAX_OPS_PER_INPUT.inc(), line)
        if (count > NO_DELIVERIES) {
            deliveredAfterSend = count.dec()
            return null
        }
    }
    bubble(line, consume = true)
    return null
}
