package studio.ui.phone

import studio.engine.query.InteractionView
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.interactionSurface

/** P18.21 uses the real sheet controller. All labels and enabled states come from the public view. */
public class DecisionPlaceholder(
    prompt: InteractionView,
    accept: (InteractionView, Input) -> Boolean,
) {
    private var shell = PhoneUiState<String>()
    public val controls: SurfaceHost<Target> =
        SurfaceRequest("decision", prompt, SurfaceStyle.Sheet, required = false, canPin = false)
            .interactionSurface({ shell.overlay }, { shell = PhoneReducer.reduce(shell, it) }, accept)
            .also { it.present() }
    public val open: Boolean get() = shell.overlay != null
}
