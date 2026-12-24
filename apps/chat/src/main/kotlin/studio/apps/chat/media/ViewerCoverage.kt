package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

private const val NONE = 0

internal val LocalViewerCoverage = staticCompositionLocalOf<ViewerCoverage?> { null }

/** A viewer covers this visit until its exit animation and dialog disposal finish. */
@Stable
internal class ViewerCoverage {
    private var dialogs by mutableIntStateOf(NONE)
    val open: Boolean get() = dialogs > NONE

    /** A previous dialog can leave after its replacement has entered. */
    @Composable
    fun cover() {
        DisposableEffect(this) {
            dialogs++
            onDispose { dialogs-- }
        }
    }
}
