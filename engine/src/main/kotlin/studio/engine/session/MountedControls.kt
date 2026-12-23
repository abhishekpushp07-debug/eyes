package studio.engine.session

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.vm.Input
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** Read marks are UI state. Never journal them as story actions, or infer them from navigation. */
internal fun SessionState.withReadMark(
    intent: Intent.View,
    screen: DirectorState,
): SessionState {
    if (intent.playback != playback || !screen.interactive() || status != SessionStatus.PLAYING) return this
    val thread = OpContext.InThread(intent.thread)
    if (screen.focus != thread || director.focus != thread) return this
    if (intent.through <= (readThrough[thread.id] ?: START) || intent.through > screen.revealed) return this
    if (view.items(thread).binarySearchBy(intent.through) { it.seq } < START) return this
    return copy(readThrough = readThrough.putting(thread.id, intent.through))
}

internal fun SessionState.allows(
    expected: SessionState,
    screen: DirectorState,
    input: Input,
): Boolean {
    if (!matches(expected, screen)) return false
    return when (input) {
        Input.Send -> expected.director.sendContextMatches() && screen.sendContextMatches()
        is Input.Choose -> screen.mode == DirectorMode.IDLE && allowsReply(input)
        else -> false
    }
}

private fun SessionState.matches(
    expected: SessionState,
    screen: DirectorState,
): Boolean {
    if (status != SessionStatus.PLAYING || expected.playback != playback || view !== expected.view) return false
    if (!expected.director.interactive() || !screen.interactive() || screen.focus == null ||
        screen.focus != expected.director.focus
    ) {
        return false
    }
    if (screen.revealed != view.raw.seq || screen.mode != expected.director.mode) return false
    return true
}

private fun SessionState.allowsReply(input: Input.Choose): Boolean {
    if (director.focus != view.raw.context) return false
    val prompt = interaction ?: return false
    return prompt.index == input.interaction && prompt.present == Presentation.REPLY &&
        prompt.options.any { it.index == input.option && !it.tried }
}

private fun DirectorState.interactive(): Boolean =
    !locked && gate == null && mode != DirectorMode.PAUSED && mode != DirectorMode.ENDED

private fun DirectorState.sendContextMatches(): Boolean =
    when (mode) {
        DirectorMode.REVEALING -> composing?.context == focus
        DirectorMode.IDLE -> ready?.context == focus
        else -> false
    }

private const val START = 0
