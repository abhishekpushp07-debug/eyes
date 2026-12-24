package studio.engine.vm

import studio.engine.world.outcome

/** Optional answers may arrive at a different stop. Only the matching ask consumes the current op. */
internal fun Execution.answer(
    index: Int,
    option: Int,
    retry: Boolean,
) {
    val selected = pack.interactions[index].options[option]
    effects(selected)
    if (!retry) close(index, CloseReason.CHOSEN, option)
    playerLine(selected)
    val cursor = world.cursor.outcome(pack, index, option)
    world = world.copy(cursor = if (retry) cursor.copy(pc = world.cursor.pc) else cursor)
}
