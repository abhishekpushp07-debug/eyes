package studio.apps.chat.composer

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

/** Even a wholly revealed prefix can be held before an interaction may open. */
internal fun BottomRequest.directorScope(
    state: DirectorState,
    routedThread: ThreadId?,
): InteractionScope {
    val ready = state.allowsControls(OpContext.InThread(thread)) && state.awaitingChoice()
    return InteractionScope(routedThread, ready, state.revealed)
}

private fun DirectorState.awaitingChoice(): Boolean =
    mode == DirectorMode.IDLE && composing == null && draft == null && ready == null && silence == null
