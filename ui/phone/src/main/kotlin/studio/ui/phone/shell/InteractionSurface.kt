package studio.ui.phone.shell

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.engine.query.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/**
 * Pass the originating view to the session so it can reject an obsolete request.
 * Return true only when the session has consumed this presentation.
 */
internal fun SurfaceRequest<InteractionView>.interactionSurface(
    active: () -> Overlay?,
    dispatch: (PhoneAction<Nothing>) -> Unit,
    accept: (InteractionView, Input) -> Boolean,
): SurfaceLayer<Target, InteractionView> =
    SurfaceLayer(copy(required = required || !view.dismissible), view.options.size, active, dispatch) { result ->
        view.input(result)?.let { accept(view, it) } ?: false
    }

/** Bind a request to the revealed world it was drawn from. Return acknowledgements on the UI scope. */
internal fun <R, Request, Services> PhoneMount<R, Request, Services>.sessionSurface(
    owner: TitleSession,
    request: SurfaceRequest<InteractionView>,
    ui: CoroutineScope,
): SurfaceLayer<Target, InteractionView>? {
    var bound = owner.state.value
    val prompt = bound.interaction ?: return null
    if (!isMounted(owner, ui) || prompt != request.view) return null
    val layer =
        SurfaceLayer.awaiting<Target, InteractionView>(
            request.copy(required = request.required || !prompt.dismissible),
            prompt.options.size,
            controller,
            ui,
        ) { result, complete ->
            val current = owner.state.value
            val input = prompt.input(result)
            if (!isMounted(owner, ui) || current.view !== bound.view || input == null) {
                complete(false)
            } else {
                owner.playFrom(current, input) { accepted, _ ->
                    ui.launch { complete(accepted) }
                }
            }
        }
    // A saved message changes the visible inventory while a tool is minimized. Rebind only on
    // that owner's explicit reopen, never during delivery of a retained click.
    layer.onReopen {
        val frame = owner.state.value
        if (!host.attachedTo(owner) || !frame.sameQuestion(bound)) return@onReopen false
        bound = frame
        true
    }
    return layer
}

private fun PhoneMount<*, *, *>.isMounted(
    owner: TitleSession,
    ui: CoroutineScope,
): Boolean = ui.isActive && host.attachedTo(owner)

private fun SessionState.sameQuestion(previous: SessionState): Boolean =
    playback == previous.playback &&
        episode == previous.episode &&
        view.revealed == previous.view.revealed &&
        interaction == previous.interaction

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
