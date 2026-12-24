package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text

/** The only route back to a library in a solo build is a failed title boot. */
@Composable
internal fun Library(
    host: RootHost,
    report: () -> Unit,
) {
    val route by host.state.collectAsState()
    val failure = (route as? RootState.Hub)?.message
    if (failure != null) {
        StudioTheme { Text(failure) }
        LaunchedEffect(failure) { report() }
    }
}
