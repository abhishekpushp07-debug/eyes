package studio.surfaces.card

import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.script.model.ir.OpContext

/**
 * Keep the origin that the phone follows on acceptance. No card can be remounted for a partial
 * reveal, a stale request or a director that has yet to release the last beat of the outcome.
 */
internal fun SessionState.outcomeOrigin(request: InteractionView): OpContext? {
    if (interaction != request || view.revealed != director.revealed) return null
    return decisionContext
}
