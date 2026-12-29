package studio.engine.vm

import studio.engine.world.Item
import studio.script.model.ir.OptionDef

/** A spoken option already begins with the compiled player's bubble. */
internal fun Execution.playerLine(
    option: OptionDef,
    answer: Input.Choose? = null,
) {
    if (world.showActions && option.say == null) {
        item(Item.PlayerAction(world.nextSeq, world.clock, option.label, option.glyph), answer = answer)
    }
}
