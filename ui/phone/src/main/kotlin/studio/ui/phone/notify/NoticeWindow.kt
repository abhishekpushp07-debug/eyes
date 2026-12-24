package studio.ui.phone.notify

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Window policy follows the owning playback even if a restart keeps the composition alive. */
@Composable
internal fun noticeWindow(
    notices: SessionNotices,
    openingApp: Boolean,
    scrollingHistory: Boolean = false,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(notices, lifecycle, openingApp, scrollingHistory) {
        kotlinx.coroutines.flow
            .combine(
                notices.state.map { it.playback }.distinctUntilChanged(),
                lifecycle.currentStateFlow,
            ) { playback, state ->
                playback to state.isAtLeast(Lifecycle.State.RESUMED)
            }.distinctUntilChanged()
            .collect { (playback, resumed) ->
                notices.environment(playback, resumed, openingApp, scrollingHistory)
            }
    }
}
