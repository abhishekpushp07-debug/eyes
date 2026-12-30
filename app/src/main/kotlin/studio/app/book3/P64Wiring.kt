package studio.app.book3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import studio.app.LocalTitleFeedback
import studio.app.RootHost
import studio.apps.calls.CallsPlugin
import studio.ui.phone.call.CallSlot
import studio.ui.phone.call.LocalCallSlot
import studio.ui.settings.LocalSettingsRows

/** Phase 64: calls over the whole phone, and the clock of the player. */
internal object P64Wiring : PhaseWiring {
    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        LocalTitleFeedback.current?.let { CallVoice(at.owner, it.audio) }
        val room =
            remember(at.owner) {
                val calls = CallsPlugin(at.owner)
                val slot: CallSlot = { host, open, leave -> calls.Call(host, open, leave = leave) }
                slot
            }
        CompositionLocalProvider(LocalCallSlot provides room) {
            RealCall(at.owner) {
                LocalPlayerClock.current?.Running(at.owner, at.title.manifest.id, content) ?: content()
            }
        }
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
