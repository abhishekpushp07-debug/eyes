package studio.app.book3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import studio.app.RootHost
import studio.kernel.TitleId
import studio.panel.PanelDesk
import studio.panel.PanelRecord
import studio.script.model.Words
import studio.script.model.words.P57PageWords
import studio.ui.kit.layout.safeTop
import studio.ui.settings.LocalSettingsRows
import studio.ui.settings.SettingsRow
import studio.ui.settings.panel.LostMe
import studio.ui.settings.panel.LostMeState

/** Phase 57: the player panel. All of it is absent for somebody who was not invited or does not want to be counted. */
internal object P57Wiring : PhaseWiring {
    /** One line in the settings for each title in which he is an invited player. */
    @Composable
    override fun Outside(
        host: RootHost,
        content: @Composable () -> Unit,
    ) {
        val panel = LocalPanel.current ?: return content()
        val titles by panel.invitedTo.collectAsState()
        val words = remember { Words.of(null) }
        val rows =
            titles.map {
                SettingsRow(words.text(P57PageWords.PAGE_HEAD), words.text(P57PageWords.PAGE_STAYS), "") {
                    panel.openPage(it)
                }
            }
        CompositionLocalProvider(LocalSettingsRows provides LocalSettingsRows.current.addingAll(rows), content)
    }

    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
            val panel = LocalPanel.current ?: return@Box
            val desk by panel.desk.collectAsState()
            desk?.let { Ring(panel, at.title.manifest.id, it) }
        }
    }
}

@Composable
private fun Ring(
    panel: PanelHost,
    id: TitleId,
    desk: PanelDesk,
) {
    val page by desk.page.collectAsState()
    if (page.yes.counts == null) return
    val state =
        remember(panel, desk) {
            LostMeState(
                line = { desk.line.value },
                keep = { at, why -> panel.atDesk(id) { it.tap(at, why) } },
                write = { at, why -> panel.atDesk(id) { it.lost(at, why) } },
            )
        }
    val line = desk.line.collectAsState()
    val lost by remember(desk) { derivedStateOf { page.records.any { it is PanelRecord.Lost && it.at == line.value } } }
    val kept by desk.kept.collectAsState()
    val held by desk.noted.collectAsState()
    LifecycleStartEffect(state) { onStopOrDispose { state.settle() } }
    LostMe(state, Modifier.safeTop(), lost, kept, held)
}
