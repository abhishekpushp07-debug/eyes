package studio.engine.place

import studio.engine.session.SessionState
import studio.engine.vm.matchingOption
import studio.engine.vm.selection
import studio.script.model.ir.Target

/**
 * Whether the open question had this answer before. No answer is taken twice, and the refusal tells the screen nothing,
 * so the screen asks here first and says it in its own words.
 */
public fun Places.answered(
    state: SessionState,
    target: Target,
): Boolean {
    val index = state.interaction?.takeIf { state.decisionContext != null }?.index ?: return false
    val asked =
        state.view.pack
            ?.interactions
            ?.getOrNull(index) ?: return false
    val world = state.view.raw
    val option = world.selection(target)?.let(asked::matchingOption) ?: return false
    return option in world.pending.attempt(index).tried
}
