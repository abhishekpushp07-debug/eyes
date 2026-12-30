package studio.ui.phone.call

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/** Somebody really calls him, and the story stands until he is back. Whoever is on the line in the story is on hold. */
public val LocalOnHold: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
