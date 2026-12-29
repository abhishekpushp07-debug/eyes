package studio.app.book3

import studio.apps.social.socialApp
import studio.apps.social.streamApp
import studio.script.model.pack.TitlePack

/** Phase 63: the social app and the live room. */
internal object P63Wiring : PhaseWiring {
    override fun apps(at: PlayingTitle) =
        listOf(
            socialApp(at.title, at.owner, at.tools.media?.video, at.tools.background),
            streamApp(at.title, at.owner),
        )

    override fun catalog(title: TitlePack?) = listOf(socialApp(title), streamApp(title))
}
