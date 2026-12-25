package studio.apps.chat

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** Replay only the prefix that precedes a mounted control. Do not assume a count or the first tool's kind. */
internal fun ExchangeSlot.replayTo(
    session: TitleSession,
    episode: EpisodePack,
    goal: Presentation,
) {
    session.intent(Intent.SetPace(Pace.INSTANT))
    session.intent(Intent.Unlock())
    timer.settle(session)
    repeat(PREFIX_LIMIT) {
        val frame = session.state.value
        if (frame.interaction?.present == goal && frame.view.offers.isEmpty()) return
        val input = frame.beforePrompt(episode)
        session.intent(Intent.Play(input))
        timer.settle(session)
        check(session.state.value.committedInputs == frame.committedInputs.inc())
    }
    error("Requested prompt was absent from the opening")
}

private fun SessionState.beforePrompt(episode: EpisodePack): Input {
    view.offers.keys
        .firstOrNull()
        ?.let { return Input.PinIt(it) }
    val open = interaction
    if (open?.present == Presentation.ACTION) {
        return Input.Act(open.actTargets.filterIsInstance<Target.Thread>().single())
    }
    if (director.ready != null) return Input.Send
    val index = checkNotNull(open).index
    val options = episode.interactions[index].options
    val chosen = options.indexOfFirst { it.result == ChoiceResult.RIGHT }
    check(chosen in options.indices)
    return Input.Choose(index, chosen)
}

private const val PREFIX_LIMIT = 100
