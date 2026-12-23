package studio.ui.phone.shell

import studio.engine.query.InteractionView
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
