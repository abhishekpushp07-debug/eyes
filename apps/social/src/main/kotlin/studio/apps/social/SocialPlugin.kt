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
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * The social apps of a title. Without a [session] the kind only has its place in the launcher, without a [video] its reels go by their stills.
 * A search of the feed works in the [background].
 */
public fun socialApp(
    title: TitlePack?,
    session: TitleSession? = null,
    video: VideoEngine? = null,
    background: CoroutineContext = EmptyCoroutineContext,
): AppPlugin =
    PagesPlugin(
        "social",
        title,
        session?.let {
            Playing(it, video, background)
        },
        Icons.Image,
    ) { route, host, playing -> SocialDesk(route, host, playing) }

/** The apps of a title in which somebody goes live. */
public fun streamApp(
    title: TitlePack?,
    session: TitleSession? = null,
): AppPlugin =
    PagesPlugin(
        "stream",
        title,
        session?.let {
            Playing(it)
        },
        Icons.Video,
    ) { route, host, playing -> StreamDesk(route, host, playing) }

private typealias DeskSlot = @Composable (AppRoute, SessionPhoneHost<*, *, *>, Playing) -> Unit

/** Apps whose pages are conversations of the story, drawn by a desk of their own. */
private class PagesPlugin(
    override val kind: String,
    title: TitlePack?,
    private val playing: Playing?,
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
        if (playing == null || route.app !in apps) return
        if (host !is SessionPhoneHost<*, *, *> || !host.attachedTo(playing.session)) return
        CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
            key(route.app, playing) { desk(route, host, playing) }
        }
    }
}
