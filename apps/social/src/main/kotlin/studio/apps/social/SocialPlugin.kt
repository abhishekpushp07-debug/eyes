package studio.apps.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.vector.ImageVector
import studio.apps.social.live.StreamDesk
import studio.engine.query.badge
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.media.video.api.VideoEngine
import studio.script.model.pack.TitlePack
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost

/** The social apps of a title. Without a [session] the kind only has its place in the launcher, without a [video] its reels go by their stills. */
public fun socialApp(
    title: TitlePack?,
    session: TitleSession? = null,
    video: VideoEngine? = null,
): AppPlugin =
    PagesPlugin("social", title, session, Icons.Image) { route, host, owner -> SocialDesk(route, host, owner, video) }

/** The apps of a title in which somebody goes live. */
public fun streamApp(
    title: TitlePack?,
    session: TitleSession? = null,
): AppPlugin =
    PagesPlugin("stream", title, session, Icons.Video) { route, host, owner -> StreamDesk(route, host, owner) }

private typealias DeskSlot = @Composable (AppRoute, SessionPhoneHost<*, *, *>, TitleSession) -> Unit

/** Apps whose pages are conversations of the story, drawn by a desk of their own. */
private class PagesPlugin(
    override val kind: String,
    title: TitlePack?,
    private val session: TitleSession?,
    override val defaultIcon: ImageVector,
    private val desk: DeskSlot,
) : AppPlugin {
    override val labelKey = "app.$kind"
    private val apps =
        title
            ?.manifest
            ?.apps
            .orEmpty()
            .filter { it.kind == kind }
            .map { it.id }

    private val pages = title?.let { known -> apps.flatMap { Social.pages(known.cast, it) } }.orEmpty()

    /** One plugin stands for every app of the kind, so the number is theirs together. */
    override fun badge(state: SessionState) = state.badge(pages)

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        if (session == null || route.app !in apps) return
        if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(session)) return
        CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
            key(route.app, session) { desk(route, host, session) }
        }
    }
}
