package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** The search scrim covers a conversation only while expanded. A minimized query stays mounted. */
public val LocalSearchCoverage: ProvidableCompositionLocal<(@Composable () -> Unit)?> =
    staticCompositionLocalOf { null }
