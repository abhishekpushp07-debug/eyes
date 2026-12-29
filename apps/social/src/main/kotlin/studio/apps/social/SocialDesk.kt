package studio.apps.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.media.video.api.VideoEngine
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost

private const val FULL = 1f

/**
 * One social app in front of the player: it draws what is revealed and takes from the story what comes to its pages.
 * The view changes with a line of the story, the frame also with every letter somebody types. Only the first draws anew.
 */
@Composable
internal fun SocialDesk(
    route: AppRoute,
    host: SessionPhoneHost<*, *, *>,
    session: TitleSession,
    video: VideoEngine?,
) {
    val app = route.app
    val frame by session.state.collectAsState()
    val past by produceState(Social.Past.None, session, frame.playback) { value = Social.past(session) }
    val next = remember(frame, app) { Social.attend(frame, app) }
    LaunchedEffect(next) { next?.let(host::intent) }
    val words = remember(host) { SocialWords(host.lex) }
    val show =
        remember(host, past, video) {
            Show(
                photos((host.services as? PhotoServices)?.images) { Social.picture(session.state.value, past, it) },
                video,
            )
        }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(FULL).fillMaxWidth()) {
            val watched = frame.viewState.player.watched
            val desk =
                remember(host, route, frame.playback, frame.view, past, watched, show) {
                    Desk(host, frame, route, past, show)
                }
            key(route.thread, route.at) { Pages(desk) }
        }
        frame.director.draft(remember(host, app) { Social.pages(host.title.cast, app) })?.let { draft ->
            DraftLine(draft, words) { session.playFrom(session.state.value, Input.Send) { _, _ -> } }
        }
    }
}
