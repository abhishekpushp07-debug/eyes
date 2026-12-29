package studio.app.book3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.LifecycleStartEffect
import studio.app.RootHost
import studio.app.RootState

/** Null in the previews and tests of a phone that nobody was invited to. */
internal val LocalPanel = staticCompositionLocalOf<PanelHost?> { null }

/**
 * Around everything that the app shows. The door of a sealed title lies over it, because until it is open there is
 * nothing behind it that could be read. The playing is watched from here and not from the phone, which goes away and
 * comes back whenever he looks into the settings.
 */
@Composable
internal fun PanelGate(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val panel = host.graph.panel ?: return content()
    val door by panel.door.collectAsState()
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPanel provides panel) {
            Box(if (door == null) Modifier else Modifier.clearAndSetSemantics { }) { content() }
        }
        door?.let { PanelDoor(panel, it) }
    }
    Watched(host, panel)
    Fallen(host, panel)
}

/** The report of a crash stays where it is. The panel learns only that there was one, and in which title. */
@Composable
private fun Fallen(
    host: RootHost,
    panel: PanelHost,
) {
    val crash by host.graph.recovery.prompt
        .collectAsState()
    LaunchedEffect(panel, crash) { crash?.title?.let(panel::fell) }
}

/** Alone, so that nothing above it is composed again when a title opens. */
@Composable
private fun Watched(
    host: RootHost,
    panel: PanelHost,
) {
    val route by host.state.collectAsState()
    val playing = route as? RootState.InTitle ?: return
    LaunchedEffect(panel, playing.session) {
        val graph = host.graph
        panel.play(playing.titleId, playing.session) { key ->
            host.title.value?.let { graph.cache.find(key, it) } ?: graph.packs.episode(key).getOrNull()
        }
    }
    LifecycleStartEffect(panel, playing.session) {
        panel.here()
        onStopOrDispose { panel.away() }
    }
}
