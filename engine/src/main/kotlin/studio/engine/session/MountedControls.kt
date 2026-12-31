package studio.engine.session

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.field.withOrder
import studio.engine.files.SessionFileIndex
import studio.engine.paper.withWriting
import studio.engine.phone.Examination
import studio.engine.phone.examTimeout
import studio.engine.phone.holds
import studio.engine.query.InteractionView
import studio.engine.query.decisionInfo
import studio.engine.query.proofChoices
import studio.engine.query.visiblePins
import studio.engine.query.withDraft
import studio.engine.vm.Input
import studio.script.model.TitleManifest
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

internal fun SessionState.viewAfter(
    intent: Intent,
    screen: DirectorState,
    manifest: TitleManifest,
): ViewState? =
    when (intent) {
        is Intent.View -> intent.state.copy(player = viewState.player)
        is Intent.EditPage -> withDraft(intent, manifest)
        is Intent.Read -> withReadMark(intent, screen).viewState
        is Intent.Route -> withRoute(intent)
        is Intent.Scroll -> withScroll(intent, screen)
        else -> withPlayer(intent)
    }

/** What the save keeps about the player. */
private fun SessionState.withPlayer(intent: Intent): ViewState? =
    when (intent) {
        is Intent.CoachSeen -> withCoachSeen(intent)
        is Intent.DismissNotice -> withDismissedNotice(intent)
        is Intent.KeepOrder -> withOrder(intent)
        is Intent.NamePin -> withPinName(intent)
        is Intent.Lay -> withLaid(intent)
        is Intent.LeaveNight -> withNight(intent)
        is Intent.Watch -> withWatched(intent)
        else -> withWriting(intent)
    }

private fun SessionState.withDismissedNotice(intent: Intent.DismissNotice): ViewState {
    val player = viewState.player
    if (intent.playback != playback || status != SessionStatus.PLAYING) return viewState
    if (intent.seq <= START || intent.seq > view.revealed || intent.seq in player.dismissedNotices) return viewState
    return viewState.copy(player = player.copy(dismissedNotices = player.dismissedNotices.adding(intent.seq)))
}

private fun SessionState.withNight(intent: Intent.LeaveNight): ViewState {
    val same = intent.playback != playback || intent.night == viewState.player.night
    return if (same) viewState else viewState.copy(player = viewState.player.copy(night = intent.night))
}

/** A post is opened once and for all. */
private fun SessionState.withWatched(intent: Intent.Watch): ViewState {
    val player = viewState.player
    val open = intent.playback == playback && status == SessionStatus.PLAYING && player.watched.size < MAX_ENTRIES
    val watched = if (open) player.watched.adding(intent.id) else player.watched
    return if (watched == player.watched) viewState else viewState.copy(player = player.copy(watched = watched))
}

/** Shown in a tool that he sees: the one he is asked with, or the one that stays open beside it. */
internal fun SessionState.withCoachSeen(intent: Intent.CoachSeen): ViewState {
    val prompt = question(intent.interaction) ?: return viewState
    if (intent.playback != playback || status != SessionStatus.PLAYING || !director.interactive()) return viewState
    if (prompt.present != Presentation.TOOL || prompt.tool != intent.kind) return viewState
    if (intent.kind in viewState.coached) return viewState
    return viewState.copy(player = viewState.player.copy(coached = viewState.coached.adding(intent.kind)))
}

internal fun SessionState.withRoute(intent: Intent.Route): ViewState =
    if (intent.playback == playback && status == SessionStatus.PLAYING && reaches(intent)) {
        viewState.copy(route = intent.route, openThread = intent.thread)
    } else {
        viewState
    }

/** A late word from the page of the phone that was just laid down must not open it on the next one. */
private fun SessionState.reaches(intent: Intent.Route): Boolean =
    view.raw.hands.isEmpty() ||
        (!director.locked && intent.thread?.let { view.holds(OpContext.InThread(it)) } != false)

/** Merge just this thread's position into the latest route, read marks and search history. */
internal fun SessionState.withScroll(
    intent: Intent.Scroll,
    screen: DirectorState,
): ViewState {
    val thread = OpContext.InThread(intent.thread)
    if (intent.playback != playback || status != SessionStatus.PLAYING || !screen.interactive()) return viewState
    if (!visiting(thread, screen) && !rereading(thread, screen)) return viewState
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

/** A conversation that was over before the story began is read in the files, where no thread is in front. */
private fun SessionState.rereading(
    thread: OpContext.InThread,
    screen: DirectorState,
): Boolean {
    val last = view.items(thread).lastOrNull() ?: return false
    return last.seq < START && screen.focus is OpContext.InApp && director.focus == screen.focus
}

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
    files: SessionFileIndex? = null,
    exam: Examination? = null,
): Boolean {
    if (!matches(expected, screen)) return false
    if (input == Input.Send) return screen.canFinish(expected.director)
    return screen.acceptsDecision(input, view.raw.seq) && lets(screen, input, files, exam)
}

private fun SessionState.lets(
    screen: DirectorState,
    input: Input,
    files: SessionFileIndex?,
    exam: Examination?,
): Boolean =
    when (input) {
        is Input.PinIt -> input.pin in view.offers
        is Input.SavePin -> files?.canSaveArchive(this, input) == true
        is Input.Act -> interaction?.acceptsAction(input) == true
        is Input.Fill -> acceptsPage(screen, input)
        is Input.Timeout -> screen.letsPass || examTimeout(exam) == input
        else -> allowsDecision(input)
    }

private fun DirectorState.canFinish(expected: DirectorState): Boolean =
    focus != null && expected.sendContextMatches() && sendContextMatches()

private fun InteractionView.acceptsAction(input: Input.Act): Boolean =
    present == Presentation.ACTION && input.target !is Target.Pick && input.target in actTargets

private fun SessionState.acceptsPage(
    screen: DirectorState,
    input: Input.Fill,
): Boolean {
    val world = view.raw
    return (screen.focus ?: world.context) is OpContext.InApp &&
        world.pending.page == input.page && input.page !in world.pages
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
            acceptsProof(prompt, input)
        }

        is Input.Submit -> {
            question(input.interaction)?.acceptsTarget(input) == true
        }

        is Input.Hint -> {
            canAsk(prompt, input)
        }

        is Input.Dismiss -> {
            prompt.dismissible && prompt.index == input.interaction
        }

        else -> {
            false
        }
    }
}

private fun SessionState.acceptsProof(
    prompt: InteractionView,
    input: Input.Present,
): Boolean {
    if (prompt.present == Presentation.PROOF && prompt.index == input.interaction) return true
    if (input.interaction !in view.raw.pending.optional) return false
    return proofChoices(input.pin.value, visiblePins()).any {
        it.index == input.interaction && director.focus == OpContext.InThread(it.line.thread)
    }
}

private fun SessionState.canAsk(
    prompt: InteractionView,
    input: Input.Hint,
): Boolean = prompt.index == input.interaction && (decisionInfo(prompt)?.remaining ?: NO_HINTS) > NO_HINTS

private const val NO_HINTS = 0

private fun InteractionView.offers(
    input: Input.Choose,
    focused: Boolean,
): Boolean =
    (present != Presentation.REPLY || focused) && index == input.interaction &&
        options.any { it.index == input.option && !it.tried }

private fun InteractionView.acceptsTarget(input: Input.Submit): Boolean =
    index == input.interaction && input.target !is Target.Pick &&
        (present == Presentation.TOOL || present == Presentation.ACTION)

/** A call lies over the lock screen, and there it can be answered. */
internal fun DirectorState.interactive(): Boolean =
    (!locked || call.live != null) && gate == null && mode != DirectorMode.PAUSED && mode != DirectorMode.ENDED

private fun DirectorState.sendContextMatches(): Boolean =
    when (mode) {
        DirectorMode.REVEALING -> composing?.context == focus
        DirectorMode.IDLE -> ready?.context == focus
        else -> false
    }

private const val START = 0
