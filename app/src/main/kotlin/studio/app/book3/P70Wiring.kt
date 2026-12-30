package studio.app.book3

import studio.surfaces.hearing.HearingPlugin
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 70: hearing and questioning. One room asks all four kinds of question, so his table is the same in all of them. */
internal object P70Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> {
        val room =
            HearingPlugin(
                at.owner,
                at.title.cast,
                at.pack.pins,
                at.card,
                choices = at.tools.feedback.choices,
                coached = at.title.manifest.phone.gestureCoach,
            )
        return listOf(room) + ALIKE.map(room::asked)
    }

    private val ALIKE = listOf("chain", "objection", "plea")
}
