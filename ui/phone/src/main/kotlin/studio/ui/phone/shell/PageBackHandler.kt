package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/** Let a nested page consume back before the phone leaves its app. */
@Composable
public fun PageBackHandler(close: () -> Unit) {
    BackHandler(onBack = close)
}

/** The same for a page that may stand aside for a while. */
@Composable
public fun PageBackHandler(
    enabled: Boolean,
    close: () -> Unit,
) {
    BackHandler(enabled, close)
}
