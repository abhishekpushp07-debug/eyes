package studio.engine.field

import studio.engine.query.Field
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.Order
import studio.script.model.story.fieldScene
import studio.script.model.story.play

/** The scene of the question that is open in this frame. */
internal fun SessionState.openField(): FieldScene? = interaction?.let { view.pack?.fieldScene(it.index) }

/** What he has kept for the open question, half finished or given. */
internal fun SessionState.keptOrder(): Order? = ordering()?.target?.let(Order::of)

/** Only an order that is given may be watched. Before that nobody learns what a plan would lead to. */
internal fun SessionState.gave(order: Order): Boolean = ordering()?.given != null && keptOrder() == order

/** The clock of a question stands from the moment he gives the order: what he watches then is his answer already. */
internal fun SessionState.stopsClock(input: Input): Boolean =
    input is Input.Timeout && input.interaction == interaction?.index && ordering()?.given != null

private fun SessionState.ordering(): ViewState.Ordering? =
    viewState.player.ordering?.takeIf { it.ask == interaction?.index }

/** Nothing changes once the order is given, and nobody walks back to a corner behind him. */
internal fun SessionState.withOrder(intent: Intent.KeepOrder): ViewState {
    val ask = interaction?.index
    if (ask == null || intent.playback != playback || status != SessionStatus.PLAYING) return viewState
    if (ordering()?.given != null || !follows(intent)) return viewState
    val given = false.takeIf { intent.given } // It has not reached the story yet.
    val ordering = ViewState.Ordering(ask, intent.order.target(), given)
    return viewState.copy(player = viewState.player.copy(ordering = ordering))
}

private fun SessionState.follows(intent: Intent.KeepOrder): Boolean {
    val scene = openField() ?: return false
    val fits = if (intent.given) scene.play(intent.order) else Field.view(this, intent.order)
    val behind = keptOrder()?.moves.orEmpty()
    return fits != null && (scene.brief !is FieldBrief.Follow || intent.order.moves.take(behind.size) == behind)
}
