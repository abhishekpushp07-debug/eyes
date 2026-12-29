package studio.ui.phone.shell

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

internal val LocalSearchKeyboard = compositionLocalOf { false }

@Composable
internal fun privatePhoneInput(content: @Composable () -> Unit) = content()

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun searchInsets(
    insets: WindowInsets = WindowInsets(0, 0, 0, 0),
    content: @Composable (Modifier, Boolean) -> Unit,
) = content(Modifier, false)
