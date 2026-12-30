package studio.apps.evidence.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import studio.kernel.PinId

/** What a phase adds to the page of a pin of the story, below its words. The phase draws nothing for a pin that is not its own. */
public val LocalPinPage: ProvidableCompositionLocal<@Composable (PinId) -> Unit> = staticCompositionLocalOf { {} }
