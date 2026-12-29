package studio.engine.bench

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.Moment
import studio.script.model.ir.Target

/**
 * Whether the player may say [target] yet. A recording that has not been shown cannot be named, not even wrongly and not by a
 * row of the list. A time names nothing: it takes one shown hour to lay, and which one it was, nobody asks.
 */
internal fun TitleSession.visibleSound(
    frame: SessionState,
    target: Target,
): Boolean =
    when (target) {
        is Moment -> target.clip in frame.view.broughtFiles()
        is Target.Hotspot -> target.asset in frame.view.broughtFiles()
        is Target.File -> target.id in frame.view.broughtFiles()
        is Target.Time -> revealedSound(frame)?.hours?.isNotEmpty() == true
        else -> false
    }

/** The kind of answer the question takes, which its keys show anyway. Which one is right stays inside. */
internal fun TitleSession.benchForm(frame: SessionState): Bench.Form? {
    if (state.value !== frame || frame.decisionContext == null) return null
    val question = frame.interaction?.takeIf { it.tool == BENCH } ?: return null
    val options =
        frame.view.pack
            ?.interactions
            ?.getOrNull(question.index)
            ?.options
            .orEmpty()
    return options.firstNotNullOfOrNull { option -> option.targets.firstNotNullOfOrNull(::form) }
}

private fun form(target: Target): Bench.Form? =
    when (target) {
        is Moment -> Bench.Form.MOMENT
        is Target.Hotspot -> Bench.Form.SIDE
        is Target.Time -> Bench.Form.CLOCK
        is Target.File -> Bench.Form.ROOMS
        else -> null
    }

internal const val BENCH = "bench"
