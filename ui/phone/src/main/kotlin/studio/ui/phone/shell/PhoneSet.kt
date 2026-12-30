package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import studio.script.model.PhoneProfile

/** What the app reads from the packs for one phone: its two walls, how the locked one moves, its sounds and touches. */
@Immutable
public class PhoneSet(
    internal val home: () -> ImageBitmap?,
    internal val cues: ShellCueOverrides,
    internal val lock: (() -> ImageBitmap?)? = null,
    internal val motion: Modifier? = null,
)

/**
 * Asked for every phone that is taken up, and for no other. So the app never needs to know whose phone it is. A title that
 * is one phone brings its set along with `StoryPhone`.
 */
public val LocalPhoneSets: ProvidableCompositionLocal<(@Composable (PhoneProfile) -> PhoneSet)?> =
    staticCompositionLocalOf { null }
