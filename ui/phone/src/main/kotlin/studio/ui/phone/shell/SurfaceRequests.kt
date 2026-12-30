package studio.ui.phone.shell

import studio.engine.query.InteractionView
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

internal fun InteractionView.automaticRequest(): PluginRequest? =
    when (present) {
        Presentation.DIALOG -> PluginRequest("dialog", this)
        Presentation.CARD -> tool?.let { PluginRequest(it, this, SurfaceStyle.Full) } ?: PluginRequest("card", this)
        else -> null
    }

/** Choose from the published director frame. Shell navigation may receive the scene one frame later. */
internal fun PluginRequest.forScene(active: Boolean): PluginRequest =
    if (active && usesSheet && style != SurfaceStyle.Sheet) copy(style = SurfaceStyle.Sheet) else this

internal val PluginRequest.usesSheet: Boolean get() = kind == "card" && interaction.present != Presentation.DIALOG

internal fun PluginRequest.layer(key: String): SurfaceRequest<InteractionView> {
    val canRoam = interaction.present == Presentation.TOOL
    val layout = if (canRoam && kind != "card") SurfaceStyle.Full else style
    return SurfaceRequest(key, interaction, layout, !canRoam && !interaction.dismissible, canPin = canPin())
}

internal fun PluginRequest.canPin(): Boolean =
    style == SurfaceStyle.Sheet &&
        (interaction.present == Presentation.TOOL || interaction.present == Presentation.PROOF)

/** Only the page owns an inline notebook choice. Ordinary cards still go through the phone. */
internal fun InteractionView.overlayUnlessInline(inline: InteractionView?): InteractionView? =
    takeUnless { present == Presentation.CARD && this == inline }
