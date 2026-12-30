package studio.ui.phone.shell

import studio.engine.director.DirectorState
import studio.engine.query.InteractionView
import studio.script.model.ir.Presentation
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.plugin.SurfaceRequest as PluginRequest

/**
 * Does the room cover the phone while this is asked? For a tool of the phone the scene gives way once he has read its last
 * line. The question is known before that, and then he already has a home, a bar and his apps before him.
 */
internal fun InteractionView.coveredByRoom(director: DirectorState): Boolean =
    director.scene != null && (present != Presentation.TOOL || inRoom)

/** A room has neither a bar nor an app from which he could open a tool, so the one the story waits for opens by itself. */
internal fun InteractionView.automaticRequest(covered: Boolean = false): PluginRequest? =
    when (present) {
        Presentation.DIALOG -> PluginRequest("dialog", this)
        Presentation.CARD -> tool?.let { PluginRequest(it, this, SurfaceStyle.Full) } ?: PluginRequest("card", this)
        Presentation.TOOL -> tool?.takeIf { covered && !dismissible }?.let { PluginRequest(it, this) }
        else -> null
    }

/** Choose from the published director frame. Shell navigation may receive the scene one frame later. */
internal fun PluginRequest.forScene(active: Boolean): PluginRequest =
    if (active && usesSheet && style != SurfaceStyle.Sheet) copy(style = SurfaceStyle.Sheet) else this

internal val PluginRequest.usesSheet: Boolean get() = kind == "card" && interaction.present != Presentation.DIALOG

/** Elsewhere a tool that was put away waits in the bar. In a room there is no way back to it, so it cannot be put away. */
internal fun PluginRequest.layer(
    key: String,
    covered: Boolean = false,
): SurfaceRequest<InteractionView> {
    val isTool = interaction.present == Presentation.TOOL
    val layout = if (isTool && kind != "card") SurfaceStyle.Full else style
    val required = !interaction.dismissible && (covered || !isTool)
    return SurfaceRequest(key, interaction, layout, required, canPin = canPin())
}

internal fun PluginRequest.canPin(): Boolean =
    style == SurfaceStyle.Sheet &&
        (interaction.present == Presentation.TOOL || interaction.present == Presentation.PROOF)

/** Only the page owns an inline notebook choice. Ordinary cards still go through the phone. */
internal fun InteractionView.overlayUnlessInline(inline: InteractionView?): InteractionView? =
    takeUnless { present == Presentation.CARD && this == inline }
