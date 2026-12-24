package studio.engine.query

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.choiceDirection

public typealias DecisionInfo = InteractionView.DecisionInfo

internal fun SessionState.visibleDecisionInfo(request: InteractionView): DecisionInfo? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null || request != interaction) {
        return null
    }
    val fields = view.pack?.choiceDirection(request.index) ?: return null
    val hints = fields["hints"] as? JsonArray
    val revealed = (hints?.getOrNull(request.hints.dec()) as? JsonPrimitive)?.content
    val count = (hints?.size ?: NO_HINTS) - request.hints
    return DecisionInfo(
        (fields["weight"] as? JsonPrimitive)?.content == "heavy",
        count.coerceAtLeast(NO_HINTS),
        revealed,
    )
}

private const val NO_HINTS = 0
