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
    val update = failure == BootResult.Failure.NeedsNewerApp.message
    var unavailable by remember(hub) { mutableStateOf(false) }
    StudioTheme {
        Column(
            Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space24),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
        ) {
            Text(failure, style = Studio.type.header)
            PrimaryButton(if (update) "Update app" else "Try again", {
                if (update) unavailable = !context.showUpdate() else host.open(target)
            })
            if (unavailable) Text("Check for updates in your app store.")
        }
    }
    LaunchedEffect(failure) {
        withFrameNanos { }
        report()
    }
}
