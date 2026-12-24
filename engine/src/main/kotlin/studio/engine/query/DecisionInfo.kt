package studio.engine.query

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.choiceDirection

/** Only the last hint that was actually journaled is available to the renderer. */
public class DecisionInfo internal constructor(
    public val heavy: Boolean,
    public val remaining: Int,
    public val revealed: String?,
)

public fun SessionState.decisionInfo(request: InteractionView): DecisionInfo? {
    if (status != SessionStatus.PLAYING || director.locked || director.gate != null || request != interaction) {
        return null
    }
    val fields = view.pack?.choiceDirection(request.index) ?: return null
    val hints = fields["hints"] as? JsonArray
    val revealed = (hints?.getOrNull(request.hints.dec()) as? JsonPrimitive)?.content
    val count = (hints?.size ?: 0) - request.hints
    return DecisionInfo((fields["weight"] as? JsonPrimitive)?.content == "heavy", count.coerceAtLeast(0), revealed)
}
