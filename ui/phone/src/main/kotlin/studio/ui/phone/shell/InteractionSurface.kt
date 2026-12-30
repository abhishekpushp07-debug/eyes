package studio.ui.phone.shell

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.callLine
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.phone.examine.UNLOCK

/**
 * Pass the originating view to the session so it can reject an obsolete request.
 * Return true only when the session has consumed this presentation.
 */
internal fun SurfaceRequest<InteractionView>.interactionSurface(
    active: () -> Overlay?,
    dispatch: (PhoneAction<Nothing>) -> Unit,
    accept: (InteractionView, Input) -> Boolean,
): SurfaceLayer<Target, InteractionView> =
    SurfaceLayer(forDisplay(), view.options.size, active, dispatch) { result ->
        returnsToQuestion(result) || (view.input(result)?.let { accept(view, it) } ?: false)
    }

private val SurfaceRequest<InteractionView>.roaming: Boolean
    get() = canPin && view.present == Presentation.TOOL

private fun SurfaceRequest<InteractionView>.forDisplay() = copy(required = required || (!roaming && !view.dismissible))

private fun SurfaceRequest<InteractionView>.returnsToQuestion(result: SurfaceResult<Target>) =
    roaming && result == SurfaceResult.Dismiss

/**
 * Bind a request to its question. The story may publish a line, a presence or a receipt while the tool lies open, and his
 * answer goes to the story as it stands then. In the middle of a line the last thing he gave waits for the end of it, and
 * Back takes it back. When the story asks something else by now, [gone] tells him so, and a press that was waiting never
 * answers the next question. Return acknowledgements on the UI scope.
 */
internal fun <R, Request, Services> PhoneMount<R, Request, Services>.sessionSurface(
    owner: TitleSession,
    request: SurfaceRequest<InteractionView>,
    ui: CoroutineScope,
    choices: ToolChoices? = null,
    gone: () -> Unit = {},
): SurfaceLayer<Target, InteractionView>? {
    val bound = owner.state.value
    val prompt = request.view
    if (!isMounted(owner, ui) || bound.interaction != prompt) return null
    val extra = choices?.forHiddenOptions(bound, prompt)
    val later = LaterAnswer(owner, bound, ui)
    lateinit var layer: SurfaceLayer<Target, InteractionView>
    layer =
        SurfaceLayer.awaiting(
            request.forDisplay(),
            extra?.rows?.size ?: prompt.options.size,
            controller,
            ui,
        ) { result, complete ->
            val current = owner.state.value
            val receipt = later.receipt(current, complete) { layer.finish(result) }
            when {
                !isMounted(owner, ui) -> {
                    complete(false)
                }

                !current.asksTheSame(bound) -> {
                    complete(false)
                    gone()
                }

                // Back closes the instrument, never the question in the journal.
                request.returnsToQuestion(result) -> {
                    complete(true)
                }

                current.decisionContext == null -> {
                    receipt(false)
                }

                else -> {
                    owner.take(current, result, extra, outcomeReceipt(current, result, ui, receipt))
                }
            }
        }
    layer.onReopen { isMounted(owner, ui) && owner.state.value.asksTheSame(bound) }
    return layer
}

private fun PhoneMount<*, *, *>.isMounted(
    owner: TitleSession,
    ui: CoroutineScope,
): Boolean = ui.isActive && host.attachedTo(owner)

/** The question and not the picture: what is tried or shown may have changed, he still answers the same one. */
private fun SessionState.asksTheSame(previous: SessionState): Boolean =
    playback == previous.playback && episode == previous.episode &&
        previous.interaction?.let { stillAsks(it.index) } == true

/** What he has given while the story could not hear it. It goes once, and only to the question that he saw. */
private class LaterAnswer(
    private val owner: TitleSession,
    private val bound: SessionState,
    private val ui: CoroutineScope,
) {
    private var waiting: Job? = null

    /**
     * For what he does now, in the place of whatever still waits. What the story has overtaken or could not hear goes to it
     * [again] when it listens. What it has turned down as it stands in [frame] it would only turn down once more.
     */
    fun receipt(
        frame: SessionState,
        complete: (Boolean) -> Unit,
        again: () -> Unit,
    ): (Boolean) -> Unit {
        waiting?.cancel()
        return { taken ->
            complete(taken)
            if (!taken &&
                (frame.decisionContext == null || owner.state.value !== frame)
            ) {
                waiting = ui.launch { wait(again) }
            }
        }
    }

    private suspend fun wait(again: () -> Unit) {
        val now = owner.state.first { !it.asksTheSame(bound) || it.decisionContext != null }
        if (now.asksTheSame(bound)) again()
    }
}

private fun OptionView.isStillOn(shown: List<OptionView>): Boolean =
    shown.any { it.index == index && it.label == label && !it.tried }

/** A message is followed into the conversation it was sent to. Every other answer leads back to its question. */
private fun SessionState.goesTo(result: SurfaceResult<Target>): Ctx? =
    when (result) {
        is SurfaceResult.Choose -> repliesIn
        is SurfaceResult.Submit -> sentTo(result.target) ?: repliesIn
        SurfaceResult.Dismiss -> null
    }

private fun SessionState.sentTo(way: Target): Ctx? =
    (way as? Target.Thread)?.takeIf { Watch.channel(this) != null }?.let { OpContext.InThread(it.id) }

/** A rejected press stays on the sheet. A late receipt must never navigate beneath its successor. */
private fun <R, Request, Services> PhoneMount<R, Request, Services>.outcomeReceipt(
    frame: SessionState,
    result: SurfaceResult<Target>,
    ui: CoroutineScope,
    complete: (Boolean) -> Unit,
): MountedOutcome {
    // Whoever is asked on the line goes back to the call, which has no page of its own in the phone underneath.
    val target = frame.goesTo(result).takeIf { it != frame.callLine }
    return MountedOutcome(ui) { accepted ->
        complete(accepted)
        if (accepted && target != null && controller.state.overlay == null) navigation.followChoice(target)
    }
}

private class MountedOutcome(
    private val ui: CoroutineScope,
    private val deliver: (Boolean) -> Unit,
) {
    fun post(accepted: Boolean) {
        ui.launch { deliver(accepted) }
    }

    suspend fun reveal() {
        ui.launch { deliver(true) }.join()
    }
}

private fun TitleSession.submitInput(
    current: SessionState,
    input: Input?,
    outcome: MountedOutcome,
) {
    // Behind a pad the phone opens first. Otherwise the player sees its glass once more.
    val leaves = input is Input.Choose || (input is Input.Submit && current.interaction?.tool != UNLOCK)
    when {
        input == null -> outcome.post(false)
        leaves -> playMounted(current, input, outcome::reveal) { outcome.post(false) }
        else -> playFrom(current, input) { accepted, _ -> outcome.post(accepted) }
    }
}

/** The list of last resort, as it stood when the tool was opened. */
private class ExtraRows(
    private val choices: ToolChoices,
    val rows: List<OptionView>,
) {
    fun submit(
        current: SessionState,
        index: Int,
        complete: (Boolean) -> Unit,
    ) {
        val option = rows.getOrNull(index)?.takeIf { it.isStillOn(choices.options(current)) }
        if (option == null || !choices.confirm(current, option, complete)) complete(false)
    }
}

private fun ToolChoices.forHiddenOptions(
    frame: SessionState,
    prompt: InteractionView,
): ExtraRows? = if (prompt.options.isEmpty()) ExtraRows(this, options(frame)) else null

private fun TitleSession.take(
    current: SessionState,
    result: SurfaceResult<Target>,
    extra: ExtraRows?,
    finish: MountedOutcome,
) {
    if (result is SurfaceResult.Choose && extra != null) {
        extra.submit(current, result.index, finish::post)
    } else {
        submitInput(current, current.interaction?.input(result), finish)
    }
}

private fun InteractionView.input(result: SurfaceResult<Target>): Input? =
    when (result) {
        is SurfaceResult.Choose -> {
            options
                .getOrNull(result.index)
                ?.takeUnless { it.tried }
                ?.let { Input.Choose(index, it.index) }
        }

        is SurfaceResult.Submit -> {
            submission(result.target)
        }

        SurfaceResult.Dismiss -> {
            if (dismissible) Input.Dismiss(index) else null
        }
    }

private fun InteractionView.submission(target: Target): Input? =
    when (present) {
        Presentation.PROOF -> (target as? Target.Pin)?.let { Input.Present(index, it.id) }
        Presentation.TOOL, Presentation.ACTION -> if (target is Target.Pick) null else Input.Submit(index, target)
        Presentation.CARD, Presentation.REPLY, Presentation.DIALOG -> null
    }
