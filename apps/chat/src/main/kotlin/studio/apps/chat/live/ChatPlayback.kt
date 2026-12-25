package studio.apps.chat.live

import androidx.compose.runtime.Stable
import kotlinx.coroutines.flow.map
import studio.apps.chat.proof.SubmittedProofs
import studio.engine.director.DirectorState
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession

private val hidden = DirectorState()

/** Each playback gets fresh observers even if the next episode reuses every thread and sequence. */
@Stable
internal class ChatPlayback(
    val session: TitleSession,
    private val playback: Long,
) {
    val submitted by lazy { SubmittedProofs() }
    val signals = session.state.map(::project)
    val current: DirectorState get() = project(session.state.value)

    fun owns(frame: SessionState): Boolean =
        frame.playback == playback && frame.status == SessionStatus.PLAYING &&
            frame.view.revealed == frame.director.revealed

    private fun project(frame: SessionState): DirectorState = if (owns(frame)) frame.director else hidden
}
