package studio.ui.kit

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** Only a live player supplies this action. A standalone shade has no settings gear. */
public val LocalOpenSettings: ProvidableCompositionLocal<(() -> Unit)?> = staticCompositionLocalOf { null }
