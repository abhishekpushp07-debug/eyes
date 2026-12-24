package studio.apps.chat.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    val signals = session.state.map(::project)
    val current: DirectorState get() = project(session.state.value)

    fun owns(frame: SessionState): Boolean =
        frame.playback == playback && frame.status == SessionStatus.PLAYING &&
            frame.view.revealed == frame.director.revealed

    private fun project(frame: SessionState): DirectorState = if (owns(frame)) frame.director else hidden
}

/** Scope a conversation to this playback without subscribing its layout to individual ticks. */
@Composable
internal fun rememberChatPlayback(session: TitleSession): ChatPlayback {
    val owner = LocalLifecycleOwner.current
    val version = remember(session) { mutableStateOf(session.state.value.playback) }
    LaunchedEffect(session, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            session.state
                .map { it.playback }
                .distinctUntilChanged()
                .collect { version.value = it }
        }
    }
    return remember(session, version.value) { ChatPlayback(session, version.value) }
}
