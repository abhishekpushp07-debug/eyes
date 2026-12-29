package studio.engine.vm

import studio.engine.world.Item
import studio.script.model.ir.OptionDef

/**
 * A spoken option already begins with the compiled player's bubble. The way of a message leaves nothing but the message:
 * its name in the conversation would tell whoever reads along where the words went.
 */
internal fun Execution.playerLine(
    option: OptionDef,
    answer: Input.Choose? = null,
) {
    if (answer != null && pack.interactions[answer.interaction].tool == "channel") return
    if (world.showActions && option.say == null) {
        item(Item.PlayerAction(world.nextSeq, world.clock, option.label, option.glyph), answer = answer)
    }
}
