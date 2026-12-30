package studio.apps.social

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.media.video.api.VideoEngine
import studio.script.model.Cast
import studio.script.model.words.P63Words
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

private const val FULL = 1f

/** What stays the same object for a whole playback: the run of the story, the one player of the phone, and where a search may take its time. */
@Immutable
internal class Playing(
    val session: TitleSession,
    val video: VideoEngine? = null,
    val background: CoroutineContext = EmptyCoroutineContext,
)

/**
 * One social app in front of the player. The view changes with a line of the story, the frame also with every letter
 * somebody types. Only the first draws anew.
 */
@Composable
internal fun SocialDesk(
    route: AppRoute,
    host: SessionPhoneHost<*, *, *>,
    playing: Playing,
) {
    val session = playing.session
    var past by remember(session) { mutableStateOf<Social.Past?>(null) }
    Attending(
        route.app,
        host,
        playing,
        // While last night is still being read nobody knows whose post it is, and to call it a new one would be wrong.
        { words, frame -> past?.let { words.place(host.title.cast, Social.replyTo(frame, it)) }.orEmpty() },
    ) { frame ->
        LaunchedEffect(session, frame.playback) { past = Social.past(session) }
        CompositionLocalProvider(LocalAnswering provides session.rememberAnswering(frame)) {
            Open(route, host, playing, frame, past ?: Social.Past.None)
        }
    }
}

/** Where his words go once he puts them up. */
private fun SocialWords.place(
    cast: Cast,
    to: ContactId?,
): String {
    val name = cast.contacts.find { it.id == to }?.name ?: return this[P63Words.DRAFT_NEW]
    return this[P63Words.COMMENT_TO, "name" to name]
}

@Composable
private fun Open(
    route: AppRoute,
    host: SessionPhoneHost<*, *, *>,
    playing: Playing,
    frame: SessionState,
    past: Social.Past,
) {
    val session = playing.session
    val show =
        remember(host, past, playing) {
            Show(
                photos((host.services as? PhotoServices)?.images) { Social.picture(session.state.value, past, it) },
                playing.video,
                playing.background,
            )
        }
    val watched = frame.viewState.player.watched
    val desk =
        remember(host, route, frame.playback, frame.view, past, watched, show) {
            Desk(host, frame, route, past, show)
        }
    key(route.thread, route.at) { Pages(desk) }
}

/**
 * What every app does whose pages are written by people: it takes from the story what comes to its pages, and the words of
 * the player's own character stand below them until he puts them up.
 */
@Composable
internal fun Attending(
    app: AppId,
    host: SessionPhoneHost<*, *, *>,
    playing: Playing,
    place: (SocialWords, SessionState) -> String = { _, _ -> "" },
    content: @Composable (SessionState) -> Unit,
) {
    val session = playing.session
    val frame by session.state.collectAsState()
    val next = remember(frame, app) { Social.attend(frame, app) }
    LaunchedEffect(next) { next?.let(host::intent) }
    val words = remember(host) { SocialWords(host.lex) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(FULL).fillMaxWidth()) { content(frame) }
        frame.director.draft(remember(host, app) { Social.pages(host.title.cast, app) })?.let { draft ->
            DraftLine(draft, if (draft.open) place(words, frame) else "", words) {
                session.playFrom(session.state.value, Input.Send) { _, _ -> }
            }
        }
    }
}

internal fun SessionPhoneHost<*, *, *>.appName(app: AppId): String =
    title.manifest.apps
        .first { it.id == app }
        .label
