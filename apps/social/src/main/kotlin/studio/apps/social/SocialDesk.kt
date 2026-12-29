package studio.apps.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.feed.Faces
import studio.apps.social.feed.FeedActs
import studio.apps.social.feed.FeedScreen
import studio.apps.social.story.StoryActs
import studio.apps.social.story.StoryScreen
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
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
        Column(Modifier.weight(FULL).fillMaxWidth()) { Pages(app, host, frame, past, picture) }
        frame.director.draft(remember(host, app) { Social.pages(host.title.cast, app) })?.let { draft ->
            DraftLine(draft, words) { session.playFrom(session.state.value, Input.Send) { _, _ -> } }
        }
    }
}

/** The view changes with a line of the story, the frame also with every letter somebody types. Only the first draws a feed anew. */
@Composable
private fun Pages(
    app: AppId,
    host: SessionPhoneHost<*, *, *>,
    frame: SessionState,
    past: Social.Past,
    picture: PictureSlot,
) {
    val watched = frame.viewState.player.watched
    val feed = remember(frame.view, past) { Social.feed(frame, app, past) }
    val faces =
        remember(frame.view, past, watched) {
            val art = { id: AssetId -> Social.picture(frame, past, id) }
            Faces(host.title.cast, host.lex, art, { Social.words(frame, it) }, watched::contains)
        }
    var story by rememberSaveable { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    val first = story
    if (first == null) {
        val name =
            host.title.manifest.apps
                .first { it.id == app }
                .label
        val face = remember(feed, faces) { faces.feed(name, feed) }
        val acts = remember { FeedActs(open = {}, page = {}, story = { story = it }) }
        FeedScreen(face, acts, picture, scroll = list)
    } else {
        val shown = remember(feed, faces) { feed.stories.map { faces.story(it, Social.keep(frame, it.line) != null) } }
        val acts =
            StoryActs(
                look = { host.intent(Intent.Watch(frame.playback, it)) },
                keep = { id -> feed.stories.find { it.id == id }?.let { host.keep(frame, it.line) } },
                leave = { story = null },
            )
        StoryScreen(shown.toPersistentList(), first, acts, picture)
    }
}

private fun SessionPhoneHost<*, *, *>.keep(
    frame: SessionState,
    line: Social.Line,
) {
    Social.keep(frame, line)?.let { intent(Intent.Play(it)) }
}
