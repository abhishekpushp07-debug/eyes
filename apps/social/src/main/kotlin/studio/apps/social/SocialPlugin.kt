package studio.apps.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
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
): AppPlugin = SocialPlugin(title, session, video)

private class SocialPlugin(
    title: TitlePack?,
    private val session: TitleSession?,
    private val video: VideoEngine?,
) : AppPlugin {
    override val kind = "social"
    override val labelKey = "app.social"
    override val defaultIcon get() = Icons.Image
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
            key(route.app, session) { SocialDesk(route, host, session, video) }
        }
    }
}
