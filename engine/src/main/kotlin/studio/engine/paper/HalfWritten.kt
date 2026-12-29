package studio.engine.paper

import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState

/** The page of the open question is kept as it stands, an empty one too. A late touch of an earlier page changes nothing. */
internal fun SessionState.withWriting(intent: Intent): ViewState? {
    if (intent !is Intent.Write) return null
    if (intent.playback != playback || status != SessionStatus.PLAYING ||
        interaction?.index != intent.ask
    ) {
        return viewState
    }
    if (view.pack?.statement(intent.ask) != intent.page.statement) return viewState
    val writing = ViewState.Writing(intent.ask, intent.page.picked)
    return viewState.copy(player = viewState.player.copy(writing = writing))
}
