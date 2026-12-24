package studio.apps.chat.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import studio.kernel.ThreadId

/** One visit is bound to one playback. The phone owns reveal validation, dwell and the read writer. */
@Stable
internal class VisitViewport(
    val thread: ThreadId,
    val expose: suspend (Flow<Set<Long>>) -> Unit,
)

/** Cover, departure and pause cancel the dwell. A scroll updates the rows without restarting the visit. */
@Composable
internal fun observeVisitViewport(
    viewport: VisitViewport,
    focus: ConversationFocus,
    displayed: () -> Set<Long>,
) {
    if (focus.visibleThread != viewport.thread || focus.coveredByViewerOrInfo) return
    val current by rememberUpdatedState(displayed)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewport, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewport.expose(snapshotFlow { current() })
        }
    }
}
