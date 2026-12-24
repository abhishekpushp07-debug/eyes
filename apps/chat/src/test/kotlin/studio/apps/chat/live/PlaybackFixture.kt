package studio.apps.chat.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.session.TitleSession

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
