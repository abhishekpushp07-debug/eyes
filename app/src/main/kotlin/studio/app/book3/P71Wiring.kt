package studio.app.book3

import studio.surfaces.statement.StatementPlugin
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 71: the statement he writes himself. Two words and a speech are asked on the card until their pages are built. */
internal object P71Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> =
        listOf(StatementPlugin(at.owner, at.title.cast, at.card))
}
