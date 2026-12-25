package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton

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

/** An instrument and the card of a proof are opened by the player. Closing them never answers for him. */
private val SurfaceRequest<InteractionView>.roaming: Boolean
    get() = (canPin && view.present == Presentation.TOOL) || (view.present == Presentation.PROOF && !view.dismissible)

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

private fun SessionState.sameQuestion(previous: SessionState): Boolean =
    playback == previous.playback &&
        episode == previous.episode &&
        view.revealed == previous.view.revealed &&
        interaction == previous.interaction

/** A rejected press stays on the sheet. A late receipt must never navigate beneath its successor. */
private fun <R, Request, Services> PhoneMount<R, Request, Services>.outcomeReceipt(
    frame: SessionState,
    result: SurfaceResult<Target>,
    ui: CoroutineScope,
    complete: (Boolean) -> Unit,
): MountedOutcome {
    val target = if (result is SurfaceResult.Choose || result is SurfaceResult.Submit) frame.decisionContext else null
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
    when (input) {
        null -> outcome.post(false)
        is Input.Choose, is Input.Submit -> playMounted(current, input, outcome::reveal) { outcome.post(false) }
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

/** Only these keep the phone before them. A proof on a card was opened by the player and can always be closed. */
internal val InteractionView.waits: Boolean get() = present != Presentation.PROOF && !dismissible

@Composable
internal fun proofExit(
    prompt: InteractionView,
    leave: () -> Unit,
) {
    if (prompt.present != Presentation.PROOF || !prompt.dismissible) return
    QuietButton(Studio.lexicon.text(LexKeys.PROOF_LEAVE), leave)
}
