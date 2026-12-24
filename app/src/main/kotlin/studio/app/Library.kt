package studio.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.ui.hub.HubController
import studio.ui.hub.HubScreen
import studio.ui.hub.HubSettings
import studio.ui.hub.HubState
import studio.ui.hub.SettingsScreen
import studio.ui.hub.TitleScreen
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text

@Composable
internal fun Library(
    host: RootHost,
    report: () -> Unit,
) {
    val startup by host.startup.collectAsState()
    val loaded = startup
    if (loaded == null) {
        HubSkeleton()
        return
    }
    val controller =
        remember(host, loaded) {
            HubController(host.scope, host.hubSource(loaded)) { id ->
                host.detail.value = null
                host.open(id)
            }
        }
    val state by controller.state.collectAsState()
    val route by host.state.collectAsState()
    var away by remember(host) { mutableStateOf(false) }
    LaunchedEffect(route) {
        if (route is RootState.Hub && away) controller.returned()
        away = route !is RootState.Hub
    }
    LaunchedEffect(state !is HubState.Loading) {
        if (state !is HubState.Loading) {
            withFrameNanos { }
            report()
        }
    }
    val preferences by host.preferences.collectAsState()
    PreferenceHost(host) { settings, update ->
        StudioTheme(textScale = settings.textScale, reduceMotion = settings.reduceMotion || preferences.reduceMotion) {
            LibraryPage(host, controller, settings, update)
        }
    }
}

@Composable
private fun LibraryPage(
    host: RootHost,
    controller: HubController,
    settings: HubSettings,
    update: (HubSettings) -> Unit,
) {
    val state by controller.state.collectAsState()
    val route by host.state.collectAsState()
    val detail by host.detail.collectAsState()
    val showSettings by host.settingsVisible.collectAsState()
    val installed = (state as? HubState.Ready)?.titles ?: persistentListOf()
    val title = installed.firstOrNull { it.id == detail }
    val close = {
        if (showSettings) host.settingsVisible.value = false else host.detail.value = null
    }
    BackHandler(enabled = showSettings || (route is RootState.Hub && title != null), onBack = close)
    when {
        showSettings -> SettingsScreen(
            settings,
            if (canResetTitles && route is RootState.Hub) installed else persistentListOf(),
            update,
            controller::reset,
            close,
        )
        title != null -> TitleScreen(title, close, controller::open, controller::restartEpisode, controller::reset)
        else -> Column(Modifier.fillMaxWidth()) {
            if (state is HubState.Ready && host.startup.value?.catalog?.getOrNull() != null) {
                (route as? RootState.Hub)?.message?.let { Text(it, Modifier.padding(Studio.dimens.space16)) }
            }
            HubScreen(
                state,
                onTitle = { id -> host.detail.value = id },
                onSettings = { host.settingsVisible.value = true },
                onRetry = controller::refresh,
                onContinue = controller::open,
            )
        }
    }
}

internal fun RootHost.applySessionSettings(
    previous: HubSettings,
    settings: HubSettings,
) {
    (state.value as? RootState.InTitle)?.session?.applyReadingSettings(previous, settings)
}

internal fun TitleSession.applyReadingSettings(
    previous: HubSettings,
    settings: HubSettings,
) {
    if (settings.autoSend != previous.autoSend) setAutoSend(settings.autoSend)
    if (settings.fast != previous.fast) intent(Intent.SetPace(if (settings.fast) Pace.FAST else Pace.NORMAL))
}
