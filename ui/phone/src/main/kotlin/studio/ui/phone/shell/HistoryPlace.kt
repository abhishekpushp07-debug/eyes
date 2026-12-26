package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import studio.kernel.ThreadId

/** The page whose reader stands among older messages. A page that leaves never clears its successor. */
@Stable
public class HistoryPlace {
    private var reader by mutableStateOf<Any?>(null)
    internal var beforeFocus: ((ThreadId?) -> Unit)? = null
    public val reading: Boolean get() = reader != null

    internal fun report(
        page: Any,
        reading: Boolean,
    ) {
        if (reading || reader === page) reader = page.takeIf { reading }
    }
}

public val LocalHistoryPlace: ProvidableCompositionLocal<HistoryPlace?> = staticCompositionLocalOf { null }

/** Send the last measured row while the actor still owns this thread's route and focus. */
@Composable
public fun onThreadDeparture(
    thread: ThreadId,
    flush: () -> Unit,
) {
    val place = LocalHistoryPlace.current ?: return
    if (LocalPhonePreview.current) return
    val latest by rememberUpdatedState(flush)
    DisposableEffect(place, thread) {
        // A committed route and its focus loss can arrive before this page is disposed.
        var active = true
        val page: (ThreadId?) -> Unit = { next ->
            if (active && next != thread) latest()
            active = next == thread
        }
        place.beforeFocus = page
        onDispose { if (place.beforeFocus === page) place.beforeFocus = null }
    }
}

/** While its player reads older messages, a conversation keeps the phone from pulsing. A Back preview is not read. */
@Composable
public fun reportHistory(scrolledBack: () -> Boolean) {
    val place = LocalHistoryPlace.current
    if (place == null || LocalPhonePreview.current) return
    val page = remember { Any() }
    LaunchedEffect(place, scrolledBack) {
        try {
            snapshotFlow(scrolledBack).collect { place.report(page, it) }
        } finally {
            place.report(page, false)
        }
    }
}
