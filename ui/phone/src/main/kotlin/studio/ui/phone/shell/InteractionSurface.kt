package studio.ui.phone.shell

import kotlinx.coroutines.CoroutineScope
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

/** Bind a request to the revealed world it was drawn from. Return acknowledgements on the UI scope. */
internal fun <R, Request, Services> PhoneMount<R, Request, Services>.sessionSurface(
    owner: TitleSession,
    request: SurfaceRequest<InteractionView>,
    ui: CoroutineScope,
    choices: ToolChoices? = null,
): SurfaceLayer<Target, InteractionView>? {
    var bound = owner.state.value
    val prompt = request.view
    if (!isMounted(owner, ui) || bound.interaction != prompt) return null
    val extra = choices?.forHiddenOptions(bound, prompt)
    val layer =
        SurfaceLayer.awaiting<Target, InteractionView>(
            request.forDisplay(),
            extra?.size ?: prompt.options.size,
            controller,
            ui,
        ) { result, complete ->
            val current = owner.state.value
            val finish = outcomeReceipt(current, result, ui, complete)
            if (current.view !== bound.view || !isMounted(owner, ui)) {
                complete(false)
            } else if (request.returnsToQuestion(result)) {
                // Back closes the instrument, never the question in the journal.
                complete(true)
            } else if (result is SurfaceResult.Choose && extra != null) {
                val choice = extra.getOrNull(result.index)
                choices.submitExtra(current, choice, finish::post)
            } else {
                owner.submitInput(current, prompt.input(result), finish)
            }
        }
    // A saved message changes the visible inventory while a tool is minimized. Rebind only on
    // that owner's explicit reopen, never during delivery of a retained click.
    layer.onReopen {
        val frame = owner.state.value
        if (!mayReopen(owner, ui, frame, bound)) return@onReopen false
        bound = frame
        true
    }
    return layer
}

private fun PhoneMount<*, *, *>.isMounted(
    owner: TitleSession,
    ui: CoroutineScope,
): Boolean = ui.isActive && host.attachedTo(owner)

private fun PhoneMount<*, *, *>.mayReopen(
    owner: TitleSession,
    ui: CoroutineScope,
    frame: SessionState,
    previous: SessionState,
): Boolean = isMounted(owner, ui) && frame.sameQuestion(previous)

/** On the line she may still finish her sentence after she has asked. It is the same question then too. */
private fun SessionState.sameQuestion(previous: SessionState): Boolean =
    playback == previous.playback &&
        episode == previous.episode &&
        view.revealed >= previous.view.revealed &&
        interaction == previous.interaction

/** A message is followed into the conversation it was sent to. Every other answer leads back to its question. */
private fun SessionState.goesTo(result: SurfaceResult<Target>): Ctx? =
    when (result) {
        is SurfaceResult.Choose -> decisionContext
        is SurfaceResult.Submit -> sentTo(result.target) ?: decisionContext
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
    // A code is said to nobody. Whoever opens a phone stands on its home and has not opened a conversation.
    // And whoever is asked on the line goes back to the call, which has no page of its own in the phone underneath.
    val target = frame.goesTo(result).takeIf { frame.interaction?.tool != UNLOCK && it != frame.callLine }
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

private fun ToolChoices.forHiddenOptions(
    frame: SessionState,
    prompt: InteractionView,
): List<OptionView>? = if (prompt.options.isEmpty()) options(frame) else null

private fun ToolChoices?.submitExtra(
    current: SessionState,
    option: OptionView?,
    complete: (Boolean) -> Unit,
) {
    if (option == null || this == null || !confirm(current, option, complete)) complete(false)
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
