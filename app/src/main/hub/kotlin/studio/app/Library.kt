package studio.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.ui.hub.BootProblem
import studio.ui.hub.BootProblemCard
import studio.ui.hub.HubController
import studio.ui.hub.HubScreen
import studio.ui.hub.HubSettings
import studio.ui.hub.HubState
import studio.ui.hub.SettingsScreen
import studio.ui.hub.TitleScreen
import studio.ui.hub.settings.LocalSoundPreview
import studio.ui.hub.settings.SoundChannel
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.kit.tokens.Sounds

internal typealias LibraryOwner = HubController

internal fun RootHost.createLibrary(data: StartupData): LibraryOwner = HubController(scope, hubSource(data), ::play)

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
    val controller = host.library ?: return
    val state by controller.state.collectAsState()
    LaunchedEffect(state !is HubState.Loading) {
        if (state !is HubState.Loading) {
            withFrameNanos { }
            report()
        }
    }
    val preferences by host.preferences.collectAsState()
    PreferenceHost(host) { settings, update ->
        StudioTheme(textScale = settings.textScale, reduceMotion = settings.reduceMotion || preferences.reduceMotion) {
            Box(Modifier.librarySurface(Studio.colors.surface0)) {
                LibraryPage(host, controller, settings, update, loaded.catalog.getOrNull() != null)
            }
        }
    }
}

private fun Modifier.librarySurface(color: Color): Modifier =
    fillMaxSize()
        .background(color)
        .safeTop()
        .safeBottom()

@Composable
private fun LibraryPage(
    host: RootHost,
    controller: HubController,
    settings: HubSettings,
    update: (HubSettings) -> Unit,
    catalogReady: Boolean,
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
        showSettings -> {
            PreviewSound(host) {
                SettingsScreen(
                    settings,
                    if (canResetTitles && route is RootState.Hub) installed else persistentListOf(),
                    update,
                    controller::reset,
                    close,
                )
            }
        }

        title != null -> {
            TitleScreen(title, close, controller::open, controller::restartEpisode, controller::reset)
        }

        else -> {
            Column(Modifier.fillMaxWidth()) {
                LaunchMessage(host, route, state, controller, catalogReady)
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

@Composable
private fun LaunchMessage(
    host: RootHost,
    route: RootState,
    state: HubState,
    controller: HubController,
    catalogReady: Boolean,
) {
    if (route !is RootState.Hub || state !is HubState.Ready) return
    val failed = route.failedTitle
    if (failed == null) {
        if (catalogReady) {
            route.message?.let { Text(it, Modifier.padding(Studio.dimens.space16)) }
        }
        return
    }
    if (route.message == BootResult.Failure.SaveDamaged.message) {
        SaveProblemCard({ controller.open(failed) }) { host.requestReset(route) }
        return
    }
    if (route.message == BootResult.Failure.AlreadyOpen.message) {
        Column(Modifier.padding(Studio.dimens.space16).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(BootResult.Failure.AlreadyOpen.message)
            PrimaryButton("Try again", { controller.open(failed) }, Modifier.fillMaxWidth())
        }
        return
    }
    BootFailure(failed.value, route.message) { controller.open(failed) }
}

@Composable
internal fun BootFailure(
    titleId: String,
    message: String?,
    retry: () -> Unit,
) {
    val context = LocalContext.current
    var hint by remember(titleId, message) { mutableStateOf<String?>(null) }
    BootProblemCard(bootProblem(message)) {
        hint = context.handleBootFailure(message, retry)
    }
    hint?.let { Text(it, Modifier.padding(Studio.dimens.space16)) }
}

@Composable
private fun PreviewSound(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val sample: (SoundChannel, Float) -> Unit = { channel, volume ->
        val cue =
            when (channel) {
                SoundChannel.INTERFACE -> Sounds.send
                SoundChannel.VOICES -> Sounds.receive
                SoundChannel.ATMOSPHERE -> Sounds.card
            }
        host.sample(cue, volume)
    }
    CompositionLocalProvider(LocalSoundPreview provides sample, content = content)
}

private fun bootProblem(message: String?): BootProblem =
    when (message) {
        BootResult.Failure.NeedsNewerApp.message -> BootProblem.UPDATE
        BootResult.Failure.Storage.message -> BootProblem.STORAGE
        else -> BootProblem.RETRY
    }
