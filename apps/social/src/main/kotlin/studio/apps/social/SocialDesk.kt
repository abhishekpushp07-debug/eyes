package studio.apps.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import studio.apps.social.feed.Faces
import studio.apps.social.feed.FeedActs
import studio.apps.social.feed.FeedScreen
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost

private const val FULL = 1f

/** One social app in front of the player: it draws what is revealed and takes from the story what comes to its pages. */
@Composable
internal fun SocialDesk(
    app: AppId,
    host: SessionPhoneHost<*, *, *>,
    session: TitleSession,
) {
    val frame by session.state.collectAsState()
    val past by produceState(Social.Past.None, session, frame.playback) { value = Social.past(session) }
    val next = remember(frame, app) { Social.attend(frame, app) }
    LaunchedEffect(next) { next?.let(host::intent) }
    val words = remember(host) { SocialWords(host.lex) }
    val picture =
        remember(host, past) {
            photos((host.services as? PhotoServices)?.images) { Social.picture(session.state.value, past, it) }
        }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(FULL).fillMaxWidth()) { Feed(app, host, frame, past, picture) }
        frame.director.draft(remember(host, app) { Social.pages(host.title.cast, app) })?.let { draft ->
            DraftLine(draft, words) { session.playFrom(session.state.value, Input.Send) { _, _ -> } }
        }
    }
}

/** The world changes with a step of the story, the frame also with every letter somebody types. Only the first draws a feed anew. */
@Composable
private fun Feed(
    app: AppId,
    host: SessionPhoneHost<*, *, *>,
    frame: SessionState,
    past: Social.Past,
    picture: PictureSlot,
) {
    val watched = frame.viewState.player.watched
    val feed = remember(frame.view, past) { Social.feed(frame, app, past) }
    val face =
        remember(feed, watched) {
            val title =
                host.title.manifest.apps
                    .first { it.id == app }
                    .label
            Faces(host.title.cast, host.lex, { Social.picture(frame, past, it) }, watched::contains).feed(title, feed)
        }
    val acts =
        remember(host, frame.playback) {
            FeedActs(open = {}, page = {}, story = { host.intent(Intent.Watch(frame.playback, it)) }, search = {})
        }
    FeedScreen(face, acts, picture)
}
