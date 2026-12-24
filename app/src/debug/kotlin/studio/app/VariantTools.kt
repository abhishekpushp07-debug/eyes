package studio.app

import androidx.compose.runtime.Composable
import studio.app.debug.DebugMenu

@Composable
internal fun VariantTools(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    DebugMenu(host, content)
}
