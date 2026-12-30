package studio.surfaces.place

import studio.engine.place.Places
import studio.engine.place.answered
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceHost

/** Hands an answer to the phone while [frame] stands. What nobody asks for and what was given before is a [miss]. */
internal class PlaceDelivery(
    private val session: TitleSession,
    private val frame: SessionState,
    private val host: SurfaceHost<Target>,
    private val miss: (SessionState) -> Unit,
) : SurfaceHost<Target> by host {
    override fun submit(target: Target) {
        val index = frame.interaction?.index ?: return
        session.routeAnswer(frame, Input.Submit(index, target), miss) {
            if (Places.answered(frame, target)) miss(frame) else host.submit(target)
        }
    }
}
