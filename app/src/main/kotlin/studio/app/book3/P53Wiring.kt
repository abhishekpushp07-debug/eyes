package studio.app.book3

import studio.apps.chat.info.DevicesPlugin
import studio.apps.chat.thread.ConversationFaces
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.surfaces.channel.ChannelPlugin
import studio.surfaces.channel.WayFace
import studio.ui.phone.plugin.SurfacePlugin

/** Phase 53: channels and watchers. */
internal object P53Wiring : PhaseWiring {
    override fun tools(at: PlayingTitle): List<SurfacePlugin> =
        listOf(ChannelPlugin(at.owner, at.title, at.card, at.wayFace()), DevicesPlugin(at.owner, at.card))

    /** Apps and tools never see each other, so the page gets its faces from here. */
    private fun PlayingTitle.wayFace(): WayFace {
        val faces = ConversationFaces(title, owner, tools.media?.images?.forTitle(title))
        return WayFace { way, last ->
            when (way) {
                is Target.Thread -> faces.Conversation(way.id, last)
                is ContactTarget -> faces.Person(way.id, last)
                else -> Unit
            }
        }
    }
}
