package studio.apps.social.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.apps.social.Attending
import studio.apps.social.appName
import studio.apps.social.feed.Faces
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost

/** The live room of one app. There is one page: what is over cannot be opened again, not even by a link. */
@Composable
internal fun StreamDesk(
    route: AppRoute,
    host: SessionPhoneHost<*, *, *>,
    session: TitleSession,
) = Attending(route.app, host, session) { frame ->
    val app = route.app
    val name = remember(host, app) { host.appName(app) }
    val room = remember(host, app, frame) { host.faces(frame, name).of(Social.room(frame, app), frame.view.storyClock) }
    val keep =
        remember(host, session, app) {
            { id: String ->
                val now = session.state.value
                val line = Social.room(now, app).said.find { it.id() == id }
                line?.let { Social.keep(now, it) }?.let { host.intent(Intent.Play(it)) } ?: Unit
            }
        }
    StreamPage(room, keep)
}

private fun SessionPhoneHost<*, *, *>.faces(
    frame: SessionState,
    name: String,
): RoomFaces {
    val faces = Faces(title.cast, lex, { Social.picture(frame, Social.Past.None, it) }, seen = { false })
    return RoomFaces(faces, name) { Social.keep(frame, it) != null }
}
