package studio.app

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
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text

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
    val hub = route as? RootState.Hub ?: return
    val failure = hub.message ?: return
    val target = hub.failedTitle ?: soloTitle ?: return
    val context = LocalContext.current
    val action =
        when (failure) {
            BootResult.Failure.NeedsNewerApp.message -> "Update app"
            BootResult.Failure.Storage.message -> "Free some space"
            else -> "Try again"
        }
    var hint by remember(hub) { mutableStateOf<String?>(null) }
    StudioTheme {
        Column(
            Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space24),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
        ) {
            Text(failure, style = Studio.type.header)
            PrimaryButton(action, {
                hint = context.handleBootFailure(failure) { host.open(target) }
            })
            hint?.let { Text(it) }
        }
    }
    LaunchedEffect(failure) {
        withFrameNanos { }
        report()
    }
}
