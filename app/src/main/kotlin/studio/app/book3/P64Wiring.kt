package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.app.RootHost
import studio.ui.settings.LocalSettingsRows

/** Phase 64: video calls and live rooms. */
internal object P64Wiring : PhaseWiring {
    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        val clock = LocalPlayerClock.current ?: return content()
        clock.Running(at.owner, at.title.manifest.id, content)
    }

    @Composable
    override fun Outside(
        host: RootHost,
        content: @Composable () -> Unit,
    ) {
        val loaded by host.startup.collectAsState()
        // The library keeps its place in the tree. Only the line comes later.
        val line = if (loaded == null) null else remember(host) { PlayerClock(host.graph.settings, host.scope) }.line()
        val rows = LocalSettingsRows.current
        CompositionLocalProvider(LocalSettingsRows provides (line?.let(rows::adding) ?: rows), content)
    }
}
