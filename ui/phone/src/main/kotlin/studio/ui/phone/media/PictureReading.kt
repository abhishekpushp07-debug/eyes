package studio.ui.phone.media

import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.script.model.ir.Details
import studio.script.model.ir.Target
import studio.ui.phone.plugin.AppPluginHost

/**
 * Some stories go on as soon as the player has read what a picture says about itself, in whatever app it lies open. A
 * writer names the details or the file, and opening the details gives both. A story that stands still hears nothing.
 */
public fun AppPluginHost.readDetails(
    session: TitleSession,
    asset: AssetId,
) {
    val state = session.state.value
    val director = state.director
    if (director.locked || director.gate != null || director.mode in DEAF) return
    val offered = state.interaction?.actTargets ?: return
    val file = Target.File(asset)
    listOf(Details(file), file).firstOrNull { it in offered }?.let { intent(Intent.Play(Input.Act(it))) }
}

private val DEAF = setOf(DirectorMode.PAUSED, DirectorMode.ENDED)
