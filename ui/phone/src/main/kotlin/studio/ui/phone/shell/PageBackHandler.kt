package studio.ui.phone.shell

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

/** Let a nested page consume back before the phone leaves its app. */
@Composable
public fun PageBackHandler(close: () -> Unit) {
    BackHandler(onBack = close)
}
