package studio.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import kotlinx.collections.immutable.persistentListOf
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.settings.SettingsScreen

/** A solo build has no shelf, refresh operations or dependency on the hub module. */
internal interface LibraryOwner {
    fun returned()

    suspend fun returnToLibrary()
}

@Suppress("UnusedParameter")
internal fun RootHost.createLibrary(data: StartupData): LibraryOwner? = null

/** A failed boot still offers recovery when the library module is absent. */
@Composable
internal fun Library(
    host: RootHost,
    report: () -> Unit,
) {
    val route by host.state.collectAsState()
    val settings by host.settingsVisible.collectAsState()
    if (settings && route is RootState.InTitle) {
        SoloSettings(host)
        return
    }
    val hub = route as? RootState.Hub ?: return
    val failure = hub.message ?: return
    val target = hub.failedTitle ?: soloTitle ?: return
    StudioTheme {
        Column(
            Modifier
                .fillMaxSize()
                .background(Studio.colors.surface0)
                .safeTop()
                .safeBottom()
                .padding(Studio.dimens.space16),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
        ) {
            if (failure == BootResult.Failure.SaveDamaged.message) {
                SaveProblemCard({ host.open(target) }) { host.requestReset(hub) }
                return@Column
            }
            SoloAction(failure) { host.open(target) }
        }
    }
    LaunchedEffect(failure) {
        withFrameNanos { }
        report()
    }
}

@Composable
private fun SoloSettings(host: RootHost) {
    val preferences by host.preferences.collectAsState()
    val close = { host.settingsVisible.value = false }
    BackHandler(onBack = close)
    PreferenceHost(host) { settings, update ->
        StudioTheme(textScale = settings.textScale, reduceMotion = settings.reduceMotion || preferences.reduceMotion) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Studio.colors.surface0)
                    .safeTop()
                    .safeBottom(),
            ) {
                SettingsScreen(settings, persistentListOf(), update, {}, close)
            }
        }
    }
}

@Composable
private fun SoloAction(
    failure: String,
    retry: () -> Unit,
) {
    val context = LocalContext.current
    val action =
        when (failure) {
            BootResult.Failure.NeedsNewerApp.message -> "Update app"
            BootResult.Failure.Storage.message -> "Free some space"
            else -> "Try again"
        }
    var hint by remember(failure) { mutableStateOf<String?>(null) }
    val style = if (failure == BootResult.Failure.Storage.message) Studio.type.body else Studio.type.header
    Text(failure, style = style)
    PrimaryButton(action, { hint = context.handleBootFailure(failure, retry) })
    hint?.let { Text(it) }
}
