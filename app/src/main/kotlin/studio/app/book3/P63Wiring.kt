package studio.app.book3

import studio.apps.social.socialApp
import studio.script.model.pack.TitlePack

/** Phase 63: the social app. */
internal object P63Wiring : PhaseWiring {
    override fun apps(at: PlayingTitle) = listOf(socialApp(at.title, at.owner, at.tools.media?.video))

    override fun catalog(title: TitlePack?) = listOf(socialApp(title))
}
