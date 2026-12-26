package studio.engine.vm

import studio.engine.world.current
import studio.script.model.ir.Op

internal fun Execution.waitsForSend(op: Op): Boolean =
    op is Op.Say && op.from == world.player && !op.meta.dated && world.cursor.frame == null

/** The main instruction is visited exactly once, at acceptance. Outcome lines were chosen already. */
internal fun Execution.send(): String? {
    if (world.pending.interaction != null || world.pending.page != null) return "Another input is pending"
    val line = world.cursor.current(pack) as? Op.Say ?: return "No message waits to be sent"
    if (!waitsForSend(line)) return "Message does not require a send"
    if (publish) {
        visited.add(world.cursor.pc)
        origin = world.cursor.pc
    }
    bubble(line, consume = true)
    return null
}
