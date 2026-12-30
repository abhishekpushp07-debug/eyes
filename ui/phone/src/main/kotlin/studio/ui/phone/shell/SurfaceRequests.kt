package studio.ui.phone.shell

import studio.engine.query.InteractionView
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

/**
 * A scene has neither a bar nor an app from which he could open a tool, so the one the story waits for opens by itself.
 * A question of the phone waits for his finger, also while the last scene still leaves the screen.
 */
internal fun InteractionView.automaticRequest(inScene: Boolean = false): PluginRequest? =
    when (present) {
        Presentation.DIALOG -> PluginRequest("dialog", this)
        Presentation.CARD -> tool?.let { PluginRequest(it, this, SurfaceStyle.Full) } ?: PluginRequest("card", this)
        Presentation.TOOL -> tool?.takeIf { inScene && context == OpContext.InScene && !dismissible }?.let { PluginRequest(it, this) }
        else -> null
    }

/** Choose from the published director frame. Shell navigation may receive the scene one frame later. */
internal fun PluginRequest.forScene(active: Boolean): PluginRequest =
    if (active && usesSheet && style != SurfaceStyle.Sheet) copy(style = SurfaceStyle.Sheet) else this

internal val PluginRequest.usesSheet: Boolean get() = kind == "card" && interaction.present != Presentation.DIALOG

/** Elsewhere a tool that was put away waits in the bar. In a scene there is no way back to it, so it cannot be put away. */
internal fun PluginRequest.layer(
    key: String,
    inScene: Boolean = false,
): SurfaceRequest<InteractionView> {
    val isTool = interaction.present == Presentation.TOOL
    val layout = if (isTool && kind != "card") SurfaceStyle.Full else style
    val required = !interaction.dismissible && (inScene || !isTool)
    return SurfaceRequest(key, interaction, layout, required, canPin = canPin())
}

internal fun PluginRequest.canPin(): Boolean =
    style == SurfaceStyle.Sheet &&
        (interaction.present == Presentation.TOOL || interaction.present == Presentation.PROOF)

/** Only the page owns an inline notebook choice. Ordinary cards still go through the phone. */
internal fun InteractionView.overlayUnlessInline(inline: InteractionView?): InteractionView? =
    takeUnless { present == Presentation.CARD && this == inline }
