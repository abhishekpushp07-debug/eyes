package studio.app.book3

import studio.script.model.words.P61Words
import studio.surfaces.coach.Finger
import studio.surfaces.coach.Gesture
import studio.surfaces.leak.LeakPlugin
import studio.ui.phone.plugin.SurfacePlugin

private const val STRIP = 0.6f
private const val MESSAGE = 0.8f

/** Phase 61: who knows, who touched, who watched. */
internal object P61Wiring : PhaseWiring {
    /** From the strip down to one of the player's own messages. They stand at the right, where his own words stand. */
    override val gestures: Map<String, Gesture> =
        mapOf("leak" to Gesture(Finger(STRIP, STRIP), Finger(STRIP, MESSAGE), P61Words.LEAK_COACH))

    override fun tools(at: PlayingTitle): List<SurfacePlugin> = listOf(LeakPlugin(at.owner, at.title, at.card))
}
