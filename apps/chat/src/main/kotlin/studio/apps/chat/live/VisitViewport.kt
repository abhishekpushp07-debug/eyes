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
import studio.apps.chat.thread.ReadTracking
import studio.kernel.ThreadId

/** Snapshot the displayed rows and the current reveal selector together, including arrivals after entry. */
internal data class VisitRows(
    val displayed: Set<Long>,
    val revealed: Set<Long>,
)

/** Hoist once per visit alongside ReadTracking. The phone owns dwell deadlines and the session writer. */
@Stable
internal class VisitViewport(
    val thread: ThreadId,
    private val tracking: ReadTracking,
    private val uptimeMs: () -> Long,
    private val observe: (ThreadId, Set<Long>, Long) -> Unit,
) {
    /** One binding per uninterrupted period of visibility, used only on the UI thread. */
    inner class Binding {
        private var attached = true

        fun display(rows: VisitRows) {
            if (!attached) return
            publish(rows.displayed, rows.revealed, true)
        }

        fun close() {
            if (!attached) return
            attached = false
            publish(emptySet(), emptySet(), false)
        }
    }

    private fun publish(
        displayed: Set<Long>,
        revealed: Set<Long>,
        focused: Boolean,
    ) {
        val batch = tracking.batch(displayed, focused, uptimeMs(), revealed)
        tracking.report(batch) {
            if (it.thread == thread) observe(it.thread, it.visible, it.nowMs)
        }
    }
}

/** A covered thread keeps its arrival chip, but contributes no exposure until it is visible again. */
@Composable
internal fun observeVisitViewport(
    viewport: VisitViewport,
    focus: ConversationFocus,
    rows: () -> VisitRows,
) {
    if (focus.visibleThread != viewport.thread || focus.coveredByViewerOrInfo) return
    val currentRows by rememberUpdatedState(rows)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewport, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val binding = viewport.Binding()
            try {
                snapshotFlow { currentRows() }.collect(binding::display)
            } finally {
                binding.close()
            }
        }
    }
}
