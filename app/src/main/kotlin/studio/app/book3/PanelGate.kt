package studio.app.book3

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.LifecycleStartEffect
import studio.app.RootHost
import studio.app.RootState
import studio.app.soloTitle
import studio.kernel.TitleId
import studio.panel.PanelDesk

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
    val step by panel.steps.now.collectAsState()
    val page by panel.page.collectAsState()
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPanel provides panel) {
            Box(if (step == null && page == null) Modifier else Modifier.clearAndSetSemantics { }) { content() }
        }
        page?.let { Over { PanelPageScreen(host, panel, it) } }
        step?.takeUnless { page?.state?.run { going || gone } == true }?.let {
            Over {
                PanelStepScreen(
                    host,
                    panel.steps,
                    it,
                )
            }
        }
        Marked(panel)
    }
    PanelSaver(host, panel, page)
    Watched(host, panel)
    Fallen(host, panel)
}

/** A finger that finds nothing here must not find what lies below. */
@Composable
private fun Over(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) { content() }

/** The report of a crash stays where it is. The panel learns only that there was one, and in which title. */
@Composable
private fun Fallen(
    host: RootHost,
    panel: PanelHost,
) {
    val crash by host.graph.recovery.prompt
        .collectAsState()
    LaunchedEffect(panel, crash) { crash?.title?.let { id -> panel.atDesk(id, PanelDesk::fell) } }
}

/** Alone, so that nothing above it is composed again when a title opens. */
@Composable
private fun Watched(
    host: RootHost,
    panel: PanelHost,
) {
    val route by host.state.collectAsState()
    var last by remember { mutableStateOf<TitleId?>(null) }
    val playing = route as? RootState.InTitle
    LaunchedEffect(playing?.titleId) { playing?.let { last = it.titleId } }
    // Back in the library he is asked. An app of one title asks before its next episode, in leaveTitle.
    LaunchedEffect(route is RootState.Hub) { if (route is RootState.Hub && soloTitle == null) last?.let(panel::ask) }
    if (playing == null) return
    LaunchedEffect(panel, playing.session) {
        val graph = host.graph
        panel.play(playing.titleId, playing.session) { key ->
            host.title.value?.let { graph.cache.find(key, it) } ?: graph.packs.episode(key).getOrNull()
        }
    }
    LifecycleStartEffect(panel, playing.session) {
        panel.atDesk(playing.titleId, PanelDesk::back)
        onStopOrDispose { panel.atDesk(playing.titleId, PanelDesk::leave) }
    }
}
