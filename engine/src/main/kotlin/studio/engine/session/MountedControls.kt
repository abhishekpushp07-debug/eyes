package studio.engine.session

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.query.InteractionView
import studio.engine.vm.Input
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

internal fun SessionState.withRoute(intent: Intent.Route): ViewState =
    if (intent.playback == playback && status == SessionStatus.PLAYING) {
        viewState.copy(route = intent.route, openThread = intent.thread)
    } else {
        viewState
    }

/** Merge just this thread's position into the latest route, read marks and search history. */
internal fun SessionState.withScroll(
    intent: Intent.Scroll,
    screen: DirectorState,
): ViewState {
    val thread = OpContext.InThread(intent.thread)
    if (intent.playback != playback || status != SessionStatus.PLAYING || !screen.interactive()) return viewState
    if (!visiting(thread, screen)) return viewState
    val saved = viewState.scroll
    val row = intent.anchor ?: return viewState.copy(scroll = saved.removing(thread.id))
    if (row.offset !in START until intent.rowHeight || row.seq > screen.revealed) return viewState
    if (view.items(thread).binarySearchBy(row.seq) { it.seq } < START) return viewState
    return viewState.copy(scroll = saved.putting(thread.id, row))
}

private fun SessionState.visiting(
    thread: OpContext.InThread,
    screen: DirectorState,
): Boolean = screen.focus == thread && director.focus == thread && viewState.openThread == thread.id

/** Read marks are UI state. Never journal them as story actions, or infer them from navigation. */
internal fun SessionState.withReadMark(
    intent: Intent.Read,
    screen: DirectorState,
): SessionState {
    if (intent.playback != playback || !screen.interactive() || status != SessionStatus.PLAYING) return this
    val thread = OpContext.InThread(intent.thread)
    if (screen.focus != thread || director.focus != thread) return this
    if (intent.through <= (readThrough[thread.id] ?: START) || intent.through > screen.revealed) return this
    if (view.items(thread).binarySearchBy(intent.through) { it.seq } < START) return this
    val marked = viewState.markRead(thread.id, intent.through)
    return copy(readThrough = marked.readThrough, viewState = marked)
}

internal fun SessionState.allows(
    expected: SessionState,
    screen: DirectorState,
    input: Input,
): Boolean {
    if (!matches(expected, screen)) return false
    return when (input) {
        Input.Send -> screen.focus != null && expected.director.sendContextMatches() && screen.sendContextMatches()
        else -> screen.acceptsDecision(input, view.raw.seq) && allowsDecision(input)
    }
}

private fun SessionState.matches(
    expected: SessionState,
    screen: DirectorState,
): Boolean {
    if (status != SessionStatus.PLAYING || expected.playback != playback || view !== expected.view) return false
    if (!expected.director.interactive() || !screen.interactive() ||
        screen.focus != expected.director.focus
    ) {
        return false
    }
    if (screen.revealed != view.raw.seq || screen.mode != expected.director.mode) return false
    return true
}

/** During a focus wait, the visible page can still hold an outstanding question. */
private fun DirectorState.acceptsDecision(
    input: Input,
    seq: Int,
): Boolean = (mode == DirectorMode.IDLE || mode == DirectorMode.WAITING_FOCUS) && accepts(input, seq)

/** A full-screen sheet temporarily clears thread focus. Replies still belong to their original thread. */
private fun SessionState.allowsDecision(input: Input): Boolean {
    val prompt = interaction ?: return false
    return when (input) {
        is Input.Choose -> {
            prompt.offers(input, director.focus == prompt.context)
        }

        is Input.Present -> {
            prompt.present == Presentation.PROOF && prompt.index == input.interaction
        }

        is Input.Submit -> {
            prompt.acceptsTarget(input)
        }

        is Input.Dismiss -> {
            prompt.dismissible && prompt.index == input.interaction
        }

        else -> {
            false
        }
    }
}

private fun InteractionView.offers(
    input: Input.Choose,
    focused: Boolean,
): Boolean =
    (present != Presentation.REPLY || focused) && index == input.interaction &&
        options.any { it.index == input.option && !it.tried }

private fun InteractionView.acceptsTarget(input: Input.Submit): Boolean =
    index == input.interaction && input.target !is Target.Pick &&
        (present == Presentation.TOOL || present == Presentation.ACTION)

private fun DirectorState.interactive(): Boolean =
    !locked && gate == null && mode != DirectorMode.PAUSED && mode != DirectorMode.ENDED

private fun DirectorState.sendContextMatches(): Boolean =
    when (mode) {
        DirectorMode.REVEALING -> composing?.context == focus
        DirectorMode.IDLE -> ready?.context == focus
        else -> false
    }

private const val START = 0
